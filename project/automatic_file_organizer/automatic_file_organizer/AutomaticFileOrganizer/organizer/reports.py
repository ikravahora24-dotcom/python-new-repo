"""Write operation results to CSV and JSON."""
import csv
import json
from datetime import datetime
from pathlib import Path

FIELDS = ["source", "destination", "actual_destination", "mode", "operation", "status", "message"]


def write_report(results, reports_dir):
    reports_dir = Path(reports_dir).expanduser().resolve()
    reports_dir.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    csv_path = reports_dir / f"organizer_report_{stamp}.csv"
    json_path = reports_dir / f"organizer_report_{stamp}.json"

    with csv_path.open("w", newline="", encoding="utf-8-sig") as handle:
        writer = csv.DictWriter(handle, fieldnames=FIELDS, extrasaction="ignore")
        writer.writeheader()
        writer.writerows(results)

    json_path.write_text(json.dumps(results, indent=2, ensure_ascii=False), encoding="utf-8")
    return csv_path, json_path
