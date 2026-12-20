"""File classification rules. All size boundaries use bytes."""
from datetime import datetime
from pathlib import Path

CATEGORY_EXTENSIONS = {
    "Documents": {".pdf", ".doc", ".docx", ".odt", ".rtf", ".txt", ".md"},
    "Images": {".jpg", ".jpeg", ".png", ".gif", ".bmp", ".svg", ".webp", ".tif", ".tiff"},
    "Audio": {".mp3", ".wav", ".aac", ".flac", ".ogg", ".m4a"},
    "Videos": {".mp4", ".mkv", ".mov", ".avi", ".wmv", ".webm"},
    "Programming": {".py", ".java", ".c", ".h", ".cpp", ".hpp", ".js", ".ts", ".html", ".css", ".php", ".sql"},
    "Spreadsheets": {".xls", ".xlsx", ".csv", ".ods"},
    "Presentations": {".ppt", ".pptx", ".odp"},
    "Archives": {".zip", ".rar", ".7z", ".tar", ".gz"},
    "Applications": {".exe", ".msi", ".apk", ".dmg"},
}

# Boundaries: small < 10 MiB; medium 10 MiB through < 100 MiB; large >= 100 MiB.
MIB = 1024 * 1024


def category_for(path):
    ext = path.suffix.lower()
    for category, extensions in CATEGORY_EXTENSIONS.items():
        if ext in extensions:
            return category
    return "Other"


def extension_folder(path):
    return path.suffix.lower().lstrip(".").upper() or "NO_EXTENSION"


def size_folder(path):
    size = path.stat().st_size
    if size < 10 * MIB:
        return "Small"
    if size < 100 * MIB:
        return "Medium"
    return "Large"


def modified_date_folder(path):
    modified = datetime.fromtimestamp(path.stat().st_mtime)
    return Path(str(modified.year)) / f"{modified.month:02d}-{modified.strftime('%B')}"
