from __future__ import annotations

import importlib.util
import json
import sys
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
FIXTURES = REPO_ROOT / "scripts" / "tests" / "fixtures" / "release-audit"
SPEC = importlib.util.spec_from_file_location("release_audit", REPO_ROOT / "scripts" / "ci" / "release-audit.py")
audit = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = audit
SPEC.loader.exec_module(audit)


def load():
    prs = json.loads((FIXTURES / "prs.json").read_text(encoding="utf-8"))
    issues = {int(number): issue for number, issue in json.loads((FIXTURES / "issues.json").read_text(encoding="utf-8")).items()}
    return {row.number: row for row in audit.rows(prs, issues)}


class ReleaseAuditTest(unittest.TestCase):
    rows = load()

    def test_a_clean_pull_request_has_no_gaps(self):
        row = self.rows[1]
        self.assertEqual(("#101", "✅ 2/2", "✅"), (row.issues, row.acceptance, row.status))

    def test_a_pull_request_without_an_issue_is_a_gap(self):
        self.assertEqual("⚠️ none", self.rows[2].issues)
        self.assertEqual(["no issue"], self.rows[2].gaps)

    def test_acceptance_counts_ticked_boxes_under_every_heading(self):
        self.assertEqual("⚠️ 1/2", self.rows[3].acceptance)
        self.assertEqual("⚠️ 0/0", self.rows[4].acceptance)
        self.assertEqual("✅ 1/1", self.rows[12].acceptance)

    def test_skipped_scenarios_are_counted_but_not_a_gap(self):
        self.assertEqual("1", self.rows[5].skipped)
        self.assertEqual("—", self.rows[1].skipped)
        self.assertEqual([], self.rows[5].gaps)

    def test_ui_changes_need_both_locales_or_the_ci_link(self):
        self.assertEqual("⚠️ missing EN or pt-BR", self.rows[6].screens)
        self.assertEqual("✅ EN, pt-BR", self.rows[7].screens)
        self.assertEqual("✅ CI", self.rows[8].screens)
        self.assertEqual("—", self.rows[9].screens)
        self.assertEqual("—", self.rows[1].screens)

    def test_a_new_schema_needs_a_migration_test(self):
        self.assertEqual("⚠️ no MigrationsTest", self.rows[10].migration)
        self.assertEqual("✅ tested", self.rows[11].migration)
        self.assertEqual("—", self.rows[1].migration)

    def test_feature_issues_need_a_readme_pull_request_that_mentions_them(self):
        self.assertEqual("✅", self.rows[12].readme)
        self.assertEqual("⚠️ #113", self.rows[13].readme)
        self.assertEqual("—", self.rows[1].readme)

    def test_strings_changed_in_one_locale_are_a_gap(self):
        self.assertEqual("⚠️ app", self.rows[15].locale)
        self.assertEqual("—", self.rows[16].locale)

    def test_audit_ok_clears_the_row(self):
        row = self.rows[17]
        self.assertTrue(row.waived)
        self.assertEqual(["no issue"], row.gaps)
        self.assertEqual("✅ `audit-ok`", row.status)

    def test_render_escapes_titles_and_counts_open_gaps(self):
        table = audit.render(list(self.rows.values()))
        self.assertIn("#17 Waived \\| with pipe", table)
        self.assertEqual(len(self.rows) + 4, len(table.splitlines()))
        open_rows = [number for number, row in self.rows.items() if row.gaps and not row.waived]
        self.assertEqual([2, 3, 4, 6, 10, 13, 15], open_rows)
        self.assertTrue(table.endswith(f"⚠️ {len(open_rows)} pull request(s) with open gaps."))

    def test_strict_mode_fails_only_with_open_gaps(self):
        clean = [self.rows[1], self.rows[17]]
        self.assertEqual(0, audit.open_gaps(clean))
        self.assertTrue(audit.render(clean).endswith("✅ No open gaps."))


    def test_the_batch_is_the_merged_pull_requests_in_the_log(self):
        log = "Merge pull request #794 from o/ci/rate\nMerge pull request #791 from o/fix/x\nMerge branch 'main' into y\nMerge pull request #794 from o/again\n"
        self.assertEqual([791, 794], audit.batch(log))

    def test_the_release_scenario_passes_without_gaps(self):
        clean = [self.rows[1], self.rows[17]]
        self.assertEqual("✅ No open gaps in 2 pull request(s)", audit.scenario(clean))

    def test_the_release_scenario_fails_with_the_gap_count(self):
        self.assertEqual("❌ 1 pull request(s) with open gaps", audit.scenario([self.rows[1], self.rows[2]]))

    def test_the_release_scenario_status_passes_the_template_check(self):
        status = audit.scenario([self.rows[1], self.rows[2]])
        self.assertTrue(any(mark in status for mark in audit.TEMPLATE_CHECK.STATUSES))

    def test_the_batch_screens_link_each_ui_pull_request(self):
        prs = json.loads((FIXTURES / "prs.json").read_text(encoding="utf-8"))
        chosen = [pr for pr in prs if pr["number"] in (1, 7, 8, 9)]
        self.assertEqual(
            "- #7: screenshots in the pull request\n- #8: CI screens: https://github.com/example/pull/8#issuecomment-1",
            audit.batch_screens(chosen),
        )

    def test_a_batch_without_ui_pull_requests_has_no_screens(self):
        prs = json.loads((FIXTURES / "prs.json").read_text(encoding="utf-8"))
        self.assertEqual("N/A", audit.batch_screens([pr for pr in prs if pr["number"] in (1, 9)]))

    def test_the_batch_screens_pass_the_template_check(self):
        prs = json.loads((FIXTURES / "prs.json").read_text(encoding="utf-8"))
        shots = audit.batch_screens([pr for pr in prs if pr["number"] == 8])
        self.assertTrue(audit.TEMPLATE_CHECK.CI_SCREENS.search(shots))

    def test_an_empty_batch_has_no_gaps(self):
        self.assertEqual("✅ No open gaps in 0 pull request(s)", audit.scenario([]))

if __name__ == "__main__":
    unittest.main()
