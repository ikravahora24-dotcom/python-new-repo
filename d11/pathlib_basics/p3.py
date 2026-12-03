from pathlib import Path

relative_path = Path("data/raw_data.txt")

print("Relative Path:")
print(relative_path)

print("\nAbsolute Path:")
print(relative_path.resolve())