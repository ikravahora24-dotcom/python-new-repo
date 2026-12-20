package com.voxclean.controller;

import com.voxclean.model.MediaFile;
import com.voxclean.service.RecordingService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recordings")
public class RecordingController {

    private final RecordingService recordingService;

    public RecordingController(RecordingService recordingService) {
        this.recordingService = recordingService;
    }

    @GetMapping
    public List<MediaFile> list() {
        return recordingService.listRecordings();
    }

    @PostMapping
    public Map<String, Object> save(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "mode", defaultValue = "microphone") String mode,
            @RequestParam(value = "outputFormat", required = false) String outputFormat) {
        MediaFile saved = recordingService.saveRecording(file, title, mode, outputFormat);
        return Map.of("status", "saved", "file", saved);
    }
}
