#!/usr/bin/env bash
# Compiles and runs the unit tests on any JDK 17. Only the pure-Java
# classes are tested here; the Android screens need a phone.
set -euo pipefail
cd "$(dirname "$0")"
if [ -z "${JAVA_HOME:-}" ] && [ -d "../.android-toolchain/jdk" ]; then
  JAVA_HOME="../.android-toolchain/jdk"
fi
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
OUT="$(mktemp -d)"
"$JAVAC" -encoding UTF-8 -d "$OUT" \
  src/com/voicekhata/app/KhataParser.java \
  src/com/voicekhata/app/Entry.java \
  src/com/voicekhata/app/Money.java \
  src/com/voicekhata/app/Report.java \
  src/com/voicekhata/app/Backup.java \
  tests/KhataParserTest.java \
  tests/ReportBackupTest.java
"$JAVA" -cp "$OUT" KhataParserTest
"$JAVA" -cp "$OUT" ReportBackupTest
