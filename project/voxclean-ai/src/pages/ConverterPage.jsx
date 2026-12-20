import React, { useEffect, useState } from "react";
import {
  FileAudio,
  Film,
  Image as ImageIcon,
  Layers,
  Upload,
  Download,
  RefreshCw,
  CheckCircle2,
  ArrowRightLeft,
} from "lucide-react";
import { useApp } from "../context/AppContext";
import {
  downloadFileUrl,
  formatBytes,
  formatDuration,
  getConverterFormats,
  getFiles,
  pollJob,
  startBatchConversion,
  startConversion,
  uploadFile,
} from "../services/api";

export default function ConverterPage({ defaultMode = "AUDIO_CONVERT" }) {
  const { selectedFile, setSelectedFile, files, refreshFiles, addToast } = useApp();
  const [mode, setMode] = useState(defaultMode);
  const [formats, setFormats] = useState({
    audio: ["mp3", "wav", "aac", "m4a", "flac", "ogg", "opus", "wma", "aiff"],
    video: ["mp4", "mkv", "avi", "mov", "wmv", "webm", "flv", "3gp", "mpeg"],
    image: ["jpg", "jpeg", "png", "webp", "gif", "bmp", "tiff", "avif"],
    resolutions: ["original", "1080p", "720p", "480p", "360p"],
    qualities: ["high", "medium", "low"],
    audioBitrates: ["320k", "256k", "192k", "128k", "96k"],
  });

  const [targetFormat, setTargetFormat] = useState("mp3");
  const [quality, setQuality] = useState("high");
  const [resolution, setResolution] = useState("original");
  const [audioBitrate, setAudioBitrate] = useState("192k");
  const [compress, setCompress] = useState(false);
  const [visualizerStyle, setVisualizerStyle] = useState("waveform");
  const [busy, setBusy] = useState(false);
  const [jobProgress, setJobProgress] = useState(null);
  const [convertedFile, setConvertedFile] = useState(null);
  const [batchMode, setBatchMode] = useState(false);
  const [batchIds, setBatchIds] = useState([]);
  const [batchJobs, setBatchJobs] = useState([]);

  useEffect(() => {
    setMode(defaultMode);
  }, [defaultMode]);

  useEffect(() => {
    getConverterFormats().then(setFormats).catch(() => {});
  }, []);

  useEffect(() => {
    if (mode === "AUDIO_CONVERT" || mode === "VIDEO_TO_AUDIO") {
      setTargetFormat("mp3");
    } else if (mode === "VIDEO_CONVERT" || mode === "AUDIO_TO_VIDEO") {
      setTargetFormat("mp4");
    } else if (mode === "IMAGE_CONVERT") {
      setTargetFormat("webp");
    }
    setConvertedFile(null);
    setBatchIds([]);
  }, [mode]);

  const sourcePool = files.filter((f) => {
    if (mode === "AUDIO_CONVERT" || mode === "AUDIO_TO_VIDEO") return f.mediaType === "AUDIO";
    if (mode === "VIDEO_CONVERT" || mode === "VIDEO_TO_AUDIO") return f.mediaType === "VIDEO";
    if (mode === "IMAGE_CONVERT") return f.mediaType === "IMAGE";
    return false;
  });

  const targetChoices =
    mode === "AUDIO_CONVERT" || mode === "VIDEO_TO_AUDIO"
      ? formats.audio
      : mode === "IMAGE_CONVERT"
      ? formats.image
      : formats.video;

  async function handleUpload(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    setBusy(true);
    try {
      const res = await uploadFile(file, "original");
      setSelectedFile(res.file);
      setConvertedFile(null);
      await refreshFiles();
      addToast(`Uploaded ${res.name}`, "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
      e.target.value = "";
    }
  }

  async function handleConvertSingle() {
    if (!selectedFile) {
      addToast("Select or upload a compatible source file first", "error");
      return;
    }
    setBusy(true);
    setConvertedFile(null);
    setJobProgress({ status: "QUEUED", progress: 5, message: "Validating media format..." });
    try {
      const job = await startConversion({
        sourceFileId: selectedFile.id,
        targetFormat,
        conversionMode: mode,
        quality,
        resolution,
        audioBitrate,
        compress,
        visualizerStyle,
      });
      const done = await pollJob(job.id, (j) => setJobProgress(j));
      const latest = await getFiles();
      await refreshFiles();
      const out = latest.find((f) => f.id === done.outputFileId);
      setConvertedFile(out || null);
      addToast(`Converted to .${targetFormat.toUpperCase()} successfully!`, "success");
    } catch (err) {
      addToast(err.message, "error");
      setJobProgress((p) => (p ? { ...p, status: "FAILED", message: err.message } : null));
    } finally {
      setBusy(false);
    }
  }

  async function handleBatchConvert() {
    if (!batchIds.length) {
      addToast("Select at least one file for batch conversion", "error");
      return;
    }
    setBusy(true);
    try {
      const jobs = await startBatchConversion({
        sourceFileIds: batchIds,
        targetFormat,
        conversionMode: mode,
        quality,
        resolution,
        audioBitrate,
        compress,
        visualizerStyle,
      });
      setBatchJobs(jobs);
      await Promise.all(
        jobs.map((j) =>
          pollJob(j.id, (u) => {
            setBatchJobs((prev) => prev.map((item) => (item.id === u.id ? u : item)));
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
      addToast("Batch conversion completed", "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  const activeSource = sourcePool.find((f) => f.id === selectedFile?.id) || null;

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="eyebrow">FFmpeg Transcoding Engine</div>
          <h1 className="page-title">
            {defaultMode === "VIDEO_CONVERT" ? "Video & Media Converter" : "Audio & Media Converter"}
          </h1>
          <p className="page-subtitle">
            Real codec transcoding across audio, video, and image formats with resolution & compression controls.
          </p>
        </div>

        <button
          type="button"
          className={`btn ${batchMode ? "btn-primary" : "btn-secondary"}`}
          onClick={() => setBatchMode((b) => !b)}
        >
          <Layers size={15} />
          {batchMode ? "Switch to Single File" : "Batch Conversion"}
        </button>
      </div>

      <div className="tabs">
        <button
          type="button"
          className={`tab-btn ${mode === "AUDIO_CONVERT" ? "active" : ""}`}
          onClick={() => setMode("AUDIO_CONVERT")}
        >
          <FileAudio size={14} /> Audio Converter
        </button>
        <button
          type="button"
          className={`tab-btn ${mode === "VIDEO_CONVERT" ? "active" : ""}`}
          onClick={() => setMode("VIDEO_CONVERT")}
        >
          <Film size={14} /> Video Converter
        </button>
        <button
          type="button"
          className={`tab-btn ${mode === "VIDEO_TO_AUDIO" ? "active" : ""}`}
          onClick={() => setMode("VIDEO_TO_AUDIO")}
        >
          <ArrowRightLeft size={14} /> Video to Audio
        </button>
        <button
          type="button"
          className={`tab-btn ${mode === "AUDIO_TO_VIDEO" ? "active" : ""}`}
          onClick={() => setMode("AUDIO_TO_VIDEO")}
        >
          <Film size={14} /> Audio to Video
        </button>
        <button
          type="button"
          className={`tab-btn ${mode === "IMAGE_CONVERT" ? "active" : ""}`}
          onClick={() => setMode("IMAGE_CONVERT")}
        >
          <ImageIcon size={14} /> Image Converter
        </button>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">{batchMode ? "1. Select Batch Files" : "1. Source Media"}</h2>
            <label className="btn btn-primary btn-sm" style={{ cursor: "pointer" }}>
              <Upload size={14} />
              Upload Media
              <input type="file" style={{ display: "none" }} onChange={handleUpload} disabled={busy} />
            </label>
          </div>

          {!batchMode ? (
            <>
              <label className="field-label">Choose a compatible source file</label>
              <select
                className="select"
                value={activeSource?.id || ""}
                onChange={(e) => {
                  const f = sourcePool.find((x) => x.id === e.target.value);
                  setSelectedFile(f || null);
                  setConvertedFile(null);
                }}
              >
                <option value="">-- Select source file --</option>
                {sourcePool.map((f) => (
                  <option key={f.id} value={f.id}>
                    [{f.folder}] {f.originalName} ({formatBytes(f.fileSize)})
                  </option>
                ))}
              </select>

              {activeSource && (
                <div style={{ marginTop: 14 }}>
                  <div className="row-actions">
                    <span className="badge">{activeSource.extension.toUpperCase()}</span>
                    <span className="badge">{formatBytes(activeSource.fileSize)}</span>
                    {activeSource.durationSeconds && (
                      <span className="badge">{formatDuration(activeSource.durationSeconds)}</span>
                    )}
                    {activeSource.width && activeSource.height && (
                      <span className="badge">
                        {activeSource.width}x{activeSource.height}
                      </span>
                    )}
                    {activeSource.codecName && <span className="badge">{activeSource.codecName}</span>}
                  </div>
                </div>
              )}
            </>
          ) : (
            <div style={{ maxHeight: 260, overflowY: "auto" }}>
              {!sourcePool.length ? (
                <div className="empty-state">No compatible files uploaded for this mode yet.</div>
              ) : (
                sourcePool.map((f) => {
                  const checked = batchIds.includes(f.id);
                  return (
                    <label key={f.id} className="file-row" style={{ cursor: "pointer" }}>
                      <span className="row-actions">
                        <input
                          type="checkbox"
                          checked={checked}
                          onChange={() =>
                            setBatchIds((prev) =>
                              checked ? prev.filter((id) => id !== f.id) : [...prev, f.id]
                            )
                          }
                        />
                        <strong>{f.originalName}</strong>
                      </span>
                      <span className="muted small">{formatBytes(f.fileSize)}</span>
                    </label>
                  );
                })
              )}
            </div>
          )}
        </div>

        <div className="card">
          <div className="card-header">
            <h2 className="card-title">2. Output Format & Quality</h2>
            <span className="badge">.{targetFormat.toUpperCase()}</span>
          </div>

          <div className="grid-2" style={{ marginBottom: 14 }}>
            <div>
              <label className="field-label">Target Format</label>
              <select className="select" value={targetFormat} onChange={(e) => setTargetFormat(e.target.value)}>
                {targetChoices.map((fmt) => (
                  <option key={fmt} value={fmt}>
                    {fmt.toUpperCase()}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="field-label">Quality Preset</label>
              <select className="select" value={quality} onChange={(e) => setQuality(e.target.value)}>
                {formats.qualities.map((q) => (
                  <option key={q} value={q}>
                    {q.toUpperCase()}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {(mode === "AUDIO_CONVERT" || mode === "VIDEO_TO_AUDIO") && (
            <div style={{ marginBottom: 14 }}>
              <label className="field-label">Audio Bitrate</label>
              <select className="select" value={audioBitrate} onChange={(e) => setAudioBitrate(e.target.value)}>
                {formats.audioBitrates.map((b) => (
                  <option key={b} value={b}>
                    {b}bps
                  </option>
                ))}
              </select>
            </div>
          )}

          {(mode === "VIDEO_CONVERT" || mode === "AUDIO_TO_VIDEO" || mode === "IMAGE_CONVERT") && (
            <div className="grid-2" style={{ marginBottom: 14 }}>
              <div>
                <label className="field-label">Resolution</label>
                <select className="select" value={resolution} onChange={(e) => setResolution(e.target.value)}>
                  {formats.resolutions.map((r) => (
                    <option key={r} value={r}>
                      {r === "original" ? "Original Resolution" : r}
                    </option>
                  ))}
                </select>
              </div>

              {mode === "AUDIO_TO_VIDEO" && (
                <div>
                  <label className="field-label">Visualizer Style</label>
                  <select
                    className="select"
                    value={visualizerStyle}
                    onChange={(e) => setVisualizerStyle(e.target.value)}
                  >
                    <option value="waveform">Studio Waveform</option>
                    <option value="spectrum">Frequency Spectrum</option>
                  </select>
                </div>
              )}
            </div>
          )}

          <label className={`toggle-chip ${compress ? "on" : ""}`} style={{ marginBottom: 18 }}>
            <input
              type="checkbox"
              checked={compress}
              onChange={(e) => setCompress(e.target.checked)}
              style={{ display: "none" }}
            />
            Enable Extra Size Compression
          </label>

          <button
            type="button"
            className="btn btn-primary"
            style={{ width: "100%", padding: "13px" }}
            disabled={busy || (!batchMode && !activeSource) || (batchMode && !batchIds.length)}
            onClick={batchMode ? handleBatchConvert : handleConvertSingle}
          >
            <RefreshCw size={16} />
            {busy
              ? "Converting Media..."
              : batchMode
              ? `Convert ${batchIds.length} File(s) to .${targetFormat.toUpperCase()}`
              : `Convert to .${targetFormat.toUpperCase()}`}
          </button>

          {!batchMode && jobProgress && (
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

          {!batchMode && convertedFile && (
            <div className="alert alert-success" style={{ marginTop: 16, marginBottom: 0, justifyContent: "space-between", alignItems: "center" }}>
              <div className="row-actions">
                <CheckCircle2 size={18} />
                <div>
                  <strong>Conversion Complete</strong>
                  <div className="small">
                    {convertedFile.originalName} ({formatBytes(convertedFile.fileSize)})
                  </div>
                </div>
              </div>
              <a className="btn btn-success btn-sm" href={downloadFileUrl(convertedFile.folder, convertedFile.id)}>
                <Download size={14} /> Download
              </a>
            </div>
          )}
        </div>
      </div>

      {batchMode && batchJobs.length > 0 && (
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">Batch Conversion Queue</h2>
          </div>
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
                  <Download size={14} /> Download
                </a>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
