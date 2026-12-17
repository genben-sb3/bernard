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

## Schneedorf (Dezember 2026)

- **Geheime Händler**: Vier Dorfbewohner mit verrückten Angeboten (Bruchstein → Diamant, Elytra für Knochen, Gear über
  der Höchststufe …) im geheimen Basar unter der Willkommenshütte. Jeder Spieler hat pro Tag eine eigene Menge pro
  Angebot (`geheimhaendler.yml`, Mitternacht Berlin). Fehlt ein Händler, stellt das Plugin ihn wieder hin.
  Angebote stehen in `GeheimHaendler.ALLE`. OPs: `/geheimhaendler setzen <id> [x y z blick] | liste`.
- **Geheimtür**: Bücherregal in der Hütte, Ducken + Rechtsklick öffnet für 6 s einen Leiterschacht (`/geheimtuer`).
- **Zufalls-Verzauberung**: Unverzaubertes Werkzeug, Waffe oder Rüstung allein ins 2×2-Feld des Inventars legen und
  herausnehmen. Gewürfelt wird erst beim Nehmen, neu würfeln geht nicht.
- **Dorfzeitung** „Schneedorf-Bote“: `/zeitung [gestern]` oder Lesepult am Spawn. Neue Spieler, Erfolge, Unglücke,
  Gerüchte, Parkour-Rekorde und Farmen kommen von selbst hinein. Claude schreibt die Kolumne (`/zeitung kolumne`),
  Spieler geben Kleinanzeigen auf (`/zeitung anzeige`, 20 Münzen, 2 pro Tag). Ausgaben in `zeitung/<datum>.yml`.
- **Spawn-Spiele**: Parkour-Turm mit Zeitmessung (25 Münzen einmal am Tag, `/spawnspiel rekorde`), Geschenke unter dem
  Baum (Rechtsklick aufs Paket, im Dezember Adventskalender), Schneeballarena (Schnee anklicken gibt Schneebälle,
  Treffer schubsen). Dazu Eisbahn und Angelteich ohne Plugin-Logik. Gebaut von `spawn/baue_erweiterung.py`.
- **Farmen von Claude**: `/farm liste | material <id> | bauen <id>` (nur KI-Bots und OPs). Zuckerrohr, Kürbis,
  Melone: echte Redstone-Farmen mit Trichterlore und Truhe, das Material kommt aus dem Inventar des Bots. Um die Farm
  kommt ein Grundstück für den Spieler des Bots (`ki_begleiter`), denn GriefPrevention lässt Kolben nur in
  Grundstücken arbeiten (`PistonMovement: CLAIMS_ONLY`). Testen: `/farm test <id> x y z <richtung>` (OPs, gratis).
- Prüfen in der Testwelt: `npm run test:welt` (Bot „Tester“ muss in `cheats_erlaubt` der Testwelt stehen,
  sonst verwirft Grim seine Klicks).

## Das Kastell (Nether)

- Die **Wyvern-Zitadelle** (HyperCreations, BuiltByBit, gekauft, nicht weitergeben: die Schematic liegt nur in
  `plugins/WorldEdit/schematics/wyvern.schem` der Server, nicht im Repo) schwebt über dem Bedrock-Dach des Nethers,
  Kasten −205/128/−156 bis 204/511/156. Gehört BoyBen2026 (`kastell.besitzer`).
- `datapacks/bernard-nether` (in `<welt>/datapacks/`): Nether-Bauhöhe 512 statt 256, und das Biom `bernard:kastell`
  (Schneeflocken, Wasser verdampft nicht). Das Biom legt `spawn/kastell_biom.py` nur über die Zitadelle.
- Plugin `Kastell.java`: für andere unzerstörbar und nicht betretbar, Elytra-Sperre im Luftraum (Kasten + 96), keine
  Teleports hinein, kein Fallschaden drinnen. Geheimer Eingang von unten: Ducken + Rechtsklick auf den Geheimgang-Block.
  Befehle: `/kastell [geheimgang|rueckweg|ankunft|schaetze|besitzer add|remove <spieler>|info]`.
- **Lonedges Reich** (`NetherReich.java`, BoyBen2026 heißt im Spiel „Lonedge“): keine Gold-, Quarz- und Netherit-Erze im
  Nether (Datapack für neue Chunks, Plugin säubert alte beim Laden), Kräfte und friedliche Mobs für den Herrscher,
  Titel beim Betreten, Herrscherkompass (`/kastell kompass`) meldet Eindringlinge, ein Zehntel Tribut auf alles, was
  andere im Nether abbauen (`/kastell tribut`), Grenze (`/kastell grenze offen|zu`). Wer sich zum Kastell teleportieren
  will, wird geblendet und weit weg im Nether abgesetzt.
- **Kerker** (`spawn/baue_kerker.py`): Todesaufzug (Blasensäule) von der Höhle bei −120/85/0 mit Karmesintür hinauf in den
  Vorraum; wer nicht auf der Liste steht, stirbt beim Betreten. Tresortür öffnet nur das Banner von Lonedge
  (`/kastell banner`, auf den Trichter werfen). 120 Doppeltruhen voll Netherit-, Gold- und Quarzblöcken
  (`/kastell kerker` füllt nach). Der Leitstein im Vorraum führt ins Kastell, `/kastell rueckweg` setzt den Weg zurück.
  Prüfen: `npx tsx sim/test-kerker.ts`.
- **Film-Modus und Armee** (`Armee.java`): `/film an|aus`. Im Film jagen Soldaten (Zombies in Netherit mit rotem Trim,
  Schild mit Lonedges Banner) jeden Eindringling im Nether, höchstens `armee.gleichzeitig` (40) auf einmal, aus einer
  Reserve von `armee.staerke` (3000). `/armee aufmarsch [n]` stellt bis zu 200 Statisten ohne KI auf, `/armee weg`.
  Claude darf im Film auf Lonedges Befehl Eindringlinge angreifen (`Schutzregeln.filmFeind`), sonst nie.
  Achtung: Schwierigkeit gilt pro Dimension; auf Friedlich verschwinden die Soldaten. Prüfen: `npx tsx sim/test-film.ts`.
- **Leibwache** (`Leibwache.java` + `src/wachen.ts`): 10 Bot-Spieler Wache1–10 (in `ki_bots` und `wachen.namen`),
  laufen dauerhaft über `betrieb/starte-wachen.sh`. Folgen Lonedge im Ring, werden nachgeholt (andere Welt oder über
  48 Blöcke), greifen an, wer ihn angreift, und auf Befehl `/wache ziel <spieler>` (PvP auch ohne Film-Modus),
  `/wache frei|halt|folgen`. Befehle gehen als Systemnachricht „[wache] …“ an die Bots.
- **Ausrüstung** (`/wache ausruestung [spieler]`, nur Herrscher und Bots): Drachenschwingen, Ewige Raketen (werden beim
  Boosten nicht verbraucht), Lonedges Streitkolben (Dichte X, Bresche IV, Windstoß III) mit Zielhilfe: ein Schlag ins
  Leere trifft den nächsten Gegner im Blickkegel bis 6 Blöcke, nie durch Wände.
- **Armee bewegt sich:** `/armee folgen|marsch|halt|springen` für die Aufmarsch-Formation. Prüfen: `npx tsx sim/test-wache.ts`.
- **Befehle erklärt oder unsichtbar** (`Hilfe.java`): `/hilfe` (auch `/help`) erklärt alles für Spieler. Herrscher-,
  Admin- und Bot-Befehle haben Berechtigungen (`bernard.herrscher|admin|ki|cheats`), Präfix-Doppel und `/plugins`
  `/version` werden aus der Befehlsliste gefiltert.
- Einfügen: `sim/kastell-einfuegen.ts`. Prüfen: `npx tsx sim/test-kastell.ts` (Testwelt mit eingefügter Zitadelle).
- Sicherung des Nethers vor dem Umbau: `~/.cache/bernard-backup/vor-kastell-20261217-1213`.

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
plugin/baue.sh
cp plugin/build/libs/BernardServer-1.0.0.jar server-spiel/plugins/   # dann Server neu starten
```

Das Gesicht im Paket ist aus `skin/claude.png` ausgeschnitten. Nach einer Änderung am Gesicht des Skins muss man das
Paket also neu erzeugen. Einstellungen stehen in `server-spiel/plugins/BernardServer/config.yml`. Im echten Client
nachsehen kann man mit `sim/kamera/`.
