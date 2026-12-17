#!/usr/bin/env bash
# Startet Claude (Windy-Snow) dauerhaft im Hintergrund, unabhängig vom Terminal. Log: logs/claude.log
cd "$(dirname "$0")/.."
if pgrep -f "tsx src/[s]tart.ts" >/dev/null; then echo "Claude läuft schon"; exit 0; fi
mkdir -p logs
(exec setsid nice -n 10 npx tsx src/start.ts) >> logs/claude.log 2>&1 < /dev/null &
for i in $(seq 1 20); do tail -5 logs/claude.log | grep -q "Claude ist da" && { echo "Claude ist auf dem Server"; exit 0; }; sleep 2; done
echo "Start dauert ungewöhnlich lange oder ist fehlgeschlagen, siehe logs/claude.log"; tail -5 logs/claude.log
