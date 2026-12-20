"""Scan individual files or folders without modifying them."""
from pathlib import Path


def _is_inside(path, parent):
    """Return True when path is parent or is located inside parent."""
    try:
        path.relative_to(parent)
        return True
    except ValueError:
        return False


def scan_files(source, output=None, recursive=False):
    source = Path(source).expanduser().resolve()
    output = Path(output).expanduser().resolve() if output else None

    if not source.exists():
        raise FileNotFoundError(f"Input does not exist: {source}")

    if output is not None and source == output:
        raise ValueError("Input and output paths must be different.")

    # A selected individual file is a valid scan input.
    if source.is_file():
        if output and _is_inside(source, output):
            return []
        return [source]

    if not source.is_dir():
        raise ValueError(f"Input is not a file or folder: {source}")

    # Avoid scanning an output folder located inside the input folder.
    if output and _is_inside(output, source):
        if output == source:
            raise ValueError("Input and output folders must be different.")

    iterator = source.rglob("*") if recursive else source.iterdir()
    found = []

    for path in iterator:
        if not path.is_file():
            continue

        resolved = path.resolve()

        # Exclude the output folder and everything inside it.
        if output and _is_inside(resolved, output):
            continue

        found.append(resolved)

    return sorted(found, key=lambda item: str(item).lower())