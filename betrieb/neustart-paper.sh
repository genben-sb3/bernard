#!/usr/bin/env bash
# Startet nur den Paper-Spielserver neu (Eingänge und playit laufen weiter), z. B. nach einem neuen Plugin.
# Wartet, bis der alte Prozess wirklich weg ist: Beim Speichern lebt er noch, nachdem der Port schon zu ist,
# und starte-server.sh hielte ihn dann für „läuft schon“.
set -euo pipefail
cd "$(dirname "$0")/.."
ss -ltn | grep -q ':25577 ' && node betrieb/rcon.mjs stop >/dev/null
for i in $(seq 1 120); do pgrep -f "[-]Xmx[0-9]G -jar ../server/paper.jar" >/dev/null || break; sleep 1; done
if pgrep -f "[-]Xmx[0-9]G -jar ../server/paper.jar" >/dev/null; then echo "Paper beendet sich nicht" >&2; exit 1; fi
./betrieb/starte-server.sh > /dev/null
betrieb/warte-auf-port.sh 25577 an 240
echo "Spielserver läuft wieder"
