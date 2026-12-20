import React, { useEffect, useState } from "react";
import {
  Files,
  Mic,
  Sparkles,
  HardDrive,
  Film,
  BrainCircuit,
  FolderKanban,
  ArrowRight,
  RefreshCw,
  FileAudio,
} from "lucide-react";
import { useApp } from "../context/AppContext";
import { formatBytes, getDashboard } from "../services/api";

export default function DashboardPage() {
  const { setActivePage, addToast } = useApp();
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);

  async function load() {
    setLoading(true);
    try {
      const res = await getDashboard();
      setData(res);
    } catch (e) {
      addToast(e.message || "Could not load dashboard metrics", "error");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  const totalBytes = data?.storage?.totalBytes || 0;
  const folders = data?.storage?.folders || {};

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="eyebrow">Studio Overview</div>
          <h1 className="page-title">VoxClean AI Control Center</h1>
          <p className="page-subtitle">
            Voice cleaning, recording, media conversion, AI transcription, and local library management.
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={load} disabled={loading}>
          <RefreshCw size={15} />
          Refresh Stats
        </button>
      </div>

      <div className="grid-4" style={{ marginBottom: 20 }}>
        <div className="stat-card">
          <div>
            <div className="stat-label">Total Media Files</div>
            <div className="stat-value">{data?.totalFiles ?? 0}</div>
          </div>
          <div className="stat-icon">
            <Files size={21} />
          </div>
        </div>

        <div className="stat-card">
          <div>
            <div className="stat-label">Recordings</div>
            <div className="stat-value">{data?.recordingsCount ?? 0}</div>
          </div>
          <div className="stat-icon">
            <Mic size={21} />
          </div>
        </div>

        <div className="stat-card">
          <div>
            <div className="stat-label">Processed Files</div>
            <div className="stat-value">{data?.processedCount ?? 0}</div>
          </div>
          <div className="stat-icon">
            <Sparkles size={21} />
          </div>
        </div>

        <div className="stat-card">
          <div>
            <div className="stat-label">Storage Used</div>
            <div className="stat-value">{formatBytes(totalBytes)}</div>
          </div>
          <div className="stat-icon">
            <HardDrive size={21} />
          </div>
        </div>
      </div>

      <div className="card">
        <div className="card-header">
          <h2 className="card-title">Quick Studio Actions</h2>
          <span className="badge">
            FFmpeg {data?.ffmpegAvailable ? "Active" : "Check Settings"}
          </span>
        </div>

        <div className="grid-3">
          <button
            type="button"
            className="btn btn-secondary"
            style={{ justifyContent: "space-between", padding: "16px" }}
            onClick={() => setActivePage("cleaner")}
          >
            <span className="row-actions">
              <Sparkles size={18} color="#a78bfa" />
              Clean Voice Audio
            </span>
            <ArrowRight size={16} />
          </button>

          <button
            type="button"
            className="btn btn-secondary"
            style={{ justifyContent: "space-between", padding: "16px" }}
            onClick={() => setActivePage("recorder")}
          >
            <span className="row-actions">
              <Mic size={18} color="#34d399" />
              Open Recording Studio
            </span>
            <ArrowRight size={16} />
          </button>

          <button
            type="button"
            className="btn btn-secondary"
            style={{ justifyContent: "space-between", padding: "16px" }}
            onClick={() => setActivePage("audio-converter")}
          >
            <span className="row-actions">
              <FileAudio size={18} color="#60a5fa" />
              Audio Converter
            </span>
            <ArrowRight size={16} />
          </button>

          <button
            type="button"
            className="btn btn-secondary"
            style={{ justifyContent: "space-between", padding: "16px" }}
            onClick={() => setActivePage("video-converter")}
          >
            <span className="row-actions">
              <Film size={18} color="#f472b6" />
              Video & Image Converter
            </span>
            <ArrowRight size={16} />
          </button>

          <button
            type="button"
            className="btn btn-secondary"
            style={{ justifyContent: "space-between", padding: "16px" }}
            onClick={() => setActivePage("ai-workspace")}
          >
            <span className="row-actions">
              <BrainCircuit size={18} color="#c084fc" />
              AI Transcription & Summary
            </span>
            <ArrowRight size={16} />
          </button>

          <button
            type="button"
            className="btn btn-secondary"
            style={{ justifyContent: "space-between", padding: "16px" }}
            onClick={() => setActivePage("media-manager")}
          >
            <span className="row-actions">
              <FolderKanban size={18} color="#fbbf24" />
              Browse Media Manager
            </span>
            <ArrowRight size={16} />
          </button>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">Storage Breakdown</h2>
            <span className="muted small">{data?.storage?.storageRoot || "./data"}</span>
          </div>
          {["original", "processed", "recordings", "exports"].map((folder) => {
            const info = folders[folder] || { count: 0, bytes: 0 };
            const pct = totalBytes > 0 ? Math.round((info.bytes / totalBytes) * 100) : 0;
            return (
              <div key={folder} style={{ marginBottom: 14 }}>
                <div className="card-header" style={{ marginBottom: 6 }}>
                  <span style={{ textTransform: "capitalize", fontWeight: 600 }}>
                    {folder} ({info.count} files)
                  </span>
                  <span className="muted small">{formatBytes(info.bytes)}</span>
                </div>
                <div className="progress-track">
                  <div className="progress-fill" style={{ width: `${Math.max(pct, info.count > 0 ? 4 : 0)}%` }} />
                </div>
              </div>
            );
          })}
        </div>

        <div className="card">
          <div className="card-header">
            <h2 className="card-title">Recent Processing Activity</h2>
            <button type="button" className="btn btn-secondary btn-sm" onClick={() => setActivePage("history")}>
              View All
            </button>
          </div>
          {!data?.recentActivity?.length ? (
            <div className="empty-state">No processing jobs executed yet.</div>
          ) : (
            data.recentActivity.slice(0, 6).map((job) => (
              <div key={job.id} className="file-row">
                <div>
                  <strong style={{ fontSize: 13.5 }}>{job.jobType.replaceAll("_", " ")}</strong>
                  <div className="muted small">{job.sourceName || job.message}</div>
                </div>
                <span
                  className={`badge ${
                    job.status === "COMPLETED" ? "ok" : job.status === "FAILED" ? "err" : "warn"
                  }`}
                >
                  {job.status} {job.status === "RUNNING" ? `${job.progress}%` : ""}
                </span>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
