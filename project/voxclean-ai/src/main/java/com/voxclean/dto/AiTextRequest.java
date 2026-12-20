package com.voxclean.dto;

public record AiTextRequest(
        String sourceFileId,
        String text,
        String mode,
        String targetLanguage,
        String title
) {}
