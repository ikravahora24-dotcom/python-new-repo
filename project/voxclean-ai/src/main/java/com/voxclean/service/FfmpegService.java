package com.voxclean.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxclean.config.FfmpegProperties;
import com.voxclean.dto.MediaProbeResult;
import com.voxclean.exception.MediaProcessingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FfmpegService {

    private static final Logger log = LoggerFactory.getLogger(FfmpegService.class);
    private static final Pattern SILENCE_START = Pattern.compile("silence_start:\\s*([0-9.]+)");
    private static final Pattern SILENCE_END = Pattern.compile("silence_end:\\s*([0-9.]+)\\s*\\|\\s*silence_duration:\\s*([0-9.]+)");

    private final FfmpegProperties props;
    private final ObjectMapper objectMapper;

    public FfmpegService(FfmpegProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
    }

    public boolean isFfmpegAvailable() {
        try {
            Process p = new ProcessBuilder(props.getPath(), "-version")
                    .redirectErrorStream(true)
                    .start();
            boolean finished = p.waitFor(10, TimeUnit.SECONDS);
            return finished && p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public String getFfmpegVersion() {
        try {
            Process p = new ProcessBuilder(props.getPath(), "-version")
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = br.readLine();
                p.waitFor(5, TimeUnit.SECONDS);
                return line != null ? line : "Unknown";
            }
        } catch (Exception e) {
            return "Unavailable: " + e.getMessage();
        }
    }

    public MediaProbeResult probe(Path mediaPath) {
        if (!Files.isRegularFile(mediaPath)) {
            throw new MediaProcessingException("File does not exist for media inspection.");
        }
        List<String> cmd = List.of(
                props.getFfprobePath(),
                "-v", "quiet",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                mediaPath.toAbsolutePath().toString()
        );
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String output;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
                output = sb.toString();
            }
            if (!p.waitFor(30, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new MediaProcessingException("Timed out inspecting media file.");
            }
            if (p.exitValue() != 0 || output.isBlank()) {
                throw new MediaProcessingException("Invalid or corrupted media file (ffprobe could not read streams).");
            }
            JsonNode root = objectMapper.readTree(output);
            JsonNode formatNode = root.path("format");
            JsonNode streams = root.path("streams");

            String formatName = formatNode.path("format_name").asText("");
            Double duration = parseDoubleOrNull(formatNode.path("duration").asText(null));
            Long bitrate = parseLongOrNull(formatNode.path("bit_rate").asText(null));

            boolean hasAudio = false;
            boolean hasVideo = false;
            String codecName = null;
            Integer sampleRate = null;
            Integer channels = null;
            Integer width = null;
            Integer height = null;

            if (streams.isArray()) {
                for (JsonNode s : streams) {
                    String type = s.path("codec_type").asText("");
                    if ("video".equals(type)) {
                        hasVideo = true;
                        if (codecName == null) codecName = s.path("codec_name").asText(null);
                        if (width == null && s.has("width")) width = s.path("width").asInt();
                        if (height == null && s.has("height")) height = s.path("height").asInt();
                    } else if ("audio".equals(type)) {
                        hasAudio = true;
                        if (codecName == null) codecName = s.path("codec_name").asText(null);
                        if (sampleRate == null && s.has("sample_rate")) {
                            sampleRate = parseIntOrNull(s.path("sample_rate").asText(null));
                        }
                        if (channels == null && s.has("channels")) {
                            channels = s.path("channels").asInt();
                        }
                        if (duration == null) {
                            duration = parseDoubleOrNull(s.path("duration").asText(null));
                        }
                    }
                }
            }

            if (!hasAudio && !hasVideo) {
                throw new MediaProcessingException("No valid audio, video, or image streams found in file.");
            }

            return new MediaProbeResult(
                    formatName, codecName, duration, sampleRate, channels,
                    width, height, bitrate, hasAudio, hasVideo
            );
        } catch (MediaProcessingException e) {
            throw e;
        } catch (Exception e) {
            throw new MediaProcessingException("Failed to inspect media file: " + e.getMessage(), e);
        }
    }

    public String runFfmpegWithProgress(List<String> args, Double expectedDurationSeconds, IntConsumer progressConsumer) {
        List<String> cmd = new ArrayList<>();
        cmd.add(props.getPath());
        cmd.add("-hide_banner");
        cmd.add("-nostdin");
        cmd.add("-progress");
        cmd.add("pipe:1");
        cmd.add("-y");
        cmd.addAll(args);

        log.info("Executing FFmpeg command with {} args", cmd.size());

        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            Process process = pb.start();

            StringBuilder stderrLog = new StringBuilder();
            Thread errThread = Thread.ofVirtual().start(() -> {
                try (BufferedReader err = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                    String line;
                    while ((line = err.readLine()) != null) {
                        if (stderrLog.length() < 16_000) {
                            stderrLog.append(line).append('\n');
                        }
                    }
                } catch (Exception ignored) {}
            });

            try (BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = out.readLine()) != null) {
                    if (progressConsumer != null && expectedDurationSeconds != null && expectedDurationSeconds > 0.05) {
                        if (line.startsWith("out_time_us=")) {
                            Long us = parseLongOrNull(line.substring("out_time_us=".length()).trim());
                            if (us != null && us >= 0) {
                                int pct = (int) Math.min(98, Math.round((us / 1_000_000.0) / expectedDurationSeconds * 100.0));
                                progressConsumer.accept(Math.max(5, pct));
                            }
                        } else if (line.equals("progress=end")) {
                            progressConsumer.accept(99);
                        }
                    }
                }
            }

            boolean finished = process.waitFor(props.getTimeoutSeconds(), TimeUnit.SECONDS);
            errThread.join(2000);
            if (!finished) {
                process.destroyForcibly();
                throw new MediaProcessingException("FFmpeg processing timed out.");
            }
            int exit = process.exitValue();
            if (exit != 0) {
                log.error("FFmpeg exited with {}: {}", exit, stderrLog);
                String summary = extractLastErrorLine(stderrLog.toString());
                throw new MediaProcessingException("FFmpeg failed: " + summary);
            }
            return stderrLog.toString();
        } catch (MediaProcessingException e) {
            throw e;
        } catch (Exception e) {
            throw new MediaProcessingException("FFmpeg execution error: " + e.getMessage(), e);
        }
    }

    public List<Double> extractWaveformPeaks(Path mediaPath, int bars) {
        int barCount = Math.max(24, Math.min(300, bars));
        List<String> cmd = List.of(
                props.getPath(),
                "-hide_banner",
                "-nostdin",
                "-i", mediaPath.toAbsolutePath().toString(),
                "-vn",
                "-ac", "1",
                "-ar", "4000",
                "-f", "s16le",
                "pipe:1"
        );
        try {
            Process p = new ProcessBuilder(cmd).start();
            byte[] pcmBytes;
            try (var in = p.getInputStream(); var baos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                int total = 0;
                int cap = 16 * 1024 * 1024;
                while ((n = in.read(buf)) != -1 && total < cap) {
                    baos.write(buf, 0, n);
                    total += n;
                }
                pcmBytes = baos.toByteArray();
            }
            p.waitFor(20, TimeUnit.SECONDS);

            int sampleCount = pcmBytes.length / 2;
            if (sampleCount == 0) {
                return Collections.nCopies(barCount, 0.08);
            }
            ShortBufferHelper samples = new ShortBufferHelper(pcmBytes, sampleCount);
            List<Double> peaks = new ArrayList<>(barCount);
            double step = (double) sampleCount / barCount;
            double globalMax = 1.0;

            double[] raw = new double[barCount];
            for (int i = 0; i < barCount; i++) {
                int start = (int) Math.floor(i * step);
                int end = Math.min(sampleCount, (int) Math.ceil((i + 1) * step));
                double maxAbs = 0.0;
                for (int j = start; j < end; j++) {
                    double v = Math.abs(samples.get(j));
                    if (v > maxAbs) maxAbs = v;
                }
                raw[i] = maxAbs;
                if (maxAbs > globalMax) globalMax = maxAbs;
            }
            for (double v : raw) {
                peaks.add(Math.max(0.04, Math.min(1.0, Math.round((v / globalMax) * 1000.0) / 1000.0)));
            }
            return peaks;
        } catch (Exception e) {
            log.warn("Could not extract waveform peaks for {}: {}", mediaPath.getFileName(), e.getMessage());
            return Collections.nCopies(barCount, 0.1);
        }
    }

    public Map<String, Object> detectSilence(Path mediaPath, double noiseDb, double minDurationSec) {
        List<String> cmd = List.of(
                props.getPath(),
                "-hide_banner",
                "-nostdin",
                "-i", mediaPath.toAbsolutePath().toString(),
                "-vn",
                "-af", String.format(Locale.ROOT, "silencedetect=noise=%.1fdB:d=%.2f", noiseDb, minDurationSec),
                "-f", "null",
                "-"
        );
        List<Map<String, Double>> intervals = new ArrayList<>();
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            Double currentStart = null;
            double totalSilence = 0.0;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    Matcher ms = SILENCE_START.matcher(line);
                    if (ms.find()) {
                        currentStart = parseDoubleOrNull(ms.group(1));
                    }
                    Matcher me = SILENCE_END.matcher(line);
                    if (me.find()) {
                        double end = Double.parseDouble(me.group(1));
                        double dur = Double.parseDouble(me.group(2));
                        double start = currentStart != null ? currentStart : Math.max(0, end - dur);
                        intervals.add(Map.of("start", start, "end", end, "duration", dur));
                        totalSilence += dur;
                        currentStart = null;
                    }
                }
            }
            p.waitFor(30, TimeUnit.SECONDS);
            return Map.of(
                    "silenceCount", intervals.size(),
                    "totalSilenceSeconds", Math.round(totalSilence * 100.0) / 100.0,
                    "intervals", intervals
            );
        } catch (Exception e) {
            return Map.of("silenceCount", 0, "totalSilenceSeconds", 0.0, "intervals", List.of());
        }
    }

    private String extractLastErrorLine(String stderr) {
        if (stderr == null || stderr.isBlank()) return "Unknown FFmpeg error";
        String[] lines = stderr.split("\\r?\\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String l = lines[i].trim();
            if (!l.isEmpty()) return l;
        }
        return "Unknown FFmpeg error";
    }

    private static Double parseDoubleOrNull(String s) {
        if (s == null || s.isBlank() || "N/A".equalsIgnoreCase(s)) return null;
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return null; }
    }

    private static Long parseLongOrNull(String s) {
        if (s == null || s.isBlank() || "N/A".equalsIgnoreCase(s)) return null;
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return null; }
    }

    private static Integer parseIntOrNull(String s) {
        if (s == null || s.isBlank() || "N/A".equalsIgnoreCase(s)) return null;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return null; }
    }

    private static final class ShortBufferHelper {
        private final ByteBuffer bb;
        private final int count;

        ShortBufferHelper(byte[] bytes, int sampleCount) {
            this.bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            this.count = sampleCount;
        }

        short get(int index) {
            if (index < 0 || index >= count) return 0;
            return bb.getShort(index * 2);
        }
    }
}
