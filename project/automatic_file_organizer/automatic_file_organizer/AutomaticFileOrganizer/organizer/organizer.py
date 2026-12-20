"""Build destination plans without moving or copying files."""
from pathlib import Path
from .classifier import category_for, extension_folder, size_folder, modified_date_folder


def build_plan(files, source, output, mode="category"):
    source = Path(source).resolve()
    output = Path(output).resolve()
    if source == output:
        raise ValueError("Input and output folders must be different.")
    if mode not in {"category", "extension", "size", "date"}:
        raise ValueError(f"Unsupported organization mode: {mode}")

    plan = []
    for file_path in files:
        file_path = Path(file_path).resolve()
        if not file_path.is_file():
            continue
        if mode == "category":
            relative_folder = Path(category_for(file_path))
        elif mode == "extension":
            relative_folder = Path(extension_folder(file_path))
        elif mode == "size":
            relative_folder = Path(size_folder(file_path))
        else:
            relative_folder = modified_date_folder(file_path)

        plan.append({
            "source": str(file_path),
            "destination": str(output / relative_folder / file_path.name),
            "mode": mode,
            "status": "planned",
        })
    return plan
