import React, { useEffect, useRef, useState } from "react";
import { Play, Pause, RotateCcw, Repeat, Volume2 } from "lucide-react";
import { formatDuration, getWaveform, streamUrl } from "../services/api";

export default function WaveformPlayer({
  file,
  compareFile = null,
  title = "Audio Waveform",
  height = 84,
}) {
  const [activeTrack, setActiveTrack] = useState("cleaned"); // "original" | "cleaned"
  const [peaks, setPeaks] = useState([]);
  const [playing, setPlaying] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [rate, setRate] = useState(1);
  const [loop, setLoop] = useState(false);

  const audioRef = useRef(null);
  const canvasRef = useRef(null);

  const activeFile = compareFile ? (activeTrack === "cleaned" ? compareFile : file) : file;

  useEffect(() => {
    setPlaying(false);
    setCurrentTime(0);
    if (!activeFile?.id) {
      setPeaks([]);
      return;
    }
    let cancelled = false;
    getWaveform(activeFile.id, 130)
      .then((res) => {
        if (!cancelled) {
          setPeaks(res.peaks || []);
          if (res.durationSeconds) setDuration(res.durationSeconds);
        }
      })
      .catch(() => {
        if (!cancelled) setPeaks(new Array(90).fill(0.18));
      });
    return () => {
      cancelled = true;
    };
  }, [activeFile?.id]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    const dpr = window.devicePixelRatio || 1;
    const w = canvas.clientWidth || 600;
    const h = height;
    canvas.width = w * dpr;
    canvas.height = h * dpr;
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, w, h);

    const list = peaks.length ? peaks : new Array(80).fill(0.12);
    const barW = Math.max(2, w / list.length - 2);
    const gap = w / list.length;
    const progressRatio = duration > 0 ? currentTime / duration : 0;

    list.forEach((p, i) => {
      const barH = Math.max(4, p * (h - 14));
      const x = i * gap;
      const y = (h - barH) / 2;
      const played = i / list.length <= progressRatio;
      if (played) {
        ctx.fillStyle = compareFile && activeTrack === "cleaned" ? "#34d399" : "#9a71ff";
      } else {
        ctx.fillStyle = "rgba(165, 164, 196, 0.28)";
      }
      ctx.beginPath();
      ctx.roundRect(x, y, barW, barH, 2);
      ctx.fill();
    });
  }, [peaks, currentTime, duration, height, compareFile, activeTrack]);

  useEffect(() => {
    if (audioRef.current) {
      audioRef.current.playbackRate = rate;
    }
  }, [rate]);

  if (!activeFile) return null;

  const src = streamUrl(activeFile.folder, activeFile.id);

  function togglePlay() {
    const el = audioRef.current;
    if (!el) return;
    if (el.paused) {
      el.play().catch(() => {});
      setPlaying(true);
    } else {
      el.pause();
      setPlaying(false);
    }
  }

  function handleCanvasClick(e) {
    const el = audioRef.current;
    const canvas = canvasRef.current;
    if (!el || !canvas || !duration) return;
    const rect = canvas.getBoundingClientRect();
    const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
    el.currentTime = ratio * duration;
    setCurrentTime(el.currentTime);
  }

  function switchComparison(nextTrack) {
    if (nextTrack === activeTrack) return;
    const el = audioRef.current;
    const savedTime = el ? el.currentTime : 0;
    const wasPlaying = el ? !el.paused : false;
    setActiveTrack(nextTrack);
    setTimeout(() => {
      const nextEl = audioRef.current;
      if (nextEl) {
        nextEl.currentTime = Math.min(savedTime, nextEl.duration || savedTime);
        if (wasPlaying) nextEl.play().catch(() => {});
      }
    }, 80);
  }

  return (
    <div className="waveform-box">
      <div className="card-header" style={{ marginBottom: 10 }}>
        <div className="row-actions">
          <Volume2 size={16} color="#b497ff" />
          <strong style={{ fontSize: 13.5 }}>{title}</strong>
          <span className="badge">{activeFile.originalName}</span>
        </div>

        {compareFile && (
          <div className="row-actions">
            <button
              type="button"
              className={`btn btn-sm ${activeTrack === "original" ? "btn-primary" : "btn-secondary"}`}
              onClick={() => switchComparison("original")}
            >
              Before (Original)
            </button>
            <button
              type="button"
              className={`btn btn-sm ${activeTrack === "cleaned" ? "btn-success" : "btn-secondary"}`}
              onClick={() => switchComparison("cleaned")}
            >
              After (Cleaned)
            </button>
          </div>
        )}
      </div>

      <canvas
        ref={canvasRef}
        className="waveform-canvas"
        style={{ height }}
        onClick={handleCanvasClick}
        title="Click anywhere on waveform to seek"
      />

      <audio
        ref={audioRef}
        src={src}
        loop={loop}
        onLoadedMetadata={(e) => setDuration(e.currentTarget.duration || activeFile.durationSeconds || 0)}
        onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
        onEnded={() => setPlaying(false)}
      />

      <div className="card-header" style={{ marginTop: 10, marginBottom: 0 }}>
        <div className="row-actions">
          <button type="button" className="btn btn-primary btn-sm" onClick={togglePlay}>
            {playing ? <Pause size={15} /> : <Play size={15} />}
            {playing ? "Pause" : "Play"}
          </button>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => {
              if (audioRef.current) {
                audioRef.current.currentTime = 0;
                setCurrentTime(0);
              }
            }}
            title="Restart"
          >
            <RotateCcw size={14} />
          </button>
          <button
            type="button"
            className={`btn btn-sm ${loop ? "btn-primary" : "btn-secondary"}`}
            onClick={() => setLoop((v) => !v)}
            title="Loop playback"
          >
            <Repeat size={14} />
          </button>
          <span className="muted small" style={{ marginLeft: 4 }}>
            {formatDuration(currentTime)} / {formatDuration(duration)}
          </span>
        </div>

        <div className="row-actions">
          {[0.75, 1, 1.25, 1.5, 2].map((r) => (
            <button
              key={r}
              type="button"
              className={`btn btn-sm ${rate === r ? "btn-primary" : "btn-secondary"}`}
              onClick={() => setRate(r)}
            >
              {r}x
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}
