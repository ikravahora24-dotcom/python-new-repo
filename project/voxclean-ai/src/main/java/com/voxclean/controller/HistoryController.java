package com.voxclean.controller;

import com.voxclean.model.ProcessingJob;
import com.voxclean.service.HistoryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HistoryController {

    private final HistoryService historyService;

    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping("/history")
    public List<ProcessingJob> listHistory() {
        return historyService.listAllJobs();
    }

    @GetMapping("/jobs/{id}")
    public ProcessingJob getJob(@PathVariable String id) {
        return historyService.getJob(id);
    }

    @DeleteMapping("/history/{id}")
    public Map<String, String> deleteJob(@PathVariable String id) {
        historyService.deleteJob(id);
        return Map.of("status", "deleted", "id", id);
    }
}
