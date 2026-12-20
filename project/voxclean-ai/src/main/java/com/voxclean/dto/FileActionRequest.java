package com.voxclean.dto;

import java.util.List;

public record FileActionRequest(
        String newName,
        String targetFolder,
        List<String> fileIds,
        String archiveName
) {}
