import React from "react";
import {
  LayoutDashboard,
  Sparkles,
  Mic,
  FileAudio,
  Film,
  BrainCircuit,
  FolderKanban,
  History,
  Download,
  Settings,
  AudioWaveform,
} from "lucide-react";
import { useApp } from "../context/AppContext";

const NAV_ITEMS = [
  { id: "dashboard", label: "Dashboard", icon: LayoutDashboard },
  { id: "cleaner", label: "AI Voice Cleaner", icon: Sparkles },
  { id: "recorder", label: "Recording Studio", icon: Mic },
  { id: "audio-converter", label: "Audio Converter", icon: FileAudio },
  { id: "video-converter", label: "Video Converter", icon: Film },
  { id: "ai-workspace", label: "AI Workspace", icon: BrainCircuit },
  { id: "media-manager", label: "Media Manager", icon: FolderKanban },
  { id: "history", label: "Processing History", icon: History },
  { id: "downloads", label: "Downloads", icon: Download },
  { id: "settings", label: "Settings", icon: Settings },
];

export default function Sidebar() {
  const { activePage, setActivePage, health } = useApp();

  return (
    <aside className="sidebar">
      <div className="brand">
        <div className="brand-icon">
          <AudioWaveform size={20} />
        </div>
        <div className="brand-text">
          <div className="brand-title">
            VoxClean <span>AI</span>
          </div>
          <div className="brand-sub">Media & Voice Studio</div>
        </div>
      </div>

      <div className="nav-section-label">Studio Navigation</div>

      <nav className="nav-list">
        {NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          const isActive = activePage === item.id;
          return (
            <button
              key={item.id}
              type="button"
              className={`nav-item ${isActive ? "active" : ""}`}
              onClick={() => setActivePage(item.id)}
              title={item.label}
            >
              <Icon size={17} />
              <span className="nav-label">{item.label}</span>
            </button>
          );
        })}
      </nav>

      <div className="sidebar-footer">
        <div className="status-dot-row">
          <span
            className={`dot ${
              health.status === "connected" ? "ok" : health.status === "disconnected" ? "err" : ""
            }`}
          />
          <span>
            {health.status === "connected"
              ? "Backend Online"
              : health.status === "disconnected"
              ? "Backend Offline"
              : "Connecting..."}
          </span>
        </div>
        <div className="muted small">
          FFmpeg: {health.ffmpegAvailable ? "Ready" : "Unavailable"}
        </div>
      </div>
    </aside>
  );
}
