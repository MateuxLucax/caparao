from __future__ import annotations

import re
import unittest
from pathlib import Path

SETTINGS = Path(__file__).resolve().parents[2] / "settings.gradle.kts"
MIRROR = 'maven("https://maven-central.storage-download.googleapis.com/maven2/")'


def blocks(text: str) -> dict[str, str]:
    found = {}
    for name in ("pluginManagement", "dependencyResolutionManagement"):
        start = text.index(name)
        depth, index = 0, text.index("{", start)
        for end in range(index, len(text)):
            depth += {"{": 1, "}": -1}.get(text[end], 0)
            if depth == 0:
                found[name] = text[index:end]
                break
    return found


class RepositoriesTest(unittest.TestCase):
    def test_the_maven_central_mirror_comes_before_maven_central(self):
        for name, block in blocks(SETTINGS.read_text(encoding="utf-8")).items():
            self.assertIn(MIRROR, block, name)
            self.assertLess(block.index(MIRROR), block.index("mavenCentral()"), name)

    def test_maven_central_stays_as_the_fallback(self):
        for name, block in blocks(SETTINGS.read_text(encoding="utf-8")).items():
            self.assertEqual(1, len(re.findall(r"\bmavenCentral\(\)", block)), name)


if __name__ == "__main__":
    unittest.main()
