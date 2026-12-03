# Automatic File Organizer
**Student:** Ikra Salimbhai Vahora | **SPU ID:** 2024008408
**Project Type:** Python Automation

A Python automation utility that organizes files from a selected folder into structured subfolders by file category, size range, or modified date. It runs a dry-run preview first, avoids overwriting existing files, and generates a report of moved files and errors.

## Features

### Core Features
- **Rule-based organization:** Sort by file extension category, file size range, or last modified date.
- **Dry-run preview first:** Displays planned source and destination paths before any file is moved.
- **Safe folder handling:** Skips subfolders by default unless enabled, and prevents moving destination folder inside itself.
- **Collision protection:** Automatically renames duplicate file names like `file (1).ext` instead of overwriting.
- **Action report:** Records successful moves and errors without stopping on a single error.

###  other New Features Added
- **1. Undo / Restore:** One-click Undo moves all files back to their original location using the last report file. No manual restore needed.
- **2. Summary Dashboard:** Before organizing, shows total files found, total size, and count per category. Example: `Found 25 files | Total 120.5 MB | Images: 10, Documents: 15`
- **3. Custom Categories (JSON):** User can add their own categories in `categories.json`. Example: `.fig` -> `Design`, `.blend` -> `3D`. Program loads custom categories first, then default categories.

## Requirements
- **Python:** Python 3.10 or higher
- **Dependencies:** Only Python standard library (`pathlib`, `shutil`, `datetime`, `argparse`, `tkinter`, `json`). No external packages, no `.env` needed.

## Installation
```powershell
cd C:\Users\ikrav\Documents\project_repo
py -m venv .venv
.\.venv\Scripts\Activate.ps1


## structure
Organized/
├── Documents/
│   └── 2026/11-November/notes.pdf
├── Images/photo.jpg
├── Design/app.fig
└── report_20261201_213000.txt


## power shell code
# GUI - Best for Demo
python organizer.py --gui

# CLI Preview - Safe, moves nothing
python organizer.py test_files --rules category

# CLI Real Move
python organizer.py test_files --rules category --apply

# CLI Undo Last Move
python organizer.py test_files --undo

