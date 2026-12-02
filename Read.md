File 1: organizer.py - Main CodeThis is the only file with Python code. Copy full:python"""
Automatic File Organizer
Student: Ikra Salimbhai Vahora | SPU ID: 2024008408
Date Used: Modified Time (st_mtime)
"""
import argparse, shutil
import tkinter as tk
from tkinter import filedialog, messagebox
from pathlib import Path
from datetime import datetime

# 1. Categories by extension
CATEGORIES = {
    "Images": {".jpg", ".jpeg", ".png", ".gif", ".webp", ".svg", ".bmp"},
    "Documents": {".pdf", ".doc", ".docx", ".txt", ".xls", ".xlsx", ".ppt", ".pptx", ".csv"},
    "Videos": {".mp4", ".mkv", ".mov", ".avi", ".webm"},
    "Audio": {".mp3", ".wav", ".m4a", ".ogg"},
    "Archives": {".zip", ".rar", ".7z", ".tar", ".gz"},
    "Code": {".py", ".js", ".html", ".css", ".java", ".cpp", ".json"},
}

def get_category(f: Path):
    ext = f.suffix.lower()
    for cat, exts in CATEGORIES.items():
        if ext in exts:
            return cat
    return "Other"

def get_size_category(size):
    # Small < 1MB, Medium 1-100MB, Large > 100MB
    if size < 1024*1024: return "Small (<1MB)"
    if size < 100*1024*1024: return "Medium (1-100MB)"
    return "Large (>100MB)"

def get_date_folder(f: Path):
    # Uses MODIFIED time, not creation time
    return datetime.fromtimestamp(f.stat().st_mtime).strftime("%Y/%m-%B")

def safe_destination(dest: Path):
    # Never overwrite: notes.pdf -> notes (1).pdf
    if not dest.exists(): return dest
    i = 1
    while True:
        new = dest.with_name(f"{dest.stem} ({i}){dest.suffix}")
        if not new.exists(): return new
        i += 1

def build_plan(source: Path, rules, recursive=False):
    plan = []
    files = source.rglob("*") if recursive else source.iterdir()
    for f in files:
        if not f.is_file(): continue
        if "Organized" in f.parts: continue  # Never scan destination
        parts = []
        if "category" in rules: parts.append(get_category(f))
        if "size" in rules: parts.append(get_size_category(f.stat().st_size))
        if "date" in rules: parts.append(get_date_folder(f))
        dest = safe_destination(source / "Organized" / Path(*parts) / f.name)
        plan.append((f, dest))
    return plan

def run_organize(source, rules, apply=False, recursive=False):
    source = Path(source)
    plan = build_plan(source, rules, recursive)
    preview = "\n".join([f"{s.name} -> {d.relative_to(source)}" for s,d in plan])
    if not apply:
        return preview + "\n\n[DRY-RUN] No files moved."
    success, failed, logs = 0, 0, []
    for src, dst in plan:
        try:
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(src), str(dst))
            logs.append(f"SUCCESS: {src} -> {dst}"); success += 1
        except Exception as e:
            logs.append(f"FAILED: {src} - {e}"); failed += 1
    report = source / "Organized" / f"report_{datetime.now().strftime('%Y%m%d_%H%M%S')}.txt"
    report.parent.mkdir(parents=True, exist_ok=True)
    report.write_text("\n".join(logs), encoding="utf-8")
    return f"Done. Success: {success}, Failed: {failed}\nReport: {report}"

def launch_gui():
    root = tk.Tk(); root.title("Automatic File Organizer - Ikra Vahora"); root.geometry("600x500")
    folder_var = tk.StringVar()
    tk.Label(root, text="1. Choose Source Folder").pack(pady=5)
    tk.Entry(root, textvariable=folder_var, width=60).pack()
    tk.Button(root, text="Browse", command=lambda: folder_var.set(filedialog.askdirectory())).pack(pady=5)
    vars = {r: tk.BooleanVar(value=(r=="category")) for r in ["category","size","date"]}
    for r,v in vars.items(): tk.Checkbutton(root, text=r.capitalize(), variable=v).pack(anchor="w", padx=100)
    recursive_var = tk.BooleanVar()
    tk.Checkbutton(root, text="Include Subfolders", variable=recursive_var).pack(anchor="w", padx=100)
    text = tk.Text(root, height=15, width=70); text.pack(pady=10)
    def preview():
        rules = [k for k,v in vars.items() if v.get()]
        out = run_organize(folder_var.get(), rules, apply=False, recursive=recursive_var.get())
        text.delete("1.0", tk.END); text.insert(tk.END, out)
    def apply():
        if not messagebox.askyesno("Confirm", "Move files?"): return
        rules = [k for k,v in vars.items() if v.get()]
        out = run_organize(folder_var.get(), rules, apply=True, recursive=recursive_var.get())
        text.delete("1.0", tk.END); text.insert(tk.END, out)
    tk.Button(root, text="Preview (Dry-Run)", command=preview).pack()
    tk.Button(root, text="Organize", command=apply, bg="lightgreen").pack(pady=5)
    root.mainloop()

if __name__ == "__main__":
    import sys
    if "--gui" in sys.argv:
        launch_gui()
    else:
        p = argparse.ArgumentParser()
        p.add_argument("folder")
        p.add_argument("--rules", nargs="+", default=["category"], choices=["category","size","date"])
        p.add_argument("--recursive", action="store_true")
        p.add_argument("--apply", action="store_true")
        a = p.parse_args()
        print(run_organize(a.folder, a.rules, apply=a.apply, recursive=a.recursive))File 2: README.md - Documentationmarkdown# Automatic File Organizer
**Student:** Ikra Salimbhai Vahora | **SPU ID:** 2024008408

## What does it do?
Organizes files in a folder like Downloads into subfolders by Category, Size, or Date. Shows preview before moving.

## Requirements
Python 3.10+ | No extra libraries needed

## How to Install
```bash
py -m venv .venv
.\.venv\Scripts\Activate.ps1How to Runbash# GUI (for demo)
python organizer.py --gui

# CLI Preview (safe, no move)
python organizer.py test_files --rules category

# CLI Real Move
python organizer.py test_files --rules category --applyRulesCategory: Images, Documents, Videos, Audio, Archives, Code, Other (by extension)Size: Small <1MB, Medium 1-100MB, Large >100MBDate: Uses Modified Time, format Year/Month like 2026/11-NovemberSafetyDry-Run is default. Nothing moves without --apply + YES.Collision: Never overwrites. notes.pdf -> notes (1).pdfDestination Organized/ is never scanned.If file fails, it is recorded as FAILED and program continues.RestoreOpen Organized/report_YYYYMMDD_HHMMSS.txt. It has SUCCESS: old -> new path. Move file back manually.LimitationsDoes not scan subfolders unless --recursive / checkbox is enabled.javascript
### File 3: `requirements.txt`

```text
# No external packages needed
# Only Python standard library: pathlib, shutil, datetime, argparse, tkinterFile 4: .gitignoregitignore.venv/
__pycache__/
*.log
Organized/How To Run After Creating Filesbashpython organizer.py --guiThat's it. 4 files = full project complete.Want me to now give you 5 easy viva answers to explain this code line-by-line?
