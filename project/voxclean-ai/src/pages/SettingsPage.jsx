import React, { useEffect, useState } from "react";
import { Settings, Save, Server, Database, Cpu, ShieldCheck } from "lucide-react";
import { useApp } from "../context/AppContext";
import { getSettings, updateSettings } from "../services/api";

export default function SettingsPage() {
  const { addToast } = useApp();
  const [settings, setSettings] = useState(null);
  const [prefs, setPrefs] = useState({
    defaultNoiseStrength: "70",
    defaultCleanFormat: "wav",
    defaultConvertQuality: "high",
    autoNormalize: "true",
  });
  const [saving, setSaving] = useState(false);

  async function load() {
    try {
      const res = await getSettings();
      setSettings(res);
      if (res.preferences) setPrefs(res.preferences);
    } catch (e) {
      addToast(e.message, "error");
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function handleSave() {
    setSaving(true);
    try {
      const updated = await updateSettings(prefs);
      setPrefs(updated);
      addToast("Preferences saved to database!", "success");
    } catch (e) {
      addToast(e.message, "error");
    } finally {
      setSaving(false);
    }
  }

  const sys = settings?.system || {};
  const ai = settings?.ai || {};

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="eyebrow">System & Configuration</div>
          <h1 className="page-title">Settings & Diagnostics</h1>
          <p className="page-subtitle">
            Verify FFmpeg, database engine, storage directories, AI provider environment status, and studio defaults.
          </p>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">
              <Server size={18} /> Runtime Environment
            </h2>
          </div>

          <div className="file-row">
            <span>FFmpeg Engine</span>
            <span className={`badge ${sys.ffmpegAvailable ? "ok" : "err"}`}>
              {sys.ffmpegAvailable ? "Available" : "Missing"}
            </span>
          </div>
          <div className="muted small" style={{ marginBottom: 12 }}>
            {sys.ffmpegVersion || "-"}
          </div>

          <div className="file-row">
            <span className="row-actions">
              <Database size={15} /> Database Connection
            </span>
            <span className={`badge ${sys.databaseConnected ? "ok" : "err"}`}>
              {sys.databaseConnected ? "Connected" : "Disconnected"}
            </span>
          </div>
          <div className="muted small" style={{ marginBottom: 12 }}>
            Engine: {sys.databaseEngine || "-"}
          </div>

          <div className="file-row">
            <span>Media Storage Root</span>
            <code className="small">{sys.storageRoot || "./data"}</code>
          </div>
        </div>

        <div className="card">
          <div className="card-header">
            <h2 className="card-title">
              <ShieldCheck size={18} /> AI Credentials & Models (Server Env Only)
            </h2>
          </div>

          <div className="file-row">
            <span>Cloud AI API Key (VOXCLEAN_AI_API_KEY)</span>
            <span className={`badge ${ai.apiConfigured ? "ok" : "warn"}`}>
              {ai.apiConfigured ? "Configured (Hidden)" : "Not Set"}
            </span>
          </div>

          <div className="file-row">
            <span>Local Whisper Model (VOXCLEAN_WHISPER_MODEL_PATH)</span>
            <span className={`badge ${ai.localWhisperConfigured ? "ok" : "warn"}`}>
              {ai.localWhisperConfigured ? "Configured" : "Not Set"}
            </span>
          </div>

          <div className="file-row">
            <span>API Base URL</span>
            <code className="small">{ai.baseUrl || "https://api.openai.com/v1"}</code>
          </div>

          <div className="file-row">
            <span>Models</span>
            <span className="small muted">
              {ai.transcribeModel} · {ai.chatModel} · {ai.ttsModel}
            </span>
          </div>

          <div className="alert alert-info" style={{ marginTop: 12, marginBottom: 0 }}>
            <Cpu size={17} style={{ flexShrink: 0, marginTop: 2 }} />
            <div className="small">
              API keys are read exclusively from server environment variables (<code>VOXCLEAN_AI_API_KEY</code> or{" "}
              <code>OPENAI_API_KEY</code>) and are never stored in browser code or returned in API responses.
            </div>
          </div>
        </div>
      </div>

      <div className="card">
        <div className="card-header">
          <h2 className="card-title">
            <Settings size={18} /> Default Studio Preferences
          </h2>
        </div>

        <div className="grid-2" style={{ marginBottom: 16 }}>
          <div>
            <label className="field-label">Default Noise Reduction Strength ({prefs.defaultNoiseStrength}%)</label>
            <input
              type="range"
              min="0"
              max="100"
              className="slider"
              value={Number(prefs.defaultNoiseStrength || 70)}
              onChange={(e) => setPrefs((p) => ({ ...p, defaultNoiseStrength: String(e.target.value) }))}
            />
          </div>

          <div>
            <label className="field-label">Default Cleaned Audio Format</label>
            <select
              className="select"
              value={prefs.defaultCleanFormat}
              onChange={(e) => setPrefs((p) => ({ ...p, defaultCleanFormat: e.target.value }))}
            >
              <option value="wav">WAV (Lossless)</option>
              <option value="flac">FLAC</option>
              <option value="mp3">MP3</option>
              <option value="m4a">M4A</option>
            </select>
          </div>

          <div>
            <label className="field-label">Default Conversion Quality</label>
            <select
              className="select"
              value={prefs.defaultConvertQuality}
              onChange={(e) => setPrefs((p) => ({ ...p, defaultConvertQuality: e.target.value }))}
            >
              <option value="high">High</option>
              <option value="medium">Medium</option>
              <option value="low">Low</option>
            </select>
          </div>

          <div>
            <label className="field-label">Auto-Normalize Volume</label>
            <select
              className="select"
              value={prefs.autoNormalize}
              onChange={(e) => setPrefs((p) => ({ ...p, autoNormalize: e.target.value }))}
            >
              <option value="true">Enabled</option>
              <option value="false">Disabled</option>
            </select>
          </div>
        </div>

        <button type="button" className="btn btn-primary" onClick={handleSave} disabled={saving}>
          <Save size={15} /> {saving ? "Saving..." : "Save Studio Preferences"}
        </button>
      </div>
    </div>
  );
}
