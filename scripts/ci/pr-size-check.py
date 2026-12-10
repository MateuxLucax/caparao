#!/usr/bin/env python3

from __future__ import annotations

import importlib.util
import json
import os
import subprocess
import sys
from pathlib import Path

LIMIT = 400
LABEL = "large-ok"
REVIEW_FROM = 200
CHECKLIST = [
    "Every acceptance box in the closed issue is met.",
    "Tests cover the new behavior.",
    "No new import breaks LayerDependencyTest's model ← data ← brew ← sync ← ui order.",
    "Frozen items, the upload contract and the Room schema are untouched, or migrated and tested.",
    "Strings and screens exist in English and pt-BR.",
]
LAYER_ORDER = ["model", "data", "brew", "sync", "ui", "watch"]


def load_pr_lines():
    path = Path(__file__).resolve().parent / "pr_lines.py"
    spec = importlib.util.spec_from_file_location("pr_lines", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


PR_LINES = load_pr_lines()


def parse_labels(raw: str) -> set[str]:
    raw = raw.strip()
    if not raw:
        return set()
    if raw.startswith("["):
        return {item["name"] if isinstance(item, dict) else str(item) for item in json.loads(raw)}
    return {part.strip() for part in raw.split(",") if part.strip()}


def evaluate(files: list[dict], labels: set[str], limit: int = LIMIT) -> tuple[bool, list[str]]:
    lines = PR_LINES.production_lines(files)
    if lines <= limit:
        return True, [f"{lines} production lines, within the {limit}-line limit."]
    if LABEL in labels:
        return True, [f"warning: {lines} production lines, over the {limit}-line limit; passing because of {LABEL}."]
    return False, [f"{lines} production lines, over the {limit}-line limit.", f"Split this PR or add {LABEL} with a reason."]


def summary(files: list[dict], messages: list[str]) -> str:
    counted = sorted(
        ((f["path"], PR_LINES.changed(f)) for f in files if PR_LINES.is_production(f["path"])),
        key=lambda row: (-row[1], row[0]),
    )
    out = ["### PR size", "", *messages, ""]
    layers = PR_LINES.layer_lines(files)
    if layers:
        ordered = sorted(layers, key=lambda name: LAYER_ORDER.index(name) if name in LAYER_ORDER else len(LAYER_ORDER))
        if len(ordered) > 1:
            out += [f"warning: this PR touches {len(ordered)} layers ({', '.join(ordered)}); prefer one layer per PR.", ""]
        out += ["| Layer | Lines |", "| --- | ---: |", *[f"| {name} | {layers[name]} |" for name in ordered], ""]
    if PR_LINES.production_lines(files) > REVIEW_FROM:
        out += [
            f"#### Review checklist (over {REVIEW_FROM} production lines: merge alone, read the diff in layer order)",
            "",
            *[f"- [ ] {item}" for item in CHECKLIST],
            "",
        ]
    if counted:
        out += ["| Production file | Lines |", "| --- | ---: |", *[f"| `{path}` | {count} |" for path, count in counted]]
    else:
        out.append("No production files changed.")
    return "\n".join(out) + "\n"


def fetch_files(repo: str, number: str) -> list[dict]:
    output = subprocess.run(
        ["gh", "api", "--paginate", f"repos/{repo}/pulls/{number}/files", "--jq", ".[] | {path: .filename, additions, deletions}"],
        capture_output=True, text=True, check=True,
    ).stdout
    return [json.loads(line) for line in output.splitlines() if line.strip()]


def main(argv: list[str]) -> int:
    if argv:
        files = json.loads(Path(argv[0]).read_text(encoding="utf-8"))
    else:
        files = fetch_files(os.environ["GH_REPO"], os.environ["PR_NUMBER"])
    ok, messages = evaluate(files, parse_labels(os.environ.get("PR_LABELS", "")))
    report = summary(files, messages)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as handle:
            handle.write(report)
    print(report, end="")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
