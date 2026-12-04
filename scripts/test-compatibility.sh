#!/usr/bin/env bash
# Compiles and runs the small set of host tests that need no libraries beyond the JDK
# (compatibility checks, crash-log filtering, the global log, game log support).
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
javac -d "$classes" app/src/main/java/com/hcode91/pocketrelic/{ApkCompatibility,NativeStartupChecks,CrashLogFilter,GlobalLogFile,GameSupportExport,GameLogProviderRule,TvLandscapeRule,ManifestPatcher,CompatibilityEvidence}.java tests/{ApkCompatibilityTest,NativeStartupChecksTest,CrashLogFilterTest,GlobalLogFileTest,GameSupportExportTest,GameLogProviderRuleTest}.java
java -cp "$classes" com.hcode91.pocketrelic.ApkCompatibilityTest
java -cp "$classes" com.hcode91.pocketrelic.NativeStartupChecksTest
java -cp "$classes" com.hcode91.pocketrelic.CrashLogFilterTest

java -cp "$classes" com.hcode91.pocketrelic.GlobalLogFileTest
java -cp "$classes" com.hcode91.pocketrelic.GameSupportExportTest
java -cp "$classes" com.hcode91.pocketrelic.GameLogProviderRuleTest
