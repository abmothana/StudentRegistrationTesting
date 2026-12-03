#!/bin/sh
# IS 1476 Team 2 - D4. One command: compiles the unchanged application and runs the team suite.
# Results are printed and also written to results/ (JUnit XML).
cd "$(dirname "$0")" || exit 1
JAR=$(ls junit-platform-console-standalone*.jar 2>/dev/null | head -n 1)
[ -z "$JAR" ] && { echo "Put junit-platform-console-standalone-*.jar in this folder first."; exit 1; }
rm -rf out out-tests results && mkdir out out-tests results
javac -d out src/registration/*.java || exit 1
javac -cp "out:$JAR" -d out-tests tests/*.java || exit 1
java -jar "$JAR" --class-path "out:out-tests" --scan-class-path --details=tree --reports-dir=results
