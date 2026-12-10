from __future__ import annotations

import importlib.util
import io
import json
import unittest
from contextlib import redirect_stdout
from datetime import datetime, timezone
from pathlib import Path
from unittest.mock import patch

REPO_ROOT = Path(__file__).resolve().parents[2]
FIXTURE = REPO_ROOT / "scripts" / "tests" / "fixtures" / "metrics" / "data.json"


def load(name: str, path: Path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


metrics = load("metrics", REPO_ROOT / "scripts" / "metrics.py")
pr_lines = load("pr_lines", REPO_ROOT / "scripts" / "ci" / "pr_lines.py")
DATA = json.loads(FIXTURE.read_text(encoding="utf-8"))
NOW = datetime(2026, 12, 10, 12, 0, tzinfo=timezone.utc)


class PrLinesTest(unittest.TestCase):
    def test_counts_production_code_scripts_gradle_and_workflows(self):
        for path in (
            "app/src/main/java/dev/mateux/caparao/ui/A.kt",
            "wear/src/debug/res/values/x.xml",
            "scripts/check.sh",
            "app/build.gradle.kts",
            ".github/workflows/build.yml",
        ):
            self.assertTrue(pr_lines.is_production(path), path)

    def test_ignores_tests_schemas_generated_translations_docs_and_assets(self):
        for path in (
            "app/src/test/java/A.kt",
            "app/src/androidTest/java/A.kt",
            "scripts/tests/test_x.py",
            "scripts/fixtures/x.json",
            "app/schemas/x/9.json",
            "app/src/release/generated/baselineProfiles/baseline-prof.txt",
            "app/src/main/res/values-pt-rBR/strings.xml",
            "README.md",
            "assets/screens/home.png",
        ):
            self.assertFalse(pr_lines.is_production(path), path)

    def test_production_lines_sum_additions_and_deletions(self):
        files = [{"path": "scripts/check.sh", "additions": 3, "deletions": 2}, {"path": "README.md", "additions": 50, "deletions": 0}]
        self.assertEqual(pr_lines.production_lines(files), 5)

    def test_layer_lines_group_app_layers_and_the_watch(self):
        files = [
            {"path": "app/src/main/java/dev/mateux/caparao/brew/A.kt", "additions": 4, "deletions": 1},
            {"path": "app/src/main/java/dev/mateux/caparao/ui/B.kt", "additions": 2, "deletions": 0},
            {"path": "wear/src/main/java/C.kt", "additions": 1, "deletions": 0},
            {"path": "app/src/main/java/dev/mateux/caparao/MainActivity.kt", "additions": 9, "deletions": 0},
        ]
        self.assertEqual(pr_lines.layer_lines(files), {"brew": 5, "ui": 2, "watch": 1})


class MetricsTest(unittest.TestCase):
    def test_review_counts_large_prs_quick_merges_layers_and_rework(self):
        found = metrics.review(DATA["prs"])
        self.assertEqual(found["large_unlabeled"], "25% (1 of 4)")
        self.assertEqual(found["large_ok"], "25% (1 of 4)")
        self.assertEqual(found["quick_merges"], "1")
        self.assertEqual(found["crossing"], "25% (1 of 4)")
        self.assertEqual(found["rework"], "25% (1 of 4)")

    def test_false_reds_count_retries_and_failures_fixed_by_a_rerun(self):
        found = metrics.false_reds(DATA["runs"])
        self.assertEqual(found["false_reds"], "67% (2 of 3)")
        self.assertEqual(found["main_false"], "0 of 1 red on main")

    def test_screenshots_count_ui_prs_with_ci_screens_and_both_variants(self):
        found = metrics.screenshots(DATA["prs"])
        self.assertEqual(found["ci_screens"], "50% (1 of 2)")
        self.assertEqual(found["pt_dark"], "50% (1 of 2)")

    def test_ci_reports_duration_runner_minutes_and_e2e_failures(self):
        found = metrics.ci(DATA["runs"], DATA["jobs"])
        self.assertEqual(found["median"], "10.0 min")
        self.assertEqual(found["p90"], "20.0 min")
        self.assertEqual(found["runner"], "15 min")
        self.assertEqual(found["e2e_failures"], "50% (1 of 2)")

    def test_audit_counts_release_prs_with_a_clean_table(self):
        self.assertEqual(metrics.audit(DATA["releases"])["audited"], "1 of the last 2")

    def test_report_marks_unmeasured_metrics_instead_of_failing(self):
        body = metrics.report({"prs": [], "runs": []}, NOW)
        self.assertIn("| Local loop |", body)
        self.assertIn("not measured yet", body)
        self.assertIn("n/a", body)

    def test_main_reads_saved_data_without_network(self):
        out = io.StringIO()
        with patch.object(metrics, "gh", side_effect=AssertionError("no network")), redirect_stdout(out):
            self.assertEqual(metrics.main(["--input", str(FIXTURE)]), 0)
        self.assertIn("| Review | PRs over 400 production lines without large-ok | 25% (1 of 4) |", out.getvalue())

    def test_publish_edits_the_existing_issue(self):
        calls = []

        def fake(*args):
            calls.append(args)
            return json.dumps([{"number": 9, "title": "Delivery metrics"}]) if args[:2] == ("issue", "list") else ""

        with patch.object(metrics, "gh", side_effect=fake):
            metrics.publish("body")
        self.assertEqual(calls[-1], ("issue", "edit", "9", "--body", "body"))

    def test_publish_creates_and_pins_the_issue_once(self):
        calls = []

        def fake(*args):
            calls.append(args)
            if args[:2] == ("issue", "list"):
                return "[]"
            return "https://github.com/o/r/issues/12\n" if args[:2] == ("issue", "create") else ""

        with patch.object(metrics, "gh", side_effect=fake):
            metrics.publish("body")
        self.assertEqual(calls[-1], ("issue", "pin", "https://github.com/o/r/issues/12"))


if __name__ == "__main__":
    unittest.main()
