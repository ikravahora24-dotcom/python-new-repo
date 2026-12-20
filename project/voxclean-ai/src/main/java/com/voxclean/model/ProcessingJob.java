package com.voxclean.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "processing_jobs")
public class ProcessingJob {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "job_type", length = 40, nullable = false)
    private String jobType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 24, nullable = false)
    private JobStatus status;

    @Column(name = "progress", nullable = false)
    private int progress;

    @Column(name = "source_file_id", length = 64)
    private String sourceFileId;

    @Column(name = "output_file_id", length = 64)
    private String outputFileId;

    @Column(name = "source_name", length = 255)
    private String sourceName;

    @Column(name = "output_name", length = 255)
    private String outputName;

    @Column(name = "parameters_json", columnDefinition = "TEXT")
    private String parametersJson;

    @Column(name = "message", columnDefinition = "TEXT")
    private String message;

    @Column(name = "error_details", columnDefinition = "TEXT")
    private String errorDetails;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getJobType() { return jobType; }
    public void setJobType(String jobType) { this.jobType = jobType; }

    public JobStatus getStatus() { return status; }
    public void setStatus(JobStatus status) { this.status = status; }

    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = progress; }

    public String getSourceFileId() { return sourceFileId; }
    public void setSourceFileId(String sourceFileId) { this.sourceFileId = sourceFileId; }

    public String getOutputFileId() { return outputFileId; }
    public void setOutputFileId(String outputFileId) { this.outputFileId = outputFileId; }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    public String getOutputName() { return outputName; }
    public void setOutputName(String outputName) { this.outputName = outputName; }

    public String getParametersJson() { return parametersJson; }
    public void setParametersJson(String parametersJson) { this.parametersJson = parametersJson; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getErrorDetails() { return errorDetails; }
    public void setErrorDetails(String errorDetails) { this.errorDetails = errorDetails; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
