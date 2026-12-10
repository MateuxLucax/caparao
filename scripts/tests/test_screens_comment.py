from __future__ import annotations

import importlib.util
import json
import sys
import tempfile
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("screens_comment", REPO_ROOT / "scripts" / "ci" / "screens-comment.py")
screens = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = screens
SPEC.loader.exec_module(screens)

BASE = "https://raw.example/ci-screens/screens/pr-7/42"
RUN = "https://github.example/runs/42"


def summary(root: Path) -> dict:
    golden = root / "screens"
    outputs = root / "outputs"
    for path in ("en-light/home-ready.png", "en-light/filter-live.png", "pt-BR-dark/filter-live.png"):
        (golden / path).parent.mkdir(parents=True, exist_ok=True)
        (golden / path).write_bytes(b"golden " + path.encode())
    (outputs / "en-light").mkdir(parents=True)
    (outputs / "en-light/filter-live_actual.png").write_bytes(b"actual")
    (outputs / "en-light/filter-live_compare.png").write_bytes(b"compare")
    (outputs / "pt-BR-dark").mkdir(parents=True)
    (outputs / "pt-BR-dark/brews-list_actual.png").write_bytes(b"added")
    return {
        "summary": {"total": 4},
        "results": [
            {"golden_file_path": str(golden / "en-light/home-ready.png"), "type": "unchanged"},
            {
                "golden_file_path": str(golden / "en-light/filter-live.png"),
                "actual_file_path": str(outputs / "en-light/filter-live_actual.png"),
                "compare_file_path": str(outputs / "en-light/filter-live_compare.png"),
                "diff_percentage": 1.5,
                "type": "changed",
            },
            {"golden_file_path": str(golden / "pt-BR-dark/filter-live.png"), "type": "unchanged"},
            {
                "golden_file_path": str(golden / "pt-BR-dark/brews-list.png"),
                "actual_file_path": str(outputs / "pt-BR-dark/brews-list_actual.png"),
                "type": "added",
            },
        ],
    }


class CollectTest(unittest.TestCase):
    def test_changed_screens_keep_reference_diff_and_new(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out = root / "pr"
            result = screens.collect(summary(root), out)
            self.assertEqual(4, len(result))
            self.assertEqual(b"golden en-light/filter-live.png", (out / "en-light/filter-live/reference.png").read_bytes())
            self.assertEqual(b"compare", (out / "en-light/filter-live/diff.png").read_bytes())
            self.assertEqual(b"actual", (out / "en-light/filter-live/new.png").read_bytes())

    def test_unchanged_and_added_screens_keep_only_the_new_image(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out = root / "pr"
            screens.collect(summary(root), out)
            self.assertEqual(["new.png"], sorted(p.name for p in (out / "en-light/home-ready").iterdir()))
            self.assertEqual(b"added", (out / "pt-BR-dark/brews-list/new.png").read_bytes())

    def test_the_manifest_round_trips(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out = root / "pr"
            collected = screens.collect(summary(root), out)
            loaded = screens.load(json.loads((out / "manifest.json").read_text(encoding="utf-8")))
            self.assertEqual(collected, loaded)


class LoadTest(unittest.TestCase):
    def test_a_path_in_a_state_name_is_rejected(self):
        with self.assertRaises(ValueError):
            screens.load([{"variant": "en-light", "state": "../../x", "kind": "changed"}])

    def test_markup_in_a_variant_is_rejected(self):
        with self.assertRaises(ValueError):
            screens.load([{"variant": "<img src=x>", "state": "home", "kind": "unchanged"}])

    def test_an_unknown_kind_is_rejected(self):
        with self.assertRaises(ValueError):
            screens.load([{"variant": "en-light", "state": "home", "kind": "deleted"}])

    def test_a_non_numeric_diff_is_rejected(self):
        with self.assertRaises(ValueError):
            screens.load([{"variant": "en-light", "state": "home", "kind": "changed", "diff": "1<b>"}])


class RenderTest(unittest.TestCase):
    def test_the_comment_starts_with_the_marker_and_links_the_run(self):
        body = screens.render([screens.Screen("en-light", "home", "unchanged")], BASE, RUN)
        self.assertTrue(body.startswith(screens.MARKER))
        self.assertIn(f"[Run]({RUN})", body)

    def test_no_change_says_so(self):
        body = screens.render([screens.Screen("en-light", "home", "unchanged")], BASE, RUN)
        self.assertIn("No screen changed against `main` (1 states compared).", body)

    def test_a_changed_screen_shows_reference_diff_and_new(self):
        body = screens.render([screens.Screen("en-light", "filter-live", "changed", 0.015)], BASE, RUN)
        self.assertIn("### en-light · filter-live · 1.50% of pixels", body)
        for image in ("reference", "diff", "new"):
            self.assertIn(f"{BASE}/en-light/filter-live/{image}.png", body)

    def test_a_new_screen_is_listed_as_new(self):
        body = screens.render([screens.Screen("pt-BR-dark", "brews-list", "added")], BASE, RUN)
        self.assertIn("0 changed and 1 new of 1 states", body)
        self.assertIn("### pt-BR-dark · brews-list (new)", body)

    def test_every_screen_is_in_the_collapsed_gallery(self):
        shown = [screens.Screen("en-light", "home", "unchanged"), screens.Screen("pt-BR-dark", "home", "unchanged")]
        body = screens.render(shown, BASE, RUN)
        gallery = body.split("<details>", 1)[1]
        self.assertIn(f"{BASE}/en-light/home/new.png", gallery)
        self.assertIn(f"{BASE}/pt-BR-dark/home/new.png", gallery)


if __name__ == "__main__":
    unittest.main()
