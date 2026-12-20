
import json
import tempfile
import unittest
from pathlib import Path

from organizer.transfer import execute_plan, restore_from_report


class TransferTests(unittest.TestCase):

    def test_copy_does_not_overwrite(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            source = root / "input.txt"
            destination = root / "out" / "input.txt"

            source.write_text("original")
            destination.parent.mkdir()
            destination.write_text("already here")

            results = execute_plan(
                [{"source": str(source), "destination": str(destination)}],
                "copy"
            )

            self.assertEqual(results[0]["status"], "success")
            self.assertEqual(destination.read_text(), "already here")
            self.assertTrue((root / "out" / "input (1).txt").exists())
            self.assertTrue(source.exists())

    def test_move_removes_original_file(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            source = root / "input.txt"
            destination = root / "out" / "input.txt"

            source.write_text("move this file")

            results = execute_plan(
                [{"source": str(source), "destination": str(destination)}],
                "move"
            )

            self.assertEqual(results[0]["status"], "success")
            self.assertFalse(source.exists())
            self.assertTrue(destination.exists())
            self.assertEqual(destination.read_text(), "move this file")

    def test_continues_after_missing_source(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            missing = root / "missing.txt"
            valid = root / "valid.txt"
            destination = root / "out" / "valid.txt"

            valid.write_text("valid content")

            plan = [
                {
                    "source": str(missing),
                    "destination": str(root / "out" / "missing.txt")
                },
                {
                    "source": str(valid),
                    "destination": str(destination)
                }
            ]

            results = execute_plan(plan, "copy")

            self.assertEqual(len(results), 2)
            self.assertEqual(results[0]["status"], "failed")
            self.assertEqual(results[1]["status"], "success")
            self.assertTrue(destination.exists())

    def test_restore_successful_move(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            original = root / "input.txt"
            moved = root / "out" / "input.txt"
            report = root / "report.json"

            moved.parent.mkdir()
            moved.write_text("restore this file")

            report.write_text(
                json.dumps([
                    {
                        "source": str(original),
                        "destination": str(moved),
                        "actual_destination": str(moved),
                        "operation": "move",
                        "status": "success"
                    }
                ]),
                encoding="utf-8"
            )

            results = restore_from_report(report)

            self.assertEqual(results[0]["status"], "success")
            self.assertTrue(original.exists())
            self.assertFalse(moved.exists())
            self.assertEqual(original.read_text(), "restore this file")

    def test_restore_refuses_to_overwrite_original(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            original = root / "input.txt"
            moved = root / "out" / "input.txt"
            report = root / "report.json"

            original.write_text("keep this content")
            moved.parent.mkdir()
            moved.write_text("moved content")

            report.write_text(
                json.dumps([
                    {
                        "source": str(original),
                        "destination": str(moved),
                        "actual_destination": str(moved),
                        "operation": "move",
                        "status": "success"
                    }
                ]),
                encoding="utf-8"
            )

            results = restore_from_report(report)

            self.assertEqual(results[0]["status"], "failed")
            self.assertTrue(original.exists())
            self.assertTrue(moved.exists())
            self.assertEqual(original.read_text(), "keep this content")


if __name__ == "__main__":
    unittest.main()
