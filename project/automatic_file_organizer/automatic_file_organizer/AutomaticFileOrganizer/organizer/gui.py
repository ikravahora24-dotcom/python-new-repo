"""Professional Tkinter interface for the Automatic File Organizer."""

from pathlib import Path
import os
import subprocess
import sys
import tkinter as tk
from tkinter import ttk, filedialog, messagebox

from .core import (
    scan_files,
    build_plan,
    execute_plan,
    write_report,
    restore_from_report,
)


def launch_gui():
    """Create and run the Automatic File Organizer desktop interface."""
    root = tk.Tk()
    root.title("Automatic File Organizer")
    root.geometry("1200x760")
    root.minsize(950, 620)
    root.configure(bg="#F3F5F9")

    project_dir = Path.cwd()
    source_var = tk.StringVar(value=str(project_dir / "Input"))
    output_var = tk.StringVar(value=str(project_dir / "Output"))
    reports_var = tk.StringVar(value=str(project_dir / "Reports"))
    mode_var = tk.StringVar(value="category")
    operation_var = tk.StringVar(value="copy")
    recursive_var = tk.BooleanVar(value=False)
    status_var = tk.StringVar(value="Ready. Select an input and output location to begin.")
    summary_var = tk.StringVar(value="No files scanned yet.")
    current_plan = []
    current_output = None

    # ---------- Theme and styles ----------
    style = ttk.Style(root)
    try:
        style.theme_use("clam")
    except tk.TclError:
        pass

    style.configure(
        "Treeview",
        background="#FFFFFF",
        fieldbackground="#FFFFFF",
        foreground="#263247",
        rowheight=30,
        borderwidth=0,
        font=("Segoe UI", 9),
    )
    style.configure(
        "Treeview.Heading",
        background="#E9EEF6",
        foreground="#263247",
        font=("Segoe UI", 9, "bold"),
        relief="flat",
    )
    style.map("Treeview", background=[("selected", "#DCE8FF")],
              foreground=[("selected", "#172B4D")])
    style.configure("TCombobox", padding=6)
    style.configure("TCheckbutton", background="#FFFFFF", foreground="#344054",
                    font=("Segoe UI", 9))
    style.configure("TRadiobutton", background="#FFFFFF", foreground="#344054",
                    font=("Segoe UI", 9))

    # ---------- Small helpers ----------
    def set_status(message):
        status_var.set(message)
        root.update_idletasks()

    def choose_folder(variable, title):
        selected = filedialog.askdirectory(title=title, mustexist=True)
        if selected:
            variable.set(selected)

    def choose_input_folder():
        choose_folder(source_var, "Select input folder")

    def choose_input_file():
        selected = filedialog.askopenfilename(title="Select an input file")
        if selected:
            source_var.set(selected)

    def choose_output_folder():
        selected = filedialog.askdirectory(title="Select output folder")
        if selected:
            output_var.set(selected)

    def choose_reports_folder():
        selected = filedialog.askdirectory(title="Select reports folder")
        if selected:
            reports_var.set(selected)

    def clear_preview():
        nonlocal current_plan
        current_plan = []
        for item in tree.get_children():
            tree.delete(item)
        summary_var.set("Preview cleared.")
        set_status("Ready.")

    def validate_locations(source_text, output_text):
        source = Path(source_text).expanduser().resolve()
        output = Path(output_text).expanduser().resolve()

        if not source.exists():
            raise FileNotFoundError(f"Input does not exist:\n{source}")
        if not (source.is_file() or source.is_dir()):
            raise ValueError("The selected input is not a file or folder.")
        if source == output:
            raise ValueError("Input and output locations must be different.")
        if source.is_dir():
            try:
                output.relative_to(source)
                raise ValueError("Choose an output folder outside the input folder.")
            except ValueError as exc:
                if str(exc) == "Choose an output folder outside the input folder.":
                    raise
        return source, output

    def scan_and_preview():
        nonlocal current_plan, current_output
        try:
            source, output = validate_locations(source_var.get(), output_var.get())
            set_status("Scanning files...")
            files = scan_files(
                source,
                output=output,
                recursive=recursive_var.get(),
            )
            if not files:
                current_plan = []
                current_output = output
                for item in tree.get_children():
                    tree.delete(item)
                summary_var.set("No files found. Check the selected folder and scan options.")
                set_status("Scan completed: no files found.")
                return

            current_plan = build_plan(
                files,
                source=source,
                output=output,
                mode=mode_var.get(),
            )
            current_output = output

            for item in tree.get_children():
                tree.delete(item)

            for index, row in enumerate(current_plan, start=1):
                src = Path(row["source"])
                dest = Path(row["destination"])
                tree.insert(
                    "",
                    "end",
                    values=(index, src.name, str(src), str(dest), "Planned"),
                )

            summary_var.set(
                f"Found {len(files)} file(s) • "
                f"Organization: {mode_var.get().title()} • "
                f"Operation: {operation_var.get().title()}"
            )
            set_status(f"Scan completed. {len(files)} file(s) ready for preview.")
        except Exception as exc:
            messagebox.showerror("Scan Error", str(exc), parent=root)
            set_status("Scan failed.")

    def confirm_and_transfer():
        nonlocal current_plan
        if not current_plan:
            messagebox.showwarning(
                "Nothing to transfer",
                "Please scan and preview files before transferring.",
                parent=root,
            )
            return

        operation = operation_var.get()
        answer = messagebox.askyesno(
            "Confirm Transfer",
            f"Are you sure you want to {operation} {len(current_plan)} file(s)?\n\n"
            "Review the preview before continuing.",
            parent=root,
        )
        if not answer:
            return

        try:
            set_status(f"{operation.title()}ing files...")
            results = execute_plan(current_plan, operation=operation)
            successful = sum(1 for item in results if item.get("status") == "success")
            failed = len(results) - successful

            report_message = ""
            try:
                csv_path, json_path = write_report(results, reports_var.get())
                report_message = (
                    f"\n\nReports saved:\n{csv_path}\n{json_path}"
                )
            except Exception as report_error:
                report_message = f"\n\nCould not save reports: {report_error}"

            for item in tree.get_children():
                tree.delete(item)

            for index, row in enumerate(results, start=1):
                tree.insert(
                    "",
                    "end",
                    values=(
                        index,
                        Path(row.get("source", "")).name,
                        row.get("source", ""),
                        row.get("actual_destination") or row.get("destination", ""),
                        row.get("status", "").title(),
                    ),
                    tags=(row.get("status", "failed"),),
                )

            tree.tag_configure("success", foreground="#16803C")
            tree.tag_configure("failed", foreground="#B42318")
            summary_var.set(
                f"Completed: {successful} successful • {failed} failed"
            )
            set_status("Transfer finished.")
            messagebox.showinfo(
                "Transfer Complete",
                f"Successful: {successful}\nFailed: {failed}{report_message}",
                parent=root,
            )
            current_plan = []
        except Exception as exc:
            messagebox.showerror("Transfer Error", str(exc), parent=root)
            set_status("Transfer failed.")

    def open_output_folder():
        folder_text = output_var.get().strip()
        if not folder_text:
            messagebox.showwarning("Output Folder", "Choose an output folder first.", parent=root)
            return

        folder = Path(folder_text).expanduser()
        try:
            folder.mkdir(parents=True, exist_ok=True)
            if os.name == "nt":
                os.startfile(str(folder))
            elif sys.platform == "darwin":
                subprocess.Popen(["open", str(folder)])
            else:
                subprocess.Popen(["xdg-open", str(folder)])
        except Exception as exc:
            messagebox.showerror("Open Folder Error", str(exc), parent=root)

    def restore_files():
        report_path = filedialog.askopenfilename(
            title="Select JSON report to restore",
            initialdir=reports_var.get(),
            filetypes=[("JSON reports", "*.json"), ("All files", "*.*")],
        )
        if not report_path:
            return

        answer = messagebox.askyesno(
            "Confirm Restore",
            "Restore successful MOVE operations listed in this report?",
            parent=root,
        )
        if not answer:
            return

        try:
            set_status("Restoring files...")
            results = restore_from_report(report_path)
            successful = sum(1 for item in results if item.get("status") == "success")
            failed = len(results) - successful

            for item in tree.get_children():
                tree.delete(item)

            for index, row in enumerate(results, start=1):
                tree.insert(
                    "",
                    "end",
                    values=(
                        index,
                        Path(row.get("source", "")).name,
                        row.get("source", ""),
                        row.get("destination", ""),
                        row.get("status", "").title(),
                    ),
                    tags=(row.get("status", "failed"),),
                )

            tree.tag_configure("success", foreground="#16803C")
            tree.tag_configure("failed", foreground="#B42318")
            summary_var.set(f"Restore: {successful} successful • {failed} failed")
            set_status("Restore completed.")
            messagebox.showinfo(
                "Restore Complete",
                f"Restored: {successful}\nFailed: {failed}",
                parent=root,
            )
        except Exception as exc:
            messagebox.showerror("Restore Error", str(exc), parent=root)
            set_status("Restore failed.")

    # ---------- Main layout ----------
    header = tk.Frame(root, bg="#172B4D", height=92)
    header.pack(fill="x")
    header.pack_propagate(False)

    tk.Label(
        header,
        text="Automatic File Organizer",
        bg="#172B4D",
        fg="#FFFFFF",
        font=("Segoe UI", 22, "bold"),
    ).pack(anchor="w", padx=28, pady=(17, 0))
    tk.Label(
        header,
        text="Scan, preview, organize, transfer and restore your files safely",
        bg="#172B4D",
        fg="#C9D6EA",
        font=("Segoe UI", 10),
    ).pack(anchor="w", padx=30, pady=(3, 0))

    body = tk.Frame(root, bg="#F3F5F9")
    body.pack(fill="both", expand=True, padx=22, pady=18)

    settings_card = tk.Frame(body, bg="#FFFFFF", highlightthickness=1,
                             highlightbackground="#E3E8F0")
    settings_card.pack(fill="x", pady=(0, 14))

    tk.Label(
        settings_card, text="Organization Settings", bg="#FFFFFF",
        fg="#172B4D", font=("Segoe UI", 12, "bold")
    ).grid(row=0, column=0, columnspan=4, sticky="w", padx=18, pady=(15, 10))

    def add_path_row(row, label_text, variable, browse_command, browse_text="Browse"):
        tk.Label(
            settings_card, text=label_text, bg="#FFFFFF", fg="#475467",
            font=("Segoe UI", 9, "bold")
        ).grid(row=row, column=0, sticky="w", padx=(18, 10), pady=6)
        entry = ttk.Entry(settings_card, textvariable=variable)
        entry.grid(row=row, column=1, sticky="ew", padx=4, pady=6, ipady=5)
        ttk.Button(settings_card, text=browse_text, command=browse_command).grid(
            row=row, column=2, sticky="ew", padx=(8, 18), pady=6
        )

    settings_card.columnconfigure(1, weight=1)
    add_path_row(1, "Input location", source_var, choose_input_folder, "Browse Folder")
    add_path_row(2, "Output location", output_var, choose_output_folder, "Browse Output")
    add_path_row(3, "Reports folder", reports_var, choose_reports_folder, "Browse Reports")

    ttk.Button(
        settings_card, text="Browse File", command=choose_input_file
    ).grid(row=1, column=3, sticky="ew", padx=(0, 18), pady=6)

    options = tk.Frame(settings_card, bg="#FFFFFF")
    options.grid(row=4, column=0, columnspan=4, sticky="ew", padx=18, pady=(8, 15))

    tk.Label(options, text="Organize by:", bg="#FFFFFF", fg="#475467",
             font=("Segoe UI", 9, "bold")).pack(side="left", padx=(0, 8))
    for value, label in (
        ("category", "Category"),
        ("extension", "Extension"),
        ("size", "File Size"),
        ("date", "Modified Date"),
    ):
        ttk.Radiobutton(options, text=label, variable=mode_var, value=value).pack(
            side="left", padx=5
        )

    tk.Frame(options, bg="#E4E7EC", width=1, height=22).pack(side="left", padx=12)
    tk.Label(options, text="Action:", bg="#FFFFFF", fg="#475467",
             font=("Segoe UI", 9, "bold")).pack(side="left", padx=(0, 8))
    ttk.Radiobutton(options, text="Copy", variable=operation_var, value="copy").pack(
        side="left", padx=5
    )
    ttk.Radiobutton(options, text="Move", variable=operation_var, value="move").pack(
        side="left", padx=5
    )
    ttk.Checkbutton(
        options, text="Include subfolders", variable=recursive_var
    ).pack(side="left", padx=(18, 0))

    button_bar = tk.Frame(body, bg="#F3F5F9")
    button_bar.pack(fill="x", pady=(0, 12))

    primary_button = tk.Button(
        button_bar, text="Scan & Preview", command=scan_and_preview,
        bg="#2563EB", fg="#FFFFFF", activebackground="#1D4ED8",
        activeforeground="#FFFFFF", relief="flat", padx=18, pady=10,
        font=("Segoe UI", 9, "bold"), cursor="hand2"
    )
    primary_button.pack(side="left", padx=(0, 8))

    tk.Button(
        button_bar, text="Confirm & Transfer", command=confirm_and_transfer,
        bg="#16803C", fg="#FFFFFF", activebackground="#126530",
        activeforeground="#FFFFFF", relief="flat", padx=18, pady=10,
        font=("Segoe UI", 9, "bold"), cursor="hand2"
    ).pack(side="left", padx=4)

    ttk.Button(
        button_bar, text="Open Output Folder", command=open_output_folder
    ).pack(side="left", padx=4, ipadx=7, ipady=5)
    ttk.Button(
        button_bar, text="Restore from Report", command=restore_files
    ).pack(side="left", padx=4, ipadx=7, ipady=5)
    ttk.Button(
        button_bar, text="Clear Preview", command=clear_preview
    ).pack(side="left", padx=4, ipadx=7, ipady=5)

    preview_card = tk.Frame(body, bg="#FFFFFF", highlightthickness=1,
                            highlightbackground="#E3E8F0")
    preview_card.pack(fill="both", expand=True)

    preview_heading = tk.Frame(preview_card, bg="#FFFFFF")
    preview_heading.pack(fill="x", padx=18, pady=(14, 5))
    tk.Label(
        preview_heading, text="File Preview & Operation Results",
        bg="#FFFFFF", fg="#172B4D", font=("Segoe UI", 12, "bold")
    ).pack(side="left")
    tk.Label(
        preview_heading, textvariable=summary_var,
        bg="#FFFFFF", fg="#667085", font=("Segoe UI", 9)
    ).pack(side="right")

    table_frame = tk.Frame(preview_card, bg="#FFFFFF")
    table_frame.pack(fill="both", expand=True, padx=18, pady=(8, 16))

    columns = ("number", "name", "source", "destination", "status")
    tree = ttk.Treeview(table_frame, columns=columns, show="headings")
    tree.heading("number", text="#")
    tree.heading("name", text="File Name")
    tree.heading("source", text="Source")
    tree.heading("destination", text="Destination")
    tree.heading("status", text="Status")
    tree.column("number", width=48, anchor="center", stretch=False)
    tree.column("name", width=180, minwidth=120)
    tree.column("source", width=330, minwidth=180)
    tree.column("destination", width=390, minwidth=180)
    tree.column("status", width=100, anchor="center", stretch=False)

    vertical_scroll = ttk.Scrollbar(table_frame, orient="vertical", command=tree.yview)
    horizontal_scroll = ttk.Scrollbar(table_frame, orient="horizontal", command=tree.xview)
    tree.configure(yscrollcommand=vertical_scroll.set, xscrollcommand=horizontal_scroll.set)

    tree.grid(row=0, column=0, sticky="nsew")
    vertical_scroll.grid(row=0, column=1, sticky="ns")
    horizontal_scroll.grid(row=1, column=0, sticky="ew")
    table_frame.rowconfigure(0, weight=1)
    table_frame.columnconfigure(0, weight=1)

    footer = tk.Frame(root, bg="#E9EEF6", height=34)
    footer.pack(fill="x", side="bottom")
    footer.pack_propagate(False)
    tk.Label(
        footer, textvariable=status_var, bg="#E9EEF6", fg="#475467",
        font=("Segoe UI", 9), anchor="w"
    ).pack(fill="both", padx=22)

    root.mainloop()


if __name__ == "__main__":
    launch_gui()
