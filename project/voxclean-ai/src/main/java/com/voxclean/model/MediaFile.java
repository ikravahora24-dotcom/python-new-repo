package com.voxclean.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "media_files")
public class MediaFile {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "original_name", length = 255, nullable = false)
    private String originalName;

    @Column(name = "stored_filename", length = 255, nullable = false)
    private String storedFilename;

    @Column(name = "folder", length = 32, nullable = false)
    private String folder;

    @Column(name = "relative_path", length = 512, nullable = false)
    private String relativePath;

    @Enumerated(EnumType.STRING)
    @Column(name = "media_type", length = 32, nullable = false)
    private MediaTypeCategory mediaType;

    @Column(name = "extension", length = 20, nullable = false)
    private String extension;

    @Column(name = "mime_type", length = 120)
    private String mimeType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "sha256", length = 64)
    private String sha256;

    @Column(name = "duration_seconds")
    private Double durationSeconds;

    @Column(name = "sample_rate")
    private Integer sampleRate;

    @Column(name = "channels")
    private Integer channels;

    @Column(name = "width")
    private Integer width;

    @Column(name = "height")
    private Integer height;

    @Column(name = "codec_name", length = 64)
    private String codecName;

    @Column(name = "bitrate")
    private Long bitrate;

    @Column(name = "source_file_id", length = 64)
    private String sourceFileId;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getOriginalName() { return originalName; }
    public void setOriginalName(String originalName) { this.originalName = originalName; }

    public String getStoredFilename() { return storedFilename; }
    public void setStoredFilename(String storedFilename) { this.storedFilename = storedFilename; }

    public String getFolder() { return folder; }
    public void setFolder(String folder) { this.folder = folder; }

    public String getRelativePath() { return relativePath; }
    public void setRelativePath(String relativePath) { this.relativePath = relativePath; }

    public MediaTypeCategory getMediaType() { return mediaType; }
    public void setMediaType(MediaTypeCategory mediaType) { this.mediaType = mediaType; }

    public String getExtension() { return extension; }
    public void setExtension(String extension) { this.extension = extension; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public long getFileSize() { return fileSize; }
    public void setFileSize(long fileSize) { this.fileSize = fileSize; }

    public String getSha256() { return sha256; }
    public void setSha256(String sha256) { this.sha256 = sha256; }

    public Double getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Double durationSeconds) { this.durationSeconds = durationSeconds; }

    public Integer getSampleRate() { return sampleRate; }
    public void setSampleRate(Integer sampleRate) { this.sampleRate = sampleRate; }

    public Integer getChannels() { return channels; }
    public void setChannels(Integer channels) { this.channels = channels; }

    public Integer getWidth() { return width; }
    public void setWidth(Integer width) { this.width = width; }

    public Integer getHeight() { return height; }
    public void setHeight(Integer height) { this.height = height; }

    public String getCodecName() { return codecName; }
    public void setCodecName(String codecName) { this.codecName = codecName; }

    public Long getBitrate() { return bitrate; }
    public void setBitrate(Long bitrate) { this.bitrate = bitrate; }

    public String getSourceFileId() { return sourceFileId; }
    public void setSourceFileId(String sourceFileId) { this.sourceFileId = sourceFileId; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Transient
    public String getDownloadUrl() {
        return "/api/files/" + folder + "/" + id + "?download=true";
    }

    @Transient
    public String getStreamUrl() {
        return "/api/files/" + folder + "/" + id;
    }
}
