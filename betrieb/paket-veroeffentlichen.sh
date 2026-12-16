#!/usr/bin/env bash
# Veröffentlicht das Ressourcenpaket (Zipfelmütze, Claudes Gesicht) auf GitHub und trägt die Adresse im Server ein.
# Jede Version bekommt einen eigenen Release-Tag mit der Prüfsumme, so lädt nie ein Spieler eine veraltete Datei.
# Danach den Server neu starten (./betrieb/stoppe-server.sh && ./betrieb/starte-server.sh).
set -euo pipefail
cd "$(dirname "$0")/.."
REPO=genben-sb3/bernard-ressourcenpaket
(cd plugin && JAVA_HOME=${JAVA_HOME:-$HOME/.local/share/jdks/jdk-25.0.5+8} nice -n 10 ./gradlew ressourcenpaket -q --max-workers=2)
ZIP=plugin/build/generated/ressourcenpaket/ressourcenpaket.zip
SHA=$(sha1sum "$ZIP" | cut -c1-12)
TAG="paket-$SHA"
if ! gh release view "$TAG" -R "$REPO" >/dev/null 2>&1; then
  cp "$ZIP" /tmp/bernard.zip
  gh release create "$TAG" /tmp/bernard.zip -R "$REPO" --title "Ressourcenpaket $SHA" \
    --notes "Zipfelmütze mit Bommel-Posen und Claudes Gesicht für den Bernard-Server (Minecraft 26.1)."
fi
ADRESSE="https://github.com/$REPO/releases/download/$TAG/bernard.zip"
CONFIG=server-spiel/plugins/BernardServer/config.yml
if grep -q '^  adresse:' "$CONFIG"; then
  sed -i "s#^  adresse:.*#  adresse: \"$ADRESSE\"#" "$CONFIG"
else
  printf '\nressourcenpaket:\n  adresse: "%s"\n' "$ADRESSE" >> "$CONFIG"
fi
echo "Veröffentlicht: $ADRESSE"
