package com.voxclean.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_task_results")
public class AiTaskResult {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "task_type", length = 40, nullable = false)
    private String taskType;

    @Column(name = "source_file_id", length = 64)
    private String sourceFileId;

    @Column(name = "provider", length = 64, nullable = false)
    private String provider;

    @Column(name = "model_name", length = 120)
    private String modelName;

    @Column(name = "language", length = 32)
    private String language;

    @Column(name = "input_excerpt", columnDefinition = "TEXT")
    private String inputExcerpt;

    @Column(name = "result_text", columnDefinition = "TEXT")
    private String resultText;

    @Column(name = "srt_content", columnDefinition = "TEXT")
    private String srtContent;

    @Column(name = "vtt_content", columnDefinition = "TEXT")
    private String vttContent;

    @Column(name = "export_file_id", length = 64)
    private String exportFileId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }

    public String getSourceFileId() { return sourceFileId; }
    public void setSourceFileId(String sourceFileId) { this.sourceFileId = sourceFileId; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getInputExcerpt() { return inputExcerpt; }
    public void setInputExcerpt(String inputExcerpt) { this.inputExcerpt = inputExcerpt; }

    public String getResultText() { return resultText; }
    public void setResultText(String resultText) { this.resultText = resultText; }

    public String getSrtContent() { return srtContent; }
    public void setSrtContent(String srtContent) { this.srtContent = srtContent; }

    public String getVttContent() { return vttContent; }
    public void setVttContent(String vttContent) { this.vttContent = vttContent; }

    public String getExportFileId() { return exportFileId; }
    public void setExportFileId(String exportFileId) { this.exportFileId = exportFileId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
