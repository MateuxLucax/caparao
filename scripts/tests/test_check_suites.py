
import pathlib
import re
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[2]


class CheckSuitesTest(unittest.TestCase):
    def test_matrix_covers_all_gradle_tasks(self):
        script = (ROOT / "scripts/check.sh").read_text()
        workflow = (ROOT / ".github/workflows/build.yml").read_text()
        suites = re.search(r"suite: \[([^]]+)\]", workflow).group(1).replace(" ", "").split(",")
        branches = {
            name: body
            for name, body in re.findall(
                r"(?ms)^  (all|tests|lint|build)\)(.*?)(?=^  (?:all|tests|lint|build|\*)\)|\Z)",
                script,
            )
        }
        tasks = lambda branch: set(re.findall(r":[\w]+(?::[\w]+)+", branches[branch]))
        self.assertEqual({"tests", "lint", "build"}, set(suites))
        self.assertEqual(tasks("all"), set().union(*(tasks(suite) for suite in suites)))


class ConfigurationCacheTest(unittest.TestCase):
    def workflow(self, name: str) -> str:
        return (ROOT / ".github/workflows" / name).read_text()

    def test_every_check_and_e2e_gradle_setup_gets_the_encryption_key(self):
        for name in ("build.yml", "e2e.yml"):
            text = self.workflow(name)
            setups = re.findall(r"uses: gradle/actions/setup-gradle@.*\n((?:        .*\n)*)", text)
            self.assertTrue(setups, name)
            for block in setups:
                self.assertIn("cache-encryption-key: ${{ secrets.GRADLE_ENCRYPTION_KEY }}", block, name)

    def test_the_key_is_passed_explicitly_to_reused_workflows(self):
        for name in ("build.yml", "release-validation.yml"):
            text = self.workflow(name)
            self.assertNotIn("secrets: inherit", text)
            self.assertIn("GRADLE_ENCRYPTION_KEY: ${{ secrets.GRADLE_ENCRYPTION_KEY }}", text, name)

    def test_signing_never_uses_the_configuration_cache(self):
        text = self.workflow("release.yml")
        self.assertNotIn("cache-encryption-key", text)
        for line in re.findall(r"\./gradlew .*", text):
            self.assertIn("--no-configuration-cache", line)


if __name__ == "__main__":
    unittest.main()
