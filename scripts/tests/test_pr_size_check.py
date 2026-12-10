from __future__ import annotations

import importlib.util
import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

REPO_ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("pr_size_check", REPO_ROOT / "scripts" / "ci" / "pr-size-check.py")
checker = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(checker)

CODE = "app/src/main/java/dev/mateux/caparao/brew/StepTracker.kt"


def lines(count: int, path: str = CODE) -> dict:
    return {"path": path, "additions": count, "deletions": 0}


class PrSizeCheckTest(unittest.TestCase):
    def test_400_lines_pass_and_401_fail(self):
        self.assertTrue(checker.evaluate([lines(400)], set())[0])
        ok, messages = checker.evaluate([lines(401)], set())
        self.assertFalse(ok)
        self.assertIn("Split this PR or add large-ok with a reason.", messages)

    def test_deletions_count_like_additions(self):
        self.assertFalse(checker.evaluate([{"path": CODE, "additions": 201, "deletions": 200}], set())[0])

    def test_tests_schemas_generated_translations_docs_and_assets_do_not_count(self):
        files = [
            lines(1000, "app/src/test/java/dev/mateux/caparao/brew/StepTrackerTest.kt"),
            lines(1000, "app/schemas/dev.mateux.caparao.data.local.BrewDatabase/10.json"),
            lines(1000, "app/src/release/generated/baselineProfiles/baseline-prof.txt"),
            lines(1000, "app/src/main/res/values-pt-rBR/strings.xml"),
            lines(1000, "README.md"),
            lines(1000, "assets/screens/home.png"),
            lines(10),
        ]
        self.assertTrue(checker.evaluate(files, set())[0])

    def test_large_ok_passes_with_a_warning(self):
        ok, messages = checker.evaluate([lines(900)], {"large-ok"})
        self.assertTrue(ok)
        self.assertTrue(messages[0].startswith("warning:"))

    def test_an_empty_pr_passes(self):
        ok, _ = checker.evaluate([], set())
        self.assertTrue(ok)
        self.assertIn("No production files changed.", checker.summary([], ["0 production lines"]))

    def test_labels_come_as_json_or_a_comma_list(self):
        self.assertEqual(checker.parse_labels('[{"name":"large-ok"},{"name":"infra"}]'), {"large-ok", "infra"})
        self.assertEqual(checker.parse_labels("large-ok, infra"), {"large-ok", "infra"})
        self.assertEqual(checker.parse_labels(""), set())

    def test_summary_lists_production_files_largest_first(self):
        report = checker.summary([lines(5, "scripts/check.sh"), lines(50), lines(9, "README.md")], ["ok"])
        self.assertLess(report.index(CODE), report.index("scripts/check.sh"))
        self.assertNotIn("README.md", report)

    def test_one_layer_gets_a_table_and_no_warning(self):
        report = checker.summary([lines(30)], ["ok"])
        self.assertIn("| brew | 30 |", report)
        self.assertNotIn("layers (", report)

    def test_several_layers_warn_in_layer_order_without_failing(self):
        files = [lines(10, "app/src/main/java/dev/mateux/caparao/ui/Home.kt"), lines(20), lines(5, "wear/src/main/java/W.kt")]
        report = checker.summary(files, ["ok"])
        self.assertIn("warning: this PR touches 3 layers (brew, ui, watch)", report)
        self.assertLess(report.index("| brew |"), report.index("| ui |"))
        self.assertTrue(checker.evaluate(files, set())[0])

    def test_no_layer_means_no_layer_table(self):
        self.assertNotIn("| Layer |", checker.summary([lines(5, "scripts/check.sh")], ["ok"]))

    def test_the_review_checklist_appears_over_200_lines(self):
        self.assertNotIn("Review checklist", checker.summary([lines(200)], ["ok"]))
        report = checker.summary([lines(201)], ["ok"])
        self.assertIn("Review checklist", report)
        self.assertEqual(5, report.count("- [ ] "))

    def test_main_writes_the_job_summary_and_fails_over_the_limit(self):
        with tempfile.TemporaryDirectory() as tmp:
            files = Path(tmp) / "files.json"
            files.write_text(json.dumps([lines(401)]))
            summary = Path(tmp) / "summary.md"
            out = io.StringIO()
            with patch.dict(os.environ, {"PR_LABELS": "[]", "GITHUB_STEP_SUMMARY": str(summary)}), redirect_stdout(out):
                self.assertEqual(checker.main([str(files)]), 1)
            self.assertIn("| `app/src/main/java/dev/mateux/caparao/brew/StepTracker.kt` | 401 |", summary.read_text())


if __name__ == "__main__":
    unittest.main()
