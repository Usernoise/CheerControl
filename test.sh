#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
javac -d "$TMP" app/src/main/java/ru/cheerscroll/app/ScrollGate.java tests/ScrollGateTest.java
java -cp "$TMP" ScrollGateTest
javac -d "$TMP" app/src/main/java/ru/cheerscroll/app/Rules.java tests/RulesTest.java
java -cp "$TMP" ru.cheerscroll.app.RulesTest
javac -d "$TMP" app/src/main/java/ru/cheerscroll/app/JournalRows.java tests/JournalRowsTest.java
java -cp "$TMP" ru.cheerscroll.app.JournalRowsTest
