from __future__ import annotations

import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts" / "screens.sh"


class ScreensScriptTest(unittest.TestCase):
    def test_an_unknown_mode_prints_usage(self):
        result = subprocess.run(["bash", str(SCRIPT), "draw"], capture_output=True, text=True)
        self.assertEqual(2, result.returncode)
        self.assertIn("usage: scripts/screens.sh record|compare", result.stderr)

    def test_it_runs_only_capture_tests_with_the_screens_property(self):
        text = SCRIPT.read_text()
        self.assertIn("-Pscreens", text)
        self.assertIn(":app:testDebugUnitTest --rerun", text)
        self.assertIn("--tests '*CaptureTest'", text)
        self.assertIn('"-Proborazzi.test.$mode=true"', text)

    def test_the_normal_unit_tests_leave_capture_tests_out(self):
        gradle = (ROOT / "app" / "build.gradle.kts").read_text()
        self.assertIn('if (!providers.gradleProperty("screens").isPresent) it.filter.excludeTestsMatching("*CaptureTest")', gradle)


if __name__ == "__main__":
    unittest.main()
