#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

start=$(date +%s)
suite="${1:-all}"
run_gradle() { ./gradlew --console=plain "$@"; }
run_scripts() { python3 -m unittest discover -s scripts/tests -p 'test_*.py'; }

case "$suite" in
  all)
    run_gradle :app:testDebugUnitTest :wear:testDebugUnitTest :wearlink:test \
      :app:lintDebug :wear:lintDebug \
      :app:assembleDebug :wear:assembleDebug \
      :app:compileDebugAndroidTestKotlin :wear:compileDebugAndroidTestKotlin
    run_scripts
    ;;
  tests) run_gradle :app:testDebugUnitTest :wear:testDebugUnitTest :wearlink:test ;;
  lint) run_gradle :app:lintDebug :wear:lintDebug ;;
  build)
    run_gradle :app:assembleDebug :wear:assembleDebug \
      :app:compileDebugAndroidTestKotlin :wear:compileDebugAndroidTestKotlin
    run_scripts
    ;;
  *) echo "usage: scripts/check.sh [all|tests|lint|build]" >&2; exit 2 ;;
esac

if [ "$suite" = all ] && command -v gitleaks >/dev/null; then
  gitleaks git --no-banner --redact .
  gitleaks dir --no-banner --redact .
elif [ "$suite" = all ]; then
  echo "warning: gitleaks not installed (brew install gitleaks); secret scan skipped" >&2
fi

echo "check.sh passed in $(( $(date +%s) - start ))s"
