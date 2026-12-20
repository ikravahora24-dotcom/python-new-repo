
import tempfile
import unittest
from pathlib import Path

from organizer.scanner import scan_files


class ScannerTests(unittest.TestCase):

    def test_scans_files_only_by_default(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "a.txt").write_text("hello")
            (root / "sub").mkdir()
            (root / "sub" / "b.txt").write_text("world")

            self.assertEqual(len(scan_files(root)), 1)
            self.assertEqual(len(scan_files(root, recursive=True)), 2)

    def test_excludes_output_folder_inside_source(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            output = root / "Output"

            (root / "input.txt").write_text("input")
            output.mkdir()
            (output / "old.txt").write_text("old")

            found = scan_files(root, output, recursive=True)

            self.assertEqual(
                [path.name for path in found],
                ["input.txt"]
            )

    def test_rejects_same_input_and_output(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)

            with self.assertRaises(ValueError):
                scan_files(root, root)

    def test_rejects_missing_input(self):
        with tempfile.TemporaryDirectory() as temp:
            missing = Path(temp) / "missing"

            with self.assertRaises(FileNotFoundError):
                scan_files(missing)


if __name__ == "__main__":
    unittest.main()
