import { useCallback, useEffect, useState } from "react";

const DB_NAME = "voxclean_recording_recovery";
const STORE_NAME = "draft_chunks";

function openDb() {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_NAME)) {
        db.createObjectStore(STORE_NAME, { keyPath: "id", autoIncrement: true });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export function useRecordingRecovery() {
  const [recoverableTake, setRecoverableTake] = useState(null);

  const checkRecovery = useCallback(async () => {
    try {
      const db = await openDb();
      const tx = db.transaction(STORE_NAME, "readonly");
      const store = tx.objectStore(STORE_NAME);
      const all = await new Promise((res, rej) => {
        const r = store.getAll();
        r.onsuccess = () => res(r.result || []);
        r.onerror = () => rej(r.error);
      });
      if (all.length > 0) {
        const mimeType = all[0].mimeType || "audio/webm";
        const mode = all[0].mode || "microphone";
        const chunks = all.map((entry) => entry.chunk);
        const blob = new Blob(chunks, { type: mimeType });
        if (blob.size > 0) {
          setRecoverableTake({
            blob,
            mimeType,
            mode,
            timestamp: all[all.length - 1].savedAt,
            chunkCount: all.length,
          });
        }
      } else {
        setRecoverableTake(null);
      }
    } catch {
      setRecoverableTake(null);
    }
  }, []);

  useEffect(() => {
    checkRecovery();
  }, [checkRecovery]);

  const appendRecoveryChunk = useCallback(async (chunk, mimeType, mode) => {
    try {
      const db = await openDb();
      const tx = db.transaction(STORE_NAME, "readwrite");
      tx.objectStore(STORE_NAME).add({
        chunk,
        mimeType,
        mode,
        savedAt: new Date().toISOString(),
      });
    } catch {
      // Ignore IndexedDB quota errors
    }
  }, []);

  const clearRecovery = useCallback(async () => {
    try {
      const db = await openDb();
      const tx = db.transaction(STORE_NAME, "readwrite");
      tx.objectStore(STORE_NAME).clear();
      setRecoverableTake(null);
    } catch {
      setRecoverableTake(null);
    }
  }, []);

  return {
    recoverableTake,
    appendRecoveryChunk,
    clearRecovery,
    checkRecovery,
  };
}
