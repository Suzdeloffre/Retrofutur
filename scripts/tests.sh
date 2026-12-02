#!/usr/bin/env bash
# Runs all automatic tests of Retrofutur, then lists the manual acceptance scenarios.
# Usage: scripts/tests.sh [--build]
set -e
cd "$(dirname "$0")/.."

status=0
GRADLE_ARGS=(testDebugUnitTest)
[ "${1:-}" = "--build" ] && GRADLE_ARGS+=(assembleDebug)
./gradlew "${GRADLE_ARGS[@]}" --console=plain -q || status=$?

dir=app/build/test-results/testDebugUnitTest
tests=0; fail=0; skipped=0
for f in "$dir"/*.xml; do
  [ -e "$f" ] || continue
  head=$(grep -m1 '<testsuite ' "$f")
  t=$(sed -n 's/.* tests="\([0-9]*\)".*/\1/p' <<<"$head")
  s=$(sed -n 's/.* skipped="\([0-9]*\)".*/\1/p' <<<"$head")
  fl=$(sed -n 's/.* failures="\([0-9]*\)".*/\1/p' <<<"$head")
  e=$(sed -n 's/.* errors="\([0-9]*\)".*/\1/p' <<<"$head")
  tests=$((tests + t)); skipped=$((skipped + s)); fail=$((fail + fl + e))
done
echo
echo "=== Résumé : $((tests - fail - skipped)) réussis, $fail échoués, $skipped ignorés (sur $tests) ==="
echo
echo "=== Scénarios à vérifier à la main (docs/tests/ACCEPTATION.md) ==="
grep -E '^\| A-[0-9]+ ' docs/tests/ACCEPTATION.md | grep -E 'Manuel *\|?$' | awk -F'|' '{printf "  %s (%s) : %s\n", $2, $3, $4}' | sed 's/  */ /g'
[ "$status" -eq 0 ] && [ "$fail" -eq 0 ]
