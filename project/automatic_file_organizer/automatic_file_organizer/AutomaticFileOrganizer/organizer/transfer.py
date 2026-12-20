"""Safe copy/move operations for files and complete folders."""
import json
import shutil
from pathlib import Path


def unique_destination(destination):
    destination = Path(destination)

    if not destination.exists():
        return destination

    parent = destination.parent
    stem = destination.stem
    suffix = destination.suffix
    counter = 1

    while True:
        candidate = parent / f"{stem} ({counter}){suffix}"
        if not candidate.exists():
            return candidate
        counter += 1


def _inside(path, parent):
    try:
        path.relative_to(parent)
        return True
    except ValueError:
        return False


def execute_plan(plan, operation="copy"):
    if operation not in {"copy", "move"}:
        raise ValueError("operation must be 'copy' or 'move'.")

    results = []

    for item in plan:
        source = Path(item["source"]).expanduser().resolve()
        requested = Path(item["destination"]).expanduser().resolve()

        row = {
            **item,
            "operation": operation,
            "actual_destination": "",
            "status": "failed",
            "message": "",
        }

        try:
            if not source.exists():
                raise FileNotFoundError(f"Source does not exist: {source}")

            if source == requested:
                raise ValueError("Source and destination cannot be the same.")

            if source.is_dir() and _inside(requested, source):
                raise ValueError(
                    "A folder cannot be copied or moved into itself or its subfolders."
                )

            destination = unique_destination(requested)
            destination.parent.mkdir(parents=True, exist_ok=True)

            if source.is_dir():
                if operation == "copy":
                    shutil.copytree(source, destination)
                else:
                    shutil.move(str(source), str(destination))
            elif source.is_file():
                if operation == "copy":
                    shutil.copy2(source, destination)
                else:
                    shutil.move(str(source), str(destination))
            else:
                raise ValueError("Unsupported source type.")

            row["actual_destination"] = str(destination)
            row["destination"] = str(destination)
            row["status"] = "success"
            row["message"] = "Completed successfully"

        except Exception as exc:
            row["message"] = f"{type(exc).__name__}: {exc}"

        results.append(row)

    return results


def restore_from_report(report_path):
    """Restore successful MOVE operations without overwriting existing paths."""
    report_path = Path(report_path).expanduser().resolve()
    data = json.loads(report_path.read_text(encoding="utf-8"))

    results = []

    for row in data:
        if row.get("status") != "success" or row.get("operation") != "move":
            continue

        original = Path(row["source"]).expanduser().resolve()
        moved = Path(
            row.get("actual_destination") or row["destination"]
        ).expanduser().resolve()

        result = {
            "source": str(moved),
            "destination": str(original),
            "status": "failed",
            "message": "",
        }

        try:
            if not moved.exists():
                raise FileNotFoundError(f"Moved item is missing: {moved}")

            if original.exists():
                raise FileExistsError(
                    f"Original path already exists; refusing to overwrite: {original}"
                )

            original.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(moved), str(original))

            result["status"] = "success"
            result["message"] = "Restored successfully"

        except Exception as exc:
            result["message"] = f"{type(exc).__name__}: {exc}"

        results.append(result)

    return results