const API = "/api";

async function parseResponse(response) {
  const text = await response.text();
  let data = {};
  try {
    data = text ? JSON.parse(text) : {};
  } catch {
    data = { message: text };
  }
  if (!response.ok) {
    const err = new Error(data.message || `Request failed (${response.status})`);
    err.code = data.code || "HTTP_ERROR";
    err.status = response.status;
    throw err;
  }
  return data;
}

export async function getHealth() {
  return parseResponse(await fetch(`${API}/health`));
}

export async function getDashboard() {
  return parseResponse(await fetch(`${API}/dashboard`));
}

export async function getFiles(params = {}) {
  const qs = new URLSearchParams();
  if (params.folder && params.folder !== "all") qs.set("folder", params.folder);
  if (params.type && params.type !== "all") qs.set("type", params.type);
  if (params.search) qs.set("search", params.search);
  if (params.sortBy) qs.set("sortBy", params.sortBy);
  if (params.sortDir) qs.set("sortDir", params.sortDir);
  const query = qs.toString();
  return parseResponse(await fetch(`${API}/media${query ? "?" + query : ""}`));
}

export async function uploadFile(file, folder = "original") {
  const body = new FormData();
  body.append("file", file);
  body.append("folder", folder);
  return parseResponse(await fetch(`${API}/media/upload`, { method: "POST", body }));
}

export async function uploadBatch(files, folder = "original") {
  const body = new FormData();
  for (const f of files) body.append("files", f);
  body.append("folder", folder);
  return parseResponse(await fetch(`${API}/media/upload-batch`, { method: "POST", body }));
}

export async function getWaveform(id, bars = 120) {
  return parseResponse(await fetch(`${API}/media/${encodeURIComponent(id)}/waveform?bars=${bars}`));
}

export async function getPreviewText(id) {
  return parseResponse(await fetch(`${API}/media/${encodeURIComponent(id)}/preview-text`));
}

export async function renameMediaFile(id, newName) {
  return parseResponse(
    await fetch(`${API}/media/${encodeURIComponent(id)}/rename`, {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ newName }),
    })
  );
}

export async function copyMediaFile(id, targetFolder) {
  return parseResponse(
    await fetch(`${API}/media/${encodeURIComponent(id)}/copy`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ targetFolder }),
    })
  );
}

export async function moveMediaFile(id, targetFolder) {
  return parseResponse(
    await fetch(`${API}/media/${encodeURIComponent(id)}/move`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ targetFolder }),
    })
  );
}

export async function deleteMediaFile(id) {
  return parseResponse(await fetch(`${API}/media/${encodeURIComponent(id)}`, { method: "DELETE" }));
}

export async function createZipArchive(fileIds, archiveName) {
  return parseResponse(
    await fetch(`${API}/media/zip`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ fileIds, archiveName }),
    })
  );
}

export async function getDuplicateFiles() {
  return parseResponse(await fetch(`${API}/media/duplicates`));
}

export async function getStorageStats() {
  return parseResponse(await fetch(`${API}/storage/stats`));
}

// Voice Cleaner
export async function startVoiceClean(fileId, options) {
  return parseResponse(
    await fetch(`${API}/cleaner/process/${encodeURIComponent(fileId)}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(options),
    })
  );
}

export async function startBatchVoiceClean(options) {
  return parseResponse(
    await fetch(`${API}/cleaner/batch`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(options),
    })
  );
}

export async function analyzeSilence(fileId, noiseDb = -35, minDuration = 0.6) {
  return parseResponse(
    await fetch(`${API}/cleaner/silence/${encodeURIComponent(fileId)}?noiseDb=${noiseDb}&minDuration=${minDuration}`)
  );
}

// Recordings
export async function getRecordings() {
  return parseResponse(await fetch(`${API}/recordings`));
}

export async function saveRecording(blob, title, mode = "microphone", outputFormat = "") {
  const body = new FormData();
  const ext = blob.type?.includes("mp4") ? "mp4" : "webm";
  body.append("file", blob, `${title || "recording"}.${ext}`);
  if (title) body.append("title", title);
  body.append("mode", mode);
  if (outputFormat) body.append("outputFormat", outputFormat);
  return parseResponse(await fetch(`${API}/recordings`, { method: "POST", body }));
}

// Converter
export async function getConverterFormats() {
  return parseResponse(await fetch(`${API}/converter/formats`));
}

export async function startConversion(payload) {
  return parseResponse(
    await fetch(`${API}/converter/start`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

export async function startBatchConversion(payload) {
  return parseResponse(
    await fetch(`${API}/converter/batch`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

// AI Workspace
export async function getAiCapabilities() {
  return parseResponse(await fetch(`${API}/ai/capabilities`));
}

export async function getAiHistory() {
  return parseResponse(await fetch(`${API}/ai/history`));
}

export async function transcribeMedia(fileId, language = "auto") {
  return parseResponse(
    await fetch(`${API}/ai/transcribe/${encodeURIComponent(fileId)}?language=${encodeURIComponent(language)}`, {
      method: "POST",
    })
  );
}

export async function runAiTextTask(payload) {
  return parseResponse(
    await fetch(`${API}/ai/text-task`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

export async function generateSubtitles(payload) {
  return parseResponse(
    await fetch(`${API}/ai/subtitles`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

export async function synthesizeTts(payload) {
  return parseResponse(
    await fetch(`${API}/ai/tts`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}

// History & Jobs
export async function getHistory() {
  return parseResponse(await fetch(`${API}/history`));
}

export async function getJobStatus(jobId) {
  return parseResponse(await fetch(`${API}/jobs/${encodeURIComponent(jobId)}`));
}

export async function deleteHistoryJob(jobId) {
  return parseResponse(await fetch(`${API}/history/${encodeURIComponent(jobId)}`, { method: "DELETE" }));
}

export async function pollJob(jobId, onUpdate, intervalMs = 600) {
  while (true) {
    const job = await getJobStatus(jobId);
    if (onUpdate) onUpdate(job);
    if (job.status === "COMPLETED") return job;
    if (job.status === "FAILED") {
      throw new Error(job.errorDetails || job.message || "Processing failed");
    }
    await new Promise((r) => setTimeout(r, intervalMs));
  }
}

// Settings
export async function getSettings() {
  return parseResponse(await fetch(`${API}/settings`));
}

export async function updateSettings(updates) {
  return parseResponse(
    await fetch(`${API}/settings`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(updates),
    })
  );
}

export const streamUrl = (folder, id) =>
  `${API}/files/${encodeURIComponent(folder)}/${encodeURIComponent(id)}`;

export const downloadFileUrl = (folder, id) =>
  `${API}/files/${encodeURIComponent(folder)}/${encodeURIComponent(id)}?download=true`;

export function formatBytes(bytes) {
  if (!bytes || bytes <= 0) return "0 B";
  const units = ["B", "KB", "MB", "GB"];
  let idx = 0;
  let val = bytes;
  while (val >= 1024 && idx < units.length - 1) {
    val /= 1024;
    idx++;
  }
  return `${val.toFixed(idx === 0 ? 0 : 2)} ${units[idx]}`;
}

export function formatDuration(seconds) {
  if (seconds === null || seconds === undefined || Number.isNaN(seconds)) return "--:--";
  const total = Math.max(0, Math.round(seconds));
  const hrs = Math.floor(total / 3600);
  const mins = Math.floor((total % 3600) / 60);
  const secs = total % 60;
  if (hrs > 0) {
    return `${hrs}:${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
  }
  return `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
}
