#!/usr/bin/env python3

from __future__ import annotations

import importlib.util
import os
import re
import subprocess
import sys
from pathlib import Path
from typing import Callable

HEADINGS = ("Acceptance", "Acceptance criteria", "Done when")
CLOSES = re.compile(r"\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s+#(\d+)", re.IGNORECASE)
CHECKBOX = re.compile(r"^\s*[-*]\s+\[[ xX]\]\s+\S.*$", re.MULTILINE)


def load_template_check():
    path = Path(__file__).resolve().parent / "pr-template-check.py"
    spec = importlib.util.spec_from_file_location("pr_template_check", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


TEMPLATE_CHECK = load_template_check()


def closed_issues(body: str) -> list[int]:
    text = TEMPLATE_CHECK.strip_comments(body)
    return sorted({int(number) for number in CLOSES.findall(text)})


def acceptance_items(body: str) -> list[str]:
    found = TEMPLATE_CHECK.sections(TEMPLATE_CHECK.strip_comments(body.replace("\r\n", "\n")))
    items: list[str] = []
    for heading in HEADINGS:
        items += [match.group(0).strip() for match in CHECKBOX.finditer(found.get(heading, ""))]
    return items


def check(pr_body: str, fetch: Callable[[int], str]) -> list[str]:
    problems = []
    for number in closed_issues(pr_body):
        issue = fetch(number)
        if not acceptance_items(issue):
            problems.append(
                f"#{number} has no acceptance checkboxes: add `## Acceptance` with `- [ ]` items "
                "(see .github/ISSUE_TEMPLATE/work.md)."
            )
    return problems


def fetch_issue(number: int) -> str:
    return subprocess.run(
        ["gh", "issue", "view", str(number), "--json", "body", "--jq", ".body"],
        capture_output=True, text=True, check=True,
    ).stdout


def main(argv: list[str]) -> int:
    if os.environ.get("PR_BASE_REF") == "release":
        print("Release PRs are exempt.")
        return 0
    problems = check(os.environ.get("PR_BODY", ""), fetch_issue)
    for problem in problems:
        print(problem)
    if problems:
        print("\nEdit the issue, then rerun this check or edit the PR description.")
        return 1
    print("Every closed issue has acceptance checkboxes.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
