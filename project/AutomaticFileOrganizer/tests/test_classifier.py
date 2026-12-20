
import os
import tempfile
import unittest
from datetime import datetime
from pathlib import Path

from organizer.classifier import (
    category_for,
    extension_folder,
    size_folder,
    modified_date_folder,
    MIB,
)


class ClassifierTests(unittest.TestCase):

    def test_category_and_extension(self):
        self.assertEqual(category_for(Path("photo.JPG")), "Images")
        self.assertEqual(extension_folder(Path("code.py")), "PY")
        self.assertEqual(category_for(Path("mystery.zzz")), "Other")

    def test_size_classification(self):
        with tempfile.TemporaryDirectory() as temp:
            file_path = Path(temp) / "sample.bin"

            with file_path.open("wb") as file:
                file.truncate(10 * MIB - 1)
            self.assertEqual(size_folder(file_path), "Small")

            with file_path.open("wb") as file:
                file.truncate(10 * MIB)
            self.assertEqual(size_folder(file_path), "Medium")

            with file_path.open("wb") as file:
                file.truncate(100 * MIB - 1)
            self.assertEqual(size_folder(file_path), "Medium")

            with file_path.open("wb") as file:
                file.truncate(100 * MIB)
            self.assertEqual(size_folder(file_path), "Large")

    def test_modified_date_classification(self):
        with tempfile.TemporaryDirectory() as temp:
            file_path = Path(temp) / "sample.txt"
            file_path.write_text("test", encoding="utf-8")

            timestamp = 1767225600
            os.utime(file_path, (timestamp, timestamp))

            modified = datetime.fromtimestamp(timestamp)
            expected = (
                Path(str(modified.year))
                / f"{modified.month:02d}-{modified.strftime('%B')}"
            )

            self.assertEqual(modified_date_folder(file_path), expected)


if __name__ == "__main__":
    unittest.main()