# Claude als Kopf

Die Figur heißt im Spiel **Claude**. Claude versteht dich ohne feste Befehle: Du schreibst einfach normal in den Chat. Er antwortet und steuert dabei seinen Körper selbst.

## Was er kann

- **Reden**: alles. Er merkt sich das Gespräch, bis du „vergiss alles“ schreibst.
- **Körper**: laufen wie mit WASD (vor, zurück, seitwärts, springen, sprinten, schleichen), sich drehen, dich anschauen, dir folgen, zu dir kommen, stehen bleiben.
- **Blöcke setzen**: vor sich, unter sich (hochbauen) oder an Koordinaten. Er setzt nur Blöcke, die er im Inventar hat.
- **Kämpfen**: Die Selbstverteidigung ist immer an. Er schlägt Monster in seiner Nähe und jeden zurück, der ihn angreift, außer seine Kumpel. Auf Zuruf („hau den Zombie um“) greift er ein Mob gezielt an und verfolgt es. Spieler greift er nie von sich aus an.
- **Rechtsklick**: Hebel, Knöpfe, Türen, Betten. Kisten und Öfen öffnet er und sagt, was drin ist. Bei Dorfbewohnern liest er die Angebote vor, Tiere füttert er, und er steigt in Boote oder Loren. Was er in der Hand hat, kann er essen oder trinken.
- **Admin-Rechte**: Ist er OP, kann er Serverbefehle ausführen (`/time`, `/give`, `/tp`, `/weather` …), aber nur, wenn ein Kumpel darum bittet. `/stop`, `/op`, `/ban`, `/whitelist` und ähnliche sind gesperrt, ebenso `kill` oder `clear` mit `@a` oder einem ungefilterten `@e` (`src/serverbefehle.ts`). Ohne OP-Rechte versucht er es gar nicht erst.
- **Name**: Er hört auf seinen Anmeldenamen und auf seinen Nametag (z. B. „Windy-Snow“).
- **Rest von Bernard**: sammeln, craften, Sachen geben, Inventar zeigen.
- **Merken, was passiert ist**: Nach seinen Aktionen bekommt Claude das Ergebnis zurück (geklappt, gescheitert und warum, neues Inventar). Er bessert dann nach oder sagt dir Bescheid, z. B. „hier sind keine Bäume, weißt du, wo welche stehen?“. Das kostet nur dann eine weitere Anfrage, wenn etwas schiefging oder es etwas zu berichten gibt.

## Woher Claude kommt

Er nutzt **dein Claude-Konto**: Der Bot ruft die Claude-Code-Kommandozeile (`claude -p`) auf, die auf diesem PC angemeldet ist. Es braucht keinen API-Schlüssel, jede Nachricht zählt aber zu deinem Nutzungslimit.

## Einstellungen (`config/bernard.json`)

```json
"name": "Claude",
"direktChat": true,
"fluestern": true,
"claude": { "modell": "sonnet", "aufwand": "low", "zeitlimitMs": 60000, "runden": 3 }
```

- `direktChat`: `true` heißt, jede Nachricht eines Kumpels geht an Claude. `false` heißt, nur Nachrichten, die mit „Claude“ beginnen, oder Flüstern (`/msg Claude …`).
- `fluestern`: `true` heißt, Claude flüstert jede Antwort nur dem Kumpel zu, der ihm geschrieben hat. Andere Spieler sehen nichts.
- `runden`: Wie oft Claude pro Chatnachricht das Ergebnis seiner Aktionen zurückbekommt und nachbessern darf (Standard 3, `0` = nie).
- `modell`: `sonnet` (versteht am besten, ca. 2,5 s), `haiku` (schneller, spart Nutzung), `opus`.
- `claude.schnellweg: true`: Feste Befehle („folge mir“, „w 2“, „dreh dich um“) laufen dann ohne Claude. Das ist schneller und spart Nutzung.
- Ohne Abschnitt `claude` läuft wieder die alte KI aus `"ki"`.

## Persönlichkeit

Steht in `config/persoenlichkeit.md`: ein kleiner, gemütlicher Abenteurer, herzlich, neugierig, ein bisschen tollpatschig und nachts etwas schreckhaft, aber mutig für seine Kumpel. Er redet kurz und locker und schreibt gelegentlich „^^“ oder „:)“. Das Server-Plugin liest das mit: Bei „^^“ lacht er auch mit den Augen.

## Aussehen

Im Spiel heißt er **Claude** (der Name kommt aus `"name"` in `config/bernard.json`). Sein Skin ist ein fröhlicher Typ: lachende Augen, rosa Bäckchen, breites Lächeln, braune Haare, gestrickter Terrakotta-Pulli mit Norweger-Band, Jeans und Sneaker.

- `skin/zeichne_skin.py` zeichnet ihn nach `skin/claude.png` und legt eine Vorschau in `skin/vorschau.png` ab.
- Auf `server-spiel` setzt das Plugin SkinsRestorer den Skin. Er ist bei MineSkin hochgeladen (unlisted) und dadurch von Mojang signiert, Textur `f982ab6aa40a3a50e70cbb43c1ef322495fd3e0a21ab505bd229f302b186ad2`.
- Die rote **Zipfelmütze** ist kein Teil des Skins, sondern ein echtes Item mit wehendem Bommel. Dazu kommt sein animiertes Gesicht, siehe [server-plugin.md](server-plugin.md).
- Nach einer Änderung am Skin: neu zeichnen, wieder bei MineSkin hochladen und auf dem Server `sr createcustom claude <textur-url> classic` und `skin set claude Claude` ausführen (per RCON, Port 25577). Ändert sich das Gesicht, auch `plugin/ressourcenpaket/erzeuge.py` neu laufen lassen.

## Datenschutz

Die Claude-Kommandozeile hängt jeder Anfrage die E-Mail-Adresse deines Kontos und eine Beschreibung des PCs an, und das lässt sich nicht abschalten. Die Systemanweisung verbietet Claude, davon etwas zu verraten (getestet: Er verweigert die Adresse). CLAUDE.md, Auto-Gedächtnis und Telemetrie sind aus, und ein gesetzter `ANTHROPIC_API_KEY` wird ignoriert, damit immer über das Abo abgerechnet wird.

## Starten

```sh
npm run bernard
```

Live-Tests auf dem flachen Testserver: `npx tsx sim/diagnose-claude.ts [haiku|sonnet]` (Körper und Kampf) und `npx tsx sim/diagnose-rueckmeldung.ts [sonnet]` (Rückmeldung und Flüstern)
