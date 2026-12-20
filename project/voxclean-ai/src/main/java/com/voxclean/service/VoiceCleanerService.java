package com.voxclean.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxclean.dto.VoiceCleanRequest;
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
public class VoiceCleanerService {

    private static final Logger log = LoggerFactory.getLogger(VoiceCleanerService.class);

    private final StorageService storageService;
    private final FfmpegService ffmpegService;
    private final ProcessingJobRepository jobRepo;
    private final ObjectMapper objectMapper;
    private final Executor executor;

    public VoiceCleanerService(StorageService storageService,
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

    public ProcessingJob startCleanJob(String fileId, VoiceCleanRequest req) {
        MediaFile source = storageService.getById(fileId);
        if (source.getMediaType() != MediaTypeCategory.AUDIO && source.getMediaType() != MediaTypeCategory.VIDEO) {
            throw new InvalidMediaException("Voice Cleaner only supports audio or video files with an audio track.");
        }
        String outFmt = MediaFormatValidator.normalizeFormat(req.outputFormat());
        if (!Set.of("wav", "mp3", "flac", "m4a", "aac", "ogg").contains(outFmt)) {
            throw new InvalidMediaException("Unsupported cleaned audio output format: ." + outFmt);
        }

        ProcessingJob job = new ProcessingJob();
        job.setId(UUID.randomUUID().toString());
        job.setJobType("VOICE_CLEAN");
        job.setStatus(JobStatus.QUEUED);
        job.setProgress(0);
        job.setSourceFileId(source.getId());
        job.setSourceName(source.getOriginalName());
        job.setMessage("Queued for voice cleaning...");
        job.setCreatedAt(Instant.now());
        try {
            job.setParametersJson(objectMapper.writeValueAsString(req));
        } catch (Exception ignored) {}
        jobRepo.save(job);

        executor.execute(() -> executeCleanJob(job.getId(), source, req, outFmt));
        return job;
    }

    public List<ProcessingJob> startBatchClean(VoiceCleanRequest req) {
        if (req.fileIds() == null || req.fileIds().isEmpty()) {
            throw new InvalidMediaException("Please select at least one file for batch voice cleaning.");
        }
        List<ProcessingJob> jobs = new ArrayList<>();
        for (String id : req.fileIds()) {
            jobs.add(startCleanJob(id, req));
        }
        return jobs;
    }

    public Map<String, Object> analyzeSilence(String fileId, double noiseDb, double minDuration) {
        MediaFile source = storageService.getById(fileId);
        Path input = storageService.resolveMediaPath(source);
        Map<String, Object> silence = ffmpegService.detectSilence(input, noiseDb, minDuration);
        Double duration = source.getDurationSeconds();
        double silenceSec = ((Number) silence.getOrDefault("totalSilenceSeconds", 0.0)).doubleValue();
        double speechPct = (duration != null && duration > 0)
                ? Math.max(0, Math.min(100, Math.round(((duration - silenceSec) / duration) * 1000.0) / 10.0))
                : 100.0;
        Map<String, Object> result = new LinkedHashMap<>(silence);
        result.put("durationSeconds", duration);
        result.put("speechPercent", speechPct);
        return result;
    }

    private void executeCleanJob(String jobId, MediaFile source, VoiceCleanRequest req, String outFmt) {
        ProcessingJob job = jobRepo.findById(jobId).orElseThrow();
        job.setStatus(JobStatus.RUNNING);
        job.setStartedAt(Instant.now());
        job.setProgress(5);
        job.setMessage("Analyzing audio & building FFmpeg DSP filter chain...");
        jobRepo.save(job);

        Path input = storageService.resolveMediaPath(source);
        String outDisplayName = FilenameUtils.getBaseName(source.getOriginalName()) + "_cleaned." + outFmt;
        Path output = storageService.allocateOutputPath(StorageFolder.processed, outDisplayName, outFmt);

        try {
            String filterChain = buildFilterChain(req);
            List<String> args = new ArrayList<>();
            args.add("-i");
            args.add(input.toAbsolutePath().toString());
            args.add("-vn");
            args.add("-af");
            args.add(filterChain);
            appendAudioCodecArgs(args, outFmt);
            args.add(output.toAbsolutePath().toString());

            ffmpegService.runFfmpegWithProgress(args, source.getDurationSeconds(), pct -> {
                jobRepo.findById(jobId).ifPresent(j -> {
                    j.setProgress(pct);
                    j.setMessage("Applying FFmpeg voice cleaning filters (" + pct + "%)...");
                    jobRepo.save(j);
                });
            });

            if (!Files.exists(output) || Files.size(output) == 0) {
                throw new IllegalStateException("FFmpeg produced an empty output file.");
            }

            String notes = String.format(Locale.ROOT,
                    "Cleaned with strength %d%% (preset: %s, filters: %s)",
                    req.strength(),
                    req.preset() != null ? req.preset() : "custom",
                    filterChain);
            MediaFile cleanedFile = storageService.registerGeneratedFile(
                    output, StorageFolder.processed, outDisplayName, source.getId(), notes);

            ProcessingJob done = jobRepo.findById(jobId).orElseThrow();
            done.setStatus(JobStatus.COMPLETED);
            done.setProgress(100);
            done.setOutputFileId(cleanedFile.getId());
            done.setOutputName(cleanedFile.getOriginalName());
            done.setMessage("Voice cleaning completed cleanly.");
            done.setCompletedAt(Instant.now());
            jobRepo.save(done);
        } catch (Exception e) {
            log.error("Voice clean job {} failed: {}", jobId, e.getMessage());
            try { Files.deleteIfExists(output); } catch (Exception ignored) {}
            ProcessingJob failed = jobRepo.findById(jobId).orElseThrow();
            failed.setStatus(JobStatus.FAILED);
            failed.setProgress(0);
            failed.setMessage("Voice cleaning failed");
            failed.setErrorDetails(e.getMessage());
            failed.setCompletedAt(Instant.now());
            jobRepo.save(failed);
        }
    }

    private String buildFilterChain(VoiceCleanRequest req) {
        List<String> filters = new ArrayList<>();
        int strength = Math.max(0, Math.min(100, req.strength()));

        // Wind noise reduction applies a steeper sub-bass cut at 130Hz
        if (req.windReduction()) {
            filters.add("highpass=f=130:poles=2");
        } else if (req.highPassEnabled()) {
            filters.add("highpass=f=80");
        }

        if (req.lowPassEnabled()) {
            filters.add("lowpass=f=12000");
        }

        // Hum reduction removes 50Hz / 60Hz mains hum & first harmonics
        if (req.humReduction()) {
            filters.add("bandreject=f=60:width_type=q:w=12");
            filters.add("bandreject=f=50:width_type=q:w=12");
            filters.add("bandreject=f=120:width_type=q:w=15");
        }

        // Spectral FFT denoising scaled by strength (0..100 -> noise floor -55dB .. -22dB)
        if (strength > 0) {
            int nf = -55 + (int) Math.round(strength * 0.33);
            int nr = 6 + (int) Math.round(strength * 0.14);
            filters.add(String.format(Locale.ROOT, "afftdn=nf=%d:nr=%d:nt=w", nf, nr));
        }

        // Echo / room-tail reduction using gentle upward/downward gating & transient tightening
        if (req.echoReduction()) {
            filters.add("agate=threshold=0.012:ratio=2.2:attack=15:release=140");
        }

        // Voice presence & speech clarity boost (3kHz presence + subtle compression)
        if (req.voiceEnhancement()) {
            filters.add("equalizer=f=220:t=q:w=1.2:g=-1.5");
            filters.add("equalizer=f=3000:t=q:w=1.4:g=3.2");
            filters.add("acompressor=threshold=-20dB:ratio=2.8:attack=12:release=140:makeup=2");
        }

        if (req.normalizeVolume()) {
            filters.add("loudnorm=I=-16:TP=-1.5:LRA=11");
        }

        if (filters.isEmpty()) {
            filters.add("anull");
        }
        return String.join(",", filters);
    }

    private void appendAudioCodecArgs(List<String> args, String fmt) {
        switch (fmt) {
            case "wav" -> {
                args.add("-c:a"); args.add("pcm_s16le");
            }
            case "mp3" -> {
                args.add("-c:a"); args.add("libmp3lame");
                args.add("-b:a"); args.add("192k");
            }
            case "flac" -> {
                args.add("-c:a"); args.add("flac");
            }
            case "m4a", "aac" -> {
                args.add("-c:a"); args.add("aac");
                args.add("-b:a"); args.add("192k");
            }
            case "ogg" -> {
                args.add("-c:a"); args.add("libvorbis");
                args.add("-q:a"); args.add("5");
            }
            default -> {
                args.add("-c:a"); args.add("pcm_s16le");
            }
        }
    }
}
