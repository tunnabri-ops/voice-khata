#!/usr/bin/env bash
# Compiles and runs the parser unit tests on any JDK 17.
set -euo pipefail
cd "$(dirname "$0")"
if [ -z "${JAVA_HOME:-}" ] && [ -d "../.android-toolchain/jdk" ]; then
  JAVA_HOME="../.android-toolchain/jdk"
fi
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
OUT="$(mktemp -d)"
"$JAVAC" -encoding UTF-8 -d "$OUT" \
  src/com/voicekhata/app/KhataParser.java tests/KhataParserTest.java
"$JAVA" -cp "$OUT" KhataParserTest
