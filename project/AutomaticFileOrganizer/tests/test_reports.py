
import csv
import json
import tempfile
import unittest
from pathlib import Path

from organizer.reports import write_report


class ReportTests(unittest.TestCase):

    def test_creates_csv_and_json_reports(self):
        with tempfile.TemporaryDirectory() as temp:
            reports_dir = Path(temp) / "Reports"

            results = [
                {
                    "source": "input.txt",
                    "destination": "Output/Documents/input.txt",
                    "actual_destination": "Output/Documents/input.txt",
                    "mode": "category",
                    "operation": "copy",
                    "status": "success",
                    "message": "Completed"
                }
            ]

            csv_path, json_path = write_report(results, reports_dir)

            self.assertTrue(csv_path.exists())
            self.assertTrue(json_path.exists())

            with csv_path.open(
                "r", encoding="utf-8-sig", newline=""
            ) as file:
                rows = list(csv.DictReader(file))

            self.assertEqual(len(rows), 1)
            self.assertEqual(rows[0]["status"], "success")
            self.assertEqual(rows[0]["operation"], "copy")

            saved_json = json.loads(
                json_path.read_text(encoding="utf-8")
            )

            self.assertEqual(len(saved_json), 1)
            self.assertEqual(saved_json[0]["source"], "input.txt")
            self.assertEqual(saved_json[0]["status"], "success")


if __name__ == "__main__":
    unittest.main()
