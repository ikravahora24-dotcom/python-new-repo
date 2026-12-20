# Automatic File Organizer (CLI + GUI)

Student: Ikra Salimbhai Vahora  
SPU ID: 2024008408  
Project type: Python automation

## 1. What it does

The application scans files in a chosen input folder, classifies them, previews destination paths, and then copies or moves them into a separate output folder. It creates CSV and JSON reports.

It has:
- CLI (Command Prompt / PowerShell)
- GUI (Tkinter desktop window)
- File scanning (non-recursive by default; optional recursive scan)
- Organization by category, extension, size, or modified date
- Preview-first workflow
- Copy by default; move is optional
- Collision-safe names such as `photo (1).jpg`
- CSV and JSON operation reports
- Conservative restore support for successful MOVE operations

No external packages are required.

## 2. Folder layout

- `Input/`: original files to scan
- `Output/`: organized copies or moved files
- `Reports/`: operation reports
- `organizer/`: application modules
- `tests/`: automated tests

Keep Input and Output as separate folders. The program rejects identical paths and skips the output folder if it is located inside the input folder.

## 3. Setup

Install Python 3.10 or newer. Open a terminal in the project root:

```bash
python --version
python -m venv .venv
```

Windows CMD:
```bat
.venv\\Scripts\\activate
```

PowerShell:
```powershell
.\\.venv\\Scripts\\Activate.ps1
```

There are no third-party dependencies to install.

## 4. GUI

```bash
python main.py gui
```

Choose Input, Output and Reports folders. Choose an organization method and copy/move. Click **Scan & Preview**. Check the planned paths. Click **Confirm & Transfer** only when the preview is correct.

Running `python main.py` also opens the GUI.

## 5. CLI

Preview only (default; no files are changed):

```bash
python main.py run --input Input --output Output --mode category
```

Apply the plan after typing `YES`:

```bash
python main.py run --input Input --output Output --mode category --execute
```

Copy is the default. To move instead:

```bash
python main.py run --input Input --output Output --mode extension --operation move --execute
```

Include subfolders:

```bash
python main.py run --input Input --output Output --mode date --recursive
```

Choose a report folder:

```bash
python main.py run --input Input --output Output --mode size --reports Reports
```

## 6. Organization methods

### Category
Documents, Images, Audio, Videos, Programming, Spreadsheets, Presentations, Archives, Applications, and Other.

### Extension
Creates one folder per extension, e.g. `PDF`, `JPG`, `PY`. Files without an extension go into `NO_EXTENSION`.

### Size
Uses file size:
- Small: less than 10 MiB
- Medium: 10 MiB to less than 100 MiB
- Large: 100 MiB or larger

1 MiB = 1,048,576 bytes.

### Date
Uses the file's **last modified time** (`st_mtime`), not creation time. The output path is `YEAR/MM-Month`.

## 7. Safety and limitations

- Preview is the default. The CLI only changes files when `--execute` is supplied and the user confirms (unless `--yes` is supplied).
- GUI always previews and asks for confirmation.
- Copy is the default, so originals remain in Input.
- Move is optional and removes the original path after a successful move.
- Existing destination names are never overwritten. A numbered alternative name is chosen.
- Files that fail are recorded and the program continues with the next file.
- The default scan does not enter subfolders. Use recursive mode only when wanted.
- The output directory is excluded from scanning if it is inside Input.
- Permission errors are recorded in the report.
- Do not organize system folders or important application folders. Start with test copies of sample files.

## 8. Reports and restore

Every executed operation creates timestamped CSV and JSON reports in the Reports folder. Each row includes source, actual destination, mode, operation, status, and message.

Restore successful MOVE operations from a JSON report:

```bash
python main.py restore --report Reports/organizer_report_YYYYMMDD_HHMMSS.json
```

Restore refuses to overwrite an existing original path. It restores only successful MOVE records; it does not delete copies made by COPY operations.

## 9. Tests

Run from the project root:

```bash
python -m unittest discover -s tests -v
```

## 10. Example output

```text
Output/
├── Documents/
├── Images/
├── Programming/
├── Audio/
└── Other/
```
