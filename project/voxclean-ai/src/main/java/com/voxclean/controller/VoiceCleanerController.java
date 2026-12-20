package com.voxclean.controller;

import com.voxclean.dto.VoiceCleanRequest;
import com.voxclean.model.ProcessingJob;
import com.voxclean.service.VoiceCleanerService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cleaner")
public class VoiceCleanerController {

    private final VoiceCleanerService voiceCleanerService;

    public VoiceCleanerController(VoiceCleanerService voiceCleanerService) {
        this.voiceCleanerService = voiceCleanerService;
    }

    @PostMapping("/process/{id}")
    public ProcessingJob cleanSingle(@PathVariable String id, @RequestBody(required = false) VoiceCleanRequest req) {
        VoiceCleanRequest effective = req != null ? req : new VoiceCleanRequest(
                70, true, true, false, true, true, true, true, false, "wav", "studio", null
        );
        return voiceCleanerService.startCleanJob(id, effective);
    }

    @PostMapping("/batch")
    public List<ProcessingJob> cleanBatch(@RequestBody VoiceCleanRequest req) {
        return voiceCleanerService.startBatchClean(req);
    }

    @GetMapping("/silence/{id}")
    public Map<String, Object> detectSilence(
            @PathVariable String id,
            @RequestParam(defaultValue = "-35") double noiseDb,
            @RequestParam(defaultValue = "0.6") double minDuration) {
        return voiceCleanerService.analyzeSilence(id, noiseDb, minDuration);
    }
}
