#!/usr/bin/env bash
# Nimmt Claude (Windy-Snow) vom Server.
for p in $(pgrep -f "tsx src/[s]tart.ts"); do kill "$p"; done && echo "Claude gestoppt"
