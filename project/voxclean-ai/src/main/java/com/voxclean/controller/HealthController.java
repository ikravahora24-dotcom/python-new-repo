package com.voxclean.controller;

import com.voxclean.model.StorageFolder;
import com.voxclean.repository.AiTaskResultRepository;
import com.voxclean.repository.MediaFileRepository;
import com.voxclean.service.FfmpegService;
import com.voxclean.service.HistoryService;
import com.voxclean.service.StorageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final FfmpegService ffmpegService;
    private final StorageService storageService;
    private final MediaFileRepository mediaRepo;
    private final HistoryService historyService;
    private final AiTaskResultRepository aiRepo;

    public HealthController(FfmpegService ffmpegService,
                            StorageService storageService,
                            MediaFileRepository mediaRepo,
                            HistoryService historyService,
                            AiTaskResultRepository aiRepo) {
        this.ffmpegService = ffmpegService;
        this.storageService = storageService;
        this.mediaRepo = mediaRepo;
        this.historyService = historyService;
        this.aiRepo = aiRepo;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "success",
                "service", "VoxClean AI Backend",
                "ffmpegAvailable", ffmpegService.isFfmpegAvailable(),
                "timestamp", Instant.now().toString()
        );
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalFiles", mediaRepo.count());
        data.put("originalCount", mediaRepo.countByFolder(StorageFolder.original.name()));
        data.put("processedCount", mediaRepo.countByFolder(StorageFolder.processed.name()));
        data.put("recordingsCount", mediaRepo.countByFolder(StorageFolder.recordings.name()));
        data.put("exportsCount", mediaRepo.countByFolder(StorageFolder.exports.name()));
        data.put("aiTasksCount", aiRepo.count());
        data.put("storage", storageService.getStorageStats());
        data.put("recentActivity", historyService.listRecentJobs());
        data.put("recentFiles", mediaRepo.findAllByOrderByCreatedAtDesc().stream().limit(8).toList());
        data.put("ffmpegAvailable", ffmpegService.isFfmpegAvailable());
        return data;
    }
}
