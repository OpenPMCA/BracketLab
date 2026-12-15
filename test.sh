#!/bin/sh
# Host tests. Needs a JDK; the Android classes are replaced by the desktop ones in tests/desktop.
set -eu
cd "$(dirname "$0")"
out=build/test
rm -rf "$out" && mkdir -p "$out"
src=src/main/java/org/openpmca/bracketlab
javac -nowarn -d "$out" tests/desktop/android/graphics/*.java \
    $src/Ink.java $src/Bracket.java $src/Brackets.java tests/BracketLabTest.java
java -ea -Djava.awt.headless=true -cp "$out" org.openpmca.bracketlab.BracketLabTest
