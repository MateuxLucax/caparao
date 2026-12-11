#!/usr/bin/env python3

from __future__ import annotations

import argparse
import importlib.util
import json
import re
import subprocess
import sys
from dataclasses import dataclass, field
from pathlib import Path

GAP = "⚠️"
OK = "✅"
NONE = "—"
WAIVER = "audit-ok"
UI_FILE = re.compile(r"/src/main/(?:(?:java|kotlin)/.*/ui/|res/layout[^/]*/|res/drawable[^/]*/|res/values[^/]*/strings\.xml$)")
CI_SCREENS = re.compile(r"CI screens:\s*(\S+)", re.IGNORECASE)
ENGLISH_MARK = re.compile(r"\bEN\b|\bEnglish\b")
PORTUGUESE_MARK = re.compile(r"\bpt-BR\b", re.IGNORECASE)
SKIPPED = ("⏭️", "⏭")
LOCALE_ROOTS = ("app/src/main/res", "wear/src/main/res")
MERGE = re.compile(r"^Merge pull request #(\d+) from ", re.MULTILINE)


def load_module(name: str):
    path = Path(__file__).resolve().parent / f"{name}.py"
    spec = importlib.util.spec_from_file_location(name.replace("-", "_"), path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


TEMPLATE_CHECK = load_module("pr-template-check")
ACCEPTANCE = load_module("issue-acceptance-check")


@dataclass
class Row:
    number: int
    title: str
    issues: str
    acceptance: str
    skipped: str
    screens: str
    migration: str
    readme: str
    locale: str
    waived: bool
    gaps: list[str] = field(default_factory=list)

    @property
    def status(self) -> str:
        if self.waived:
            return f"{OK} `{WAIVER}`"
        return OK if not self.gaps else f"{GAP} " + ", ".join(self.gaps)


def paths(pr: dict) -> list[str]:
    return [file["path"] for file in pr.get("files") or []]


def labels(item: dict) -> set[str]:
    return {label["name"] for label in item.get("labels") or []}


def closing_numbers(pr: dict) -> list[int]:
    return sorted({reference["number"] for reference in pr.get("closingIssuesReferences") or []})


def acceptance_column(numbers: list[int], issues: dict[int, dict]) -> tuple[str, bool]:
    items = [item for number in numbers for item in ACCEPTANCE.acceptance_items(issues.get(number, {}).get("body") or "")]
    ticked = sum(1 for item in items if re.match(r"^\s*[-*]\s+\[[xX]\]", item))
    if not items:
        return f"{GAP} 0/0", True
    return (f"{OK} {ticked}/{len(items)}", False) if ticked == len(items) else (f"{GAP} {ticked}/{len(items)}", True)


def skipped_column(body: str) -> str:
    scenarios = TEMPLATE_CHECK.sections(TEMPLATE_CHECK.strip_comments(body)).get("Test scenarios", "")
    count = sum(1 for row in TEMPLATE_CHECK.table_rows(scenarios) if row and any(mark in row[-1] for mark in SKIPPED))
    return str(count) if count else NONE


def screens_column(pr: dict) -> tuple[str, bool]:
    if not any(UI_FILE.search(path) for path in paths(pr)):
        return NONE, False
    shots = screenshots(pr)
    if CI_SCREENS.search(shots):
        return f"{OK} CI", False
    if ENGLISH_MARK.search(shots) and PORTUGUESE_MARK.search(shots):
        return f"{OK} EN, pt-BR", False
    return f"{GAP} missing EN or pt-BR", True


def screenshots(pr: dict) -> str:
    return TEMPLATE_CHECK.sections(TEMPLATE_CHECK.strip_comments(pr.get("body") or "")).get("Screenshots", "")


def batch_screens(prs: list[dict]) -> str:
    lines = []
    for pr in sorted(prs, key=lambda item: item["number"]):
        if not any(UI_FILE.search(path) for path in paths(pr)):
            continue
        link = CI_SCREENS.search(screenshots(pr))
        lines.append(f"- #{pr['number']}: CI screens: {link.group(1)}" if link else f"- #{pr['number']}: screenshots in the pull request")
    return "\n".join(lines) if lines else "N/A"


def migration_column(pr: dict) -> tuple[str, bool]:
    files = pr.get("files") or []
    schema = any(
        (file["path"].startswith("app/schemas/") and file.get("changeType") == "ADDED")
        or file["path"].endswith("/BrewDatabase.kt")
        for file in files
    )
    if not schema:
        return NONE, False
    if any(path.endswith("/MigrationsTest.kt") for path in paths(pr)):
        return f"{OK} tested", False
    return f"{GAP} no MigrationsTest", True


def documented_issues(prs: list[dict]) -> set[int]:
    found: set[int] = set()
    for pr in prs:
        if "README.md" in paths(pr):
            found |= {int(number) for number in re.findall(r"#(\d+)\b", pr.get("body") or "")}
            found |= set(closing_numbers(pr))
    return found


def readme_column(numbers: list[int], issues: dict[int, dict], documented: set[int]) -> tuple[str, bool]:
    features = [number for number in numbers if "feature" in labels(issues.get(number, {}))]
    if not features:
        return NONE, False
    missing = [number for number in features if number not in documented]
    if missing:
        return f"{GAP} " + ", ".join(f"#{number}" for number in missing), True
    return OK, False


def locale_column(pr: dict) -> tuple[str, bool]:
    changed = set(paths(pr))
    lonely = []
    for root in LOCALE_ROOTS:
        english = f"{root}/values/strings.xml" in changed
        portuguese = f"{root}/values-pt-rBR/strings.xml" in changed
        if english != portuguese:
            lonely.append(root.split("/")[0])
    if lonely:
        return f"{GAP} " + ", ".join(lonely), True
    return NONE, False


def rows(prs: list[dict], issues: dict[int, dict]) -> list[Row]:
    documented = documented_issues(prs)
    result = []
    for pr in sorted(prs, key=lambda item: item["number"]):
        numbers = closing_numbers(pr)
        gaps = []
        if not numbers:
            gaps.append("no issue")
        acceptance, gap = acceptance_column(numbers, issues) if numbers else (NONE, False)
        if gap:
            gaps.append("acceptance")
        screens, gap = screens_column(pr)
        if gap:
            gaps.append("screens")
        migration, gap = migration_column(pr)
        if gap:
            gaps.append("migration")
        readme, gap = readme_column(numbers, issues, documented)
        if gap:
            gaps.append("README")
        locale, gap = locale_column(pr)
        if gap:
            gaps.append("single locale")
        result.append(Row(
            number=pr["number"],
            title=pr.get("title") or "",
            issues=", ".join(f"#{number}" for number in numbers) if numbers else f"{GAP} none",
            acceptance=acceptance,
            skipped=skipped_column(pr.get("body") or ""),
            screens=screens,
            migration=migration,
            readme=readme,
            locale=locale,
            waived=WAIVER in labels(pr),
            gaps=gaps,
        ))
    return result


def open_gaps(found: list[Row]) -> int:
    return sum(1 for row in found if row.gaps and not row.waived)


def render(found: list[Row]) -> str:
    title = lambda text: text.replace("|", "\\|")
    lines = [
        "| PR | Issue | Acceptance | ⏭️ | Screens | Migration | README | Locale | Status |",
        "|----|-------|------------|----|---------|-----------|--------|--------|--------|",
    ]
    for row in found:
        lines.append(
            f"| #{row.number} {title(row.title)} | {row.issues} | {row.acceptance} | {row.skipped} | {row.screens} "
            f"| {row.migration} | {row.readme} | {row.locale} | {row.status} |"
        )
    gaps = open_gaps(found)
    lines.append("")
    lines.append(f"{OK} No open gaps." if not gaps else f"{GAP} {gaps} pull request(s) with open gaps.")
    return "\n".join(lines)


def batch(log: str) -> list[int]:
    return sorted({int(number) for number in MERGE.findall(log)})


def scenario(found: list[Row]) -> str:
    gaps = open_gaps(found)
    return f"{OK} No open gaps in {len(found)} pull request(s)" if not gaps else f"❌ {gaps} pull request(s) with open gaps"


def git_log(revisions: str) -> str:
    return subprocess.run(
        ["git", "log", "--merges", "--first-parent", "--format=%s", revisions], capture_output=True, text=True, check=True,
    ).stdout


def gh_json(*args: str):
    return json.loads(subprocess.run(["gh", *args], capture_output=True, text=True, check=True).stdout)


def fetch(numbers: list[int]) -> tuple[list[dict], dict[int, dict]]:
    prs = [
        gh_json("pr", "view", str(number), "--json", "number,title,body,files,labels,closingIssuesReferences")
        for number in numbers
    ]
    issues = {
        number: gh_json("issue", "view", str(number), "--json", "body,labels")
        for number in sorted({number for pr in prs for number in closing_numbers(pr)})
    }
    return prs, issues


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description="Audit the pull requests in a release batch.")
    parser.add_argument("prs", nargs="*", type=int)
    parser.add_argument("--git-range", help="audit the pull requests merged into this range, such as origin/release..HEAD")
    parser.add_argument("--scenario-out", type=Path, help="write the release scenario's status cell to this file")
    parser.add_argument("--screens-out", type=Path, help="write the batch's CI screens links to this file")
    parser.add_argument("--strict", action="store_true", help="exit 1 when a gap is open")
    args = parser.parse_args(argv[1:])
    numbers = sorted(set(args.prs) | set(batch(git_log(args.git_range)) if args.git_range else set()))
    if not numbers and not args.git_range:
        parser.error("give pull request numbers or --git-range")
    prs, issues = fetch(numbers) if numbers else ([], {})
    found = rows(prs, issues)
    print(render(found))
    if args.screens_out:
        args.screens_out.write_text(batch_screens(prs), encoding="utf-8")
    if args.scenario_out:
        args.scenario_out.write_text(scenario(found), encoding="utf-8")
    return 1 if args.strict and open_gaps(found) else 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
