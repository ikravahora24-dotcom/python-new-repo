from pathlib import Path

file = Path("notes.txt")

# Create file if it doesn't exist
if not file.exists():
    file.write_text("This is a notes file.")

# Print information
print("File Name:", file.name)
print("File Size:", file.stat().st_size, "bytes")
print("File Extension:", file.suffix)