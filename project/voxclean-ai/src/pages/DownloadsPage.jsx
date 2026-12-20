import React, { useEffect, useState } from "react";
import { Download, Archive, RefreshCw } from "lucide-react";
import { useApp } from "../context/AppContext";
import { createZipArchive, downloadFileUrl, formatBytes, getFiles } from "../services/api";

export default function DownloadsPage() {
  const { addToast, refreshFiles } = useApp();
  const [deliverables, setDeliverables] = useState([]);
  const [tab, setTab] = useState("all");
  const [busy, setBusy] = useState(false);

  async function load() {
    try {
      const [proc, exp, rec] = await Promise.all([
        getFiles({ folder: "processed" }),
        getFiles({ folder: "exports" }),
        getFiles({ folder: "recordings" }),
      ]);
      const combined = [...proc, ...exp, ...rec].sort(
        (a, b) => new Date(b.createdAt) - new Date(a.createdAt)
      );
      setDeliverables(combined);
    } catch (e) {
      addToast(e.message, "error");
    }
  }

  useEffect(() => {
    load();
  }, []);

  const filtered = deliverables.filter((f) => tab === "all" || f.folder === tab);

  async function handleBundleAll() {
    if (!filtered.length) return;
    setBusy(true);
    try {
      const zip = await createZipArchive(
        filtered.map((f) => f.id),
        `voxclean-downloads-${Date.now()}`
      );
      await load();
      await refreshFiles();
      addToast(`ZIP archive ${zip.originalName} created`, "success");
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
          <div className="eyebrow">Ready Deliverables</div>
          <h1 className="page-title">Downloads & Exports</h1>
          <p className="page-subtitle">
            Download cleaned audio, converted videos, studio recordings, subtitles, AI reports, and ZIP bundles.
          </p>
        </div>
        <div className="row-actions">
          <button type="button" className="btn btn-secondary" onClick={load}>
            <RefreshCw size={15} /> Refresh
          </button>
          <button
            type="button"
            className="btn btn-primary"
            disabled={!filtered.length || busy}
            onClick={handleBundleAll}
          >
            <Archive size={15} /> Bundle All to ZIP
          </button>
        </div>
      </div>

      <div className="tabs">
        {[
          ["all", "All Deliverables"],
          ["processed", "Cleaned & Converted"],
          ["exports", "Subtitles, Reports & ZIPs"],
          ["recordings", "Recordings"],
        ].map(([val, lbl]) => (
          <button
            key={val}
            type="button"
            className={`tab-btn ${tab === val ? "active" : ""}`}
            onClick={() => setTab(val)}
          >
            {lbl}
          </button>
        ))}
      </div>

      <div className="card">
        {!filtered.length ? (
          <div className="empty-state">No processed outputs or exports available yet.</div>
        ) : (
          filtered.map((f) => (
            <div key={f.id} className="file-row">
              <div style={{ flex: 1 }}>
                <strong>{f.originalName}</strong>
                <div className="muted small">
                  <span className="badge" style={{ marginRight: 6 }}>
                    /{f.folder}
                  </span>
                  {f.extension.toUpperCase()} · {formatBytes(f.fileSize)} ·{" "}
                  {f.notes || "Processed output"}
                </div>
              </div>
              <a className="btn btn-success btn-sm" href={downloadFileUrl(f.folder, f.id)}>
                <Download size={14} /> Download
              </a>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
