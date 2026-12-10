#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

start=$(date +%s)
suite="${1:-all}"
RESOLUTION_FAILURE='was not found in any of the following sources|Could not find .*\.pom|Could not GET'

resolution_causes() {
  grep -E "$RESOLUTION_FAILURE|Could not (HEAD|resolve)|Received status code|Failed to get resource|Caused by:" "$1" | sed 's/^[[:space:]]*//' | sort -u | head -n 20
}

report_resolution_failure() {
  local log=$1 attempt=$2
  echo "Dependency resolution failed (attempt $attempt):" >&2
  resolution_causes "$log" >&2
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    {
      echo "### Dependency resolution failed (attempt $attempt)"
      if grep -qE "HTTP 429|status code 429" "$log"; then
        echo "A repository answered HTTP 429 Too Many Requests: it is rate limiting this runner."
      fi
      echo '```text'
      resolution_causes "$log"
      echo '```'
    } >> "$GITHUB_STEP_SUMMARY"
  fi
}

run_gradle() {
  if [ "${CI:-}" != true ]; then
    ./gradlew --console=plain "$@"
    return
  fi
  local log status attempt retry=()
  log=$(mktemp)
  for attempt in 1 2; do
    status=0
    ./gradlew --console=plain --stacktrace "${retry[@]}" "$@" 2>&1 | tee "$log" || status=$?
    [ "$status" -eq 0 ] && break
    grep -qE "$RESOLUTION_FAILURE" "$log" || break
    report_resolution_failure "$log" "$attempt"
    retry=(--info)
    sleep "${RESOLUTION_RETRY_DELAY:-60}"
  done
  rm -f "$log"
  return "$status"
}
run_scripts() { python3 -m unittest discover -s scripts/tests -p 'test_*.py'; }

case "$suite" in
  quick) run_gradle :app:jvmUnitTest :wearlink:test :model:test :brew:test ;;
  e2e) run_gradle :app:assembleDebug :app:assembleDebugAndroidTest ;;
  all)
    run_gradle :app:testDebugUnitTest :wear:testDebugUnitTest :wearlink:test :model:test :brew:test \
      :app:lintDebug :wear:lintDebug \
      :app:assembleDebug :wear:assembleDebug \
      :app:compileDebugAndroidTestKotlin :wear:compileDebugAndroidTestKotlin
    run_scripts
    ;;
  tests) run_gradle :app:testDebugUnitTest :wear:testDebugUnitTest :wearlink:test :model:test :brew:test ;;
  lint) run_gradle :app:lintDebug :wear:lintDebug ;;
  build)
    run_gradle :app:assembleDebug :wear:assembleDebug \
      :app:compileDebugAndroidTestKotlin :wear:compileDebugAndroidTestKotlin
    run_scripts
    ;;
  *) echo "usage: scripts/check.sh [quick|e2e|all|tests|lint|build]" >&2; exit 2 ;;
esac

if [ "$suite" = all ] && command -v gitleaks >/dev/null; then
  gitleaks git --no-banner --redact .
  gitleaks dir --no-banner --redact .
elif [ "$suite" = all ]; then
  echo "warning: gitleaks not installed (brew install gitleaks); secret scan skipped" >&2
fi

echo "check.sh passed in $(( $(date +%s) - start ))s"
