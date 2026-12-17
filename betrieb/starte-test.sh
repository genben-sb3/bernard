#!/usr/bin/env bash
# Startet die Testwelt (server-test, 127.0.0.1:25568, RCON 25578) mit dem frisch gebauten Plugin und wartet, bis sie bereit ist.
# Stoppen: node betrieb/rcon.mjs --test stop
set -euo pipefail
cd "$(dirname "$0")/.."
if ss -ltn | grep -q ':25568 '; then echo "Testwelt läuft schon"; exit 0; fi
cp plugin/build/libs/BernardServer-1.0.0.jar server-test/plugins/
(cd server-test && exec setsid nice -n 10 ../.tools/java/bin/java -Xmx1536M -jar ../server/paper.jar --nogui) > server-test/konsole.log 2>&1 < /dev/null &
betrieb/warte-auf-port.sh 25578 an 180   # RCON lauscht erst, wenn der Server fertig ist
echo "Testwelt bereit"
