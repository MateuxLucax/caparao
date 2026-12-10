from __future__ import annotations

import re
import unittest
from pathlib import Path

WORKFLOWS = Path(__file__).resolve().parents[2] / ".github" / "workflows"
RELEASE_SECRET = re.compile(r"secrets\.(SIGNING_[A-Z_]+|PLAY_[A-Z_]+)")
JOB = re.compile(r"^  ([A-Za-z0-9_-]+):\s*$")
ENVIRONMENT = re.compile(r"^    environment:\s*(\S+)")
RELEASE_JOBS = {("release.yml", "sign"), ("release.yml", "play")}


def jobs(path: Path) -> dict[str, list[str]]:
    found: dict[str, list[str]] = {}
    current = None
    in_jobs = False
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith("jobs:"):
            in_jobs = True
            continue
        if in_jobs and line and not line.startswith(" ") and not line.startswith("#"):
            in_jobs = False
        match = JOB.match(line) if in_jobs else None
        if match:
            current = match.group(1)
            found[current] = []
        elif in_jobs and current is not None:
            found[current].append(line)
    return found


def workflows() -> dict[tuple[str, str], list[str]]:
    return {(path.name, job): lines for path in sorted(WORKFLOWS.glob("*.yml")) for job, lines in jobs(path).items()}


def environment(lines: list[str]) -> str | None:
    for line in lines:
        match = ENVIRONMENT.match(line)
        if match:
            return match.group(1)
    return None


class ReleaseSecretsTest(unittest.TestCase):
    def test_only_the_sign_and_play_jobs_read_signing_and_play_secrets(self):
        readers = {key for key, lines in workflows().items() if any(RELEASE_SECRET.search(line) for line in lines)}
        self.assertEqual(RELEASE_JOBS, readers)

    def test_only_the_sign_and_play_jobs_use_the_release_environment(self):
        users = {key for key, lines in workflows().items() if environment(lines) == "release"}
        self.assertEqual(RELEASE_JOBS, users)

    def test_secrets_outside_a_job_are_found(self):
        self.assertIsNotNone(RELEASE_SECRET.search("key: ${{ secrets.SIGNING_KEY_PASSWORD }}"))
        self.assertIsNotNone(RELEASE_SECRET.search("json: ${{ secrets.PLAY_SERVICE_ACCOUNT_JSON }}"))
        self.assertIsNone(RELEASE_SECRET.search("id: ${{ secrets.RELEASE_APP_ID }}"))


if __name__ == "__main__":
    unittest.main()
