#!/usr/bin/env bash
# Prüft das Plugin in der echten Testwelt: bauen, Testwelt frisch starten, sim/test-schneedorf.ts, Testwelt wieder stoppen.
# Dauert etwa eine Minute und braucht viel CPU, deshalb nicht im Pre-commit-Hook. Aufruf: npm run test:welt
set -uo pipefail
cd "$(dirname "$0")/.."
plugin/baue.sh || exit 1
stoppe() {
  ss -ltn | grep -q ':25578 ' && node betrieb/rcon.mjs --test stop >/dev/null 2>&1
  betrieb/warte-auf-port.sh 25568 aus 120 || pkill -f "[-]Xmx3072M -jar ../server/paper.jar"
}
# Eine laufende Testwelt hätte noch das alte Plugin geladen: immer neu starten
if ss -ltn | grep -q ':25568 '; then echo "Testwelt läuft schon, starte sie mit dem neuen Plugin neu"; stoppe; fi
trap stoppe EXIT   # auch bei Fehlern und Abbruch: kein Server bleibt im Hintergrund liegen
rm -f server-test/plugins/BernardServer/spawnspiele.yml   # Tagesstände (Geschenk, Parkour) zurück, sonst gilt der Test nur einmal am Tag
betrieb/starte-test.sh || exit 1
timeout 300 nice -n 10 npx tsx sim/test-schneedorf.ts
