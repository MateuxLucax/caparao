#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

case "${1:-}" in
  record) mode=record ;;
  compare) mode=compare ;;
  *) echo "usage: scripts/screens.sh record|compare" >&2; exit 2 ;;
esac

if [ "$mode" = record ]; then rm -rf app/build/screens; fi
./gradlew --console=plain :app:testDebugUnitTest --rerun -Pscreens "-Proborazzi.test.$mode=true" --tests '*CaptureTest'
find app/build/screens -name '*.png' ! -name '*_compare.png' ! -name '*_actual.png' | sort
