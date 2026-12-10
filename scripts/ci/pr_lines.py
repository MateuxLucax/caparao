from __future__ import annotations

import re

PRODUCTION = (
    re.compile(r"^(app|wear|wearlink|baselineprofile|macrobenchmark)/src/(main|debug)/"),
    re.compile(r"^scripts/(?!tests/|fixtures/)"),
    re.compile(r"\.gradle\.kts$"),
    re.compile(r"^\.github/workflows/"),
)
EXCLUDED = (
    re.compile(r"/src/test/"),
    re.compile(r"/src/androidTest/"),
    re.compile(r"^app/schemas/"),
    re.compile(r"^app/src/release/generated/"),
    re.compile(r"/values-pt-rBR/"),
    re.compile(r"\.md$"),
    re.compile(r"^assets/"),
)
LAYERS = ("model", "data", "brew", "sync", "ui")
APP_LAYER = re.compile(r"^app/src/main/java/dev/mateux/caparao/(" + "|".join(LAYERS) + r")/")
WATCH = re.compile(r"^(wear|wearlink)/src/main/")


def is_production(path: str) -> bool:
    return any(p.search(path) for p in PRODUCTION) and not any(p.search(path) for p in EXCLUDED)


def changed(file: dict) -> int:
    return int(file.get("additions", 0)) + int(file.get("deletions", 0))


def production_lines(files: list[dict]) -> int:
    return sum(changed(f) for f in files if is_production(f["path"]))


def layer_of(path: str) -> str | None:
    match = APP_LAYER.match(path)
    if match:
        return match.group(1)
    if WATCH.match(path):
        return "watch"
    return None


def layer_lines(files: list[dict]) -> dict[str, int]:
    found: dict[str, int] = {}
    for f in files:
        layer = layer_of(f["path"])
        if layer is not None:
            found[layer] = found.get(layer, 0) + changed(f)
    return found
