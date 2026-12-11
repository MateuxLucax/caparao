#!/usr/bin/env python3
from __future__ import annotations

import argparse
import json
import re
import shutil
import sys
from dataclasses import dataclass
from pathlib import Path

MARKER = "<!-- caparao-screens -->"
NAME = re.compile(r"^[a-z0-9][a-z0-9-]*$")
KINDS = ("changed", "added", "unchanged")


@dataclass(frozen=True)
class Screen:
    variant: str
    state: str
    kind: str
    diff: float | None = None

    @property
    def folder(self) -> str:
        return f"{self.variant}/{self.state}"


def collect(summary: dict, out: Path) -> list[Screen]:
    screens = []
    for result in summary["results"]:
        golden = Path(result["golden_file_path"])
        kind = result["type"]
        if kind not in KINDS:
            continue
        screen = Screen(golden.parent.name, golden.stem, kind, result.get("diff_percentage"))
        target = out / screen.folder
        target.mkdir(parents=True, exist_ok=True)
        actual = Path(result.get("actual_file_path") or golden)
        shutil.copyfile(actual if actual.exists() else golden, target / "new.png")
        if kind == "changed":
            shutil.copyfile(golden, target / "reference.png")
            shutil.copyfile(result["compare_file_path"], target / "diff.png")
        screens.append(screen)
    screens.sort(key=lambda s: (s.variant, s.state))
    (out / "manifest.json").write_text(json.dumps([s.__dict__ for s in screens], indent=1), encoding="utf-8")
    return screens


def load(manifest: list[dict]) -> list[Screen]:
    screens = []
    for entry in manifest:
        screen = Screen(str(entry["variant"]), str(entry["state"]), str(entry["kind"]), entry.get("diff"))
        if not NAME.match(screen.variant.lower()) or not NAME.match(screen.state) or screen.kind not in KINDS:
            raise ValueError(f"unexpected manifest entry: {entry!r}")
        if screen.diff is not None and not isinstance(screen.diff, (int, float)):
            raise ValueError(f"unexpected diff in {entry!r}")
        screens.append(screen)
    return screens


def render(screens: list[Screen], base_url: str, run_url: str) -> str:
    changed = [s for s in screens if s.kind == "changed"]
    added = [s for s in screens if s.kind == "added"]
    lines = [MARKER, "## Screens", ""]
    if not changed and not added:
        lines.append(f"No screen changed against `main` ({len(screens)} states compared).")
    else:
        lines.append(f"{len(changed)} changed and {len(added)} new of {len(screens)} states, compared with `main`.")
        for screen in changed:
            url = f"{base_url}/{screen.folder}"
            diff = f" · {screen.diff * 100:.2f}% of pixels" if screen.diff is not None else ""
            lines += [
                "",
                f"### {screen.variant} · {screen.state}{diff}",
                "",
                "| Reference | Diff | New |",
                "|---|---|---|",
                f'| <img src="{url}/reference.png" width="240"> | <img src="{url}/diff.png" width="240"> | <img src="{url}/new.png" width="240"> |',
            ]
        for screen in added:
            lines += ["", f"### {screen.variant} · {screen.state} (new)", "", f'<img src="{base_url}/{screen.folder}/new.png" width="240">']
    lines += ["", "<details><summary>All screens</summary>", ""]
    for variant in sorted({s.variant for s in screens}):
        lines += [f"**{variant}**", ""]
        lines += [f'<img src="{base_url}/{s.folder}/new.png" width="160" title="{s.state}">' for s in screens if s.variant == variant]
        lines.append("")
    lines += ["</details>", "", f"[Run]({run_url})", ""]
    return "\n".join(lines)


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    collect_cmd = commands.add_parser("collect")
    collect_cmd.add_argument("summary", type=Path)
    collect_cmd.add_argument("out", type=Path)
    render_cmd = commands.add_parser("render")
    render_cmd.add_argument("manifest", type=Path)
    render_cmd.add_argument("--base-url", required=True)
    render_cmd.add_argument("--run-url", required=True)
    args = parser.parse_args(argv)
    if args.command == "collect":
        screens = collect(json.loads(args.summary.read_text(encoding="utf-8")), args.out)
        print(f"{len(screens)} screens, {sum(s.kind != 'unchanged' for s in screens)} changed or new")
    else:
        print(render(load(json.loads(args.manifest.read_text(encoding="utf-8"))), args.base_url, args.run_url))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
