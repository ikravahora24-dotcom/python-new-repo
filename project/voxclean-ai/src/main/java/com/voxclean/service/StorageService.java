package com.voxclean.service;

import com.voxclean.config.StorageProperties;
import com.voxclean.dto.MediaProbeResult;
import com.voxclean.exception.InvalidMediaException;
import com.voxclean.exception.ResourceNotFoundException;
import com.voxclean.model.MediaFile;
import com.voxclean.model.MediaTypeCategory;
import com.voxclean.model.StorageFolder;
import com.voxclean.repository.MediaFileRepository;
import com.voxclean.utility.FilenameUtils;
import com.voxclean.utility.MediaFormatValidator;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final StorageProperties storageProps;
    private final MediaFileRepository mediaRepo;
    private final FfmpegService ffmpegService;

    private Path rootDir;
    private final Map<StorageFolder, Path> folderPaths = new EnumMap<>(StorageFolder.class);
    private Path tempDir;

    public StorageService(StorageProperties storageProps,
                          MediaFileRepository mediaRepo,
                          FfmpegService ffmpegService) {
        this.storageProps = storageProps;
        this.mediaRepo = mediaRepo;
        this.ffmpegService = ffmpegService;
    }

    @PostConstruct
    public void init() throws IOException {
        rootDir = Path.of(storageProps.getRoot()).toAbsolutePath().normalize();
        for (StorageFolder folder : StorageFolder.values()) {
            Path p = rootDir.resolve(folder.name()).normalize();
            Files.createDirectories(p);
            folderPaths.put(folder, p);
        }
        tempDir = rootDir.resolve("temp").normalize();
        Files.createDirectories(tempDir);
        Files.createDirectories(rootDir.resolve("db").normalize());
        Files.createDirectories(Path.of("./logs").toAbsolutePath().normalize());

        importExistingFilesIfMissingInDb();
    }

    public Path getRootDir() {
        return rootDir;
    }

    public Path getFolderPath(StorageFolder folder) {
        return folderPaths.get(folder);
    }

    public Path getTempDir() {
        return tempDir;
    }

    public Path resolveMediaPath(MediaFile file) {
        StorageFolder folder = StorageFolder.fromString(file.getFolder());
        return FilenameUtils.resolveSafe(getFolderPath(folder), file.getStoredFilename());
    }

    public Path allocateOutputPath(StorageFolder folder, String desiredDisplayName, String extension) {
        String safe = FilenameUtils.sanitizeFilename(desiredDisplayName);
        String unique = FilenameUtils.uniqueStoredName(safe, extension);
        return FilenameUtils.resolveSafe(getFolderPath(folder), unique);
    }

    public MediaFile storeUploadedFile(MultipartFile multipart, StorageFolder targetFolder, boolean allowAnyMedia) {
        if (multipart == null || multipart.isEmpty()) {
            throw new InvalidMediaException("Please select a non-empty file to upload.");
        }
        if (multipart.getSize() > storageProps.getMaxFileBytes()) {
            throw new InvalidMediaException("File exceeds maximum allowed size of "
                    + (storageProps.getMaxFileBytes() / (1024 * 1024)) + " MB.");
        }

        String originalName = FilenameUtils.sanitizeFilename(multipart.getOriginalFilename());
        String ext = FilenameUtils.getExtension(originalName);
        if (ext.isBlank()) {
            throw new InvalidMediaException("File must have a valid extension.");
        }
        if (allowAnyMedia && !MediaFormatValidator.isUploadAllowed(ext)) {
            throw new InvalidMediaException("Unsupported file format: ." + ext);
        }

        String id = UUID.randomUUID().toString();
        String storedFilename = FilenameUtils.uniqueStoredName(originalName, ext);
        Path targetPath = FilenameUtils.resolveSafe(getFolderPath(targetFolder), storedFilename);

        try {
            Files.copy(multipart.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            MediaTypeCategory category = MediaFormatValidator.detectCategory(ext);

            MediaProbeResult probe = null;
            if (category == MediaTypeCategory.AUDIO || category == MediaTypeCategory.VIDEO || category == MediaTypeCategory.IMAGE) {
                try {
                    probe = ffmpegService.probe(targetPath);
                } catch (Exception e) {
                    Files.deleteIfExists(targetPath);
                    throw new InvalidMediaException("File extension ." + ext
                            + " does not match a valid readable media file: " + e.getMessage());
                }
            }

            return saveMediaRecord(id, originalName, storedFilename, targetFolder, category, ext, targetPath, probe, null, null);
        } catch (InvalidMediaException e) {
            throw e;
        } catch (Exception e) {
            try { Files.deleteIfExists(targetPath); } catch (IOException ignored) {}
            throw new InvalidMediaException("Failed to store uploaded file: " + e.getMessage());
        }
    }

    public MediaFile registerGeneratedFile(Path filePath,
                                           StorageFolder folder,
                                           String displayName,
                                           String sourceFileId,
                                           String notes) {
        if (!Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Generated output file not found on disk.");
        }
        String safeDisplay = FilenameUtils.sanitizeFilename(displayName);
        String ext = FilenameUtils.getExtension(filePath.getFileName().toString());
        MediaTypeCategory category = MediaFormatValidator.detectCategory(ext);

        MediaProbeResult probe = null;
        if (category == MediaTypeCategory.AUDIO || category == MediaTypeCategory.VIDEO || category == MediaTypeCategory.IMAGE) {
            try {
                probe = ffmpegService.probe(filePath);
            } catch (Exception e) {
                log.warn("Probe skipped for {}: {}", filePath.getFileName(), e.getMessage());
            }
        }
        String id = UUID.randomUUID().toString();
        try {
            return saveMediaRecord(id, safeDisplay, filePath.getFileName().toString(), folder,
                    category, ext, filePath, probe, sourceFileId, notes);
        } catch (IOException e) {
            throw new RuntimeException("Failed to register generated file metadata: " + e.getMessage(), e);
        }
    }

    public MediaFile writeTextExport(String displayName, String content, String sourceFileId, String notes) {
        String safe = FilenameUtils.sanitizeFilename(displayName);
        String ext = FilenameUtils.getExtension(safe);
        if (ext.isBlank()) ext = "txt";
        Path target = allocateOutputPath(StorageFolder.exports, safe, ext);
        try {
            Files.writeString(target, content, StandardCharsets.UTF_8);
            return registerGeneratedFile(target, StorageFolder.exports, safe, sourceFileId, notes);
        } catch (IOException e) {
            throw new RuntimeException("Failed to write export file: " + e.getMessage(), e);
        }
    }

    public MediaFile getById(String id) {
        return mediaRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Media file not found: " + id));
    }

    public List<MediaFile> listFiles(String folderFilter, String typeFilter, String search, String sortBy, String sortDir) {
        List<MediaFile> items = mediaRepo.findAllByOrderByCreatedAtDesc();

        if (folderFilter != null && !folderFilter.isBlank() && !"all".equalsIgnoreCase(folderFilter)) {
            StorageFolder sf = StorageFolder.fromString(folderFilter);
            items = items.stream().filter(f -> sf.name().equalsIgnoreCase(f.getFolder())).toList();
        }
        if (typeFilter != null && !typeFilter.isBlank() && !"all".equalsIgnoreCase(typeFilter)) {
            String t = typeFilter.trim().toUpperCase(Locale.ROOT);
            items = items.stream().filter(f -> f.getMediaType().name().equals(t)).toList();
        }
        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase(Locale.ROOT);
            items = items.stream().filter(f ->
                    f.getOriginalName().toLowerCase(Locale.ROOT).contains(q)
                            || f.getExtension().toLowerCase(Locale.ROOT).contains(q)
                            || (f.getNotes() != null && f.getNotes().toLowerCase(Locale.ROOT).contains(q))
            ).toList();
        }

        Comparator<MediaFile> comparator = switch (sortBy == null ? "date" : sortBy.toLowerCase(Locale.ROOT)) {
            case "name" -> Comparator.comparing(m -> m.getOriginalName().toLowerCase(Locale.ROOT));
            case "size" -> Comparator.comparingLong(MediaFile::getFileSize);
            default -> Comparator.comparing(MediaFile::getCreatedAt);
        };
        if (!"asc".equalsIgnoreCase(sortDir)) {
            comparator = comparator.reversed();
        }
        return items.stream().sorted(comparator).toList();
    }

    public MediaFile renameFile(String id, String newName) {
        if (newName == null || newName.isBlank()) {
            throw new InvalidMediaException("New file name cannot be empty.");
        }
        MediaFile file = getById(id);
        String sanitized = FilenameUtils.sanitizeFilename(newName);
        if (FilenameUtils.getExtension(sanitized).isBlank() && !file.getExtension().isBlank()) {
            sanitized = sanitized + "." + file.getExtension();
        }
        file.setOriginalName(sanitized);
        file.setUpdatedAt(Instant.now());
        return mediaRepo.save(file);
    }

    public MediaFile copyFile(String id, String targetFolderName) {
        MediaFile source = getById(id);
        StorageFolder targetFolder = StorageFolder.fromString(targetFolderName);
        Path srcPath = resolveMediaPath(source);
        if (!Files.isRegularFile(srcPath)) {
            throw new ResourceNotFoundException("Source file missing on disk.");
        }
        Path destPath = allocateOutputPath(targetFolder, source.getOriginalName(), source.getExtension());
        try {
            Files.copy(srcPath, destPath);
            return registerGeneratedFile(destPath, targetFolder, source.getOriginalName(),
                    source.getId(), "Copied from " + source.getFolder());
        } catch (IOException e) {
            throw new RuntimeException("Failed to copy file: " + e.getMessage(), e);
        }
    }

    public MediaFile moveFile(String id, String targetFolderName) {
        MediaFile file = getById(id);
        StorageFolder targetFolder = StorageFolder.fromString(targetFolderName);
        if (targetFolder.name().equalsIgnoreCase(file.getFolder())) {
            return file;
        }
        Path srcPath = resolveMediaPath(file);
        if (!Files.isRegularFile(srcPath)) {
            throw new ResourceNotFoundException("Source file missing on disk.");
        }
        Path destPath = allocateOutputPath(targetFolder, file.getOriginalName(), file.getExtension());
        try {
            Files.move(srcPath, destPath);
            file.setFolder(targetFolder.name());
            file.setStoredFilename(destPath.getFileName().toString());
            file.setRelativePath(targetFolder.name() + "/" + destPath.getFileName());
            file.setUpdatedAt(Instant.now());
            return mediaRepo.save(file);
        } catch (IOException e) {
            throw new RuntimeException("Failed to move file: " + e.getMessage(), e);
        }
    }

    public void deleteFile(String id) {
        MediaFile file = getById(id);
        Path path = resolveMediaPath(file);
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Could not delete file on disk {}: {}", path, e.getMessage());
        }
        mediaRepo.delete(file);
    }

    public MediaFile createZipArchive(List<String> fileIds, String archiveName) {
        if (fileIds == null || fileIds.isEmpty()) {
            throw new InvalidMediaException("Select at least one file to archive.");
        }
        String base = (archiveName == null || archiveName.isBlank()) ? "voxclean-archive" : archiveName;
        String safeZipName = FilenameUtils.getBaseName(FilenameUtils.sanitizeFilename(base)) + ".zip";
        Path zipPath = allocateOutputPath(StorageFolder.exports, safeZipName, "zip");

        Set<String> usedEntryNames = new HashSet<>();
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipPath))) {
            for (String fid : fileIds) {
                MediaFile mf = getById(fid);
                Path p = resolveMediaPath(mf);
                if (!Files.isRegularFile(p)) continue;
                String entryName = mf.getOriginalName();
                int counter = 1;
                while (!usedEntryNames.add(entryName)) {
                    String stem = FilenameUtils.getBaseName(mf.getOriginalName());
                    String ext = FilenameUtils.getExtensionWithDot(mf.getOriginalName());
                    entryName = stem + " (" + counter++ + ")" + ext;
                }
                zos.putNextEntry(new ZipEntry(entryName));
                Files.copy(p, zos);
                zos.closeEntry();
            }
        } catch (IOException e) {
            try { Files.deleteIfExists(zipPath); } catch (IOException ignored) {}
            throw new RuntimeException("Failed to create ZIP archive: " + e.getMessage(), e);
        }
        return registerGeneratedFile(zipPath, StorageFolder.exports, safeZipName, null,
                "ZIP archive containing " + fileIds.size() + " file(s)");
    }

    public List<Map<String, Object>> findDuplicates() {
        List<MediaFile> all = mediaRepo.findAll();
        Map<String, List<MediaFile>> byHash = all.stream()
                .filter(f -> f.getSha256() != null && !f.getSha256().isBlank())
                .collect(Collectors.groupingBy(MediaFile::getSha256));

        List<Map<String, Object>> groups = new ArrayList<>();
        for (var entry : byHash.entrySet()) {
            if (entry.getValue().size() > 1) {
                groups.add(Map.of(
                        "sha256", entry.getKey(),
                        "count", entry.getValue().size(),
                        "files", entry.getValue()
                ));
            }
        }
        return groups;
    }

    public Map<String, Object> getStorageStats() {
        Map<String, Object> folderStats = new LinkedHashMap<>();
        for (StorageFolder folder : StorageFolder.values()) {
            folderStats.put(folder.name(), Map.of(
                    "count", mediaRepo.countByFolder(folder.name()),
                    "bytes", mediaRepo.sumFileSizeByFolder(folder.name())
            ));
        }
        return Map.of(
                "totalFiles", mediaRepo.count(),
                "totalBytes", mediaRepo.sumTotalFileSize(),
                "folders", folderStats,
                "storageRoot", rootDir.toString()
        );
    }

    public Path resolveFileForDownload(String folderName, String idOrStoredName) {
        StorageFolder folder = StorageFolder.fromString(folderName);
        Optional<MediaFile> byId = mediaRepo.findById(idOrStoredName);
        if (byId.isPresent()) {
            return resolveMediaPath(byId.get());
        }
        return FilenameUtils.resolveSafe(getFolderPath(folder), idOrStoredName);
    }

    private MediaFile saveMediaRecord(String id,
                                    String originalName,
                                    String storedFilename,
                                    StorageFolder folder,
                                    MediaTypeCategory category,
                                    String ext,
                                    Path path,
                                    MediaProbeResult probe,
                                    String sourceFileId,
                                    String notes) throws IOException {
        Instant now = Instant.now();
        MediaFile mf = new MediaFile();
        mf.setId(id);
        mf.setOriginalName(originalName);
        mf.setStoredFilename(storedFilename);
        mf.setFolder(folder.name());
        mf.setRelativePath(folder.name() + "/" + storedFilename);
        mf.setMediaType(category);
        mf.setExtension(ext);
        mf.setMimeType(MediaFormatValidator.getMimeType(ext));
        mf.setFileSize(Files.size(path));
        mf.setSha256(computeSha256(path));
        if (probe != null) {
            mf.setDurationSeconds(probe.durationSeconds());
            mf.setSampleRate(probe.sampleRate());
            mf.setChannels(probe.channels());
            mf.setWidth(probe.width());
            mf.setHeight(probe.height());
            mf.setCodecName(probe.codecName());
            mf.setBitrate(probe.bitrate());
        }
        mf.setSourceFileId(sourceFileId);
        mf.setNotes(notes);
        mf.setCreatedAt(now);
        mf.setUpdatedAt(now);
        return mediaRepo.save(mf);
    }

    private void importExistingFilesIfMissingInDb() {
        for (StorageFolder folder : StorageFolder.values()) {
            Path dir = getFolderPath(folder);
            try (Stream<Path> s = Files.list(dir)) {
                s.filter(Files::isRegularFile).forEach(p -> {
                    String name = p.getFileName().toString();
                    if (mediaRepo.findByFolderAndStoredFilename(folder.name(), name).isEmpty()) {
                        try {
                            String ext = FilenameUtils.getExtension(name);
                            if (ext.isBlank()) return;
                            MediaTypeCategory cat = MediaFormatValidator.detectCategory(ext);
                            MediaProbeResult probe = null;
                            if (cat == MediaTypeCategory.AUDIO || cat == MediaTypeCategory.VIDEO || cat == MediaTypeCategory.IMAGE) {
                                try { probe = ffmpegService.probe(p); } catch (Exception ignored) {}
                            }
                            saveMediaRecord(UUID.randomUUID().toString(), name, name, folder,
                                    cat, ext, p, probe, null, "Imported existing file");
                        } catch (Exception e) {
                            log.debug("Skipped non-media file {}: {}", name, e.getMessage());
                        }
                    }
                });
            } catch (IOException e) {
                log.warn("Could not scan folder {}: {}", dir, e.getMessage());
            }
        }
    }

    private String computeSha256(Path path) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            try (InputStream in = Files.newInputStream(path)) {
                int n;
                while ((n = in.read(buf)) != -1) {
                    md.update(buf, 0, n);
                }
            }
            byte[] digest = md.digest();
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
