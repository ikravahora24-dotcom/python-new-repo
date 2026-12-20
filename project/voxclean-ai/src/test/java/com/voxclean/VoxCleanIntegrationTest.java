package com.voxclean;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class VoxCleanIntegrationTest {

    @TempDir
    static Path tempRoot;

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("voxclean.storage.root", () -> tempRoot.toAbsolutePath().toString());
        registry.add("spring.datasource.url", () ->
                "jdbc:h2:file:" + tempRoot.resolve("testdb").toAbsolutePath() + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH");
        registry.add("voxclean.ai.api-key", () -> "");
        registry.add("voxclean.ai.whisper-model-path", () -> "");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthDashboardAndSettingsWork() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.ffmpegAvailable").value(true));

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ffmpegAvailable").value(true));

        mockMvc.perform(get("/api/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.system.databaseConnected").value(true))
                .andExpect(jsonPath("$.ai.apiConfigured").value(false));
    }

    @Test
    void fullMediaLifecycleUploadCleanConvertZipAndErrorHandling() throws Exception {
        // Generate a real 2-second test WAV file via FFmpeg
        Path sampleWav = tempRoot.resolve("sample_input.wav");
        Process p = new ProcessBuilder(
                "ffmpeg", "-hide_banner", "-y",
                "-f", "lavfi", "-i", "sine=frequency=440:duration=2",
                "-ar", "16000", "-ac", "1", sampleWav.toString()
        ).redirectErrorStream(true).start();
        assertThat(p.waitFor()).isEqualTo(0);

        byte[] wavBytes = Files.readAllBytes(sampleWav);
        MockMultipartFile multipart = new MockMultipartFile(
                "file", "voice_sample.wav", "audio/wav", wavBytes
        );

        // 1. Upload
        MvcResult uploadRes = mockMvc.perform(multipart("/api/media/upload").file(multipart))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("uploaded"))
                .andReturn();
        JsonNode uploadJson = objectMapper.readTree(uploadRes.getResponse().getContentAsString());
        String fileId = uploadJson.get("id").asText();

        // 2. Waveform & Silence detection
        mockMvc.perform(get("/api/media/" + fileId + "/waveform"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peaks").isArray());

        mockMvc.perform(get("/api/cleaner/silence/" + fileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.speechPercent").isNumber());

        // 3. Voice Cleaner job + poll
        String cleanBody = objectMapper.writeValueAsString(Map.of(
                "strength", 70,
                "highPassEnabled", true,
                "lowPassEnabled", true,
                "windReduction", false,
                "humReduction", true,
                "echoReduction", true,
                "voiceEnhancement", true,
                "normalizeVolume", true,
                "outputFormat", "wav",
                "preset", "studio"
        ));
        MvcResult cleanStart = mockMvc.perform(post("/api/cleaner/process/" + fileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cleanBody))
                .andExpect(status().isOk())
                .andReturn();
        String cleanJobId = objectMapper.readTree(cleanStart.getResponse().getContentAsString()).get("id").asText();
        JsonNode completedClean = pollUntilDone(cleanJobId);
        assertThat(completedClean.get("status").asText()).isEqualTo("COMPLETED");
        String cleanedOutputId = completedClean.get("outputFileId").asText();

        // 4. Download cleaned file
        mockMvc.perform(get("/api/files/processed/" + cleanedOutputId + "?download=true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")));

        // 5. Audio conversion (WAV -> MP3)
        String convertBody = objectMapper.writeValueAsString(Map.of(
                "sourceFileId", fileId,
                "targetFormat", "mp3",
                "conversionMode", "AUDIO_CONVERT",
                "quality", "high",
                "audioBitrate", "192k",
                "compress", false
        ));
        MvcResult convStart = mockMvc.perform(post("/api/converter/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(convertBody))
                .andExpect(status().isOk())
                .andReturn();
        String convJobId = objectMapper.readTree(convStart.getResponse().getContentAsString()).get("id").asText();
        JsonNode completedConv = pollUntilDone(convJobId);
        assertThat(completedConv.get("status").asText()).isEqualTo("COMPLETED");

        // 6. Recording save endpoint
        MockMultipartFile recFile = new MockMultipartFile("file", "take1.wav", "audio/wav", wavBytes);
        mockMvc.perform(multipart("/api/recordings")
                        .file(recFile)
                        .param("title", "Studio Take 1")
                        .param("mode", "microphone")
                        .param("outputFormat", "wav"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("saved"));

        // 7. ZIP Archive + Subtitles export
        String zipReq = objectMapper.writeValueAsString(Map.of(
                "fileIds", List.of(fileId, cleanedOutputId),
                "archiveName", "test-bundle"
        ));
        mockMvc.perform(post("/api/media/zip")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(zipReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extension").value("zip"));

        String subReq = objectMapper.writeValueAsString(Map.of(
                "sourceFileId", fileId,
                "text", "Hello world. This is a test subtitle export.",
                "title", "sample_sub"
        ));
        mockMvc.perform(post("/api/ai/subtitles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(subReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.srt").isString())
                .andExpect(jsonPath("$.vtt").isString());

        // 8. Error handling: AI without credentials returns 503 AI_NOT_CONFIGURED (never fake output)
        mockMvc.perform(post("/api/ai/transcribe/" + fileId))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_NOT_CONFIGURED"));

        // 9. Error handling: Invalid file format rejected
        MockMultipartFile badFile = new MockMultipartFile("file", "script.exe", "application/octet-stream", "MZ".getBytes());
        mockMvc.perform(multipart("/api/media/upload").file(badFile))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void videoAudioToVideoVideoToAudioAndImageConversionWork() throws Exception {
        // Generate sample 1-sec MP4 video with audio + 1 sample PNG image via FFmpeg
        Path sampleMp4 = tempRoot.resolve("sample_video.mp4");
        Process p1 = new ProcessBuilder(
                "ffmpeg", "-hide_banner", "-y",
                "-f", "lavfi", "-i", "color=c=blue:s=320x240:d=1",
                "-f", "lavfi", "-i", "sine=frequency=520:duration=1",
                "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac",
                sampleMp4.toString()
        ).redirectErrorStream(true).start();
        assertThat(p1.waitFor()).isEqualTo(0);

        Path samplePng = tempRoot.resolve("sample_img.png");
        Process p2 = new ProcessBuilder(
                "ffmpeg", "-hide_banner", "-y",
                "-f", "lavfi", "-i", "color=c=purple:s=320x240:d=1",
                "-frames:v", "1", samplePng.toString()
        ).redirectErrorStream(true).start();
        assertThat(p2.waitFor()).isEqualTo(0);

        // Upload video & image
        MvcResult vidUp = mockMvc.perform(multipart("/api/media/upload")
                        .file(new MockMultipartFile("file", "clip.mp4", "video/mp4", Files.readAllBytes(sampleMp4))))
                .andExpect(status().isOk()).andReturn();
        String vidId = objectMapper.readTree(vidUp.getResponse().getContentAsString()).get("id").asText();

        MvcResult imgUp = mockMvc.perform(multipart("/api/media/upload")
                        .file(new MockMultipartFile("file", "cover.png", "image/png", Files.readAllBytes(samplePng))))
                .andExpect(status().isOk()).andReturn();
        String imgId = objectMapper.readTree(imgUp.getResponse().getContentAsString()).get("id").asText();

        // Video -> MKV
        MvcResult v2v = mockMvc.perform(post("/api/converter/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceFileId", vidId, "targetFormat", "mkv", "conversionMode", "VIDEO_CONVERT",
                                "quality", "medium", "resolution", "360p", "compress", true))))
                .andExpect(status().isOk()).andReturn();
        assertThat(pollUntilDone(objectMapper.readTree(v2v.getResponse().getContentAsString()).get("id").asText())
                .get("status").asText()).isEqualTo("COMPLETED");

        // Video -> Audio (FLAC)
        MvcResult v2a = mockMvc.perform(post("/api/converter/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceFileId", vidId, "targetFormat", "flac", "conversionMode", "VIDEO_TO_AUDIO",
                                "quality", "high", "compress", false))))
                .andExpect(status().isOk()).andReturn();
        JsonNode v2aDone = pollUntilDone(objectMapper.readTree(v2a.getResponse().getContentAsString()).get("id").asText());
        assertThat(v2aDone.get("status").asText()).isEqualTo("COMPLETED");
        String extractedAudioId = v2aDone.get("outputFileId").asText();

        // Audio -> Video visualizer (MP4)
        MvcResult a2v = mockMvc.perform(post("/api/converter/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceFileId", extractedAudioId, "targetFormat", "mp4", "conversionMode", "AUDIO_TO_VIDEO",
                                "quality", "medium", "resolution", "360p", "visualizerStyle", "waveform", "compress", false))))
                .andExpect(status().isOk()).andReturn();
        assertThat(pollUntilDone(objectMapper.readTree(a2v.getResponse().getContentAsString()).get("id").asText())
                .get("status").asText()).isEqualTo("COMPLETED");

        // Image -> WEBP
        MvcResult i2i = mockMvc.perform(post("/api/converter/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceFileId", imgId, "targetFormat", "webp", "conversionMode", "IMAGE_CONVERT",
                                "quality", "high", "resolution", "original", "compress", true))))
                .andExpect(status().isOk()).andReturn();
        assertThat(pollUntilDone(objectMapper.readTree(i2i.getResponse().getContentAsString()).get("id").asText())
                .get("status").asText()).isEqualTo("COMPLETED");
    }

    private JsonNode pollUntilDone(String jobId) throws Exception {
        for (int i = 0; i < 40; i++) {
            MvcResult r = mockMvc.perform(get("/api/jobs/" + jobId))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode node = objectMapper.readTree(r.getResponse().getContentAsString());
            String st = node.get("status").asText();
            if ("COMPLETED".equals(st) || "FAILED".equals(st)) {
                return node;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("Job " + jobId + " did not finish in time");
    }
}
