package com.voxclean.service;

import com.voxclean.exception.InvalidMediaException;
import com.voxclean.model.MediaFile;
import com.voxclean.model.StorageFolder;
import com.voxclean.utility.FilenameUtils;
import com.voxclean.utility.MediaFormatValidator;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

@Service
public class RecordingService {

    private final StorageService storageService;
    private final FfmpegService ffmpegService;

    public RecordingService(StorageService storageService, FfmpegService ffmpegService) {
        this.storageService = storageService;
        this.ffmpegService = ffmpegService;
    }

    public MediaFile saveRecording(MultipartFile file, String title, String recordingMode, String convertToFormat) {
        if (file == null || file.isEmpty()) {
            throw new InvalidMediaException("Recording payload is empty.");
        }

        String safeTitle = (title != null && !title.isBlank())
                ? FilenameUtils.sanitizeFilename(title)
                : "recording_" + System.currentTimeMillis();

        String rawExt = FilenameUtils.getExtension(file.getOriginalFilename());
        if (rawExt.isBlank()) {
            rawExt = "webcam".equalsIgnoreCase(recordingMode) || "screen".equalsIgnoreCase(recordingMode)
                    ? "webm" : "webm";
        }
        String displayOriginal = FilenameUtils.getBaseName(safeTitle) + "." + rawExt;
        Path rawPath = storageService.allocateOutputPath(StorageFolder.recordings, displayOriginal, rawExt);

        try {
            Files.copy(file.getInputStream(), rawPath);
            ffmpegService.probe(rawPath);

            String desiredOut = MediaFormatValidator.normalizeFormat(convertToFormat);
            if (!desiredOut.isBlank() && !desiredOut.equalsIgnoreCase(rawExt)) {
                String outDisplay = FilenameUtils.getBaseName(safeTitle) + "." + desiredOut;
                Path convertedPath = storageService.allocateOutputPath(StorageFolder.recordings, outDisplay, desiredOut);
                List<String> args = buildRecordingTranscodeArgs(rawPath, convertedPath, desiredOut);
                ffmpegService.runFfmpegWithProgress(args, null, null);
                Files.deleteIfExists(rawPath);
                return storageService.registerGeneratedFile(
                        convertedPath, StorageFolder.recordings, outDisplay, null,
                        "Studio recording (" + (recordingMode == null ? "microphone" : recordingMode) + ")");
            }

            return storageService.registerGeneratedFile(
                    rawPath, StorageFolder.recordings, displayOriginal, null,
                    "Studio recording (" + (recordingMode == null ? "microphone" : recordingMode) + ")");
        } catch (InvalidMediaException e) {
            try { Files.deleteIfExists(rawPath); } catch (Exception ignored) {}
            throw e;
        } catch (Exception e) {
            try { Files.deleteIfExists(rawPath); } catch (Exception ignored) {}
            throw new InvalidMediaException("Could not save recording: " + e.getMessage());
        }
    }

    public List<MediaFile> listRecordings() {
        return storageService.listFiles(StorageFolder.recordings.name(), null, null, "date", "desc");
    }

    private List<String> buildRecordingTranscodeArgs(Path input, Path output, String fmt) {
        return switch (fmt.toLowerCase(Locale.ROOT)) {
            case "wav" -> List.of("-i", input.toString(), "-vn", "-c:a", "pcm_s16le", output.toString());
            case "mp3" -> List.of("-i", input.toString(), "-vn", "-c:a", "libmp3lame", "-b:a", "192k", output.toString());
            case "mp4" -> List.of("-i", input.toString(), "-c:v", "libx264", "-preset", "fast", "-crf", "21",
                    "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", output.toString());
            default -> throw new InvalidMediaException("Unsupported recording output format: ." + fmt);
        };
    }
}
