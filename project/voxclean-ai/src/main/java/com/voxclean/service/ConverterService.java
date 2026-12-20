package com.voxclean.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxclean.dto.ConvertRequest;
import com.voxclean.dto.MediaProbeResult;
import com.voxclean.exception.InvalidMediaException;
import com.voxclean.model.JobStatus;
import com.voxclean.model.MediaFile;
import com.voxclean.model.MediaTypeCategory;
import com.voxclean.model.ProcessingJob;
import com.voxclean.model.StorageFolder;
import com.voxclean.repository.ProcessingJobRepository;
import com.voxclean.utility.FilenameUtils;
import com.voxclean.utility.MediaFormatValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Executor;

@Service
public class ConverterService {

    private static final Logger log = LoggerFactory.getLogger(ConverterService.class);

    private final StorageService storageService;
    private final FfmpegService ffmpegService;
    private final ProcessingJobRepository jobRepo;
    private final ObjectMapper objectMapper;
    private final Executor executor;

    public ConverterService(StorageService storageService,
                            FfmpegService ffmpegService,
                            ProcessingJobRepository jobRepo,
                            ObjectMapper objectMapper,
                            @Qualifier("mediaTaskExecutor") Executor executor) {
        this.storageService = storageService;
        this.ffmpegService = ffmpegService;
        this.jobRepo = jobRepo;
        this.objectMapper = objectMapper;
        this.executor = executor;
    }

    public ProcessingJob startConversion(ConvertRequest req) {
        if (req.sourceFileId() == null || req.sourceFileId().isBlank()) {
            throw new InvalidMediaException("Source file ID is required.");
        }
        MediaFile source = storageService.getById(req.sourceFileId());
        String targetFmt = MediaFormatValidator.normalizeFormat(req.targetFormat());
        if (targetFmt.isBlank()) {
            throw new InvalidMediaException("Target output format is required.");
        }

        String mode = resolveConversionMode(source, targetFmt, req.conversionMode());
        validateSourceAndTarget(source, targetFmt, mode);

        ProcessingJob job = new ProcessingJob();
        job.setId(UUID.randomUUID().toString());
        job.setJobType(mode);
        job.setStatus(JobStatus.QUEUED);
        job.setProgress(0);
        job.setSourceFileId(source.getId());
        job.setSourceName(source.getOriginalName());
        job.setMessage("Queued for " + mode.toLowerCase(Locale.ROOT).replace('_', ' ') + "...");
        job.setCreatedAt(Instant.now());
        try {
            job.setParametersJson(objectMapper.writeValueAsString(req));
        } catch (Exception ignored) {}
        jobRepo.save(job);

        executor.execute(() -> executeConversion(job.getId(), source, targetFmt, mode, req));
        return job;
    }

    public List<ProcessingJob> startBatchConversion(ConvertRequest req) {
        List<String> ids = req.sourceFileIds();
        if (ids == null || ids.isEmpty()) {
            throw new InvalidMediaException("Select at least one file for batch conversion.");
        }
        List<ProcessingJob> jobs = new ArrayList<>();
        for (String id : ids) {
            ConvertRequest single = new ConvertRequest(
                    id, null, req.targetFormat(), req.conversionMode(),
                    req.quality(), req.resolution(), req.audioBitrate(),
                    req.compress(), req.visualizerStyle()
            );
            jobs.add(startConversion(single));
        }
        return jobs;
    }

    private String resolveConversionMode(MediaFile source, String targetFmt, String requestedMode) {
        if (requestedMode != null && !requestedMode.isBlank()) {
            return requestedMode.trim().toUpperCase(Locale.ROOT);
        }
        if (source.getMediaType() == MediaTypeCategory.VIDEO && MediaFormatValidator.isAudioFormat(targetFmt)) {
            return "VIDEO_TO_AUDIO";
        }
        if (source.getMediaType() == MediaTypeCategory.AUDIO && MediaFormatValidator.isVideoFormat(targetFmt)) {
            return "AUDIO_TO_VIDEO";
        }
        if (source.getMediaType() == MediaTypeCategory.AUDIO && MediaFormatValidator.isAudioFormat(targetFmt)) {
            return "AUDIO_CONVERT";
        }
        if (source.getMediaType() == MediaTypeCategory.VIDEO && MediaFormatValidator.isVideoFormat(targetFmt)) {
            return "VIDEO_CONVERT";
        }
        if (source.getMediaType() == MediaTypeCategory.IMAGE && MediaFormatValidator.isImageFormat(targetFmt)) {
            return "IMAGE_CONVERT";
        }
        throw new InvalidMediaException("Cannot convert " + source.getMediaType() + " to ." + targetFmt);
    }

    private void validateSourceAndTarget(MediaFile source, String targetFmt, String mode) {
        switch (mode) {
            case "AUDIO_CONVERT" -> {
                if (source.getMediaType() != MediaTypeCategory.AUDIO || !MediaFormatValidator.isAudioFormat(targetFmt)) {
                    throw new InvalidMediaException("Invalid audio conversion format combination.");
                }
            }
            case "VIDEO_CONVERT" -> {
                if (source.getMediaType() != MediaTypeCategory.VIDEO || !MediaFormatValidator.isVideoFormat(targetFmt)) {
                    throw new InvalidMediaException("Invalid video conversion format combination.");
                }
            }
            case "VIDEO_TO_AUDIO" -> {
                if (source.getMediaType() != MediaTypeCategory.VIDEO || !MediaFormatValidator.isAudioFormat(targetFmt)) {
                    throw new InvalidMediaException("Video-to-audio requires a video source and audio output format.");
                }
            }
            case "AUDIO_TO_VIDEO" -> {
                if (source.getMediaType() != MediaTypeCategory.AUDIO || !MediaFormatValidator.isVideoFormat(targetFmt)) {
                    throw new InvalidMediaException("Audio-to-video requires an audio source and video output format.");
                }
            }
            case "IMAGE_CONVERT" -> {
                if (source.getMediaType() != MediaTypeCategory.IMAGE || !MediaFormatValidator.isImageFormat(targetFmt)) {
                    throw new InvalidMediaException("Image conversion requires an image source and image output format.");
                }
            }
            default -> throw new InvalidMediaException("Unsupported conversion mode: " + mode);
        }
    }

    private void executeConversion(String jobId, MediaFile source, String targetFmt, String mode, ConvertRequest req) {
        ProcessingJob job = jobRepo.findById(jobId).orElseThrow();
        job.setStatus(JobStatus.RUNNING);
        job.setStartedAt(Instant.now());
        job.setProgress(5);
        job.setMessage("Validating source streams with FFprobe...");
        jobRepo.save(job);

        Path input = storageService.resolveMediaPath(source);
        String outDisplayName = FilenameUtils.getBaseName(source.getOriginalName()) + "_converted." + targetFmt;
        Path output = storageService.allocateOutputPath(StorageFolder.processed, outDisplayName, targetFmt);

        try {
            MediaProbeResult probe = ffmpegService.probe(input);
            if (("AUDIO_CONVERT".equals(mode) || "VIDEO_TO_AUDIO".equals(mode) || "AUDIO_TO_VIDEO".equals(mode))
                    && !probe.hasAudio()) {
                throw new InvalidMediaException("Source file does not contain an audio stream.");
            }
            if (("VIDEO_CONVERT".equals(mode) || "IMAGE_CONVERT".equals(mode)) && !probe.hasVideo()) {
                throw new InvalidMediaException("Source file does not contain a video or image stream.");
            }

            List<String> args = buildConversionArgs(input, output, targetFmt, mode, req, probe);
            Double duration = probe.durationSeconds() != null ? probe.durationSeconds() : source.getDurationSeconds();

            ffmpegService.runFfmpegWithProgress(args, duration, pct -> {
                jobRepo.findById(jobId).ifPresent(j -> {
                    j.setProgress(pct);
                    j.setMessage("Converting to ." + targetFmt.toUpperCase(Locale.ROOT) + " (" + pct + "%)...");
                    jobRepo.save(j);
                });
            });

            if (!Files.exists(output) || Files.size(output) == 0) {
                throw new IllegalStateException("FFmpeg produced an empty converted file.");
            }

            String notes = String.format(Locale.ROOT,
                    "Converted (%s) to .%s [quality=%s, resolution=%s, compress=%s]",
                    mode, targetFmt,
                    safeStr(req.quality(), "high"),
                    safeStr(req.resolution(), "original"),
                    req.compress());
            MediaFile converted = storageService.registerGeneratedFile(
                    output, StorageFolder.processed, outDisplayName, source.getId(), notes);

            ProcessingJob done = jobRepo.findById(jobId).orElseThrow();
            done.setStatus(JobStatus.COMPLETED);
            done.setProgress(100);
            done.setOutputFileId(converted.getId());
            done.setOutputName(converted.getOriginalName());
            done.setMessage("Converted to ." + targetFmt.toUpperCase(Locale.ROOT) + " successfully.");
            done.setCompletedAt(Instant.now());
            jobRepo.save(done);
        } catch (Exception e) {
            log.error("Conversion job {} failed: {}", jobId, e.getMessage());
            try { Files.deleteIfExists(output); } catch (Exception ignored) {}
            ProcessingJob failed = jobRepo.findById(jobId).orElseThrow();
            failed.setStatus(JobStatus.FAILED);
            failed.setProgress(0);
            failed.setMessage("Conversion failed");
            failed.setErrorDetails(e.getMessage());
            failed.setCompletedAt(Instant.now());
            jobRepo.save(failed);
        }
    }

    private List<String> buildConversionArgs(Path input,
                                             Path output,
                                             String targetFmt,
                                             String mode,
                                             ConvertRequest req,
                                             MediaProbeResult probe) {
        List<String> args = new ArrayList<>();
        String quality = safeStr(req.quality(), "high").toLowerCase(Locale.ROOT);
        String bitrate = resolveAudioBitrate(req.audioBitrate(), quality, req.compress());

        if ("AUDIO_CONVERT".equals(mode) || "VIDEO_TO_AUDIO".equals(mode)) {
            args.add("-i");
            args.add(input.toAbsolutePath().toString());
            args.add("-vn");
            appendAudioOutputArgs(args, targetFmt, bitrate, req.compress());
            args.add(output.toAbsolutePath().toString());
            return args;
        }

        if ("AUDIO_TO_VIDEO".equals(mode)) {
            String vis = safeStr(req.visualizerStyle(), "waveform").toLowerCase(Locale.ROOT);
            String res = resolveDimensions(req.resolution(), "1280x720");
            String filterGraph = "spectrum".equals(vis)
                    ? "color=c=#0b0d1d:s=" + res + ":r=25[bg];[0:a]showspectrum=s=" + res + ":mode=combined:color=intensity[fg];[bg][fg]overlay=shortest=1:format=auto[v]"
                    : "color=c=#0b0d1d:s=" + res + ":r=25[bg];[0:a]showwaves=s=" + res + ":mode=cline:colors=#a78bfa|#6c70ff:rate=25[fg];[bg][fg]overlay=shortest=1:format=auto[v]";

            args.add("-i");
            args.add(input.toAbsolutePath().toString());
            args.add("-filter_complex");
            args.add(filterGraph);
            args.add("-map");
            args.add("[v]");
            args.add("-map");
            args.add("0:a");
            args.add("-shortest");
            appendVideoOutputArgs(args, targetFmt, quality, "original", bitrate, req.compress());
            args.add(output.toAbsolutePath().toString());
            return args;
        }

        if ("IMAGE_CONVERT".equals(mode)) {
            args.add("-i");
            args.add(input.toAbsolutePath().toString());
            String scale = buildScaleFilter(req.resolution(), false);
            if (scale != null) {
                args.add("-vf");
                args.add(scale);
            }
            if (!"gif".equals(targetFmt)) {
                args.add("-frames:v");
                args.add("1");
            }
            appendImageOutputArgs(args, targetFmt, quality, req.compress());
            args.add(output.toAbsolutePath().toString());
            return args;
        }

        // VIDEO_CONVERT
        args.add("-i");
        args.add(input.toAbsolutePath().toString());
        String vf = buildScaleFilter(req.resolution(), true);
        if (vf != null) {
            args.add("-vf");
            args.add(vf);
        }
        appendVideoOutputArgs(args, targetFmt, quality, req.resolution(), bitrate, req.compress());
        if (!probe.hasAudio()) {
            args.add("-an");
        }
        args.add(output.toAbsolutePath().toString());
        return args;
    }

    private void appendAudioOutputArgs(List<String> args, String fmt, String bitrate, boolean compress) {
        switch (fmt) {
            case "mp3" -> {
                args.add("-c:a"); args.add("libmp3lame");
                args.add("-b:a"); args.add(bitrate);
            }
            case "wav" -> {
                args.add("-c:a"); args.add("pcm_s16le");
            }
            case "aiff" -> {
                args.add("-c:a"); args.add("pcm_s16be");
            }
            case "flac" -> {
                args.add("-c:a"); args.add("flac");
                args.add("-compression_level"); args.add(compress ? "8" : "5");
            }
            case "aac" -> {
                args.add("-c:a"); args.add("aac");
                args.add("-b:a"); args.add(bitrate);
                args.add("-f"); args.add("adts");
            }
            case "m4a" -> {
                args.add("-c:a"); args.add("aac");
                args.add("-b:a"); args.add(bitrate);
                args.add("-movflags"); args.add("+faststart");
            }
            case "ogg" -> {
                args.add("-c:a"); args.add("libvorbis");
                args.add("-b:a"); args.add(bitrate);
            }
            case "opus" -> {
                args.add("-c:a"); args.add("libopus");
                args.add("-b:a"); args.add(compress ? "96k" : bitrate);
            }
            case "wma" -> {
                args.add("-c:a"); args.add("wmav2");
                args.add("-b:a"); args.add(bitrate);
            }
            default -> throw new InvalidMediaException("Unsupported audio format: ." + fmt);
        }
    }

    private void appendVideoOutputArgs(List<String> args, String fmt, String quality, String resolution, String audioBitrate, boolean compress) {
        int crf = switch (quality) {
            case "low" -> compress ? 32 : 28;
            case "medium" -> compress ? 27 : 23;
            default -> compress ? 24 : 19;
        };

        switch (fmt) {
            case "mp4", "mov", "mkv" -> {
                args.add("-c:v"); args.add("libx264");
                args.add("-preset"); args.add(compress ? "slow" : "medium");
                args.add("-crf"); args.add(String.valueOf(crf));
                args.add("-pix_fmt"); args.add("yuv420p");
                args.add("-c:a"); args.add("aac");
                args.add("-b:a"); args.add(audioBitrate);
                if ("mp4".equals(fmt) || "mov".equals(fmt)) {
                    args.add("-movflags"); args.add("+faststart");
                }
            }
            case "webm" -> {
                args.add("-c:v"); args.add("libvpx-vp9");
                args.add("-crf"); args.add(String.valueOf(Math.min(40, crf + 8)));
                args.add("-b:v"); args.add("0");
                args.add("-deadline"); args.add("realtime");
                args.add("-c:a"); args.add("libopus");
                args.add("-b:a"); args.add(audioBitrate);
            }
            case "avi" -> {
                args.add("-c:v"); args.add("mpeg4");
                args.add("-q:v"); args.add(compress ? "8" : "4");
                args.add("-c:a"); args.add("libmp3lame");
                args.add("-b:a"); args.add(audioBitrate);
            }
            case "wmv" -> {
                args.add("-c:v"); args.add("wmv2");
                args.add("-b:v"); args.add(compress ? "1200k" : "2500k");
                args.add("-c:a"); args.add("wmav2");
                args.add("-b:a"); args.add(audioBitrate);
            }
            case "flv" -> {
                args.add("-c:v"); args.add("flv");
                args.add("-b:v"); args.add(compress ? "1000k" : "2000k");
                args.add("-c:a"); args.add("libmp3lame");
                args.add("-ar"); args.add("44100");
                args.add("-b:a"); args.add(audioBitrate);
            }
            case "3gp" -> {
                args.add("-c:v"); args.add("mpeg4");
                args.add("-b:v"); args.add(compress ? "400k" : "800k");
                args.add("-c:a"); args.add("aac");
                args.add("-ar"); args.add("16000");
                args.add("-ac"); args.add("1");
                args.add("-b:a"); args.add("64k");
            }
            case "mpeg" -> {
                args.add("-c:v"); args.add("mpeg2video");
                args.add("-q:v"); args.add(compress ? "7" : "3");
                args.add("-c:a"); args.add("mp2");
                args.add("-b:a"); args.add("192k");
            }
            default -> throw new InvalidMediaException("Unsupported video format: ." + fmt);
        }
    }

    private void appendImageOutputArgs(List<String> args, String fmt, String quality, boolean compress) {
        int q = switch (quality) {
            case "low" -> compress ? 18 : 12;
            case "medium" -> compress ? 10 : 6;
            default -> compress ? 6 : 2;
        };
        switch (fmt) {
            case "jpg", "jpeg" -> {
                args.add("-q:v"); args.add(String.valueOf(q));
            }
            case "webp" -> {
                int webpQ = switch (quality) {
                    case "low" -> compress ? 45 : 60;
                    case "medium" -> compress ? 65 : 78;
                    default -> compress ? 80 : 92;
                };
                args.add("-quality"); args.add(String.valueOf(webpQ));
            }
            case "png" -> {
                args.add("-compression_level"); args.add(compress ? "9" : "6");
            }
            case "avif" -> {
                args.add("-c:v"); args.add("libaom-av1");
                args.add("-still-picture"); args.add("1");
                args.add("-crf"); args.add(compress ? "36" : "26");
            }
            default -> {
                // gif, bmp, tiff work directly with FFmpeg defaults
            }
        }
    }

    private String buildScaleFilter(String resolution, boolean ensureEvenDimensions) {
        if (resolution == null || resolution.isBlank() || "original".equalsIgnoreCase(resolution)) {
            return ensureEvenDimensions ? "scale=trunc(iw/2)*2:trunc(ih/2)*2" : null;
        }
        return switch (resolution.toLowerCase(Locale.ROOT)) {
            case "1080p" -> "scale=-2:1080";
            case "720p" -> "scale=-2:720";
            case "480p" -> "scale=-2:480";
            case "360p" -> "scale=-2:360";
            default -> ensureEvenDimensions ? "scale=trunc(iw/2)*2:trunc(ih/2)*2" : null;
        };
    }

    private String resolveDimensions(String resolution, String fallback) {
        if (resolution == null || resolution.isBlank() || "original".equalsIgnoreCase(resolution)) {
            return fallback;
        }
        return switch (resolution.toLowerCase(Locale.ROOT)) {
            case "1080p" -> "1920x1080";
            case "720p" -> "1280x720";
            case "480p" -> "854x480";
            case "360p" -> "640x360";
            default -> fallback;
        };
    }

    private String resolveAudioBitrate(String requested, String quality, boolean compress) {
        if (requested != null && requested.matches("\\d{2,3}k")) {
            return requested;
        }
        if (compress) {
            return "low".equals(quality) ? "96k" : "128k";
        }
        return switch (quality) {
            case "low" -> "128k";
            case "medium" -> "192k";
            default -> "256k";
        };
    }

    private static String safeStr(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
