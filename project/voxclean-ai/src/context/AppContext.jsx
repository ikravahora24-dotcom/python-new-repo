import React, { createContext, useCallback, useContext, useEffect, useState } from "react";
import { getFiles, getHealth } from "../services/api";

const AppContext = createContext(null);

export function AppProvider({ children }) {
  const [activePage, setActivePage] = useState("dashboard");
  const [selectedFile, setSelectedFile] = useState(null);
  const [files, setFiles] = useState([]);
  const [health, setHealth] = useState({ status: "checking", ffmpegAvailable: false });
  const [toasts, setToasts] = useState([]);

  const addToast = useCallback((message, type = "info") => {
    const id = `${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
    setToasts((prev) => [...prev, { id, message, type }]);
    setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 4500);
  }, []);

  const removeToast = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const refreshFiles = useCallback(async () => {
    try {
      const list = await getFiles();
      setFiles(list);
      return list;
    } catch (e) {
      addToast(e.message || "Failed to load media files", "error");
      return [];
    }
  }, [addToast]);

  const refreshHealth = useCallback(async () => {
    try {
      const h = await getHealth();
      setHealth({ ...h, status: "connected" });
    } catch {
      setHealth({ status: "disconnected", ffmpegAvailable: false });
    }
  }, []);

  useEffect(() => {
    refreshHealth();
    refreshFiles();
    const timer = setInterval(refreshHealth, 25000);
    return () => clearInterval(timer);
  }, [refreshHealth, refreshFiles]);

  const openFileInTool = useCallback((file, page) => {
    setSelectedFile(file);
    setActivePage(page);
  }, []);

  return (
    <AppContext.Provider
      value={{
        activePage,
        setActivePage,
        selectedFile,
        setSelectedFile,
        openFileInTool,
        files,
        refreshFiles,
        health,
        refreshHealth,
        toasts,
        addToast,
        removeToast,
      }}
    >
      {children}
    </AppContext.Provider>
  );
}

export function useApp() {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error("useApp must be used inside AppProvider");
  return ctx;
}
