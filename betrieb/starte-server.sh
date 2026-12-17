#!/usr/bin/env bash
# Startet den Spielserver mit seinen zwei Eingängen:
#   Spieler-Eingang  0.0.0.0:25570    Velocity, Online-Modus (Mojang prüft jedes Konto)
#   Bot-Eingang      127.0.0.1:25569  Velocity ohne Prüfung, nur von diesem PC (für Claude)
#   Paper-Server     127.0.0.1:25567  nimmt nur Verbindungen über die beiden Eingänge an
set -euo pipefail
cd "$(dirname "$0")/.."
JAVA=.tools/java/bin/java
laeuft() { pgrep -f -- "$1" >/dev/null || return 1; }
if ! laeuft "[-]Xmx[0-9]G -jar ../server/paper.jar"; then
  # Umleitungen am ganzen Unterprozess, sonst hält er die Ausgabe dieses Skripts offen und es kehrt nicht zurück
  (cd server-spiel && exec setsid nice -n 10 ../$JAVA -Xmx3G -jar ../server/paper.jar --nogui) > server-spiel/logs/konsole.log 2>&1 < /dev/null &
  echo "Paper startet …"
fi
for i in $(seq 1 60); do (exec 3<>/dev/tcp/127.0.0.1/25567) 2>/dev/null && break; sleep 2; done
for eingang in proxy-tor proxy-bots; do
  if ! laeuft "[v]elocity.jar.*$eingang"; then
    (cd $eingang && exec setsid nice -n 10 ../$JAVA -Xmx256M -Dbernard.eingang=$eingang -jar velocity.jar) > $eingang/konsole.log 2>&1 < /dev/null &
  fi
done
# playit.gg-Tunnel (öffentliche Adresse cried-shuffling.tun.ply.gg, Sprachchat cried-corrective.tun.ply.gg:5952)
PLAYIT=$HOME/.local/share/playit
if [ -x "$PLAYIT/playit" ] && ! laeuft "[p]layit --secret-path"; then
  (cd "$PLAYIT" && exec setsid nice -n 10 ./playit --secret-path secret.key --socket-path "$PLAYIT/playitd.sock" -l playit.log) > "$PLAYIT/daemon.out" 2>&1 < /dev/null &
fi
sleep 5
ss -ltn | grep -E ':(25567|25569|25570|25577|25580) ' | awk '{print "lauscht:", $4}'
