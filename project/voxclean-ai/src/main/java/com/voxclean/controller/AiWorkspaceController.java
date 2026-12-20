package com.voxclean.controller;

import com.voxclean.dto.AiTextRequest;
import com.voxclean.dto.TtsRequest;
import com.voxclean.model.AiTaskResult;
import com.voxclean.model.MediaFile;
import com.voxclean.service.AiWorkspaceService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiWorkspaceController {

    private final AiWorkspaceService aiService;

    public AiWorkspaceController(AiWorkspaceService aiService) {
        this.aiService = aiService;
    }

    @GetMapping("/capabilities")
    public Map<String, Object> capabilities() {
        return aiService.getCapabilities();
    }

    @GetMapping("/history")
    public List<AiTaskResult> history() {
        return aiService.listHistory();
    }

    @PostMapping("/transcribe/{fileId}")
    public Map<String, Object> transcribe(
            @PathVariable String fileId,
            @RequestParam(value = "language", defaultValue = "auto") String language) {
        return aiService.transcribeMedia(fileId, language);
    }

    @PostMapping("/text-task")
    public Map<String, Object> textTask(@RequestBody AiTextRequest req) {
        return aiService.processTextTask(req);
    }

    @PostMapping("/subtitles")
    public Map<String, Object> subtitles(@RequestBody AiTextRequest req) {
        return aiService.exportSubtitlesFromText(req);
    }

    @PostMapping("/tts")
    public Map<String, Object> tts(@RequestBody TtsRequest req) {
        MediaFile audio = aiService.synthesizeSpeech(req);
        return Map.of("status", "completed", "file", audio);
    }
}
