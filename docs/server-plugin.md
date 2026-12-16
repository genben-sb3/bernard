# Server-Plugin „BernardServer“

Ein Paper-Plugin für den Server, auf dem Spieler und KI-Bots zusammen spielen. Alles läuft auf dem Server:
Spieler brauchen keinen Mod. Der Server bietet beim Beitreten ein kleines Ressourcenpaket an, das reicht.

## Was es kann

- **Zipfelmütze**: ein Item, das man auf den Kopf setzt (Rechtsklick oder in den Helm-Platz). Rote Mütze mit
  weißem Fellrand, der Zipfel hängt hinten herunter und endet in einem Bommel.
  - Rezept: oben rechts rote Wolle, Mitte rote Wolle, unten drei weiße Wolle.
  - Befehl: `/zipfelmuetze [spieler]` (nur OPs). Ist der Kopf frei, setzt er sie gleich auf.
  - Spieler in `muetze_beim_beitreten` (Standard: Claude) bekommen sie beim Beitreten aufgesetzt.
- **Bommel-Physik**: Der Bommel ist ein gedämpftes Pendel. Anfahren, Bremsen, Springen und schnelle Kopfdrehungen
  lassen ihn schwingen, beim Laufen wippt er im Schritt, im Stand kommt er zur Ruhe.
- **Gesicht** für Spieler in `gesichter` (Standard: Claude), solange sie die Mütze tragen: Er blinzelt, schaut mal
  zur Seite und bewegt beim Reden den Mund (Chat und Flüstern). Die Augen zeigen die Stimmung des Satzes: Bei „^^“,
  „:)“, „haha“ oder „juhu“ lacht er, bei „wow“, „huch“ oder „?!“ macht er große Augen. Er staunt auch bei Schaden und
  freut sich, wenn er etwas aufhebt.

- **Namensschild**: `/nametag <spieler> <name|reset>` (nur OPs) ändert den Namen über dem Kopf, in der Tab-Liste und im
  Chat, ohne Neu-Beitreten. Der Skin bleibt, der Name wird gespeichert. Claude heißt so gerade „Windy-Snow“.
- **OP-Tag**: OPs haben ein rotes **[OP]** vor dem Namen. `/optag aus` versteckt es für dich, `/optag an` zeigt es wieder,
  OPs können es mit `/optag aus <spieler>` auch für andere ändern. /op und /deop wirken innerhalb einer Sekunde.

## Wie es funktioniert

- Das Item ist Papier mit `item_model = bernard:zipfelmuetze` und `equippable` (Kopf) ohne Rüstungstextur.
  So zeichnet Minecraft es als 3D-Modell auf dem Kopf, wie einen Kürbis.
- Das Modell ist ein `composite` aus Kappe, Zipfel (7 × 7 Posen), Augen (6) und Mund (4). Welche Teile, wählen die
  `custom_model_data`-Zahlen [vor, seite, augen, mund].
- Das Plugin rechnet jeden Tick Physik und Gesicht und schickt den Spielern in der Nähe nur ein Bild des Items mit
  der passenden Pose (`sendEquipmentChange`). Das echte Item des Trägers bleibt unverändert.
- Das Ressourcenpaket liefert das Plugin selbst aus (Port 25580), über dieselbe Adresse, mit der sich der Spieler
  verbunden hat.

## Bauen und installieren

```sh
python3 -I plugin/ressourcenpaket/erzeuge.py   # nur nach Änderungen an Modell, Gesicht oder Skin; schreibt auch vorschau.png
cd plugin && JAVA_HOME=~/.local/share/jdks/jdk-25.0.5+8 ./gradlew build
cp build/libs/BernardServer-1.0.0.jar ../server-spiel/plugins/   # dann Server neu starten
```

Das Gesicht im Paket ist aus `skin/claude.png` ausgeschnitten. Nach einer Änderung am Gesicht des Skins muss man das
Paket also neu erzeugen. Einstellungen stehen in `server-spiel/plugins/BernardServer/config.yml`. Im echten Client
nachsehen kann man mit `sim/kamera/`.
