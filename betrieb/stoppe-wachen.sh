#!/usr/bin/env bash
# Zieht Lonedges Leibwache vom Server ab.
for p in $(pgrep -f "tsx src/[w]achen.ts"); do kill "$p"; done
for i in $(seq 1 20); do pgrep -f "tsx src/[w]achen.ts" >/dev/null || { echo "Wache abgezogen"; exit 0; }; sleep 1; done
pkill -9 -f "tsx src/[w]achen.ts"; echo "Wache abgezogen"
