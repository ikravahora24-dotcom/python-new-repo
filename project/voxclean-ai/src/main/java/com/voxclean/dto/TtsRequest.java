package com.voxclean.dto;

public record TtsRequest(
        String text,
        String voice,
        String format
) {}
