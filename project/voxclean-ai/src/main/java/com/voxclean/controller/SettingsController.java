package com.voxclean.controller;

import com.voxclean.service.SettingsService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public Map<String, Object> getSettings() {
        return settingsService.getSettingsPayload();
    }

    @PutMapping
    public Map<String, String> updateSettings(@RequestBody Map<String, String> updates) {
        return settingsService.updatePreferences(updates);
    }
}
