package com.voxclean.service;

import com.voxclean.config.AiProperties;
import com.voxclean.model.AppSetting;
import com.voxclean.repository.AppSettingRepository;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.*;

@Service
public class SettingsService {

    private final AppSettingRepository settingRepo;
    private final AiProperties aiProperties;
    private final FfmpegService ffmpegService;
    private final StorageService storageService;
    private final DataSource dataSource;
    private final Environment environment;

    public SettingsService(AppSettingRepository settingRepo,
                           AiProperties aiProperties,
                           FfmpegService ffmpegService,
                           StorageService storageService,
                           DataSource dataSource,
                           Environment environment) {
        this.settingRepo = settingRepo;
        this.aiProperties = aiProperties;
        this.ffmpegService = ffmpegService;
        this.storageService = storageService;
        this.dataSource = dataSource;
        this.environment = environment;
    }

    public Map<String, Object> getSettingsPayload() {
        Map<String, String> userPrefs = new LinkedHashMap<>();
        userPrefs.put("defaultNoiseStrength", "70");
        userPrefs.put("defaultCleanFormat", "wav");
        userPrefs.put("defaultConvertQuality", "high");
        userPrefs.put("autoNormalize", "true");
        for (AppSetting s : settingRepo.findAll()) {
            userPrefs.put(s.getSettingKey(), s.getSettingValue());
        }

        String dbProduct = "Unknown";
        boolean dbConnected = false;
        try (Connection c = dataSource.getConnection()) {
            dbProduct = c.getMetaData().getDatabaseProductName() + " " + c.getMetaData().getDatabaseProductVersion();
            dbConnected = true;
        } catch (Exception ignored) {}

        Map<String, Object> aiStatus = new LinkedHashMap<>();
        aiStatus.put("apiConfigured", aiProperties.isApiConfigured());
        aiStatus.put("localWhisperConfigured", aiProperties.isLocalWhisperConfigured());
        aiStatus.put("baseUrl", aiProperties.getBaseUrl());
        aiStatus.put("transcribeModel", aiProperties.getTranscribeModel());
        aiStatus.put("chatModel", aiProperties.getChatModel());
        aiStatus.put("ttsModel", aiProperties.getTtsModel());
        aiStatus.put("ttsVoice", aiProperties.getTtsVoice());
        aiStatus.put("whisperModelPathSet", aiProperties.isLocalWhisperConfigured());

        Map<String, Object> system = new LinkedHashMap<>();
        system.put("ffmpegAvailable", ffmpegService.isFfmpegAvailable());
        system.put("ffmpegVersion", ffmpegService.getFfmpegVersion());
        system.put("databaseConnected", dbConnected);
        system.put("databaseEngine", dbProduct);
        system.put("activeProfiles", Arrays.asList(environment.getActiveProfiles()));
        system.put("storageRoot", storageService.getRootDir().toString());

        return Map.of(
                "preferences", userPrefs,
                "ai", aiStatus,
                "system", system
        );
    }

    public Map<String, String> updatePreferences(Map<String, String> updates) {
        if (updates != null) {
            Instant now = Instant.now();
            for (var entry : updates.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isBlank()) continue;
                // Never store secrets in user settings table
                String lower = entry.getKey().toLowerCase(Locale.ROOT);
                if (lower.contains("key") || lower.contains("secret") || lower.contains("password")) {
                    continue;
                }
                settingRepo.save(new AppSetting(entry.getKey(), Objects.toString(entry.getValue(), ""), now));
            }
        }
        Map<String, String> result = new LinkedHashMap<>();
        settingRepo.findAll().forEach(s -> result.put(s.getSettingKey(), s.getSettingValue()));
        return result;
    }
}
