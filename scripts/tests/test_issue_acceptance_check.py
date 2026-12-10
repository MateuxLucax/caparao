from __future__ import annotations

import importlib.util
import io
import os
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

REPO_ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location(
    "issue_acceptance_check", REPO_ROOT / "scripts" / "ci" / "issue-acceptance-check.py"
)
checker = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(checker)


def issue(heading: str, items: str) -> str:
    return f"## Context\n\nWhy.\n\n## {heading}\n\n{items}\n\n## Out of scope\n\n- [ ] not this\n"


class IssueAcceptanceCheckTest(unittest.TestCase):
    def test_all_three_headings_count(self):
        for heading in ("Acceptance", "Acceptance criteria", "Done when"):
            self.assertEqual(["- [ ] it works"], checker.acceptance_items(issue(heading, "- [ ] it works")), heading)

    def test_ticked_boxes_count(self):
        self.assertEqual(1, len(checker.acceptance_items(issue("Acceptance", "- [x] done"))))

    def test_plain_bullets_and_other_sections_do_not_count(self):
        self.assertEqual([], checker.acceptance_items(issue("Acceptance", "- it works")))

    def test_an_issue_without_the_section_fails(self):
        problems = checker.check("Closes #12", lambda number: "## Context\n\n- [ ] stray box\n")
        self.assertEqual(1, len(problems))
        self.assertIn("#12 has no acceptance checkboxes", problems[0])

    def test_every_closed_issue_is_checked(self):
        bodies = {3: issue("Acceptance", "- [ ] ok"), 4: issue("Acceptance", "nothing")}
        problems = checker.check("Fixes #3\nResolves #4\nRefs #5", bodies.__getitem__)
        self.assertEqual(["#4"], [problem.split()[0] for problem in problems])

    def test_closing_words_inside_comments_are_ignored(self):
        self.assertEqual([], checker.closed_issues("<!-- Closes #9 -->\nRefs #10"))

    def test_release_prs_are_exempt(self):
        with patch.dict(os.environ, {"PR_BASE_REF": "release", "PR_BODY": "Closes #1"}), redirect_stdout(io.StringIO()):
            self.assertEqual(0, checker.main([]))


if __name__ == "__main__":
    unittest.main()
