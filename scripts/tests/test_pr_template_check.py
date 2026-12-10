from __future__ import annotations

import importlib.util
import os
import unittest
from pathlib import Path
from unittest.mock import patch

REPO_ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("pr_template_check", REPO_ROOT / "scripts" / "ci" / "pr-template-check.py")
checker = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(checker)

IMAGES = '| <img src="https://github.com/user-attachments/assets/a" /> | <img src="https://github.com/user-attachments/assets/b" /> |'
UI_FILES = ["app/src/main/java/dev/mateux/caparao/ui/home/HomeScreen.kt", "app/src/main/res/layout/widget_week.xml"]

FILLED = """## Objective

Show one clock on the French press steep screen.

## Description

The press art moves above the ring. Closes #302

## Test scenarios

<!-- One row per scenario. -->

| ID | Goal | Preconditions | Steps | Expected result | Status |
|----|------|---------------|-------|-----------------|--------|
| TS-01 | One clock | Steep running | 1. Reach the steep | Only the countdown | ✅ |

## Evidence

```text
check.sh passed in 203s
```

## Screenshots

| Before | After |
|--------|-------|
| <img src="https://github.com/user-attachments/assets/a" /> | <img src="https://github.com/user-attachments/assets/b" /> |

## Out of scope

- The deadline screen: unchanged by design.
"""


class PrTemplateCheckTest(unittest.TestCase):
    def test_filled_body_passes(self) -> None:
        self.assertEqual([], checker.check(FILLED))

    def test_untouched_template_fails_every_section(self) -> None:
        template = (REPO_ROOT / ".github" / "pull_request_template.md").read_text(encoding="utf-8")
        problems = checker.check(template)
        joined = "\n".join(problems)
        for name in ("Objective", "Description", "Test scenarios", "Evidence", "Screenshots", "Out of scope"):
            self.assertIn(name, joined)
        self.assertIn("Closes #<n>", joined)

    def test_free_text_body_fails(self) -> None:
        problems = checker.check("Moved the art.\n\nCloses #302")
        self.assertIn("Missing section: ## Screenshots", problems)

    def test_screenshots_accept_not_applicable(self) -> None:
        body = FILLED.replace('| <img src="https://github.com/user-attachments/assets/a" /> | <img src="https://github.com/user-attachments/assets/b" /> |', "| N/A | N/A |")
        self.assertEqual([], checker.check(body))

    def test_ui_pull_request_accepts_the_ci_screens_link(self) -> None:
        body = FILLED.replace(IMAGES, "CI screens: https://github.com/o/r/pull/1#issuecomment-2")
        self.assertEqual([], checker.check(body, files=UI_FILES))

    def test_ui_pull_request_accepts_images_labeled_pt_br_and_dark(self) -> None:
        body = FILLED.replace(IMAGES, IMAGES + "\n\nEN light | pt-BR dark")
        self.assertEqual([], checker.check(body, files=UI_FILES))

    def test_ui_pull_request_without_pt_br_or_dark_fails(self) -> None:
        for label in ("EN light | pt-BR light", "EN light | EN dark"):
            body = FILLED.replace(IMAGES, IMAGES + "\n\n" + label)
            self.assertTrue(any("changes the UI" in p for p in checker.check(body, files=UI_FILES)), label)

    def test_ui_pull_request_cannot_write_not_applicable(self) -> None:
        body = FILLED.replace(IMAGES, "| N/A | N/A |")
        self.assertTrue(any("changes the UI" in p for p in checker.check(body, files=UI_FILES)))

    def test_non_ui_pull_request_keeps_not_applicable(self) -> None:
        body = FILLED.replace(IMAGES, "| N/A | N/A |")
        self.assertEqual([], checker.check(body, files=["scripts/check.sh", "app/src/main/java/dev/mateux/caparao/data/Db.kt"]))

    def test_ui_paths(self) -> None:
        for name in UI_FILES + ["app/src/main/res/drawable-night/x.xml", "app/src/main/res/values-pt-rBR/strings.xml"]:
            self.assertTrue(checker.touches_ui([name]), name)
        for name in ("app/src/main/res/values/colors.xml", "app/src/test/java/dev/mateux/caparao/ui/screens/ScreensCaptureTest.kt"):
            self.assertFalse(checker.touches_ui([name]), name)

    def test_screenshots_need_an_image_or_not_applicable(self) -> None:
        body = FILLED.replace('| <img src="https://github.com/user-attachments/assets/a" /> | <img src="https://github.com/user-attachments/assets/b" /> |', "| | |")
        self.assertTrue(any("Screenshots" in p for p in checker.check(body)))

    def test_skipped_scenario_needs_a_reason(self) -> None:
        self.assertTrue(any("say why" in p for p in checker.check(FILLED.replace("| ✅ |", "| ⏭️ |"))))
        self.assertEqual([], checker.check(FILLED.replace("| ✅ |", "| ⏭️ needs a real Dot |")))

    def test_empty_evidence_block_fails(self) -> None:
        body = FILLED.replace("check.sh passed in 203s\n", "")
        self.assertTrue(any("Evidence" in p for p in checker.check(body)))

    def test_bare_out_of_scope_bullet_fails(self) -> None:
        body = FILLED.replace("- The deadline screen: unchanged by design.", "- ")
        self.assertTrue(any("Out of scope" in p for p in checker.check(body)))

    def test_closing_keyword_is_required(self) -> None:
        self.assertIn("Link the issue this PR closes: Closes #<n>", checker.check(FILLED.replace("Closes #302", "See #302")))

    def test_release_sync_pr_may_link_its_decision_without_closing_it(self) -> None:
        body = FILLED.replace("Closes #302", "See #362")
        with patch.dict(os.environ, {"PR_BASE_REF": "release", "PR_HEAD_REF": "main"}):
            self.assertEqual([], checker.check(body))

    def test_sections_come_from_the_template(self) -> None:
        self.assertEqual(
            ["Objective", "Description", "Test scenarios", "Evidence", "Screenshots", "Out of scope"],
            checker.template_sections(),
        )

    def test_template_prompts_for_the_closing_link(self) -> None:
        template = (REPO_ROOT / ".github" / "pull_request_template.md").read_text(encoding="utf-8")
        self.assertIn("Closes #<n>", template)

    def test_headings_inside_code_blocks_are_not_sections(self) -> None:
        for fence in ("```", "~~~"):
            body = (
                "## Objective\n\nAdd the check.\n\n## Evidence\n\n"
                f"{fence}\n## Screenshots\nN/A\n{fence}\n\n"
                "## Out of scope\n\n- none\n"
            )
            self.assertNotIn("Screenshots", checker.sections(body), fence)

    def test_not_applicable_is_case_sensitive(self) -> None:
        row = '| <img src="https://github.com/user-attachments/assets/a" /> | <img src="https://github.com/user-attachments/assets/b" /> |'
        self.assertTrue(any("Screenshots" in p for p in checker.check(FILLED.replace(row, "| na | na |"))))
        self.assertEqual([], checker.check(FILLED.replace(row, "| NA | NA |")))

    def test_evidence_needs_output_or_a_link(self) -> None:
        block = "```text\ncheck.sh passed in 203s\n```"
        self.assertTrue(any("Evidence" in p for p in checker.check(FILLED.replace(block, "TBD"))))
        self.assertEqual([], checker.check(FILLED.replace(block, "CI: https://github.com/MateuxLucax/caparao/actions/runs/1")))

    def test_tilde_evidence_block_counts(self) -> None:
        block = "```text\ncheck.sh passed in 203s\n```"
        self.assertEqual([], checker.check(FILLED.replace(block, "~~~text\ncheck.sh passed in 203s\n~~~")))

    def test_short_objective_passes(self) -> None:
        self.assertEqual([], checker.check(FILLED.replace("Show one clock on the French press steep screen.", "Fix typo.")))

    def test_comments_do_not_count_as_content(self) -> None:
        body = FILLED.replace("check.sh passed in 203s\n", "").replace("```text\n```", "<!-- logs here -->")
        self.assertTrue(any("Evidence" in p for p in checker.check(body)))


if __name__ == "__main__":
    unittest.main()
