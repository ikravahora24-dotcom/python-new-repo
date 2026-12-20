import React, { useEffect, useRef, useState } from "react";
import {
  Mic,
  Video,
  Monitor,
  Square,
  Pause,
  Play,
  Save,
  Download,
  RefreshCw,
  Trash2,
  Sparkles,
  BrainCircuit,
  AlertTriangle,
  Edit3,
} from "lucide-react";
import { useApp } from "../context/AppContext";
import { useRecordingRecovery } from "../hooks/useRecordingRecovery";
import {
  downloadFileUrl,
  formatBytes,
  formatDuration,
  getRecordings,
  renameMediaFile,
  saveRecording,
  streamUrl,
} from "../services/api";

export default function RecordingStudioPage() {
  const { addToast, refreshFiles, openFileInTool } = useApp();
  const { recoverableTake, appendRecoveryChunk, clearRecovery } = useRecordingRecovery();

  const [mode, setMode] = useState("microphone"); // microphone | webcam | screen
  const [devices, setDevices] = useState([]);
  const [selectedMicId, setSelectedMicId] = useState("");
  const [recordingState, setRecordingState] = useState("idle"); // idle | recording | paused
  const [elapsedSec, setElapsedSec] = useState(0);
  const [recordedBlob, setRecordedBlob] = useState(null);
  const [previewUrl, setPreviewUrl] = useState("");
  const [title, setTitle] = useState("");
  const [outputFormat, setOutputFormat] = useState("wav");
  const [recordings, setRecordings] = useState([]);
  const [saving, setSaving] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [editingName, setEditingName] = useState("");

  const mediaRecorderRef = useRef(null);
  const streamRef = useRef(null);
  const chunksRef = useRef([]);
  const timerRef = useRef(null);
  const canvasRef = useRef(null);
  const liveVideoRef = useRef(null);
  const audioCtxRef = useRef(null);
  const animRef = useRef(null);

  async function loadRecordings() {
    try {
      const list = await getRecordings();
      setRecordings(list);
    } catch (e) {
      addToast(e.message, "error");
    }
  }

  async function refreshDevices() {
    try {
      if (!navigator.mediaDevices?.enumerateDevices) return;
      const all = await navigator.mediaDevices.enumerateDevices();
      const mics = all.filter((d) => d.kind === "audioinput");
      setDevices(mics);
      if (mics.length && !selectedMicId) {
        setSelectedMicId(mics[0].deviceId);
      }
    } catch {
      // Permission not yet granted
    }
  }

  useEffect(() => {
    loadRecordings();
    refreshDevices();
    return () => {
      cleanupStreams();
      if (previewUrl) URL.revokeObjectURL(previewUrl);
    };
  }, []);

  function cleanupStreams() {
    if (timerRef.current) clearInterval(timerRef.current);
    if (animRef.current) cancelAnimationFrame(animRef.current);
    if (audioCtxRef.current) {
      audioCtxRef.current.close().catch(() => {});
      audioCtxRef.current = null;
    }
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
  }

  function startWaveformVisualizer(stream) {
    try {
      const AudioContext = window.AudioContext || window.webkitAudioContext;
      const ctx = new AudioContext();
      audioCtxRef.current = ctx;
      const source = ctx.createMediaStreamSource(stream);
      const analyser = ctx.createAnalyser();
      analyser.fftSize = 256;
      source.connect(analyser);

      const data = new Uint8Array(analyser.frequencyBinCount);
      const draw = () => {
        const canvas = canvasRef.current;
        if (!canvas) return;
        const c2d = canvas.getContext("2d");
        const w = canvas.width;
        const h = canvas.height;
        c2d.clearRect(0, 0, w, h);

        analyser.getByteTimeDomainData(data);
        c2d.lineWidth = 2.2;
        c2d.strokeStyle = "#a78bfa";
        c2d.beginPath();
        const slice = w / data.length;
        for (let i = 0; i < data.length; i++) {
          const v = data[i] / 128.0;
          const y = (v * h) / 2;
          if (i === 0) c2d.moveTo(0, y);
          else c2d.lineTo(i * slice, y);
        }
        c2d.lineTo(w, h / 2);
        c2d.stroke();
        animRef.current = requestAnimationFrame(draw);
      };
      draw();
    } catch {
      // Waveform optional if no audio track
    }
  }

  async function startRecording() {
    try {
      setRecordedBlob(null);
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
        setPreviewUrl("");
      }
      await clearRecovery();

      let stream;
      if (mode === "microphone") {
        stream = await navigator.mediaDevices.getUserMedia({
          audio: selectedMicId ? { deviceId: { exact: selectedMicId } } : true,
        });
      } else if (mode === "webcam") {
        stream = await navigator.mediaDevices.getUserMedia({
          audio: selectedMicId ? { deviceId: { exact: selectedMicId } } : true,
          video: { width: { ideal: 1280 }, height: { ideal: 720 } },
        });
      } else {
        const displayStream = await navigator.mediaDevices.getDisplayMedia({
          video: true,
          audio: true,
        });
        try {
          const micStream = await navigator.mediaDevices.getUserMedia({ audio: true });
          stream = new MediaStream([
            ...displayStream.getVideoTracks(),
            ...displayStream.getAudioTracks(),
            ...micStream.getAudioTracks(),
          ]);
        } catch {
          stream = displayStream;
        }
      }

      streamRef.current = stream;
      refreshDevices();

      if ((mode === "webcam" || mode === "screen") && liveVideoRef.current) {
        liveVideoRef.current.srcObject = stream;
      }
      if (stream.getAudioTracks().length > 0) {
        startWaveformVisualizer(stream);
      }

      const mimeCandidates =
        mode === "microphone"
          ? ["audio/webm;codecs=opus", "audio/webm", "audio/mp4"]
          : ["video/webm;codecs=vp9,opus", "video/webm;codecs=vp8,opus", "video/webm"];
      const mimeType = mimeCandidates.find((m) => MediaRecorder.isTypeSupported(m)) || "";

      const mr = mimeType ? new MediaRecorder(stream, { mimeType }) : new MediaRecorder(stream);
      mediaRecorderRef.current = mr;
      chunksRef.current = [];

      mr.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) {
          chunksRef.current.push(ev.data);
          appendRecoveryChunk(ev.data, mr.mimeType || "audio/webm", mode);
        }
      };

      mr.onstop = () => {
        const finalBlob = new Blob(chunksRef.current, { type: mr.mimeType || "audio/webm" });
        setRecordedBlob(finalBlob);
        setPreviewUrl(URL.createObjectURL(finalBlob));
        setRecordingState("idle");
        cleanupStreams();
      };

      mr.start(1000);
      setRecordingState("recording");
      setElapsedSec(0);
      setTitle(`${mode}_${new Date().toISOString().slice(0, 19).replace(/[:T]/g, "-")}`);
      setOutputFormat(mode === "microphone" ? "wav" : "mp4");

      timerRef.current = setInterval(() => {
        setElapsedSec((s) => s + 1);
      }, 1000);
    } catch (err) {
      cleanupStreams();
      addToast(`Permission or device error: ${err.message}`, "error");
    }
  }

  function pauseRecording() {
    if (mediaRecorderRef.current?.state === "recording") {
      mediaRecorderRef.current.pause();
      if (timerRef.current) clearInterval(timerRef.current);
      setRecordingState("paused");
    }
  }

  function resumeRecording() {
    if (mediaRecorderRef.current?.state === "paused") {
      mediaRecorderRef.current.resume();
      timerRef.current = setInterval(() => setElapsedSec((s) => s + 1), 1000);
      setRecordingState("recording");
    }
  }

  function stopRecording() {
    if (mediaRecorderRef.current && mediaRecorderRef.current.state !== "inactive") {
      mediaRecorderRef.current.stop();
    }
  }

  async function handleSaveToLibrary() {
    if (!recordedBlob) return;
    setSaving(true);
    try {
      await saveRecording(recordedBlob, title, mode, outputFormat);
      await clearRecovery();
      await loadRecordings();
      await refreshFiles();
      addToast("Recording saved to Recording Library!", "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setSaving(false);
    }
  }

  function handleRecoverTake() {
    if (!recoverableTake) return;
    setRecordedBlob(recoverableTake.blob);
    setMode(recoverableTake.mode || "microphone");
    setOutputFormat(recoverableTake.mode === "microphone" ? "wav" : "mp4");
    setTitle(`recovered_${new Date().toISOString().slice(0, 19).replace(/[:T]/g, "-")}`);
    setPreviewUrl(URL.createObjectURL(recoverableTake.blob));
    addToast("Incomplete recording recovered into preview!", "info");
  }

  async function handleRename(id) {
    if (!editingName.trim()) return;
    try {
      await renameMediaFile(id, editingName.trim());
      setEditingId(null);
      await loadRecordings();
      await refreshFiles();
      addToast("Recording renamed", "success");
    } catch (err) {
      addToast(err.message, "error");
    }
  }

  const isVideoMode = mode === "webcam" || mode === "screen";

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="eyebrow">Capture & Studio</div>
          <h1 className="page-title">Recording Studio</h1>
          <p className="page-subtitle">
            Record microphone audio, webcam video, or screen captures with live waveform & crash recovery.
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={refreshDevices}>
          <RefreshCw size={15} />
          Refresh Microphones
        </button>
      </div>

      {recoverableTake && !recordedBlob && (
        <div className="alert alert-warn" style={{ justifyContent: "space-between", alignItems: "center" }}>
          <div className="row-actions">
            <AlertTriangle size={18} />
            <div>
              <strong>Incomplete Recording Detected:</strong> A previous {recoverableTake.mode} session (
              {formatBytes(recoverableTake.blob.size)}) can be recovered.
            </div>
          </div>
          <div className="row-actions">
            <button type="button" className="btn btn-primary btn-sm" onClick={handleRecoverTake}>
              Recover Take
            </button>
            <button type="button" className="btn btn-secondary btn-sm" onClick={clearRecovery}>
              Discard
            </button>
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">Live Capture Deck</h2>
            <span className={`badge ${recordingState === "recording" ? "err" : recordingState === "paused" ? "warn" : ""}`}>
              {recordingState.toUpperCase()} · {formatDuration(elapsedSec)}
            </span>
          </div>

          <div className="tabs">
            <button
              type="button"
              className={`tab-btn ${mode === "microphone" ? "active" : ""}`}
              onClick={() => setMode("microphone")}
              disabled={recordingState !== "idle"}
            >
              <Mic size={14} /> Microphone
            </button>
            <button
              type="button"
              className={`tab-btn ${mode === "webcam" ? "active" : ""}`}
              onClick={() => setMode("webcam")}
              disabled={recordingState !== "idle"}
            >
              <Video size={14} /> Webcam + Mic
            </button>
            <button
              type="button"
              className={`tab-btn ${mode === "screen" ? "active" : ""}`}
              onClick={() => setMode("screen")}
              disabled={recordingState !== "idle"}
            >
              <Monitor size={14} /> Screen + Audio
            </button>
          </div>

          <div style={{ marginBottom: 14 }}>
            <label className="field-label">Microphone Input Device</label>
            <select
              className="select"
              value={selectedMicId}
              onChange={(e) => setSelectedMicId(e.target.value)}
              disabled={recordingState !== "idle"}
            >
              {!devices.length && <option value="">Default System Microphone</option>}
              {devices.map((d, idx) => (
                <option key={d.deviceId || idx} value={d.deviceId}>
                  {d.label || `Microphone ${idx + 1}`}
                </option>
              ))}
            </select>
          </div>

          {isVideoMode && recordingState !== "idle" && (
            <video
              ref={liveVideoRef}
              autoPlay
              muted
              playsInline
              style={{
                width: "100%",
                maxHeight: 220,
                borderRadius: 10,
                background: "#05060e",
                marginBottom: 12,
              }}
            />
          )}

          <div className="waveform-box" style={{ marginBottom: 16 }}>
            <div className="small muted" style={{ marginBottom: 6 }}>
              Live Input Waveform Monitor
            </div>
            <canvas ref={canvasRef} width={560} height={86} style={{ width: "100%", height: 86, display: "block" }} />
          </div>

          <div className="row-actions">
            {recordingState === "idle" && (
              <button type="button" className="btn btn-primary" onClick={startRecording}>
                <Mic size={16} /> Start Recording
              </button>
            )}
            {recordingState === "recording" && (
              <>
                <button type="button" className="btn btn-secondary" onClick={pauseRecording}>
                  <Pause size={16} /> Pause
                </button>
                <button type="button" className="btn btn-danger" onClick={stopRecording}>
                  <Square size={16} /> Stop
                </button>
              </>
            )}
            {recordingState === "paused" && (
              <>
                <button type="button" className="btn btn-primary" onClick={resumeRecording}>
                  <Play size={16} /> Resume
                </button>
                <button type="button" className="btn btn-danger" onClick={stopRecording}>
                  <Square size={16} /> Stop
                </button>
              </>
            )}
          </div>
        </div>

        <div className="card">
          <div className="card-header">
            <h2 className="card-title">Take Preview & Save</h2>
            {recordedBlob && <span className="badge ok">{formatBytes(recordedBlob.size)}</span>}
          </div>

          {!recordedBlob ? (
            <div className="empty-state">
              Record a new audio, webcam, or screen take to preview, rename, download, or save it to your library.
            </div>
          ) : (
            <div>
              {recordedBlob.type.startsWith("video/") ? (
                <video controls src={previewUrl} style={{ width: "100%", borderRadius: 10, maxHeight: 230 }} />
              ) : (
                <audio controls src={previewUrl} style={{ width: "100%", marginBottom: 12 }} />
              )}

              <div style={{ marginTop: 14, marginBottom: 12 }}>
                <label className="field-label">Recording Name</label>
                <input
                  className="input"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="e.g. client-interview-take-1"
                />
              </div>

              <div style={{ marginBottom: 16 }}>
                <label className="field-label">Save Format</label>
                <select className="select" value={outputFormat} onChange={(e) => setOutputFormat(e.target.value)}>
                  {mode === "microphone" ? (
                    <>
                      <option value="wav">WAV (Studio PCM)</option>
                      <option value="mp3">MP3 (192 kbps)</option>
                      <option value="">WebM (Native Browser Format)</option>
                    </>
                  ) : (
                    <>
                      <option value="mp4">MP4 (H.264 + AAC)</option>
                      <option value="">WebM (Native Browser Format)</option>
                    </>
                  )}
                </select>
              </div>

              <div className="row-actions">
                <button type="button" className="btn btn-primary" onClick={handleSaveToLibrary} disabled={saving}>
                  <Save size={15} /> {saving ? "Saving..." : "Save to Recording Library"}
                </button>
                <a className="btn btn-secondary" href={previewUrl} download={`${title || "recording"}.webm`}>
                  <Download size={15} /> Download Local Take
                </a>
              </div>
            </div>
          )}
        </div>
      </div>

      <div className="card">
        <div className="card-header">
          <h2 className="card-title">Saved Recording Library ({recordings.length})</h2>
          <button type="button" className="btn btn-secondary btn-sm" onClick={loadRecordings}>
            <RefreshCw size={14} /> Refresh
          </button>
        </div>

        {!recordings.length ? (
          <div className="empty-state">No saved recordings yet.</div>
        ) : (
          recordings.map((rec) => (
            <div key={rec.id} className="file-row">
              <div style={{ flex: 1, minWidth: 220 }}>
                {editingId === rec.id ? (
                  <div className="row-actions">
                    <input
                      className="input"
                      style={{ maxWidth: 260 }}
                      value={editingName}
                      onChange={(e) => setEditingName(e.target.value)}
                    />
                    <button type="button" className="btn btn-primary btn-sm" onClick={() => handleRename(rec.id)}>
                      Save
                    </button>
                    <button type="button" className="btn btn-secondary btn-sm" onClick={() => setEditingId(null)}>
                      Cancel
                    </button>
                  </div>
                ) : (
                  <>
                    <strong>{rec.originalName}</strong>
                    <div className="muted small">
                      {rec.extension.toUpperCase()} · {formatBytes(rec.fileSize)} ·{" "}
                      {formatDuration(rec.durationSeconds)}
                    </div>
                  </>
                )}
              </div>

              {rec.mediaType === "VIDEO" ? (
                <video
                  controls
                  src={streamUrl(rec.folder, rec.id)}
                  style={{ height: 42, maxWidth: 210, borderRadius: 6 }}
                />
              ) : (
                <audio controls src={streamUrl(rec.folder, rec.id)} style={{ height: 34 }} />
              )}

              <div className="row-actions">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => {
                    setEditingId(rec.id);
                    setEditingName(rec.originalName);
                  }}
                >
                  <Edit3 size={13} /> Rename
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => openFileInTool(rec, "cleaner")}
                >
                  <Sparkles size={13} /> Clean
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => openFileInTool(rec, "ai-workspace")}
                >
                  <BrainCircuit size={13} /> Transcribe
                </button>
                <a className="btn btn-success btn-sm" href={downloadFileUrl(rec.folder, rec.id)}>
                  <Download size={13} /> Download
                </a>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
