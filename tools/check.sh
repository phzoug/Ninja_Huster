#!/bin/sh
# Runs the same checks as the JUnit adapter without Maven.
set -eu
cd "$(dirname "$0")/.."
mkdir -p target/check-classes
find src/main/java -name '*.java' > target/check-sources.txt
printf '%s\n' src/test/java/vn/benmu/IntegrationChecks.java src/test/java/vn/benmu/NavigationChecks.java src/test/java/vn/benmu/PolishChecks.java >> target/check-sources.txt
if command -v javac >/dev/null 2>&1; then
    javac -source 21 -target 21 -encoding UTF-8 -d target/check-classes @target/check-sources.txt
else
    java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -encoding UTF-8 -d target/check-classes @target/check-sources.txt
fi
java -Djava.awt.headless=true -cp target/check-classes:src/main/resources vn.benmu.IntegrationChecks target/verification
