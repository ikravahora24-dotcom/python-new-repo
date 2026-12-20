package com.voxclean.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "voxclean.ai")
public class AiProperties {
    private String apiKey = "";
    private String baseUrl = "https://api.openai.com/v1";
    private String transcribeModel = "whisper-1";
    private String chatModel = "gpt-4o-mini";
    private String ttsModel = "gpt-4o-mini-tts";
    private String ttsVoice = "alloy";
    private String whisperModelPath = "";

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getTranscribeModel() {
        return transcribeModel;
    }

    public void setTranscribeModel(String transcribeModel) {
        this.transcribeModel = transcribeModel;
    }

    public String getChatModel() {
        return chatModel;
    }

    public void setChatModel(String chatModel) {
        this.chatModel = chatModel;
    }

    public String getTtsModel() {
        return ttsModel;
    }

    public void setTtsModel(String ttsModel) {
        this.ttsModel = ttsModel;
    }

    public String getTtsVoice() {
        return ttsVoice;
    }

    public void setTtsVoice(String ttsVoice) {
        this.ttsVoice = ttsVoice;
    }

    public String getWhisperModelPath() {
        return whisperModelPath;
    }

    public void setWhisperModelPath(String whisperModelPath) {
        this.whisperModelPath = whisperModelPath;
    }

    public boolean isApiConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public boolean isLocalWhisperConfigured() {
        return whisperModelPath != null && !whisperModelPath.isBlank();
    }
}
