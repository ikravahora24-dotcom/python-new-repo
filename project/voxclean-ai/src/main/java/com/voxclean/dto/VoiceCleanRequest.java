package com.voxclean.dto;

import java.util.List;

public record VoiceCleanRequest(
        int strength,
        boolean highPassEnabled,
        boolean lowPassEnabled,
        boolean windReduction,
        boolean humReduction,
        boolean echoReduction,
        boolean voiceEnhancement,
        boolean normalizeVolume,
        boolean detectSilence,
        String outputFormat,
        String preset,
        List<String> fileIds
) {
    public VoiceCleanRequest {
        if (strength < 0) strength = 0;
        if (strength > 100) strength = 100;
        if (outputFormat == null || outputFormat.isBlank()) outputFormat = "wav";
    }
}
