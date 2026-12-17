#!/usr/bin/env bash
# Baut das Plugin mit dem JDK 25 aus ~/.local/share/jdks (ohne gesetztes JAVA_HOME findet gradlew kein Java).
# Weitere Argumente gehen an gradlew, Standard: build -q
cd "$(dirname "$0")"
export JAVA_HOME=${JAVA_HOME:-$HOME/.local/share/jdks/jdk-25.0.5+8}
exec nice -n 10 ./gradlew "${@:-build}" -q --max-workers=2
