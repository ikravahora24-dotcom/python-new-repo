import React, { useEffect, useState } from "react";
import {
  Sparkles,
  Upload,
  Download,
  Sliders,
  Info,
  Activity,
  Layers,
  CheckCircle2,
  AlertTriangle,
} from "lucide-react";
import { useApp } from "../context/AppContext";
import {
  analyzeSilence,
  downloadFileUrl,
  formatBytes,
  formatDuration,
  getFiles,
  pollJob,
  startBatchVoiceClean,
  startVoiceClean,
  uploadFile,
} from "../services/api";
import WaveformPlayer from "../components/WaveformPlayer";

const PRESETS = {
  studio: {
    label: "Studio Voice",
    strength: 65,
    highPassEnabled: true,
    lowPassEnabled: true,
    windReduction: false,
    humReduction: true,
    echoReduction: true,
    voiceEnhancement: true,
    normalizeVolume: true,
  },
  podcast: {
    label: "Podcast Clarity",
    strength: 75,
    highPassEnabled: true,
    lowPassEnabled: true,
    windReduction: false,
    humReduction: true,
    echoReduction: true,
    voiceEnhancement: true,
    normalizeVolume: true,
  },
  outdoor: {
    label: "Outdoor / Wind",
    strength: 80,
    highPassEnabled: true,
    lowPassEnabled: true,
    windReduction: true,
    humReduction: false,
    echoReduction: false,
    voiceEnhancement: true,
    normalizeVolume: true,
  },
  heavy: {
    label: "Heavy Noise",
    strength: 92,
    highPassEnabled: true,
    lowPassEnabled: true,
    windReduction: true,
    humReduction: true,
    echoReduction: true,
    voiceEnhancement: true,
    normalizeVolume: true,
  },
  gentle: {
    label: "Gentle Polish",
    strength: 35,
    highPassEnabled: true,
    lowPassEnabled: false,
    windReduction: false,
    humReduction: true,
    echoReduction: false,
    voiceEnhancement: true,
    normalizeVolume: true,
  },
};

export default function VoiceCleanerPage() {
  const { selectedFile, setSelectedFile, files, refreshFiles, addToast } = useApp();
  const [preset, setPreset] = useState("studio");
  const [options, setOptions] = useState(PRESETS.studio);
  const [outputFormat, setOutputFormat] = useState("wav");
  const [busy, setBusy] = useState(false);
  const [jobProgress, setJobProgress] = useState(null);
  const [cleanedFile, setCleanedFile] = useState(null);
  const [silenceReport, setSilenceReport] = useState(null);
  const [batchMode, setBatchMode] = useState(false);
  const [batchSelectedIds, setBatchSelectedIds] = useState([]);
  const [batchJobs, setBatchJobs] = useState([]);

  const eligibleFiles = files.filter((f) => f.mediaType === "AUDIO" || f.mediaType === "VIDEO");

  useEffect(() => {
    if (selectedFile && (selectedFile.mediaType === "AUDIO" || selectedFile.mediaType === "VIDEO")) {
      setCleanedFile(null);
      setSilenceReport(null);
    }
  }, [selectedFile?.id]);

  function applyPreset(key) {
    setPreset(key);
    setOptions(PRESETS[key]);
  }

  function toggleOpt(key) {
    setPreset("custom");
    setOptions((prev) => ({ ...prev, [key]: !prev[key] }));
  }

  async function handleUpload(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    setBusy(true);
    try {
      const res = await uploadFile(file, "original");
      setSelectedFile(res.file);
      setCleanedFile(null);
      setSilenceReport(null);
      await refreshFiles();
      addToast(`Uploaded ${res.name} (original preserved)`, "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
      e.target.value = "";
    }
  }

  async function handleCleanSingle() {
    if (!selectedFile) {
      addToast("Select or upload an audio/video file first", "error");
      return;
    }
    setBusy(true);
    setCleanedFile(null);
    setJobProgress({ status: "QUEUED", progress: 5, message: "Submitting job..." });
    try {
      const job = await startVoiceClean(selectedFile.id, {
        ...options,
        outputFormat,
        preset,
        detectSilence: false,
      });
      const finalJob = await pollJob(job.id, (j) => setJobProgress(j));
      const latest = await getFiles();
      await refreshFiles();
      const out = latest.find((f) => f.id === finalJob.outputFileId);
      setCleanedFile(out || null);
      addToast("Voice cleaning completed cleanly!", "success");
    } catch (err) {
      addToast(err.message || "Voice cleaning failed", "error");
      setJobProgress((p) => (p ? { ...p, status: "FAILED", message: err.message } : null));
    } finally {
      setBusy(false);
    }
  }

  async function handleAnalyzeSilence() {
    if (!selectedFile) return;
    setBusy(true);
    try {
      const res = await analyzeSilence(selectedFile.id, -35, 0.5);
      setSilenceReport(res);
      addToast(`Detected ${res.silenceCount} silence interval(s)`, "info");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function handleBatchClean() {
    if (!batchSelectedIds.length) {
      addToast("Select at least one file for batch cleaning", "error");
      return;
    }
    setBusy(true);
    try {
      const jobs = await startBatchVoiceClean({
        ...options,
        outputFormat,
        preset,
        fileIds: batchSelectedIds,
      });
      setBatchJobs(jobs);
      await Promise.all(
        jobs.map((j) =>
          pollJob(j.id, (updated) => {
            setBatchJobs((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
          }).catch((err) => {
            setBatchJobs((prev) =>
              prev.map((item) =>
                item.id === j.id ? { ...item, status: "FAILED", errorDetails: err.message } : item
              )
            );
          })
        )
      );
      await refreshFiles();
      addToast(`Batch voice cleaning finished for ${jobs.length} file(s)`, "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="eyebrow">Voice Enhancement Studio</div>
          <h1 className="page-title">AI Voice Cleaner</h1>
          <p className="page-subtitle">
            Reduce background noise, hum, wind, and room echo while preserving your original audio file.
          </p>
        </div>

        <div className="row-actions">
          <button
            type="button"
            className={`btn ${!batchMode ? "btn-primary" : "btn-secondary"}`}
            onClick={() => setBatchMode(false)}
          >
            <Sliders size={15} />
            Single Studio
          </button>
          <button
            type="button"
            className={`btn ${batchMode ? "btn-primary" : "btn-secondary"}`}
            onClick={() => setBatchMode(true)}
          >
            <Layers size={15} />
            Batch Processing
          </button>
        </div>
      </div>

      <div className="alert alert-info">
        <Info size={18} style={{ flexShrink: 0, marginTop: 2 }} />
        <div>
          <strong>DSP Processing Transparency:</strong> Voice cleaning uses FFmpeg spectral FFT denoising (
          <code>afftdn</code>), notch hum filters (50/60 Hz), high/low-pass filtering, acoustic gating, presence EQ,
          compression, and EBU R128 loudness normalization (<code>loudnorm</code>). Deep-learning stem isolation is not
          claimed unless an external neural model is added.
        </div>
      </div>

      {!batchMode ? (
        <div className="grid-2">
          <div className="card">
            <div className="card-header">
              <h2 className="card-title">1. Source Audio</h2>
              <label className="btn btn-primary btn-sm" style={{ cursor: "pointer" }}>
                <Upload size={14} />
                Upload Audio / Video
                <input
                  type="file"
                  accept=".mp3,.wav,.m4a,.aac,.flac,.ogg,.opus,.wma,.aiff,.mp4,.mkv,.mov,.webm,audio/*,video/*"
                  style={{ display: "none" }}
                  onChange={handleUpload}
                  disabled={busy}
                />
              </label>
            </div>

            <label className="field-label">Or choose an existing file from your library</label>
            <select
              className="select"
              value={selectedFile?.id || ""}
              onChange={(e) => {
                const found = eligibleFiles.find((f) => f.id === e.target.value);
                setSelectedFile(found || null);
                setCleanedFile(null);
                setSilenceReport(null);
              }}
            >
              <option value="">-- Select audio or video file --</option>
              {eligibleFiles.map((f) => (
                <option key={f.id} value={f.id}>
                  [{f.folder}] {f.originalName} ({formatBytes(f.fileSize)})
                </option>
              ))}
            </select>

            {selectedFile && (
              <div style={{ marginTop: 16 }}>
                <div className="row-actions" style={{ marginBottom: 12 }}>
                  <span className="badge">{selectedFile.extension.toUpperCase()}</span>
                  <span className="badge">{formatBytes(selectedFile.fileSize)}</span>
                  <span className="badge">{formatDuration(selectedFile.durationSeconds)}</span>
                  {selectedFile.sampleRate && <span className="badge">{selectedFile.sampleRate} Hz</span>}
                </div>

                <WaveformPlayer
                  file={selectedFile}
                  compareFile={cleanedFile}
                  title={cleanedFile ? "Before & After A/B Comparison" : "Original Audio Waveform"}
                />

                <div className="row-actions" style={{ marginTop: 12 }}>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={handleAnalyzeSilence}
                    disabled={busy}
                  >
                    <Activity size={14} />
                    Detect Silence Intervals
                  </button>
                </div>

                {silenceReport && (
                  <div className="alert alert-info" style={{ marginTop: 12, marginBottom: 0 }}>
                    <div>
                      <strong>Speech Activity:</strong> {silenceReport.speechPercent}% speech ·{" "}
                      {silenceReport.silenceCount} silence segment(s) ({silenceReport.totalSilenceSeconds}s total)
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>

          <div className="card">
            <div className="card-header">
              <h2 className="card-title">2. Cleaning Controls & Filters</h2>
              <span className="badge">{preset.toUpperCase()}</span>
            </div>

            <div className="tabs" style={{ marginBottom: 14 }}>
              {Object.entries(PRESETS).map(([key, val]) => (
                <button
                  key={key}
                  type="button"
                  className={`tab-btn ${preset === key ? "active" : ""}`}
                  onClick={() => applyPreset(key)}
                >
                  {val.label}
                </button>
              ))}
            </div>

            <div style={{ marginBottom: 16 }}>
              <div className="card-header" style={{ marginBottom: 6 }}>
                <label className="field-label" style={{ marginBottom: 0 }}>
                  Noise Reduction Strength
                </label>
                <strong>{options.strength}%</strong>
              </div>
              <input
                type="range"
                min="0"
                max="100"
                className="slider"
                value={options.strength}
                onChange={(e) => {
                  setPreset("custom");
                  setOptions((p) => ({ ...p, strength: Number(e.target.value) }));
                }}
              />
            </div>

            <div className="row-actions" style={{ marginBottom: 18 }}>
              {[
                ["humReduction", "Hum Reduction (50/60Hz)"],
                ["windReduction", "Wind Filter (130Hz Steep)"],
                ["echoReduction", "Echo / Room Gate"],
                ["voiceEnhancement", "Speech Clarity EQ"],
                ["normalizeVolume", "Volume Normalize (LUFS)"],
                ["highPassEnabled", "High-Pass (80Hz)"],
                ["lowPassEnabled", "Low-Pass (12kHz)"],
              ].map(([key, label]) => (
                <button
                  key={key}
                  type="button"
                  className={`toggle-chip ${options[key] ? "on" : ""}`}
                  onClick={() => toggleOpt(key)}
                >
                  {label}
                </button>
              ))}
            </div>

            <div style={{ marginBottom: 18 }}>
              <label className="field-label">Cleaned Output Format</label>
              <select className="select" value={outputFormat} onChange={(e) => setOutputFormat(e.target.value)}>
                <option value="wav">WAV (Lossless PCM 16-bit - Recommended)</option>
                <option value="flac">FLAC (Lossless Compressed)</option>
                <option value="mp3">MP3 (192 kbps)</option>
                <option value="m4a">M4A / AAC (192 kbps)</option>
                <option value="ogg">OGG Vorbis</option>
              </select>
            </div>

            <button
              type="button"
              className="btn btn-primary"
              style={{ width: "100%", padding: "13px" }}
              disabled={!selectedFile || busy}
              onClick={handleCleanSingle}
            >
              <Sparkles size={17} />
              {busy ? "Processing Audio..." : "Clean Voice & Save Separate Copy"}
            </button>

            {jobProgress && (
              <div style={{ marginTop: 16 }}>
                <div className="card-header" style={{ marginBottom: 6 }}>
                  <span className="small muted">{jobProgress.message}</span>
                  <strong className="small">{jobProgress.progress}%</strong>
                </div>
                <div className="progress-track">
                  <div className="progress-fill" style={{ width: `${jobProgress.progress}%` }} />
                </div>
              </div>
            )}

            {cleanedFile && (
              <div className="alert alert-success" style={{ marginTop: 16, marginBottom: 0, justifyContent: "space-between", alignItems: "center" }}>
                <div className="row-actions">
                  <CheckCircle2 size={18} />
                  <div>
                    <strong>Cleaned copy saved in /processed</strong>
                    <div className="small">
                      {cleanedFile.originalName} ({formatBytes(cleanedFile.fileSize)})
                    </div>
                  </div>
                </div>
                <a className="btn btn-success btn-sm" href={downloadFileUrl(cleanedFile.folder, cleanedFile.id)}>
                  <Download size={14} />
                  Download
                </a>
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">Batch Voice Cleaning</h2>
            <span className="badge">{batchSelectedIds.length} selected</span>
          </div>
          <p className="muted small" style={{ marginBottom: 14 }}>
            Select multiple audio or video files below to clean them using strength {options.strength}% and export as .
            {outputFormat.toUpperCase()}.
          </p>

          <div style={{ maxHeight: 280, overflowY: "auto", marginBottom: 16 }}>
            {eligibleFiles.map((f) => {
              const checked = batchSelectedIds.includes(f.id);
              return (
                <label key={f.id} className="file-row" style={{ cursor: "pointer" }}>
                  <span className="row-actions">
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() =>
                        setBatchSelectedIds((prev) =>
                          checked ? prev.filter((id) => id !== f.id) : [...prev, f.id]
                        )
                      }
                    />
                    <strong>{f.originalName}</strong>
                  </span>
                  <span className="muted small">
                    {f.folder} · {formatBytes(f.fileSize)}
                  </span>
                </label>
              );
            })}
          </div>

          <button
            type="button"
            className="btn btn-primary"
            disabled={busy || !batchSelectedIds.length}
            onClick={handleBatchClean}
          >
            <Layers size={16} />
            {busy ? "Processing Batch..." : `Start Batch Cleaning (${batchSelectedIds.length} files)`}
          </button>

          {batchJobs.length > 0 && (
            <div style={{ marginTop: 18 }}>
              {batchJobs.map((j) => (
                <div key={j.id} className="file-row">
                  <div style={{ flex: 1 }}>
                    <strong>{j.sourceName}</strong>
                    <div className="muted small">{j.errorDetails || j.message}</div>
                  </div>
                  <div style={{ width: 160 }}>
                    <div className="progress-track">
                      <div className="progress-fill" style={{ width: `${j.progress}%` }} />
                    </div>
                  </div>
                  <span className={`badge ${j.status === "COMPLETED" ? "ok" : j.status === "FAILED" ? "err" : "warn"}`}>
                    {j.status}
                  </span>
                  {j.outputFileId && (
                    <a className="btn btn-success btn-sm" href={downloadFileUrl("processed", j.outputFileId)}>
                      <Download size={14} />
                      Download
                    </a>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
