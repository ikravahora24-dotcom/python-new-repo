package com.voxclean.model;

public enum StorageFolder {
    original,
    processed,
    recordings,
    exports;

    public static StorageFolder fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Folder is required");
        }
        String normalized = value.trim().toLowerCase();
        if ("media".equals(normalized)) {
            return original;
        }
        if ("cleaned".equals(normalized)) {
            return processed;
        }
        for (StorageFolder folder : values()) {
            if (folder.name().equals(normalized)) {
                return folder;
            }
        }
        throw new IllegalArgumentException("Invalid folder: " + value);
    }
}
