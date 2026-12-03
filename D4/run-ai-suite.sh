#!/bin/sh
# Runs the AI-generated R1 suite (appendix for D7) on its own, against the same unchanged build.
cd "$(dirname "$0")" || exit 1
JAR=$(ls junit-platform-console-standalone*.jar 2>/dev/null | head -n 1)
rm -rf out out-ai results-ai && mkdir out out-ai results-ai
javac -d out src/registration/*.java || exit 1
javac -cp "out:$JAR" -d out-ai ai-generated/*.java || exit 1
java -jar "$JAR" --class-path "out:out-ai" --scan-class-path --details=tree --reports-dir=results-ai
