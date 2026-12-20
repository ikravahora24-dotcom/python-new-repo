package com.voxclean.dto;

public record MediaProbeResult(
        String formatName,
        String codecName,
        Double durationSeconds,
        Integer sampleRate,
        Integer channels,
        Integer width,
        Integer height,
        Long bitrate,
        boolean hasAudio,
        boolean hasVideo
) {}
