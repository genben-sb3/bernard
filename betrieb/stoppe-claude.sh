#!/usr/bin/env bash
# Nimmt Claude (Windy-Snow) vom Server und wartet, bis der Prozess wirklich beendet ist.
for p in $(pgrep -f "tsx src/[s]tart.ts"); do kill "$p"; done
for i in $(seq 1 30); do pgrep -f "tsx src/[s]tart.ts" >/dev/null || { echo "Claude gestoppt"; exit 0; }; sleep 1; done
echo "Claude reagiert nicht, beende hart"; pkill -9 -f "tsx src/[s]tart.ts"; echo "Claude gestoppt"
