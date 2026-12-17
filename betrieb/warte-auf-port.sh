#!/usr/bin/env bash
# Wartet, bis auf einem lokalen Port jemand lauscht (an), bzw. bis keiner mehr lauscht (aus).
# Aufruf: betrieb/warte-auf-port.sh <port> [an|aus] [sekunden, Standard 180]
# Über den Port statt über pgrep: ein pgrep-Muster trifft leicht die eigene Kommandozeile.
port=$1; wie=${2:-an}; frist=${3:-180}
for ((i = 0; i < frist; i++)); do
  if ss -ltn | grep -q ":$port "; then [ "$wie" = an ] && exit 0; else [ "$wie" = aus ] && exit 0; fi
  sleep 1
done
echo "Port $port nach $frist s immer noch nicht $wie" >&2; exit 1
