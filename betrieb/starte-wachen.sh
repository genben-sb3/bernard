#!/usr/bin/env bash
# Startet Lonedges Leibwache (10 Bot-Spieler) dauerhaft im Hintergrund. Log: logs/wachen.log. Stoppen: betrieb/stoppe-wachen.sh
cd "$(dirname "$0")/.."
if pgrep -f "tsx src/[w]achen.ts" >/dev/null; then echo "Die Wache ist schon im Dienst"; exit 0; fi
mkdir -p logs
(exec setsid nice -n 10 npx tsx src/wachen.ts) >> logs/wachen.log 2>&1 < /dev/null &
echo "Wache rückt aus (alle 10 sind nach etwa einer Minute da), Log: logs/wachen.log"
