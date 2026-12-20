import React from "react";
import { AppProvider, useApp } from "./context/AppContext";
import Sidebar from "./components/Sidebar";
import ToastContainer from "./components/ToastContainer";
import DashboardPage from "./pages/DashboardPage";
import VoiceCleanerPage from "./pages/VoiceCleanerPage";
import RecordingStudioPage from "./pages/RecordingStudioPage";
import ConverterPage from "./pages/ConverterPage";
import AiWorkspacePage from "./pages/AiWorkspacePage";
import MediaManagerPage from "./pages/MediaManagerPage";
import HistoryPage from "./pages/HistoryPage";
import DownloadsPage from "./pages/DownloadsPage";
import SettingsPage from "./pages/SettingsPage";

function WorkspaceShell() {
  const { activePage } = useApp();

  function renderPage() {
    switch (activePage) {
      case "dashboard":
        return <DashboardPage />;
      case "cleaner":
        return <VoiceCleanerPage />;
      case "recorder":
        return <RecordingStudioPage />;
      case "audio-converter":
        return <ConverterPage defaultMode="AUDIO_CONVERT" />;
      case "video-converter":
        return <ConverterPage defaultMode="VIDEO_CONVERT" />;
      case "ai-workspace":
        return <AiWorkspacePage />;
      case "media-manager":
        return <MediaManagerPage />;
      case "history":
        return <HistoryPage />;
      case "downloads":
        return <DownloadsPage />;
      case "settings":
        return <SettingsPage />;
      default:
        return <DashboardPage />;
    }
  }

  return (
    <div className="app-shell">
      <Sidebar />
      <main className="main-content">{renderPage()}</main>
      <ToastContainer />
    </div>
  );
}

export default function App() {
  return (
    <AppProvider>
      <WorkspaceShell />
    </AppProvider>
  );
}
