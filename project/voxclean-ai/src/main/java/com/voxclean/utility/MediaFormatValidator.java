package com.voxclean.utility;

import com.voxclean.exception.InvalidMediaException;
import com.voxclean.model.MediaTypeCategory;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class MediaFormatValidator {

    public static final Set<String> AUDIO_FORMATS = Set.of(
            "mp3", "wav", "aac", "m4a", "flac", "ogg", "opus", "wma", "aiff"
    );

    public static final Set<String> VIDEO_FORMATS = Set.of(
            "mp4", "mkv", "avi", "mov", "wmv", "webm", "flv", "3gp", "mpeg"
    );

    public static final Set<String> IMAGE_FORMATS = Set.of(
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "tiff", "avif"
    );

    public static final Set<String> DOCUMENT_FORMATS = Set.of(
            "srt", "vtt", "txt", "md", "json", "zip"
    );

    private static final Map<String, String> MIME_TYPES = Map.ofEntries(
            Map.entry("mp3", "audio/mpeg"),
            Map.entry("wav", "audio/wav"),
            Map.entry("aac", "audio/aac"),
            Map.entry("m4a", "audio/mp4"),
            Map.entry("flac", "audio/flac"),
            Map.entry("ogg", "audio/ogg"),
            Map.entry("opus", "audio/opus"),
            Map.entry("wma", "audio/x-ms-wma"),
            Map.entry("aiff", "audio/aiff"),
            Map.entry("mp4", "video/mp4"),
            Map.entry("mkv", "video/x-matroska"),
            Map.entry("avi", "video/x-msvideo"),
            Map.entry("mov", "video/quicktime"),
            Map.entry("wmv", "video/x-ms-wmv"),
            Map.entry("webm", "video/webm"),
            Map.entry("flv", "video/x-flv"),
            Map.entry("3gp", "video/3gpp"),
            Map.entry("mpeg", "video/mpeg"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("png", "image/png"),
            Map.entry("webp", "image/webp"),
            Map.entry("gif", "image/gif"),
            Map.entry("bmp", "image/bmp"),
            Map.entry("tiff", "image/tiff"),
            Map.entry("avif", "image/avif"),
            Map.entry("srt", "application/x-subrip"),
            Map.entry("vtt", "text/vtt"),
            Map.entry("txt", "text/plain"),
            Map.entry("md", "text/markdown"),
            Map.entry("json", "application/json"),
            Map.entry("zip", "application/zip")
    );

    private MediaFormatValidator() {}

    public static String normalizeFormat(String format) {
        if (format == null) return "";
        String f = format.trim().toLowerCase(Locale.ROOT);
        if (f.startsWith(".")) f = f.substring(1);
        return f;
    }

    public static MediaTypeCategory detectCategory(String extension) {
        String ext = normalizeFormat(extension);
        if (AUDIO_FORMATS.contains(ext)) return MediaTypeCategory.AUDIO;
        if (VIDEO_FORMATS.contains(ext)) return MediaTypeCategory.VIDEO;
        if (IMAGE_FORMATS.contains(ext)) return MediaTypeCategory.IMAGE;
        if (DOCUMENT_FORMATS.contains(ext)) return MediaTypeCategory.DOCUMENT;
        throw new InvalidMediaException("Unsupported file format: ." + ext);
    }

    public static boolean isUploadAllowed(String extension) {
        String ext = normalizeFormat(extension);
        return AUDIO_FORMATS.contains(ext)
                || VIDEO_FORMATS.contains(ext)
                || IMAGE_FORMATS.contains(ext);
    }

    public static boolean isAudioFormat(String extension) {
        return AUDIO_FORMATS.contains(normalizeFormat(extension));
    }

    public static boolean isVideoFormat(String extension) {
        return VIDEO_FORMATS.contains(normalizeFormat(extension));
    }

    public static boolean isImageFormat(String extension) {
        return IMAGE_FORMATS.contains(normalizeFormat(extension));
    }

    public static String getMimeType(String extension) {
        return MIME_TYPES.getOrDefault(normalizeFormat(extension), "application/octet-stream");
    }
}
