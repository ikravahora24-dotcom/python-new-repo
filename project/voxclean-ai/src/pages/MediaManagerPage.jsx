import React, { useEffect, useState } from "react";
import {
  FolderKanban,
  Upload,
  Search,
  Trash2,
  Download,
  Edit3,
  Copy,
  FolderInput,
  Archive,
  Eye,
  Sparkles,
  RefreshCw,
  AlertTriangle,
  X,
} from "lucide-react";
import { useApp } from "../context/AppContext";
import {
  copyMediaFile,
  createZipArchive,
  deleteMediaFile,
  downloadFileUrl,
  formatBytes,
  formatDuration,
  getDuplicateFiles,
  getFiles,
  getPreviewText,
  getStorageStats,
  moveMediaFile,
  renameMediaFile,
  streamUrl,
  uploadBatch,
} from "../services/api";

export default function MediaManagerPage() {
  const { addToast, refreshFiles, openFileInTool } = useApp();

  const [items, setItems] = useState([]);
  const [stats, setStats] = useState(null);
  const [folder, setFolder] = useState("all");
  const [type, setType] = useState("all");
  const [search, setSearch] = useState("");
  const [sortBy, setSortBy] = useState("date");
  const [sortDir, setSortDir] = useState("desc");
  const [selectedIds, setSelectedIds] = useState([]);
  const [duplicates, setDuplicates] = useState([]);
  const [showDuplicates, setShowDuplicates] = useState(false);

  const [previewItem, setPreviewItem] = useState(null);
  const [previewText, setPreviewText] = useState("");
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [renameTarget, setRenameTarget] = useState(null);
  const [renameValue, setRenameValue] = useState("");
  const [folderAction, setFolderAction] = useState(null); // { item, mode: 'copy'|'move', target: 'processed' }
  const [dragOver, setDragOver] = useState(false);
  const [busy, setBusy] = useState(false);

  async function load() {
    try {
      const [list, st] = await Promise.all([
        getFiles({ folder, type, search, sortBy, sortDir }),
        getStorageStats(),
      ]);
      setItems(list);
      setStats(st);
    } catch (e) {
      addToast(e.message, "error");
    }
  }

  useEffect(() => {
    load();
  }, [folder, type, search, sortBy, sortDir]);

  async function handleUploadFiles(fileList) {
    if (!fileList || !fileList.length) return;
    setBusy(true);
    try {
      const targetFolder = folder === "all" ? "original" : folder;
      await uploadBatch(Array.from(fileList), targetFolder);
      await load();
      await refreshFiles();
      addToast(`Uploaded ${fileList.length} file(s)`, "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function handlePreview(item) {
    setPreviewItem(item);
    setPreviewText("");
    if (item.mediaType === "DOCUMENT" && item.extension !== "zip") {
      try {
        const res = await getPreviewText(item.id);
        setPreviewText(res.content || "");
      } catch {
        setPreviewText("[Unable to load text preview]");
      }
    }
  }

  async function confirmDelete() {
    if (!deleteTarget) return;
    try {
      await deleteMediaFile(deleteTarget.id);
      setSelectedIds((prev) => prev.filter((id) => id !== deleteTarget.id));
      setDeleteTarget(null);
      await load();
      await refreshFiles();
      addToast("File deleted", "success");
    } catch (err) {
      addToast(err.message, "error");
    }
  }

  async function submitRename() {
    if (!renameTarget || !renameValue.trim()) return;
    try {
      await renameMediaFile(renameTarget.id, renameValue.trim());
      setRenameTarget(null);
      await load();
      await refreshFiles();
      addToast("File renamed", "success");
    } catch (err) {
      addToast(err.message, "error");
    }
  }

  async function submitFolderAction() {
    if (!folderAction) return;
    try {
      if (folderAction.mode === "copy") {
        await copyMediaFile(folderAction.item.id, folderAction.target);
        addToast(`Copied to /${folderAction.target}`, "success");
      } else {
        await moveMediaFile(folderAction.item.id, folderAction.target);
        addToast(`Moved to /${folderAction.target}`, "success");
      }
      setFolderAction(null);
      await load();
      await refreshFiles();
    } catch (err) {
      addToast(err.message, "error");
    }
  }

  async function handleCreateZip() {
    if (!selectedIds.length) {
      addToast("Select at least one file to bundle into a ZIP archive", "error");
      return;
    }
    setBusy(true);
    try {
      const zip = await createZipArchive(selectedIds, `voxclean-bundle-${Date.now()}`);
      await load();
      await refreshFiles();
      addToast(`Created ${zip.originalName} in Exports`, "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function handleCheckDuplicates() {
    try {
      const dups = await getDuplicateFiles();
      setDuplicates(dups);
      setShowDuplicates(true);
      if (!dups.length) addToast("No duplicate files detected!", "success");
    } catch (err) {
      addToast(err.message, "error");
    }
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="eyebrow">Storage & Asset Organization</div>
          <h1 className="page-title">Media Manager</h1>
          <p className="page-subtitle">
            Browse Original, Processed, Recordings, and Exports libraries with duplicate detection and ZIP packaging.
          </p>
        </div>
        <div className="row-actions">
          <button type="button" className="btn btn-secondary" onClick={handleCheckDuplicates}>
            <AlertTriangle size={15} /> Find Duplicates
          </button>
          <button
            type="button"
            className="btn btn-primary"
            disabled={!selectedIds.length || busy}
            onClick={handleCreateZip}
          >
            <Archive size={15} /> Create ZIP ({selectedIds.length})
          </button>
        </div>
      </div>

      <div
        className={`dropzone ${dragOver ? "drag" : ""}`}
        style={{ marginBottom: 18 }}
        onDragOver={(e) => {
          e.preventDefault();
          setDragOver(true);
        }}
        onDragLeave={() => setDragOver(false)}
        onDrop={(e) => {
          e.preventDefault();
          setDragOver(false);
          handleUploadFiles(e.dataTransfer.files);
        }}
      >
        <Upload size={22} color="#b497ff" style={{ marginBottom: 8 }} />
        <div style={{ fontWeight: 600, marginBottom: 4 }}>
          Drag & drop audio, video, or image files here
        </div>
        <div className="muted small" style={{ marginBottom: 12 }}>
          Total storage used: <strong>{formatBytes(stats?.totalBytes || 0)}</strong> across{" "}
          <strong>{stats?.totalFiles || 0}</strong> file(s)
        </div>
        <label className="btn btn-primary btn-sm" style={{ cursor: "pointer" }}>
          Select Files to Upload
          <input
            type="file"
            multiple
            style={{ display: "none" }}
            onChange={(e) => {
              handleUploadFiles(e.target.files);
              e.target.value = "";
            }}
          />
        </label>
      </div>

      <div className="tabs">
        {[
          ["all", "All Libraries"],
          ["original", "Original Files"],
          ["processed", "Processed Files"],
          ["recordings", "Recording Library"],
          ["exports", "Export Library"],
        ].map(([val, lbl]) => (
          <button
            key={val}
            type="button"
            className={`tab-btn ${folder === val ? "active" : ""}`}
            onClick={() => setFolder(val)}
          >
            {lbl}
          </button>
        ))}
      </div>

      <div className="card">
        <div className="grid-4" style={{ marginBottom: 16 }}>
          <div style={{ position: "relative" }}>
            <input
              className="input"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search filename or notes..."
            />
          </div>
          <select className="select" value={type} onChange={(e) => setType(e.target.value)}>
            <option value="all">All Media Types</option>
            <option value="AUDIO">Audio Only</option>
            <option value="VIDEO">Video Only</option>
            <option value="IMAGE">Images Only</option>
            <option value="DOCUMENT">Subtitles / Reports / ZIP</option>
          </select>
          <select className="select" value={sortBy} onChange={(e) => setSortBy(e.target.value)}>
            <option value="date">Sort by Date</option>
            <option value="name">Sort by Name</option>
            <option value="size">Sort by Size</option>
          </select>
          <div className="row-actions">
            <select className="select" value={sortDir} onChange={(e) => setSortDir(e.target.value)}>
              <option value="desc">Descending</option>
              <option value="asc">Ascending</option>
            </select>
            <button type="button" className="btn btn-secondary btn-sm" onClick={load}>
              <RefreshCw size={14} />
            </button>
          </div>
        </div>

        {showDuplicates && duplicates.length > 0 && (
          <div className="alert alert-warn" style={{ flexDirection: "column" }}>
            <div className="card-header" style={{ width: "100%", marginBottom: 4 }}>
              <strong>Duplicate File Groups Detected ({duplicates.length})</strong>
              <button type="button" className="btn btn-secondary btn-sm" onClick={() => setShowDuplicates(false)}>
                Hide
              </button>
            </div>
            {duplicates.map((grp) => (
              <div key={grp.sha256} className="small">
                SHA-256 <code>{grp.sha256.slice(0, 12)}...</code>:{" "}
                {grp.files.map((f) => `${f.folder}/${f.originalName}`).join("  |  ")}
              </div>
            ))}
          </div>
        )}

        {!items.length ? (
          <div className="empty-state">No media files match the current filter.</div>
        ) : (
          items.map((f) => {
            const checked = selectedIds.includes(f.id);
            return (
              <div key={f.id} className="file-row">
                <div className="row-actions" style={{ flex: 1, minWidth: 230 }}>
                  <input
                    type="checkbox"
                    checked={checked}
                    onChange={() =>
                      setSelectedIds((prev) =>
                        checked ? prev.filter((id) => id !== f.id) : [...prev, f.id]
                      )
                    }
                  />
                  <div>
                    <strong>{f.originalName}</strong>
                    <div className="muted small">
                      <span className="badge" style={{ marginRight: 6 }}>
                        /{f.folder}
                      </span>
                      {f.mediaType} · {f.extension.toUpperCase()} · {formatBytes(f.fileSize)}
                      {f.durationSeconds ? ` · ${formatDuration(f.durationSeconds)}` : ""}
                    </div>
                  </div>
                </div>

                <div className="row-actions">
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => handlePreview(f)}>
                    <Eye size={13} /> Preview
                  </button>
                  {(f.mediaType === "AUDIO" || f.mediaType === "VIDEO") && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={() => openFileInTool(f, "cleaner")}
                    >
                      <Sparkles size={13} /> Clean
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => {
                      setRenameTarget(f);
                      setRenameValue(f.originalName);
                    }}
                  >
                    <Edit3 size={13} />
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => setFolderAction({ item: f, mode: "copy", target: "exports" })}
                    title="Copy to folder"
                  >
                    <Copy size={13} />
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => setFolderAction({ item: f, mode: "move", target: "processed" })}
                    title="Move to folder"
                  >
                    <FolderInput size={13} />
                  </button>
                  <a className="btn btn-success btn-sm" href={downloadFileUrl(f.folder, f.id)}>
                    <Download size={13} />
                  </a>
                  <button type="button" className="btn btn-danger btn-sm" onClick={() => setDeleteTarget(f)}>
                    <Trash2 size={13} />
                  </button>
                </div>
              </div>
            );
          })
        )}
      </div>

      {/* Preview Modal */}
      {previewItem && (
        <div className="modal-backdrop" onClick={() => setPreviewItem(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div className="card-header">
              <h3 className="card-title">{previewItem.originalName}</h3>
              <button type="button" className="btn btn-secondary btn-sm" onClick={() => setPreviewItem(null)}>
                <X size={15} />
              </button>
            </div>
            {previewItem.mediaType === "AUDIO" && (
              <audio controls src={streamUrl(previewItem.folder, previewItem.id)} style={{ width: "100%" }} />
            )}
            {previewItem.mediaType === "VIDEO" && (
              <video controls src={streamUrl(previewItem.folder, previewItem.id)} style={{ width: "100%", maxHeight: 380 }} />
            )}
            {previewItem.mediaType === "IMAGE" && (
              <img
                src={streamUrl(previewItem.folder, previewItem.id)}
                alt={previewItem.originalName}
                style={{ maxWidth: "100%", maxHeight: 400, borderRadius: 8 }}
              />
            )}
            {previewItem.mediaType === "DOCUMENT" && (
              <textarea className="textarea" readOnly value={previewText || "Binary / ZIP archive"} />
            )}
          </div>
        </div>
      )}

      {/* Rename Modal */}
      {renameTarget && (
        <div className="modal-backdrop" onClick={() => setRenameTarget(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h3 className="card-title" style={{ marginBottom: 14 }}>
              Rename File
            </h3>
            <input className="input" value={renameValue} onChange={(e) => setRenameValue(e.target.value)} />
            <div className="row-actions" style={{ marginTop: 16, justifyContent: "flex-end" }}>
              <button type="button" className="btn btn-secondary" onClick={() => setRenameTarget(null)}>
                Cancel
              </button>
              <button type="button" className="btn btn-primary" onClick={submitRename}>
                Save Name
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Copy / Move Modal */}
      {folderAction && (
        <div className="modal-backdrop" onClick={() => setFolderAction(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h3 className="card-title" style={{ marginBottom: 12 }}>
              {folderAction.mode === "copy" ? "Copy File to Folder" : "Move File to Folder"}
            </h3>
            <p className="muted small" style={{ marginBottom: 12 }}>
              {folderAction.item.originalName}
            </p>
            <select
              className="select"
              value={folderAction.target}
              onChange={(e) => setFolderAction((p) => ({ ...p, target: e.target.value }))}
            >
              <option value="original">original</option>
              <option value="processed">processed</option>
              <option value="recordings">recordings</option>
              <option value="exports">exports</option>
            </select>
            <div className="row-actions" style={{ marginTop: 16, justifyContent: "flex-end" }}>
              <button type="button" className="btn btn-secondary" onClick={() => setFolderAction(null)}>
                Cancel
              </button>
              <button type="button" className="btn btn-primary" onClick={submitFolderAction}>
                Confirm
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Delete Confirmation Modal */}
      {deleteTarget && (
        <div className="modal-backdrop" onClick={() => setDeleteTarget(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h3 className="card-title" style={{ marginBottom: 10 }}>
              Confirm File Deletion
            </h3>
            <p className="muted">
              Are you sure you want to permanently delete <strong>{deleteTarget.originalName}</strong> from /
              {deleteTarget.folder}?
            </p>
            <div className="row-actions" style={{ marginTop: 18, justifyContent: "flex-end" }}>
              <button type="button" className="btn btn-secondary" onClick={() => setDeleteTarget(null)}>
                Cancel
              </button>
              <button type="button" className="btn btn-danger" onClick={confirmDelete}>
                <Trash2 size={14} /> Delete Permanently
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
