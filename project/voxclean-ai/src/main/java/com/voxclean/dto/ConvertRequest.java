package com.voxclean.dto;

import java.util.List;

public record ConvertRequest(
        String sourceFileId,
        List<String> sourceFileIds,
        String targetFormat,
        String conversionMode,
        String quality,
        String resolution,
        String audioBitrate,
        boolean compress,
        String visualizerStyle
) {}
