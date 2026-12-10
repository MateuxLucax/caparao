
import os
import pathlib
import re
import shutil
import subprocess
import tempfile
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[2]


class CheckSuitesTest(unittest.TestCase):
    def test_ci_runs_every_suite_in_one_job(self):
        script = (ROOT / "scripts/check.sh").read_text()
        workflow = (ROOT / ".github/workflows/build.yml").read_text()
        branches = {
            name: body
            for name, body in re.findall(
                r"(?ms)^  (all|tests|lint|build)\)(.*?)(?=^  (?:all|tests|lint|build|\*)\)|\Z)",
                script,
            )
        }
        tasks = lambda branch: set(re.findall(r":[\w]+(?::[\w]+)+", branches[branch]))
        self.assertIn("run: scripts/check.sh all", workflow)
        self.assertNotIn("matrix:", workflow)
        self.assertEqual(tasks("all"), tasks("tests") | tasks("lint") | tasks("build"))
        self.assertIn("run_scripts", branches["all"])


PLUGIN_NOT_FOUND = """* What went wrong:
Plugin [id: 'org.jetbrains.kotlin.plugin.serialization', version: '2.5.0', apply: false] was not found in any of the following sources:
- Plugin Repositories (could not resolve plugin artifact 'org.jetbrains.kotlin.plugin.serialization:org.jetbrains.kotlin.plugin.serialization.gradle.plugin:2.5.0')
Caused by: org.gradle.internal.resource.transport.http.HttpErrorStatusCodeException: Could not GET 'https://plugins.gradle.org/m2/x.pom'. Received status code 502 from server: Bad Gateway
"""
POM_NOT_FOUND = """* What went wrong:
Could not resolve all files for configuration ':app:debugRuntimeClasspath'.
> Could not find androidx.core:core:1.17.0.
  Required by: project :app
Could not find androidx.core-1.17.0.pom
"""
RATE_LIMITED = """* What went wrong:
Plugin [id: 'io.sentry.android.gradle', version: '6.28.0', apply: false] was not found in any of the following sources:
Failed to get resource: HEAD. [HTTP 429: https://repo.maven.apache.org/maven2/io/sentry/x.pom)]
"""
COMPILE_ERROR = "e: file:///app/src/main/java/A.kt:3:1 Unresolved reference 'x'.\n"


class ResolutionRetryTest(unittest.TestCase):
    def run_check(self, outputs: list[tuple[int, str]], ci: bool = True):
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            (root / "scripts").mkdir()
            shutil.copy(ROOT / "scripts/check.sh", root / "scripts/check.sh")
            for i, (status, text) in enumerate(outputs, start=1):
                (root / f"out{i}").write_text(text)
                (root / f"status{i}").write_text(str(status))
            (root / "gradlew").write_text(
                "#!/usr/bin/env bash\n"
                "n=$(( $(cat calls 2>/dev/null || echo 0) + 1 )); echo $n > calls; echo \"$@\" > args$n\n"
                "cat out$n; exit $(cat status$n)\n"
            )
            (root / "gradlew").chmod(0o755)
            summary = root / "summary.md"
            env = {k: v for k, v in os.environ.items() if k not in ("CI", "GITHUB_STEP_SUMMARY")}
            if ci:
                env.update(CI="true", GITHUB_STEP_SUMMARY=str(summary), RESOLUTION_RETRY_DELAY="0")
            result = subprocess.run(["bash", "scripts/check.sh", "lint"], cwd=root, env=env, capture_output=True, text=True)
            calls = int((root / "calls").read_text()) if (root / "calls").exists() else 0
            args = (root / "args1").read_text() if (root / "args1").exists() else ""
            self.retry_args = (root / "args2").read_text() if (root / "args2").exists() else ""
            return result, calls, args, summary.read_text() if summary.exists() else ""

    def test_a_missing_plugin_is_retried_once_and_its_cause_reported(self):
        result, calls, args, summary = self.run_check([(1, PLUGIN_NOT_FOUND), (0, "BUILD SUCCESSFUL")])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(calls, 2)
        self.assertIn("--stacktrace", args)
        self.assertIn("Received status code 502", summary)
        self.assertNotIn("--refresh-dependencies", args + self.retry_args)
        self.assertIn("--info", self.retry_args)
        self.assertNotIn("--info", args)

    def test_a_rate_limit_is_named_in_the_summary(self):
        result, calls, _, summary = self.run_check([(1, RATE_LIMITED), (0, "BUILD SUCCESSFUL")])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(calls, 2)
        self.assertIn("HTTP 429 Too Many Requests", summary)
        self.assertIn("Failed to get resource: HEAD. [HTTP 429", summary)

    def test_a_missing_pom_is_retried_once(self):
        result, calls, _, summary = self.run_check([(1, POM_NOT_FOUND), (0, "BUILD SUCCESSFUL")])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(calls, 2)
        self.assertIn("Could not find androidx.core-1.17.0.pom", summary)

    def test_a_second_resolution_failure_stays_red(self):
        result, calls, _, summary = self.run_check([(1, PLUGIN_NOT_FOUND), (1, PLUGIN_NOT_FOUND)])
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(calls, 2)
        self.assertIn("attempt 2", summary)

    def test_other_failures_are_never_retried(self):
        result, calls, _, summary = self.run_check([(1, COMPILE_ERROR), (0, "BUILD SUCCESSFUL")])
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(calls, 1)
        self.assertEqual(summary, "")

    def test_local_runs_do_not_retry_or_add_stacktrace(self):
        result, calls, args, _ = self.run_check([(1, PLUGIN_NOT_FOUND), (0, "BUILD SUCCESSFUL")], ci=False)
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(calls, 1)
        self.assertNotIn("--stacktrace", args)


class EmulatorPinTest(unittest.TestCase):
    def test_both_emulator_steps_use_the_pinned_build_and_guest_gpu(self):
        workflow = (ROOT / ".github/workflows/e2e.yml").read_text()
        self.assertEqual(2, workflow.count("emulator-build: ${{ env.EMULATOR_BUILD }}"))
        self.assertEqual(2, workflow.count("-gpu guest"))
        self.assertNotIn("swiftshader", workflow)
        self.assertEqual(2, workflow.count("key: avd-${{ runner.os }}-api-36-google-apis-x86_64-emu${{ env.EMULATOR_BUILD }}-v2"))


class RetryDelayTest(unittest.TestCase):
    def test_the_retry_waits_a_minute_by_default(self):
        self.assertIn('sleep "${RESOLUTION_RETRY_DELAY:-60}"', (ROOT / "scripts/check.sh").read_text())


class E2eBuildTest(unittest.TestCase):
    def test_the_e2e_build_retries_resolution_failures(self):
        workflow = (ROOT / ".github/workflows/e2e.yml").read_text()
        script = (ROOT / "scripts/check.sh").read_text()
        self.assertIn("scripts/check.sh e2e", workflow)
        self.assertIn("e2e) run_gradle :app:assembleDebug :app:assembleDebugAndroidTest", script)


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

class WorkflowLintTest(unittest.TestCase):
    def test_fast_requires_actionlint_and_zizmor(self):
        workflow = (ROOT / ".github/workflows/build.yml").read_text()
        self.assertIn("needs: [checks, workflow-lint]", workflow)
        self.assertIn('[ "$CHECKS" = success ] && [ "$WORKFLOW_LINT" = success ]', workflow)
        self.assertIn('sha256sum -c -', workflow)
        self.assertIn("zizmorcore/zizmor-action@1b4550e929643b8b26a62303c6bd64814271a4f1", workflow)
        self.assertIn("config: .github/zizmor.yml", workflow)
        self.assertTrue((ROOT / ".github/zizmor.yml").is_file())

class ModuleTestsTest(unittest.TestCase):
    def test_quick_tests_and_all_run_the_jvm_module_tests(self):
        script = (ROOT / "scripts/check.sh").read_text()
        for suite in ("quick)", "tests)", "all)"):
            body = script.split(f"  {suite}", 1)[1].split(";;", 1)[0]
            self.assertIn(":model:test :brew:test", body, suite)


if __name__ == "__main__":
    unittest.main()
