"""Entry point for the Automatic File Organizer."""
import argparse
from pathlib import Path

from organizer.core import scan_files, build_plan, execute_plan, write_report, restore_from_report
from organizer.gui import launch_gui


def run_cli(args):
    source = Path(args.input).expanduser().resolve()
    output = Path(args.output).expanduser().resolve()
    reports = Path(args.reports).expanduser().resolve()

    files = scan_files(source, output, recursive=args.recursive)
    plan = build_plan(files, source, output, mode=args.mode)

    print(f"\nInput folder : {source}")
    print(f"Output folder: {output}")
    print(f"Files found  : {len(files)}")
    print(f"Rule         : {args.mode}")
    print(f"Operation    : {args.operation}")
    print("\nPREVIEW")
    print("-" * 100)
    if not plan:
        print("No eligible files found.")
    for item in plan:
        print(f"{item['source']}  ->  {item['destination']}")

    if not args.execute:
        print("\nPreview only. Nothing has been changed.")
        print("Run again with --execute to apply this plan.")
        return

    if not args.yes:
        answer = input("\nApply these operations? Type YES to continue: ")
        if answer != "YES":
            print("Cancelled. No files were changed.")
            return

    results = execute_plan(plan, operation=args.operation)
    csv_path, json_path = write_report(results, reports)
    succeeded = sum(row["status"] == "success" for row in results)
    failed = len(results) - succeeded
    print(f"\nFinished. Successful: {succeeded}; Failed: {failed}")
    print(f"CSV report : {csv_path}")
    print(f"JSON report: {json_path}")


def main():
    parser = argparse.ArgumentParser(
        description="Scan, preview, and safely organize files into a separate output folder."
    )
    sub = parser.add_subparsers(dest="command")

    sub.add_parser("gui", help="Open the desktop application")

    run = sub.add_parser("run", help="Run the organizer from the command line")
    run.add_argument("--input", required=True, help="Source folder")
    run.add_argument("--output", required=True, help="Separate destination folder")
    run.add_argument("--reports", default="Reports", help="Report folder (default: Reports)")
    run.add_argument("--mode", choices=["category", "extension", "size", "date"], default="category")
    run.add_argument("--operation", choices=["copy", "move"], default="copy")
    run.add_argument("--recursive", action="store_true", help="Include files in subfolders")
    run.add_argument("--execute", action="store_true", help="Apply the plan; default is preview only")
    run.add_argument("--yes", action="store_true", help="Skip confirmation (use carefully)")

    restore = sub.add_parser("restore", help="Restore successful MOVE operations from a JSON report")
    restore.add_argument("--report", required=True, help="Path to a JSON report")

    args = parser.parse_args()
    if args.command in (None, "gui"):
        launch_gui()
    elif args.command == "run":
        run_cli(args)
    elif args.command == "restore":
        results = restore_from_report(Path(args.report).expanduser().resolve())
        print(f"Restore completed. Restored: {sum(r['status'] == 'success' for r in results)}")
        for row in results:
            if row["status"] != "success":
                print(f"Could not restore {row.get('destination')}: {row.get('message')}")


if __name__ == "__main__":
    main()
