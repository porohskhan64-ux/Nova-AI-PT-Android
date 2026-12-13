#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/com/porosh/novapt/Commands.java checks/CommandCheck.java app/src/main/java/com/porosh/novapt/AppNameMatcher.java checks/AppNameCheck.java app/src/main/java/com/porosh/novapt/WakeGate.java checks/WakeGateCheck.java
java -cp "$out" com.porosh.novapt.CommandCheck

java -cp "$out" com.porosh.novapt.AppNameCheck

java -cp "$out" com.porosh.novapt.WakeGateCheck
