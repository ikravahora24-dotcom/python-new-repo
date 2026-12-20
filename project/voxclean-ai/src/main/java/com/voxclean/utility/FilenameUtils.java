package com.voxclean.utility;

import com.voxclean.exception.InvalidMediaException;

import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

public final class FilenameUtils {

    private FilenameUtils() {}

    public static String sanitizeFilename(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "untitled";
        }
        String base = Path.of(rawName).getFileName().toString().trim();
        // Remove control characters and unsafe path/shell chars
        String cleaned = base.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "_")
                .replaceAll("\\s+", " ")
                .trim();
        if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("..")) {
            return "untitled";
        }
        if (cleaned.length() > 180) {
            String ext = getExtensionWithDot(cleaned);
            String stem = getBaseName(cleaned);
            int maxStem = Math.max(20, 180 - ext.length());
            cleaned = stem.substring(0, Math.min(stem.length(), maxStem)) + ext;
        }
        return cleaned;
    }

    public static String getExtensionWithDot(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot).toLowerCase(Locale.ROOT);
    }

    public static String getExtension(String filename) {
        String ext = getExtensionWithDot(filename);
        return ext.startsWith(".") ? ext.substring(1) : ext;
    }

    public static String getBaseName(String filename) {
        if (filename == null || filename.isBlank()) return "file";
        String name = Path.of(filename).getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    public static String uniqueStoredName(String safeOriginalName, String extOverride) {
        String ext = (extOverride != null && !extOverride.isBlank())
                ? (extOverride.startsWith(".") ? extOverride.toLowerCase(Locale.ROOT) : "." + extOverride.toLowerCase(Locale.ROOT))
                : getExtensionWithDot(safeOriginalName);
        String stem = getBaseName(safeOriginalName)
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        if (stem.length() > 48) {
            stem = stem.substring(0, 48);
        }
        if (stem.isBlank()) {
            stem = "media";
        }
        return UUID.randomUUID() + "_" + stem + ext;
    }

    public static Path resolveSafe(Path directory, String childName) {
        if (childName == null || childName.isBlank()
                || childName.contains("/") || childName.contains("\\")
                || childName.contains("..") || childName.equals(".")) {
            throw new InvalidMediaException("Invalid file reference.");
        }
        Path resolved = directory.resolve(childName).normalize();
        if (!resolved.startsWith(directory.normalize())) {
            throw new InvalidMediaException("Path traversal attempt blocked.");
        }
        return resolved;
    }
}
