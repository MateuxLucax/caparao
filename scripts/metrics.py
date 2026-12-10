#!/usr/bin/env python3

from __future__ import annotations

import argparse
import importlib.util
import json
import re
import subprocess
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path
from statistics import median



def load_pr_lines():
    path = Path(__file__).resolve().parent / "ci" / "pr_lines.py"
    spec = importlib.util.spec_from_file_location("pr_lines", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


PR_LINES = load_pr_lines()
is_production = PR_LINES.is_production
layer_lines = PR_LINES.layer_lines
production_lines = PR_LINES.production_lines

TITLE = "Delivery metrics"
LARGE = 400
REVIEW_ALONE = 200
QUICK_MERGE = timedelta(seconds=60)
REWORK = timedelta(days=3)
PR_WINDOW = timedelta(days=28)
RED_WINDOW = timedelta(days=14)
NOT_MEASURED = "not measured yet"
UI_PATH = re.compile(r"^(app|wear)/src/main/(java/.*/ui/|res/(layout|drawable)[^/]*/|res/values[^/]*/strings\.xml$)")
PT_BR = re.compile(r"pt-?br|pt_br", re.IGNORECASE)
DARK = re.compile(r"\bdark\b|escuro", re.IGNORECASE)


def when(text: str) -> datetime:
    return datetime.fromisoformat(text.replace("Z", "+00:00"))


def percent(part: int, whole: int) -> str:
    return "n/a" if whole == 0 else f"{round(100 * part / whole)}% ({part} of {whole})"


def percentile(values: list[float], share: float) -> float:
    ordered = sorted(values)
    index = max(0, min(len(ordered) - 1, round(share * (len(ordered) - 1))))
    return ordered[index]


def labels(pr: dict) -> set[str]:
    return {label["name"] for label in pr.get("labels", [])}


def screenshots_section(body: str) -> str:
    match = re.search(r"(?ms)^##\s+Screenshots\s*$(.*?)(?=^##\s|\Z)", body or "")
    return match.group(1) if match else ""


def review(prs: list[dict]) -> dict[str, str]:
    merged = sorted((p for p in prs if p.get("baseRefName", "main") == "main"), key=lambda p: when(p["mergedAt"]))
    lines = {p["number"]: production_lines(p.get("files", [])) for p in merged}
    large = [p for p in merged if lines[p["number"]] > LARGE]
    unlabeled = [p for p in large if "large-ok" not in labels(p)]
    labeled = [p for p in merged if "large-ok" in labels(p)]
    quick = [
        current
        for previous, current in zip(merged, merged[1:])
        if lines[current["number"]] > REVIEW_ALONE and when(current["mergedAt"]) - when(previous["mergedAt"]) < QUICK_MERGE
    ]
    crossing = [p for p in merged if len(layer_lines(p.get("files", []))) > 1]
    total_lines = sum(lines.values())
    large_lines = sum(lines[p["number"]] for p in large)
    return {
        "large_unlabeled": percent(len(unlabeled), len(merged)),
        "large_lines": percent(large_lines, total_lines).split(" ")[0] if total_lines else "n/a",
        "large_ok": percent(len(labeled), len(merged)),
        "quick_merges": str(len(quick)),
        "crossing": percent(len(crossing), len(merged)),
        "rework": percent(len(reworked(merged)), len(merged)),
    }


def reworked(merged: list[dict]) -> list[dict]:
    found = []
    for i, pr in enumerate(merged):
        files = {f["path"] for f in pr.get("files", []) if is_production(f["path"])}
        start = when(pr["mergedAt"])
        for later in merged[i + 1 :]:
            if when(later["mergedAt"]) - start > REWORK:
                break
            if later.get("headRefName", "").startswith("fix/") and files & {f["path"] for f in later.get("files", [])}:
                found.append(pr)
                break
    return found


def false_reds(runs: list[dict]) -> dict[str, str]:
    green_shas = {r["headSha"] for r in runs if r.get("conclusion") == "success"}
    red = false = 0
    main_red = main_false = 0
    for run in runs:
        retried = max(0, int(run.get("attempt", 1)) - 1)
        failed_last = run.get("conclusion") == "failure"
        saved = retried if run.get("conclusion") == "success" else 0
        superseded = 1 if failed_last and run["headSha"] in green_shas else 0
        red += retried + (1 if failed_last else 0)
        false += saved + superseded
        if run.get("headBranch") == "main" and run.get("event") == "push":
            main_red += retried + (1 if failed_last else 0)
            main_false += saved + superseded
    return {"false_reds": percent(false, red), "main_false": f"{main_false} of {main_red} red on main"}


def screenshots(prs: list[dict]) -> dict[str, str]:
    ui = [p for p in prs if any(UI_PATH.match(f["path"]) for f in p.get("files", []))]
    ci = [p for p in ui if "CI screens:" in (p.get("body") or "")]
    both = [p for p in ui if PT_BR.search(screenshots_section(p.get("body") or "")) and DARK.search(screenshots_section(p.get("body") or ""))]
    return {"ci_screens": percent(len(ci), len(ui)), "pt_dark": percent(len(both), len(ui))}


def ci(runs: list[dict], jobs: dict[str, list[dict]]) -> dict[str, str]:
    finished = [r for r in runs if r.get("event") == "pull_request" and r.get("conclusion") in ("success", "failure")]
    minutes = [(when(r["updatedAt"]) - when(r["startedAt"])).total_seconds() / 60 for r in finished]
    runner = [
        sum((when(j["completed_at"]) - when(j["started_at"])).total_seconds() for j in run_jobs if j.get("completed_at") and j.get("started_at")) / 60
        for run_jobs in jobs.values()
    ]
    e2e = [j for run_jobs in jobs.values() for j in run_jobs if j["name"].startswith("e2e")]
    e2e_failed = [j for j in e2e if j.get("conclusion") == "failure"]
    return {
        "median": f"{median(minutes):.1f} min" if minutes else "n/a",
        "p90": f"{percentile(minutes, 0.9):.1f} min" if minutes else "n/a",
        "runner": f"{median(runner):.0f} min" if runner else "n/a",
        "e2e_failures": percent(len(e2e_failed), len(e2e)),
    }


def audit(releases: list[dict]) -> dict[str, str]:
    last = sorted(releases, key=lambda p: when(p["mergedAt"]), reverse=True)[:5]
    clean = [p for p in last if "## Audit" in (p.get("body") or "") and "⚠️" not in (p.get("body") or "")]
    return {"audited": f"{len(clean)} of the last {len(last)}"}


def report(data: dict, now: datetime) -> str:
    r = review(data["prs"])
    f = false_reds(data["runs"])
    s = screenshots(data["prs"])
    c = ci(data["runs"], data.get("jobs", {}))
    a = audit(data.get("releases", []))
    rows = [
        ("Review", "PRs over 400 production lines without large-ok", r["large_unlabeled"], "≤ 5%", f"fix/ PR on the same file within 3 days: {r['rework']}"),
        ("False reds", "red CI attempts later green on the same commit (14 days)", f["false_reds"], "< 10%", f["main_false"]),
        ("Screenshots", "UI PRs with CI screens", s["ci_screens"], "> 80%", f"UI PRs with pt-BR and dark: {s['pt_dark']}"),
        ("Local loop", "edit-to-green for a change in brew", NOT_MEASURED, "≤ 15 s", "full local suite: " + NOT_MEASURED),
        ("CI and E2E", "p90 PR duration in CI", c["p90"], "≤ 10 min", f"runner minutes per PR: {c['runner']}; e2e job failures: {c['e2e_failures']}"),
        ("Release audit", "releases with an audit table and no open gaps", a["audited"], "all", NOT_MEASURED),
    ]
    out = [
        f"Updated {now:%Y-%m-%d %H:%M} UTC by `scripts/metrics.py`. Pull requests merged in the last {PR_WINDOW.days} days.",
        "",
        "| Bottleneck | Main metric | Now | Target | Guard |",
        "| --- | --- | --- | --- | --- |",
        *[f"| {' | '.join(row)} |" for row in rows],
        "",
        "## Review",
        "",
        f"- Share of changed production lines in PRs over {LARGE} lines: {r['large_lines']}",
        f"- PRs with large-ok: {r['large_ok']}",
        f"- PRs over {REVIEW_ALONE} lines merged less than 60 s after the previous merge: {r['quick_merges']}",
        f"- PRs touching more than one layer: {r['crossing']}",
        f"- Median PR duration in CI: {c['median']}",
    ]
    return "\n".join(out) + "\n"


def gh(*args: str) -> str:
    return subprocess.run(["gh", *args], capture_output=True, text=True, check=True).stdout


def collect(now: datetime, job_sample: int) -> dict:
    since = (now - PR_WINDOW).date().isoformat()
    red_since = (now - RED_WINDOW).date().isoformat()
    prs = json.loads(gh("pr", "list", "--state", "merged", "--base", "main", "--search", f"merged:>={since}", "--limit", "300", "--json", "number,mergedAt,labels,files,body,baseRefName,headRefName"))
    releases = json.loads(gh("pr", "list", "--state", "merged", "--base", "release", "--limit", "5", "--json", "number,mergedAt,body"))
    runs = json.loads(gh("run", "list", "--workflow", "build.yml", "--created", f">={red_since}", "--limit", "500", "--json", "databaseId,attempt,conclusion,event,headSha,headBranch,startedAt,updatedAt"))
    sample = [r for r in runs if r.get("event") == "pull_request" and r.get("conclusion") in ("success", "failure")][:job_sample]
    jobs = {
        str(r["databaseId"]): json.loads(gh("api", f"repos/{{owner}}/{{repo}}/actions/runs/{r['databaseId']}/jobs", "--jq", ".jobs"))
        for r in sample
    }
    return {"prs": prs, "releases": releases, "runs": runs, "jobs": jobs}


def publish(body: str) -> None:
    found = json.loads(gh("issue", "list", "--state", "open", "--search", f'"{TITLE}" in:title', "--json", "number,title"))
    match = next((i for i in found if i["title"] == TITLE), None)
    if match is None:
        url = gh("issue", "create", "--title", TITLE, "--body", body).strip()
        gh("issue", "pin", url)
    else:
        gh("issue", "edit", str(match["number"]), "--body", body)


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description="Weekly delivery metrics.")
    parser.add_argument("--input", type=Path, help="read collected data from JSON instead of GitHub")
    parser.add_argument("--save", type=Path, help="write the collected data as JSON")
    parser.add_argument("--publish", action="store_true", help=f"update the pinned '{TITLE}' issue")
    parser.add_argument("--job-sample", type=int, default=40)
    args = parser.parse_args(argv)
    now = datetime.now(timezone.utc)
    data = json.loads(args.input.read_text(encoding="utf-8")) if args.input else collect(now, args.job_sample)
    if args.save:
        args.save.write_text(json.dumps(data), encoding="utf-8")
    body = report(data, now)
    if args.publish:
        publish(body)
    print(body, end="")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
