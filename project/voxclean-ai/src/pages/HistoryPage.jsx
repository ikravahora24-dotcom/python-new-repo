import React, { useEffect, useState } from "react";
import { History, RefreshCw, Download, Trash2 } from "lucide-react";
import { useApp } from "../context/AppContext";
import { deleteHistoryJob, downloadFileUrl, getHistory } from "../services/api";

export default function HistoryPage() {
  const { addToast } = useApp();
  const [jobs, setJobs] = useState([]);
  const [statusFilter, setStatusFilter] = useState("ALL");

  async function load() {
    try {
      const list = await getHistory();
      setJobs(list);
    } catch (e) {
      addToast(e.message, "error");
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function handleDelete(id) {
    try {
      await deleteHistoryJob(id);
      setJobs((prev) => prev.filter((j) => j.id !== id));
      addToast("History entry removed", "success");
    } catch (err) {
      addToast(err.message, "error");
    }
  }

  const filtered = jobs.filter((j) => statusFilter === "ALL" || j.status === statusFilter);

  return (
    <div>
      <div className="page-header">
        <div>
          <div className="eyebrow">Audit & Job Log</div>
          <h1 className="page-title">Processing History</h1>
          <p className="page-subtitle">
            Complete history of voice cleaning, media conversions, and AI transcription jobs.
          </p>
        </div>
        <button type="button" className="btn btn-secondary" onClick={load}>
          <RefreshCw size={15} /> Refresh
        </button>
      </div>

      <div className="tabs">
        {["ALL", "COMPLETED", "RUNNING", "FAILED"].map((st) => (
          <button
            key={st}
            type="button"
            className={`tab-btn ${statusFilter === st ? "active" : ""}`}
            onClick={() => setStatusFilter(st)}
          >
            {st}
          </button>
        ))}
      </div>

      <div className="card">
        {!filtered.length ? (
          <div className="empty-state">No processing jobs recorded yet.</div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Job Type</th>
                  <th>Source</th>
                  <th>Output</th>
                  <th>Status</th>
                  <th>Details</th>
                  <th>Created</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((j) => (
                  <tr key={j.id}>
                    <td>
                      <strong>{j.jobType.replaceAll("_", " ")}</strong>
                    </td>
                    <td>{j.sourceName || "-"}</td>
                    <td>{j.outputName || "-"}</td>
                    <td>
                      <span
                        className={`badge ${
                          j.status === "COMPLETED" ? "ok" : j.status === "FAILED" ? "err" : "warn"
                        }`}
                      >
                        {j.status} {j.status === "RUNNING" ? `${j.progress}%` : ""}
                      </span>
                    </td>
                    <td className="small muted">{j.errorDetails || j.message}</td>
                    <td className="small muted">
                      {j.createdAt ? new Date(j.createdAt).toLocaleString() : "-"}
                    </td>
                    <td>
                      <div className="row-actions">
                        {j.outputFileId && (
                          <a
                            className="btn btn-success btn-sm"
                            href={downloadFileUrl(
                              j.jobType === "TRANSCRIBE" ? "exports" : "processed",
                              j.outputFileId
                            )}
                          >
                            <Download size={13} />
                          </a>
                        )}
                        <button
                          type="button"
                          className="btn btn-danger btn-sm"
                          onClick={() => handleDelete(j.id)}
                        >
                          <Trash2 size={13} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
