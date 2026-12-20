package com.voxclean.utility;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SubtitleFormatter {

    public record Segment(double startSeconds, double endSeconds, String text) {}

    private SubtitleFormatter() {}

    public static String toSrt(List<Segment> segments) {
        StringBuilder sb = new StringBuilder();
        int idx = 1;
        for (Segment seg : segments) {
            if (seg.text() == null || seg.text().isBlank()) continue;
            sb.append(idx++).append("\n");
            sb.append(formatSrtTime(seg.startSeconds()))
              .append(" --> ")
              .append(formatSrtTime(seg.endSeconds()))
              .append("\n");
            sb.append(seg.text().trim()).append("\n\n");
        }
        return sb.toString().trim() + "\n";
    }

    public static String toVtt(List<Segment> segments) {
        StringBuilder sb = new StringBuilder("WEBVTT\n\n");
        for (Segment seg : segments) {
            if (seg.text() == null || seg.text().isBlank()) continue;
            sb.append(formatVttTime(seg.startSeconds()))
              .append(" --> ")
              .append(formatVttTime(seg.endSeconds()))
              .append("\n");
            sb.append(seg.text().trim()).append("\n\n");
        }
        return sb.toString().trim() + "\n";
    }

    public static List<Segment> buildTimedSegmentsFromText(String text, double totalDurationSeconds) {
        List<Segment> segments = new ArrayList<>();
        if (text == null || text.isBlank()) return segments;

        String[] sentences = text.trim().split("(?<=[.!?])\\s+|\\r?\\n+");
        List<String> nonEmpty = new ArrayList<>();
        for (String s : sentences) {
            String trimmed = s.trim();
            if (!trimmed.isEmpty()) nonEmpty.add(trimmed);
        }
        if (nonEmpty.isEmpty()) return segments;

        double duration = totalDurationSeconds > 1.0 ? totalDurationSeconds : nonEmpty.size() * 4.0;
        int totalChars = nonEmpty.stream().mapToInt(String::length).sum();
        double cursor = 0.0;
        for (String sentence : nonEmpty) {
            double slice = Math.max(1.5, duration * ((double) sentence.length() / Math.max(1, totalChars)));
            double end = Math.min(duration + 5.0, cursor + slice);
            segments.add(new Segment(cursor, end, sentence));
            cursor = end;
        }
        return segments;
    }

    private static String formatSrtTime(double seconds) {
        long msTotal = Math.max(0, Math.round(seconds * 1000.0));
        long hrs = msTotal / 3_600_000;
        long mins = (msTotal % 3_600_000) / 60_000;
        long secs = (msTotal % 60_000) / 1000;
        long ms = msTotal % 1000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d,%03d", hrs, mins, secs, ms);
    }

    private static String formatVttTime(double seconds) {
        long msTotal = Math.max(0, Math.round(seconds * 1000.0));
        long hrs = msTotal / 3_600_000;
        long mins = (msTotal % 3_600_000) / 60_000;
        long secs = (msTotal % 60_000) / 1000;
        long ms = msTotal % 1000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d.%03d", hrs, mins, secs, ms);
    }
}
