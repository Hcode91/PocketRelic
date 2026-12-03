#!/usr/bin/env bash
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
