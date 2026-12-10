#!/usr/bin/env python3

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

TEMPLATE = Path(__file__).resolve().parents[2] / ".github" / "pull_request_template.md"
STATUSES = ("✅", "❌", "⏭️", "⏭")
CLOSING = re.compile(r"\b(close[sd]?|fix(e[sd])?|resolve[sd]?)\s+#\d+", re.IGNORECASE)
NOT_APPLICABLE = re.compile(r"\bN/A\b|\bNA\b")
LINK = re.compile(r"https?://\S+")
FENCE = re.compile(r"(?P<fence>```|~~~)[^\n]*\n(.*?)(?P=fence)", re.DOTALL)
CI_SCREENS = re.compile(r"CI screens:\s*https?://\S+", re.IGNORECASE)
UI_FILE = re.compile(r"/src/main/(.*/ui/|res/(layout|drawable)[^/]*/|res/values[^/]*/strings\.xml$)")
IMAGE = re.compile(r"!\[[^\]]*\]\([^)]+\)|<img\s[^>]*src=|<video\s|https://github\.com/user-attachments/", re.IGNORECASE)


def strip_comments(text: str) -> str:
    return re.sub(r"<!--.*?-->", "", text, flags=re.DOTALL)


def sections(body: str) -> dict[str, str]:
    found: dict[str, str] = {}
    current = None
    lines: list[str] = []
    fence: str | None = None
    for line in body.splitlines():
        stripped = line.lstrip()
        if fence is not None:
            if stripped.startswith(fence):
                fence = None
        elif stripped.startswith("```") or stripped.startswith("~~~"):
            fence = stripped[:3]
        heading = None if fence is not None else re.fullmatch(r"##\s+(.+?)\s*#*\s*", line)
        if heading:
            if current is not None:
                found[current] = "\n".join(lines).strip()
            current, lines = heading.group(1).strip(), []
        elif current is not None:
            lines.append(line)
    if current is not None:
        found[current] = "\n".join(lines).strip()
    return found


def template_sections(path: Path = TEMPLATE) -> list[str]:
    return list(sections(strip_comments(path.read_text(encoding="utf-8"))))


def table_rows(text: str) -> list[list[str]]:
    rows = []
    for line in text.splitlines():
        line = line.strip()
        if not line.startswith("|"):
            continue
        cells = [cell.strip() for cell in line.strip("|").split("|")]
        if all(re.fullmatch(r":?-+:?", cell) for cell in cells if cell):
            continue
        rows.append(cells)
    return rows[1:]


def touches_ui(files: list[str]) -> bool:
    return any(UI_FILE.search(name) for name in files)


def check(body: str, required: list[str] | None = None, files: list[str] | None = None) -> list[str]:
    required = template_sections() if required is None else required
    body = re.sub(r"(?m)^\s*Closes #<n>\s*$", "", strip_comments(body.replace("\r\n", "\n")))
    found = sections(body)
    problems = [f"Missing section: ## {name}" for name in required if name not in found]
    for name in required:
        if name in found and not found[name]:
            problems.append(f"Empty section: ## {name}")

    scenarios = table_rows(found.get("Test scenarios", ""))
    filled = [row for row in scenarios if len(row) >= 6 and all(row[1:5]) and row[3] != "1. …"]
    if found.get("Test scenarios") is not None and not filled:
        problems.append("## Test scenarios: fill at least one row (goal, preconditions, steps, expected result)")
    for row in filled:
        if not any(status in row[5] for status in STATUSES):
            problems.append(f"## Test scenarios: {row[0] or 'a row'} needs a status (✅, ❌ or ⏭️)")
        elif "⏭" in row[5] and len(re.sub(r"[⏭️\s]", "", row[5])) == 0:
            problems.append(f"## Test scenarios: {row[0] or 'a row'} is not run; say why")

    evidence = found.get("Evidence", "")
    blocks = [match.group(2) for match in FENCE.finditer(evidence)]
    outside = FENCE.sub("", evidence).strip()
    if "Evidence" in found and not any(block.strip() for block in blocks) and not LINK.search(outside):
        problems.append("## Evidence: paste command output in a code block, or link CI runs or logs")

    shots = found.get("Screenshots", "")
    if "Screenshots" in found:
        if touches_ui(files or []):
            manual = IMAGE.search(shots) and re.search(r"\bpt-BR\b", shots, re.IGNORECASE) and re.search(r"\bdark\b", shots, re.IGNORECASE)
            if not CI_SCREENS.search(shots) and not manual:
                problems.append(
                    "## Screenshots: this PR changes the UI; add \"CI screens: <link to the Screens comment>\", "
                    "or attach screens labeled with pt-BR and dark next to English and light"
                )
        elif not NOT_APPLICABLE.search(shots) and not IMAGE.search(shots):
            problems.append("## Screenshots: add before/after screens, or write N/A when nothing is visible")

    scope = found.get("Out of scope", "")
    if "Out of scope" in found and not re.sub(r"^[-*]\s*$", "", scope, flags=re.MULTILINE).strip():
        problems.append("## Out of scope: list what was left out, or write None")

    release_sync = os.environ.get("PR_BASE_REF") == "release" and os.environ.get("PR_HEAD_REF") == "main"
    if not CLOSING.search(body) and not release_sync:
        problems.append("Link the issue this PR closes: Closes #<n>")
    return problems


def main(argv: list[str]) -> int:
    body = Path(argv[1]).read_text(encoding="utf-8") if len(argv) > 1 else os.environ.get("PR_BODY", "")
    files = [name for name in os.environ.get("PR_FILES", "").splitlines() if name.strip()]
    problems = check(body, files=files)
    for problem in problems:
        print(problem)
    if problems:
        print("\nEdit the PR description to follow .github/pull_request_template.md; this check reruns on edit.")
        return 1
    print("PR description follows the template.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
