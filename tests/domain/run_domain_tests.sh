#!/usr/bin/env bash
# Compiles the framework-free domain classes and their JUnit tests with plain javac.
# Useful when Maven Central is unreachable; "mvn verify" runs the same tests and more.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
JUNIT="${JUNIT_STANDALONE:-/usr/share/java/junit-platform-console-standalone.jar}"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
mapfile -t SOURCES < <(find "$ROOT"/services/*/src -path '*/domain/*.java')
javac -Xlint:all -d "$OUT" -cp "$JUNIT" "${SOURCES[@]}"
java -jar "$JUNIT" -cp "$OUT" --scan-classpath --disable-banner
