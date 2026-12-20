package com.voxclean.controller;

import com.voxclean.dto.ConvertRequest;
import com.voxclean.model.ProcessingJob;
import com.voxclean.service.ConverterService;
import com.voxclean.utility.MediaFormatValidator;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/converter")
public class ConverterController {

    private final ConverterService converterService;

    public ConverterController(ConverterService converterService) {
        this.converterService = converterService;
    }

    @GetMapping("/formats")
    public Map<String, Object> formats() {
        return Map.of(
                "audio", MediaFormatValidator.AUDIO_FORMATS.stream().sorted().toList(),
                "video", MediaFormatValidator.VIDEO_FORMATS.stream().sorted().toList(),
                "image", MediaFormatValidator.IMAGE_FORMATS.stream().sorted().toList(),
                "resolutions", List.of("original", "1080p", "720p", "480p", "360p"),
                "qualities", List.of("high", "medium", "low"),
                "audioBitrates", List.of("320k", "256k", "192k", "128k", "96k")
        );
    }

    @PostMapping("/start")
    public ProcessingJob start(@RequestBody ConvertRequest req) {
        return converterService.startConversion(req);
    }

    @PostMapping("/batch")
    public List<ProcessingJob> batch(@RequestBody ConvertRequest req) {
        return converterService.startBatchConversion(req);
    }
}
