package com.voxclean.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxclean.config.AiProperties;
import com.voxclean.dto.AiTextRequest;
import com.voxclean.dto.TtsRequest;
import com.voxclean.exception.AiNotConfiguredException;
import com.voxclean.exception.InvalidMediaException;
import com.voxclean.exception.MediaProcessingException;
import com.voxclean.model.AiTaskResult;
import com.voxclean.model.JobStatus;
import com.voxclean.model.MediaFile;
import com.voxclean.model.MediaTypeCategory;
import com.voxclean.model.ProcessingJob;
import com.voxclean.model.StorageFolder;
import com.voxclean.repository.AiTaskResultRepository;
import com.voxclean.repository.ProcessingJobRepository;
import com.voxclean.utility.FilenameUtils;
import com.voxclean.utility.SubtitleFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class AiWorkspaceService {

    private static final Logger log = LoggerFactory.getLogger(AiWorkspaceService.class);

    private final AiProperties aiProps;
    private final StorageService storageService;
    private final FfmpegService ffmpegService;
    private final AiTaskResultRepository aiRepo;
    private final ProcessingJobRepository jobRepo;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public AiWorkspaceService(AiProperties aiProps,
                              StorageService storageService,
                              FfmpegService ffmpegService,
                              AiTaskResultRepository aiRepo,
                              ProcessingJobRepository jobRepo,
                              ObjectMapper objectMapper) {
        this.aiProps = aiProps;
        this.storageService = storageService;
        this.ffmpegService = ffmpegService;
        this.aiRepo = aiRepo;
        this.jobRepo = jobRepo;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .build();
    }

    public Map<String, Object> getCapabilities() {
        boolean apiOk = aiProps.isApiConfigured();
        boolean localWhisperOk = hasValidLocalWhisperModel();
        return Map.of(
                "transcriptionReady", apiOk || localWhisperOk,
                "llmReady", apiOk,
                "ttsReady", apiOk,
                "subtitleFormattingReady", true,
                "localWhisperReady", localWhisperOk,
                "apiConfigured", apiOk,
                "transcribeModel", aiProps.getTranscribeModel(),
                "chatModel", aiProps.getChatModel(),
                "ttsModel", aiProps.getTtsModel(),
                "configurationMessage", (apiOk || localWhisperOk)
                        ? "AI provider is configured and ready."
                        : "Set VOXCLEAN_AI_API_KEY (or OPENAI_API_KEY) for cloud transcription, summarization, translation, and TTS, or set VOXCLEAN_WHISPER_MODEL_PATH to a local ggml whisper model for offline transcription."
        );
    }

    public List<AiTaskResult> listHistory() {
        return aiRepo.findAllByOrderByCreatedAtDesc();
    }

    public Map<String, Object> transcribeMedia(String fileId, String language) {
        MediaFile source = storageService.getById(fileId);
        if (source.getMediaType() != MediaTypeCategory.AUDIO && source.getMediaType() != MediaTypeCategory.VIDEO) {
            throw new InvalidMediaException("Transcription supports audio and video files.");
        }

        boolean localWhisper = hasValidLocalWhisperModel();
        boolean apiConfigured = aiProps.isApiConfigured();
        if (!localWhisper && !apiConfigured) {
            throw new AiNotConfiguredException(
                    "AI transcription requires configuration. Set VOXCLEAN_AI_API_KEY (or OPENAI_API_KEY) in environment variables, "
                            + "or configure VOXCLEAN_WHISPER_MODEL_PATH pointing to a local whisper.cpp GGML model file.");
        }

        ProcessingJob job = createRunningJob("TRANSCRIBE", source);
        Path tempAudio = storageService.getTempDir().resolve(UUID.randomUUID() + "_transcribe.mp3");
        Path tempSrt = storageService.getTempDir().resolve(UUID.randomUUID() + "_local.srt");

        try {
            Path inputPath = storageService.resolveMediaPath(source);
            // Extract/prepare lightweight audio track for transcription
            ffmpegService.runFfmpegWithProgress(List.of(
                    "-i", inputPath.toAbsolutePath().toString(),
                    "-vn", "-ac", "1", "-ar", "16000",
                    "-c:a", "libmp3lame", "-b:a", "64k",
                    tempAudio.toAbsolutePath().toString()
            ), source.getDurationSeconds(), null);

            String transcriptText;
            List<SubtitleFormatter.Segment> segments;
            String provider;
            String modelUsed;

            if (localWhisper) {
                provider = "local-ffmpeg-whisper";
                modelUsed = Path.of(aiProps.getWhisperModelPath()).getFileName().toString();
                String langOpt = (language != null && !language.isBlank() && !"auto".equalsIgnoreCase(language))
                        ? ":language=" + language.trim() : "";
                String escapedModel = escapeFilterPath(aiProps.getWhisperModelPath());
                String escapedDest = escapeFilterPath(tempSrt.toAbsolutePath().toString());
                String filter = "whisper=model='" + escapedModel + "'" + langOpt + ":format=srt:destination='" + escapedDest + "'";

                ffmpegService.runFfmpegWithProgress(List.of(
                        "-i", inputPath.toAbsolutePath().toString(),
                        "-vn", "-af", filter, "-f", "null", "-"
                ), source.getDurationSeconds(), null);

                String srtRaw = Files.exists(tempSrt) ? Files.readString(tempSrt, StandardCharsets.UTF_8) : "";
                segments = parseSrtSegments(srtRaw);
                transcriptText = segments.stream().map(SubtitleFormatter.Segment::text)
                        .reduce((a, b) -> a + " " + b).orElse("").trim();
            } else {
                provider = "openai-compatible";
                modelUsed = aiProps.getTranscribeModel();
                JsonNode resp = callOpenAiTranscription(tempAudio, language);
                transcriptText = resp.path("text").asText("").trim();
                segments = extractSegmentsFromVerboseJson(resp, transcriptText,
                        source.getDurationSeconds() != null ? source.getDurationSeconds() : 0.0);
            }

            String srtContent = SubtitleFormatter.toSrt(segments);
            String vttContent = SubtitleFormatter.toVtt(segments);
            String baseName = FilenameUtils.getBaseName(source.getOriginalName());

            MediaFile txtExport = storageService.writeTextExport(
                    baseName + "_transcript.txt", transcriptText, source.getId(), "AI speech-to-text transcript");
            MediaFile srtExport = storageService.writeTextExport(
                    baseName + "_subtitles.srt", srtContent, source.getId(), "AI generated SRT subtitles");
            MediaFile vttExport = storageService.writeTextExport(
                    baseName + "_subtitles.vtt", vttContent, source.getId(), "AI generated WebVTT subtitles");

            AiTaskResult result = new AiTaskResult();
            result.setId(UUID.randomUUID().toString());
            result.setTaskType("TRANSCRIPTION");
            result.setSourceFileId(source.getId());
            result.setProvider(provider);
            result.setModelName(modelUsed);
            result.setLanguage(language != null ? language : "auto");
            result.setResultText(transcriptText);
            result.setSrtContent(srtContent);
            result.setVttContent(vttContent);
            result.setExportFileId(txtExport.getId());
            result.setCreatedAt(Instant.now());
            aiRepo.save(result);

            completeJob(job, txtExport, "Transcription completed (" + provider + ").");

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("task", result);
            payload.put("transcript", transcriptText);
            payload.put("srt", srtContent);
            payload.put("vtt", vttContent);
            payload.put("exports", Map.of(
                    "txt", txtExport,
                    "srt", srtExport,
                    "vtt", vttExport
            ));
            return payload;
        } catch (AiNotConfiguredException e) {
            failJob(job, e.getMessage());
            throw e;
        } catch (Exception e) {
            failJob(job, e.getMessage());
            throw new MediaProcessingException("Transcription failed: " + e.getMessage(), e);
        } finally {
            try { Files.deleteIfExists(tempAudio); } catch (IOException ignored) {}
            try { Files.deleteIfExists(tempSrt); } catch (IOException ignored) {}
        }
    }

    public Map<String, Object> processTextTask(AiTextRequest req) {
        if (req.text() == null || req.text().isBlank()) {
            throw new InvalidMediaException("Please provide transcript or text content to analyze.");
        }
        String mode = (req.mode() == null || req.mode().isBlank()) ? "SUMMARY" : req.mode().trim().toUpperCase(Locale.ROOT);

        if (!aiProps.isApiConfigured()) {
            throw new AiNotConfiguredException(
                    "AI text analysis (" + mode + ") requires an API key. Set VOXCLEAN_AI_API_KEY (or OPENAI_API_KEY) "
                            + "in your environment variables and restart the backend.");
        }

        String systemPrompt = switch (mode) {
            case "MEETING_SUMMARY" ->
                    "You are an expert meeting assistant. Produce a clean, structured Meeting Summary with sections: "
                            + "1) Executive Overview, 2) Key Decisions, 3) Action Items (with owners if mentioned), 4) Open Questions.";
            case "KEY_POINTS" ->
                    "Extract the most important points, facts, and takeaways as concise, clearly grouped bullet points.";
            case "TRANSLATION" -> {
                String lang = (req.targetLanguage() == null || req.targetLanguage().isBlank()) ? "Spanish" : req.targetLanguage().trim();
                yield "You are a professional translator. Translate the following text accurately into " + lang
                        + ", preserving tone, formatting, and speaker clarity. Output only the translation.";
            }
            case "REPORT" ->
                    "Create a formal, well-structured Markdown analytical report from the provided transcript/notes, including "
                            + "Title, Executive Summary, Detailed Findings, Key Quotes/Topics, and Next Steps.";
            default ->
                    "Summarize the following transcript/text clearly and concisely with an Executive Summary and Bullet Highlights.";
        };

        String outputText = callChatCompletion(systemPrompt, req.text());
        String ext = "REPORT".equals(mode) ? "md" : "txt";
        String stem = (req.title() != null && !req.title().isBlank())
                ? FilenameUtils.getBaseName(FilenameUtils.sanitizeFilename(req.title()))
                : "voxclean_" + mode.toLowerCase(Locale.ROOT);
        MediaFile exportFile = storageService.writeTextExport(
                stem + "_" + mode.toLowerCase(Locale.ROOT) + "." + ext,
                outputText,
                req.sourceFileId(),
                "AI " + mode + " export");

        AiTaskResult result = new AiTaskResult();
        result.setId(UUID.randomUUID().toString());
        result.setTaskType(mode);
        result.setSourceFileId(req.sourceFileId());
        result.setProvider("openai-compatible");
        result.setModelName(aiProps.getChatModel());
        result.setLanguage(req.targetLanguage());
        result.setInputExcerpt(req.text().length() > 400 ? req.text().substring(0, 400) + "..." : req.text());
        result.setResultText(outputText);
        result.setExportFileId(exportFile.getId());
        result.setCreatedAt(Instant.now());
        aiRepo.save(result);

        return Map.of(
                "task", result,
                "resultText", outputText,
                "exportFile", exportFile
        );
    }

    public Map<String, Object> exportSubtitlesFromText(AiTextRequest req) {
        if (req.text() == null || req.text().isBlank()) {
            throw new InvalidMediaException("Provide transcript text to generate SRT and VTT subtitle files.");
        }
        double duration = 0.0;
        if (req.sourceFileId() != null && !req.sourceFileId().isBlank()) {
            MediaFile mf = storageService.getById(req.sourceFileId());
            if (mf.getDurationSeconds() != null) duration = mf.getDurationSeconds();
        }
        List<SubtitleFormatter.Segment> segments = SubtitleFormatter.buildTimedSegmentsFromText(req.text(), duration);
        String srt = SubtitleFormatter.toSrt(segments);
        String vtt = SubtitleFormatter.toVtt(segments);

        String stem = (req.title() != null && !req.title().isBlank())
                ? FilenameUtils.getBaseName(FilenameUtils.sanitizeFilename(req.title()))
                : "subtitles_" + System.currentTimeMillis();
        MediaFile srtFile = storageService.writeTextExport(stem + ".srt", srt, req.sourceFileId(), "Generated SRT subtitles");
        MediaFile vttFile = storageService.writeTextExport(stem + ".vtt", vtt, req.sourceFileId(), "Generated WebVTT subtitles");

        return Map.of(
                "srt", srt,
                "vtt", vtt,
                "srtFile", srtFile,
                "vttFile", vttFile
        );
    }

    public MediaFile synthesizeSpeech(TtsRequest req) {
        if (req.text() == null || req.text().isBlank()) {
            throw new InvalidMediaException("Please enter text for Text-to-Speech synthesis.");
        }
        if (!aiProps.isApiConfigured()) {
            throw new AiNotConfiguredException(
                    "Server Text-to-Speech requires VOXCLEAN_AI_API_KEY (or OPENAI_API_KEY). "
                            + "Configure your API key in environment variables to generate downloadable speech audio.");
        }

        String fmt = (req.format() == null || req.format().isBlank()) ? "mp3" : req.format().toLowerCase(Locale.ROOT);
        if (!Set.of("mp3", "wav", "opus", "aac", "flac").contains(fmt)) {
            fmt = "mp3";
        }
        String voice = (req.voice() == null || req.voice().isBlank()) ? aiProps.getTtsVoice() : req.voice().trim();
        Path output = storageService.allocateOutputPath(StorageFolder.exports, "tts_speech." + fmt, fmt);

        try {
            Map<String, Object> bodyMap = Map.of(
                    "model", aiProps.getTtsModel(),
                    "input", req.text(),
                    "voice", voice,
                    "response_format", fmt
            );
            String json = objectMapper.writeValueAsString(bodyMap);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(trimTrailingSlash(aiProps.getBaseUrl()) + "/audio/speech"))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + aiProps.getApiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new MediaProcessingException("AI TTS provider returned HTTP " + response.statusCode()
                        + ": " + new String(response.body(), StandardCharsets.UTF_8));
            }
            Files.write(output, response.body());
            return storageService.registerGeneratedFile(
                    output, StorageFolder.exports, "tts_" + voice + "_" + System.currentTimeMillis() + "." + fmt,
                    null, "AI Text-to-Speech (" + voice + ")");
        } catch (AiNotConfiguredException | MediaProcessingException e) {
            try { Files.deleteIfExists(output); } catch (IOException ignored) {}
            throw e;
        } catch (Exception e) {
            try { Files.deleteIfExists(output); } catch (IOException ignored) {}
            throw new MediaProcessingException("TTS synthesis failed: " + e.getMessage(), e);
        }
    }

    private JsonNode callOpenAiTranscription(Path audioFile, String language) throws Exception {
        String boundary = "----VoxCleanBoundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        writeFormField(baos, boundary, "model", aiProps.getTranscribeModel());
        writeFormField(baos, boundary, "response_format", "verbose_json");
        if (language != null && !language.isBlank() && !"auto".equalsIgnoreCase(language)) {
            writeFormField(baos, boundary, "language", language.trim());
        }
        writeFileField(baos, boundary, "file", audioFile.getFileName().toString(), "audio/mpeg", Files.readAllBytes(audioFile));
        baos.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(trimTrailingSlash(aiProps.getBaseUrl()) + "/audio/transcriptions"))
                .timeout(Duration.ofMinutes(4))
                .header("Authorization", "Bearer " + aiProps.getApiKey())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(baos.toByteArray()))
                .build();

        HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new MediaProcessingException("Transcription API error (HTTP " + resp.statusCode() + "): " + resp.body());
        }
        return objectMapper.readTree(resp.body());
    }

    private String callChatCompletion(String systemPrompt, String userContent) {
        try {
            Map<String, Object> body = Map.of(
                    "model", aiProps.getChatModel(),
                    "temperature", 0.3,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userContent)
                    )
            );
            String payload = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(trimTrailingSlash(aiProps.getBaseUrl()) + "/chat/completions"))
                    .timeout(Duration.ofSeconds(120))
                    .header("Authorization", "Bearer " + aiProps.getApiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new MediaProcessingException("AI API error (HTTP " + resp.statusCode() + "): " + resp.body());
            }
            JsonNode root = objectMapper.readTree(resp.body());
            return root.path("choices").path(0).path("message").path("content").asText("").trim();
        } catch (MediaProcessingException e) {
            throw e;
        } catch (Exception e) {
            throw new MediaProcessingException("Failed to call AI service: " + e.getMessage(), e);
        }
    }

    private List<SubtitleFormatter.Segment> extractSegmentsFromVerboseJson(JsonNode resp, String fullText, double duration) {
        JsonNode segNode = resp.path("segments");
        if (segNode.isArray() && !segNode.isEmpty()) {
            List<SubtitleFormatter.Segment> list = new ArrayList<>();
            for (JsonNode s : segNode) {
                list.add(new SubtitleFormatter.Segment(
                        s.path("start").asDouble(0.0),
                        s.path("end").asDouble(0.0),
                        s.path("text").asText("")
                ));
            }
            return list;
        }
        return SubtitleFormatter.buildTimedSegmentsFromText(fullText, duration);
    }

    private List<SubtitleFormatter.Segment> parseSrtSegments(String srtRaw) {
        if (srtRaw == null || srtRaw.isBlank()) return List.of();
        List<SubtitleFormatter.Segment> list = new ArrayList<>();
        String[] blocks = srtRaw.trim().split("\\r?\\n\\r?\\n");
        for (String block : blocks) {
            String[] lines = block.split("\\r?\\n");
            if (lines.length >= 3 && lines[1].contains("-->")) {
                String[] times = lines[1].split("-->");
                double start = parseSrtTimestamp(times[0].trim());
                double end = parseSrtTimestamp(times[1].trim());
                String text = String.join(" ", Arrays.copyOfRange(lines, 2, lines.length)).trim();
                list.add(new SubtitleFormatter.Segment(start, end, text));
            }
        }
        return list;
    }

    private double parseSrtTimestamp(String ts) {
        try {
            String[] mainAndMs = ts.replace(',', '.').split("\\.");
            String[] hms = mainAndMs[0].split(":");
            double h = Double.parseDouble(hms[0]);
            double m = Double.parseDouble(hms[1]);
            double s = Double.parseDouble(hms[2]);
            double ms = mainAndMs.length > 1 ? Double.parseDouble("0." + mainAndMs[1]) : 0.0;
            return h * 3600 + m * 60 + s + ms;
        } catch (Exception e) {
            return 0.0;
        }
    }

    private boolean hasValidLocalWhisperModel() {
        if (!aiProps.isLocalWhisperConfigured()) return false;
        try {
            return Files.isRegularFile(Path.of(aiProps.getWhisperModelPath()));
        } catch (Exception e) {
            return false;
        }
    }

    private ProcessingJob createRunningJob(String type, MediaFile source) {
        ProcessingJob job = new ProcessingJob();
        job.setId(UUID.randomUUID().toString());
        job.setJobType(type);
        job.setStatus(JobStatus.RUNNING);
        job.setProgress(25);
        job.setSourceFileId(source.getId());
        job.setSourceName(source.getOriginalName());
        job.setMessage("Running AI task...");
        job.setCreatedAt(Instant.now());
        job.setStartedAt(Instant.now());
        return jobRepo.save(job);
    }

    private void completeJob(ProcessingJob job, MediaFile export, String msg) {
        job.setStatus(JobStatus.COMPLETED);
        job.setProgress(100);
        job.setOutputFileId(export.getId());
        job.setOutputName(export.getOriginalName());
        job.setMessage(msg);
        job.setCompletedAt(Instant.now());
        jobRepo.save(job);
    }

    private void failJob(ProcessingJob job, String err) {
        job.setStatus(JobStatus.FAILED);
        job.setProgress(0);
        job.setMessage("AI task failed");
        job.setErrorDetails(err);
        job.setCompletedAt(Instant.now());
        jobRepo.save(job);
    }

    private static void writeFormField(ByteArrayOutputStream out, String boundary, String name, String value) throws IOException {
        String part = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n"
                + value + "\r\n";
        out.write(part.getBytes(StandardCharsets.UTF_8));
    }

    private static void writeFileField(ByteArrayOutputStream out, String boundary, String name,
                                       String filename, String contentType, byte[] data) throws IOException {
        String header = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + name + "\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: " + contentType + "\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.UTF_8));
        out.write(data);
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private static String trimTrailingSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String escapeFilterPath(String rawPath) {
        return rawPath.replace("\\", "/").replace(":", "\\:");
    }
}
