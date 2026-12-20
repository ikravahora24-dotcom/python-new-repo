import React, { useEffect, useState } from "react";
import {
  BrainCircuit,
  FileText,
  Languages,
  Captions,
  Volume2,
  Download,
  AlertTriangle,
  CheckCircle2,
  Sparkles,
} from "lucide-react";
import { useApp } from "../context/AppContext";
import {
  downloadFileUrl,
  formatBytes,
  generateSubtitles,
  getAiCapabilities,
  getAiHistory,
  runAiTextTask,
  streamUrl,
  synthesizeTts,
  transcribeMedia,
} from "../services/api";

export default function AiWorkspacePage() {
  const { selectedFile, setSelectedFile, files, refreshFiles, addToast } = useApp();
  const [caps, setCaps] = useState(null);
  const [history, setHistory] = useState([]);
  const [language, setLanguage] = useState("auto");
  const [transcriptText, setTranscriptText] = useState("");
  const [srtText, setSrtText] = useState("");
  const [vttText, setVttText] = useState("");
  const [subtitleFiles, setSubtitleFiles] = useState(null);

  const [analysisMode, setAnalysisMode] = useState("SUMMARY");
  const [targetLanguage, setTargetLanguage] = useState("Spanish");
  const [analysisOutput, setAnalysisOutput] = useState("");
  const [analysisExportFile, setAnalysisExportFile] = useState(null);

  const [ttsText, setTtsText] = useState("");
  const [ttsVoice, setTtsVoice] = useState("alloy");
  const [ttsFile, setTtsFile] = useState(null);
  const [busy, setBusy] = useState(false);

  const mediaCandidates = files.filter((f) => f.mediaType === "AUDIO" || f.mediaType === "VIDEO");

  async function load() {
    try {
      const [c, h] = await Promise.all([getAiCapabilities(), getAiHistory()]);
      setCaps(c);
      setHistory(h);
    } catch (e) {
      addToast(e.message, "error");
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function handleTranscribe() {
    if (!selectedFile) {
      addToast("Select an audio or video file first", "error");
      return;
    }
    setBusy(true);
    try {
      const res = await transcribeMedia(selectedFile.id, language);
      setTranscriptText(res.transcript || "");
      setSrtText(res.srt || "");
      setVttText(res.vtt || "");
      setSubtitleFiles(res.exports || null);
      await refreshFiles();
      await load();
      addToast("Transcription & subtitle export completed!", "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function handleRunTextTask() {
    if (!transcriptText.trim()) {
      addToast("Enter or transcribe text first", "error");
      return;
    }
    setBusy(true);
    try {
      const res = await runAiTextTask({
        sourceFileId: selectedFile?.id || null,
        text: transcriptText,
        mode: analysisMode,
        targetLanguage,
        title: selectedFile?.originalName || "voxclean_ai",
      });
      setAnalysisOutput(res.resultText || "");
      setAnalysisExportFile(res.exportFile || null);
      await refreshFiles();
      await load();
      addToast("AI analysis & export generated!", "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function handleExportSubtitles() {
    if (!transcriptText.trim()) {
      addToast("Enter transcript text to generate SRT and VTT subtitles", "error");
      return;
    }
    setBusy(true);
    try {
      const res = await generateSubtitles({
        sourceFileId: selectedFile?.id || null,
        text: transcriptText,
        title: selectedFile?.originalName || "subtitles",
      });
      setSrtText(res.srt || "");
      setVttText(res.vtt || "");
      setSubtitleFiles({ srt: res.srtFile, vtt: res.vttFile });
      await refreshFiles();
      addToast("SRT & VTT subtitle files saved to Exports!", "success");
    } catch (err) {
      addToast(err.message, "error");
    } finally {
      setBusy(false);
    }
  }

  async function handleTts() {
    if (!ttsText.trim()) {
      addToast("Enter text to synthesize speech", "error");
      return;
    }
    if (!caps?.ttsReady) {
      if ("speechSynthesis" in window) {
        const utter = new SpeechSynthesisUtterance(ttsText);
        window.speechSynthesis.cancel();
        window.speechSynthesis.speak(utter);
        addToast("Server TTS API not configured — playing local Browser Speech Synthesis preview", "info");
      } else {
        addToast("Configure VOXCLEAN_AI_API_KEY to synthesize downloadable speech audio.", "error");
      }
      return;
    }
    setBusy(true);
    try {
      const res = await synthesizeTts({ text: ttsText, voice: ttsVoice, format: "mp3" });
      setTtsFile(res.file);
      await refreshFiles();
      addToast("Text-to-Speech audio generated!", "success");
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
          <div className="eyebrow">Speech & Language Intelligence</div>
          <h1 className="page-title">AI Workspace</h1>
          <p className="page-subtitle">
            Audio/video transcription, summaries, key points, translation, SRT/VTT subtitles, reports, and TTS.
          </p>
        </div>
      </div>

      {caps && (
        <div className={`alert ${caps.transcriptionReady || caps.llmReady ? "alert-success" : "alert-warn"}`}>
          {caps.transcriptionReady || caps.llmReady ? (
            <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 2 }} />
          ) : (
            <AlertTriangle size={18} style={{ flexShrink: 0, marginTop: 2 }} />
          )}
          <div>
            <strong>AI Service Status:</strong> {caps.configurationMessage}
            <div className="row-actions" style={{ marginTop: 8 }}>
              <span className={`badge ${caps.transcriptionReady ? "ok" : "warn"}`}>
                Transcription: {caps.transcriptionReady ? "Ready" : "Key / Local Model Needed"}
              </span>
              <span className={`badge ${caps.llmReady ? "ok" : "warn"}`}>
                LLM Summary/Translate: {caps.llmReady ? "Ready" : "API Key Needed"}
              </span>
              <span className="badge ok">SRT / VTT Formatter: Ready</span>
            </div>
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">
              <BrainCircuit size={18} /> 1. Speech-to-Text Transcription
            </h2>
          </div>

          <div style={{ marginBottom: 12 }}>
            <label className="field-label">Select Audio or Video File</label>
            <select
              className="select"
              value={selectedFile?.id || ""}
              onChange={(e) => setSelectedFile(mediaCandidates.find((f) => f.id === e.target.value) || null)}
            >
              <option value="">-- Choose audio or video file --</option>
              {mediaCandidates.map((f) => (
                <option key={f.id} value={f.id}>
                  [{f.folder}] {f.originalName} ({formatBytes(f.fileSize)})
                </option>
              ))}
            </select>
          </div>

          <div style={{ marginBottom: 14 }}>
            <label className="field-label">Spoken Language (optional ISO code or auto)</label>
            <input
              className="input"
              value={language}
              onChange={(e) => setLanguage(e.target.value)}
              placeholder="auto, en, es, fr, hi..."
            />
          </div>

          <button
            type="button"
            className="btn btn-primary"
            style={{ width: "100%", marginBottom: 14 }}
            onClick={handleTranscribe}
            disabled={busy || !selectedFile}
          >
            <Sparkles size={15} /> {busy ? "Transcribing..." : "Transcribe Audio / Video"}
          </button>

          <label className="field-label">Transcript / Working Text</label>
          <textarea
            className="textarea"
            value={transcriptText}
            onChange={(e) => setTranscriptText(e.target.value)}
            placeholder="Transcribed speech appears here, or paste any transcript/meeting notes to summarize, translate, or export SRT/VTT subtitles..."
          />

          <div className="row-actions" style={{ marginTop: 12 }}>
            <button type="button" className="btn btn-secondary btn-sm" onClick={handleExportSubtitles} disabled={busy}>
              <Captions size={14} /> Generate SRT & VTT Subtitles
            </button>
            {subtitleFiles?.srt && (
              <a className="btn btn-success btn-sm" href={downloadFileUrl("exports", subtitleFiles.srt.id)}>
                <Download size={14} /> .SRT
              </a>
            )}
            {subtitleFiles?.vtt && (
              <a className="btn btn-success btn-sm" href={downloadFileUrl("exports", subtitleFiles.vtt.id)}>
                <Download size={14} /> .VTT
              </a>
            )}
            {subtitleFiles?.txt && (
              <a className="btn btn-success btn-sm" href={downloadFileUrl("exports", subtitleFiles.txt.id)}>
                <Download size={14} /> .TXT
              </a>
            )}
          </div>
        </div>

        <div className="card">
          <div className="card-header">
            <h2 className="card-title">
              <FileText size={18} /> 2. AI Analysis, Translation & Reports
            </h2>
          </div>

          <div className="tabs">
            {[
              ["SUMMARY", "Summary"],
              ["MEETING_SUMMARY", "Meeting Notes"],
              ["KEY_POINTS", "Key Points"],
              ["TRANSLATION", "Translate"],
              ["REPORT", "Full Report"],
            ].map(([val, lbl]) => (
              <button
                key={val}
                type="button"
                className={`tab-btn ${analysisMode === val ? "active" : ""}`}
                onClick={() => setAnalysisMode(val)}
              >
                {lbl}
              </button>
            ))}
          </div>

          {analysisMode === "TRANSLATION" && (
            <div style={{ marginBottom: 12 }}>
              <label className="field-label">Target Language</label>
              <input
                className="input"
                value={targetLanguage}
                onChange={(e) => setTargetLanguage(e.target.value)}
                placeholder="Spanish, French, German, Japanese..."
              />
            </div>
          )}

          <button
            type="button"
            className="btn btn-primary"
            style={{ width: "100%", marginBottom: 14 }}
            onClick={handleRunTextTask}
            disabled={busy || !transcriptText.trim()}
          >
            <Languages size={15} /> {busy ? "Running AI Task..." : `Run ${analysisMode.replace("_", " ")}`}
          </button>

          <label className="field-label">Generated Output</label>
          <textarea
            className="textarea"
            value={analysisOutput}
            onChange={(e) => setAnalysisOutput(e.target.value)}
            placeholder="AI summary, meeting notes, key points, translation, or report output..."
          />

          {analysisExportFile && (
            <div className="row-actions" style={{ marginTop: 12 }}>
              <a className="btn btn-success btn-sm" href={downloadFileUrl("exports", analysisExportFile.id)}>
                <Download size={14} /> Download {analysisExportFile.originalName}
              </a>
            </div>
          )}
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">
              <Captions size={18} /> Subtitle Preview (SRT / VTT)
            </h2>
          </div>
          {!srtText && !vttText ? (
            <div className="empty-state">Generate subtitles from a transcript or transcription job to preview SRT & VTT.</div>
          ) : (
            <div className="grid-2">
              <div>
                <div className="field-label">SRT Format</div>
                <textarea className="textarea" readOnly value={srtText} />
              </div>
              <div>
                <div className="field-label">WebVTT Format</div>
                <textarea className="textarea" readOnly value={vttText} />
              </div>
            </div>
          )}
        </div>

        <div className="card">
          <div className="card-header">
            <h2 className="card-title">
              <Volume2 size={18} /> Text-to-Speech Studio
            </h2>
            <span className="badge">{caps?.ttsReady ? "Cloud TTS" : "Browser Preview"}</span>
          </div>

          <textarea
            className="textarea"
            style={{ minHeight: 110, marginBottom: 12 }}
            value={ttsText}
            onChange={(e) => setTtsText(e.target.value)}
            placeholder="Enter text to synthesize spoken audio..."
          />

          <div className="row-actions" style={{ marginBottom: 12 }}>
            <select className="select" style={{ maxWidth: 180 }} value={ttsVoice} onChange={(e) => setTtsVoice(e.target.value)}>
              {["alloy", "echo", "fable", "onyx", "nova", "shimmer"].map((v) => (
                <option key={v} value={v}>
                  Voice: {v}
                </option>
              ))}
            </select>
            <button type="button" className="btn btn-primary" onClick={handleTts} disabled={busy || !ttsText.trim()}>
              <Volume2 size={15} /> {caps?.ttsReady ? "Synthesize Downloadable Audio" : "Preview Speech"}
            </button>
          </div>

          {ttsFile && (
            <div className="row-actions">
              <audio controls src={streamUrl("exports", ttsFile.id)} style={{ flex: 1 }} />
              <a className="btn btn-success btn-sm" href={downloadFileUrl("exports", ttsFile.id)}>
                <Download size={14} /> Download
              </a>
            </div>
          )}
        </div>
      </div>

      {history.length > 0 && (
        <div className="card">
          <div className="card-header">
            <h2 className="card-title">Recent AI Tasks ({history.length})</h2>
          </div>
          {history.slice(0, 8).map((item) => (
            <div key={item.id} className="file-row">
              <div style={{ flex: 1 }}>
                <strong>{item.taskType}</strong>{" "}
                <span className="badge">{item.provider}</span>
                <div className="muted small" style={{ marginTop: 4 }}>
                  {(item.resultText || "").slice(0, 140)}
                </div>
              </div>
              {item.exportFileId && (
                <a className="btn btn-success btn-sm" href={downloadFileUrl("exports", item.exportFileId)}>
                  <Download size={14} /> Export
                </a>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
