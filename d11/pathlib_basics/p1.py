from pathlib import Path
backup_dir = Path("backup")
if not backup_dir.exists():
    backup_dir.mkdir()
    print("backup directory created")
else:
    print("backup directory already exists")
    