package com.voxclean.controller;

import com.voxclean.dto.FileActionRequest;
import com.voxclean.model.MediaFile;
import com.voxclean.model.StorageFolder;
import com.voxclean.service.FfmpegService;
import com.voxclean.service.StorageService;
import com.voxclean.utility.MediaFormatValidator;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@RestController
@RequestMapping("/api")
public class MediaController {

    private final StorageService storageService;
    private final FfmpegService ffmpegService;

    public MediaController(StorageService storageService, FfmpegService ffmpegService) {
        this.storageService = storageService;
        this.ffmpegService = ffmpegService;
    }

    @PostMapping("/media/upload")
    public Map<String, Object> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "folder", defaultValue = "original") String folder) {
        StorageFolder targetFolder = StorageFolder.fromString(folder);
        MediaFile saved = storageService.storeUploadedFile(file, targetFolder, true);
        return Map.of(
                "status", "uploaded",
                "file", saved,
                "id", saved.getId(),
                "name", saved.getOriginalName(),
                "size", saved.getFileSize()
        );
    }

    @PostMapping("/media/upload-batch")
    public Map<String, Object> uploadBatch(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "folder", defaultValue = "original") String folder) {
        StorageFolder targetFolder = StorageFolder.fromString(folder);
        List<MediaFile> saved = new ArrayList<>();
        for (MultipartFile file : files) {
            saved.add(storageService.storeUploadedFile(file, targetFolder, true));
        }
        return Map.of("status", "uploaded", "count", saved.size(), "files", saved);
    }

    @GetMapping("/media")
    public List<MediaFile> list(
            @RequestParam(value = "folder", required = false) String folder,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "sortBy", defaultValue = "date") String sortBy,
            @RequestParam(value = "sortDir", defaultValue = "desc") String sortDir) {
        return storageService.listFiles(folder, type, search, sortBy, sortDir);
    }

    @GetMapping("/media/{id}")
    public MediaFile getOne(@PathVariable String id) {
        return storageService.getById(id);
    }

    @GetMapping("/media/{id}/waveform")
    public Map<String, Object> waveform(
            @PathVariable String id,
            @RequestParam(value = "bars", defaultValue = "120") int bars) {
        MediaFile mf = storageService.getById(id);
        Path p = storageService.resolveMediaPath(mf);
        List<Double> peaks = ffmpegService.extractWaveformPeaks(p, bars);
        return Map.of("fileId", id, "peaks", peaks, "durationSeconds", mf.getDurationSeconds() != null ? mf.getDurationSeconds() : 0.0);
    }

    @GetMapping("/media/{id}/preview-text")
    public Map<String, Object> previewText(@PathVariable String id) throws Exception {
        MediaFile mf = storageService.getById(id);
        Path p = storageService.resolveMediaPath(mf);
        if (!Files.isRegularFile(p)) {
            return Map.of("content", "");
        }
        long size = Files.size(p);
        if (size > 1_000_000) {
            return Map.of("content", "[File too large for inline text preview]");
        }
        return Map.of("content", Files.readString(p, StandardCharsets.UTF_8));
    }

    @PatchMapping("/media/{id}/rename")
    public MediaFile rename(@PathVariable String id, @RequestBody FileActionRequest req) {
        return storageService.renameFile(id, req.newName());
    }

    @PostMapping("/media/{id}/copy")
    public MediaFile copy(@PathVariable String id, @RequestBody FileActionRequest req) {
        return storageService.copyFile(id, req.targetFolder());
    }

    @PostMapping("/media/{id}/move")
    public MediaFile move(@PathVariable String id, @RequestBody FileActionRequest req) {
        return storageService.moveFile(id, req.targetFolder());
    }

    @DeleteMapping("/media/{id}")
    public Map<String, String> delete(@PathVariable String id) {
        storageService.deleteFile(id);
        return Map.of("status", "deleted", "id", id);
    }

    @PostMapping("/media/zip")
    public MediaFile createZip(@RequestBody FileActionRequest req) {
        return storageService.createZipArchive(req.fileIds(), req.archiveName());
    }

    @GetMapping("/media/duplicates")
    public List<Map<String, Object>> duplicates() {
        return storageService.findDuplicates();
    }

    @GetMapping("/storage/stats")
    public Map<String, Object> storageStats() {
        return storageService.getStorageStats();
    }

    @GetMapping("/files/{folder}/{id}")
    public ResponseEntity<Resource> serveFile(
            @PathVariable String folder,
            @PathVariable String id,
            @RequestParam(value = "download", defaultValue = "false") boolean download) throws Exception {

        Path filePath = storageService.resolveFileForDownload(folder, id);
        if (!Files.isRegularFile(filePath)) {
            return ResponseEntity.notFound().build();
        }

        String displayName = filePath.getFileName().toString();
        String mimeType = null;
        try {
            MediaFile mf = storageService.getById(id);
            displayName = mf.getOriginalName();
            mimeType = mf.getMimeType();
        } catch (Exception ignored) {}

        if (mimeType == null || mimeType.isBlank()) {
            String ext = com.voxclean.utility.FilenameUtils.getExtension(filePath.getFileName().toString());
            mimeType = MediaFormatValidator.getMimeType(ext);
        }

        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(displayName, StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mimeType))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(filePath));
    }
}
