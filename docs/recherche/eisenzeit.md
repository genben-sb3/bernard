# Recherche Eisenzeit (Spec 013, Tickets 02–05)

Stand 2026-10-09. Grundlage: mineflayer 4.39.0 (gepatcht), mineflayer-pathfinder 2.4.5, minecraft-data 3.117.0, prismarine-block 1.23.0, prismarine-recipe 1.5.0, prismarine-windows 2.10.0. `node_modules/…` ist unten mit `nm/` abgekürzt, `nm/md/` steht für `nm/minecraft-data/minecraft-data/data/`. Wo nichts anderes steht, wurde die Aussage im Quellcode oder durch ein Skript gegen die Daten von '26.1' geprüft, ohne Server.

## Was das für die Tickets heißt

**Überraschungen zuerst:**

1. **mineflayer schätzt die Abbauzeit von Eisenerz viermal zu lang.** minecraft-data gibt `iron_ore` das Material `incorrect_for_wooden_tool` statt `mineable/pickaxe`. Dieses Material kennt nur Holzwerkzeuge. Deshalb rechnet `digTime` eine Stein- oder Eisenspitzhacke ohne Tempo-Bonus. Ergebnis: Eisenerz 4,55 s (richtig: 1,15 s mit Stein, 0,75 s mit Eisen), Tiefenschiefer-Eisenerz 6,75 s. Dasselbe gilt für Kupfer-, Gold-, Diamant- und Redstone-Erz. Kohleerz ist richtig (`mineable/pickaxe`). Belege: `nm/md/pc/26.1/materials.json:65`, `nm/prismarine-block/index.js:306-316`. Folge: Bernard wartet länger als nötig (der Server nimmt das späte Ende an), aber es funktioniert. Zeitlimits pro Block (`ZEITLIMIT_PRO_BLOCK_MS = 20000`, `src/sammeln.ts:36`) reichen.
2. **Auf Y 16 gibt es kaum Kohle.** Kohle entsteht in 26.1 nur zwischen Y 0 und 320, mit dem meisten bei Y 96 (siehe Frage 7). Eisen dagegen hat bei Y 16 seine Spitze. Vorrat „8 Kohle“ und „32 Fackeln“ (8 Kohle) besorgt Bernard am besten als **Holzkohle** aus Stämmen. Das kann er heute schon.
3. **`besorge('kohle')` läuft heute ins Leere** (nach Code-Lesen, nicht ausgeführt). Das Ding `kohle` hat weder `herstellen` noch `schmelzen` (`src/dinge.ts:38`) und ist nicht sammelbar. `besorge` landet in `crafteMitZutaten` mit leeren Zielen. Der Planer liefert „fehlt nichts“ (`src/craftplan.ts:252`). Dann folgen sechs Runden mit der Ansage „Dafür hole ich erst .“ (`src/besorgen.ts:137`). Für den Vorrat „8 Kohle“ in Ticket 02 braucht `kohle` einen Weg, zum Beispiel `schmelzen: 'charcoal'` oder eine Sonderregel in `besorge`.
4. **Kupferwerkzeuge fehlen im Werkzeugrang.** 26.1 hat `copper_pickaxe` usw. (`nm/md/pc/26.1/items.json`). `WERKZEUGRANG` (`src/stufen.ts:41`) kennt `copper` nicht. Eine Kupferspitzhacke zählt also nicht für die Steinspitzhacke (Rang −1). In 26.1 kann Kupfer Eisenerz abbauen (siehe Frage 4).
5. **Die Wegfindung gräbt senkrecht, sobald sie graben darf.** `getMoveDown` baut den Block unter den Füßen ab (`nm/mineflayer-pathfinder/lib/movements.js:503-521`). Es gibt keinen Schalter dagegen. Die Treppe muss Bernard also selbst Block für Block graben (über `baueAb`). Für den Weg zurück nach oben reicht die normale Wegfindung ohne Graben, wenn die Treppe drei Blöcke hoch frei ist (Frage 7).
6. **Die Schnellerkennung kennt „besorg“ nicht.** „besorg 5 Eisen“ und auch „hol 5 Eisen“ ergeben heute `null` und gehen zur KI. `SAMMELN` nimmt nur die sieben Materialien (`src/befehle.ts:89`, `:145`). Dagegen funktionieren „mach 5 Eisen“ und „schmelz 5 Eisen“ schon: Sie werden zu `craften` mit `eisenbarren` und laufen über `besorge`.
7. **Pro Welt wird heute nichts gespeichert.** Es gibt nur die Laufberichte (`src/bernard.ts:280-290`). Die Lagerdatei ist ein neues Muster. In der Simulation muss sie pro Lauf neu sein (Frage 6).
8. **Die Kiste gibt es schon als Ding `truhe`** (`src/dinge.ts:35`, Wort „kiste“ in `:94`). Ticket 02 braucht kein neues Ding „Kiste“.

**Ticket 02 (Eisenzeit als Daten):**
- 9 Eisenbarren stimmen: Spitzhacke 3, Schwert 2, Schild 1, Eimer 3. Mit Eisenaxt wären es 12. Holz für alles: 8 Bretter (Schild 6, dazu 3 Stöcke), also 2 Stämme. Mit 9 Barren und 4 Eichenstämmen plant der Craft-Planer alle vier Dinge nacheinander ohne Fehlbestand (Skript gegen `src/craftplan.ts`).
- Ohne Eisen meldet der Planer `3 iron_ingot` als fehlend. Die Kreisrezepte über Nuggets und Eisenblock verdrängen das nicht. `besorge` macht daraus „eisenbarren“, und `schmelzeMitZutaten` meldet „9 Roheisen“ (`src/besorgen.ts:86`, `:113-117`). Das ist das ehrliche Verhalten, das Ticket 02 verlangt.
- Alle vier Soll-Dinge brauchen die Werkbank. Wie bisher nimmt Bernard eine Werkbank im Umkreis von 4 Blöcken oder stellt eine auf und nimmt sie wieder mit.
- Neue Dinge in `DINGE` und `WOERTER` (`src/dinge.ts`), dazu `WERKZEUGRANG` um `copper` ergänzen (zwischen Stein und Eisen, siehe Frage 4).

**Ticket 03 (Lager anlegen):**
- Lagerblöcke mit `stelleAuf` setzen (`src/craften.ts:121`), nicht über `crafte`/`schmelze`. Diese nehmen selbst aufgestellte Blöcke im `finally` wieder mit (`src/craften.ts:60`, `src/schmelzen.ts:59`).
- Werkbank und Ofen werden nur im Umkreis von **4 Blöcken** gefunden (`src/craften.ts:23`, `src/schmelzen.ts:18`). Bernard muss also erst zum Lager gehen, sonst stellt er eigene auf.
- Über die Kiste darf kein Vollblock kommen, sonst geht sie nicht auf (Frage 5).

**Ticket 04 (Lager als Besitz):** `openContainer` wartet 20 s auf das Fenster und wirft danach. Einräumen und Holen klicken ohne Rückmeldung des Servers. Den Abgleich deshalb immer aus einem frisch geöffneten Fenster lesen (Frage 5). Eine zweite Kiste daneben wird automatisch zur Doppelkiste mit 54 Fächern.

**Ticket 05 (Mine):** Die Abbaustufe immer aus `block.harvestTools` prüfen, nicht mit `endsWith('_pickaxe')` wie in `src/sammeln.ts:23`. Eine Holzspitzhacke bekommt aus Eisenerz nichts. Treppe selbst graben, Gefahren mit `findBlocks` erkennen (Frage 7). Die flache Testwelt hat nur 4 Schichten. Mine-Szenarien brauchen die Normalwelt oder einen künstlichen Steinblock (Frage 9).

---

## 1. Version

- **Server:** Paper `26.1.2-74-e4e17fc (MC: 26.1.2)` (`server/version_history.json`, `server/versions/` enthält `26.1.2`).
- **Bot:** `version: '26.1'` (`config/bernard.json`, `sim/lauf.ts:38`). mineflayer führt '26.1' als neueste getestete Version (`nm/mineflayer/lib/version.js`).
- **Protokoll:** 26.1, 26.1.1 und 26.1.2 haben alle Protokoll 775 (`nm/md/pc/common/protocolVersions.json:266-320`). '26.1' passt also zum Server 26.1.2. Data-Versionen: 4786 (26.1) und 4790 (26.1.2). Kleine Datenunterschiede zwischen den Patch-Versionen sind möglich, aber nicht belegt.
- **minecraft-data für '26.1'** (`nm/md/dataPaths.json:1723`): Blöcke, Items, Rezepte, Materialien und Protokoll stammen aus `pc/26.1`. Lücken:
  - `blockLoot` stammt aus `pc/1.20`, `entityLoot` ebenfalls. Für Eisenerz steht dort `raw_iron` mit `stackSizeRange [1,2]` und `dropChance 0.5`. Das ist unbrauchbar: Ohne Glück fällt genau 1 Roheisen ([Wiki Iron Ore](https://minecraft.wiki/w/Iron_Ore)).
  - `windows` stammt aus `pc/1.16.1`. prismarine-windows baut die Fenstertypen selbst (`nm/prismarine-windows/index.js:7-40`). Truhe (`generic_9x3`/`9x6`) und Ofen funktionieren nachweislich (Ticket 004).
  - `commands` stammt aus `pc/1.20.3`. Für uns egal.
  - **Keine Ofenrezepte und keine Brennstoffwerte** in minecraft-data. Deshalb gibt es die eigene Tabelle in `src/schmelzplan.ts:1-2`.
  - **Keine Weltgenerierung** (Erzhöhen). Dafür gilt das Wiki.
  - **Material-Fehler bei Erzen**, siehe Überraschung 1.
- **Umfang:** 1506 Items, 1168 Blöcke, 887 Items mit Crafting-Rezept. Alle unten genannten Items und Blöcke sind vorhanden.

## 2. Rezepte (minecraft-data 26.1, `nm/md/pc/26.1/recipes.json`)

Ob eine Werkbank nötig ist, berechnet prismarine-recipe: mehr als 2 Zeilen, mehr als 2 Spalten oder mehr als 4 Zutaten (`nm/prismarine-recipe/lib/recipe.js:39-55`).

| Ding | Item | Zutaten | Ergebnis | Werkbank |
|---|---|---|---|---|
| Eisenspitzhacke | `iron_pickaxe` (934) | 3 `iron_ingot`, 2 `stick` | 1 | ja |
| Eisenschwert | `iron_sword` (932) | 2 `iron_ingot`, 1 `stick` | 1 | ja (3 Zeilen) |
| Eisenaxt | `iron_axe` (935) | 3 `iron_ingot`, 2 `stick` | 1 | ja |
| Schild | `shield` (1296) | 1 `iron_ingot`, 6 Bretter **derselben Sorte** (12 Rezepte) | 1 | ja |
| Eimer | `bucket` (1013), stapelt bis 16 | 3 `iron_ingot` (V-Form, 2×3) | 1 | ja |
| Fackel | `torch` (323) | 1 `coal` **oder** 1 `charcoal`, 1 `stick` | 4 | nein |
| Ofen | `furnace` (335) | 8 `cobblestone` oder 8 `cobbled_deepslate` oder 8 `blackstone` | 1 | ja |
| Truhe | `chest` (332) | 8 Bretter derselben Sorte | 1 | ja |
| Werkbank | `crafting_table` (333) | 4 Bretter derselben Sorte | 1 | nein |

- **Eisen für das Soll-Inventar aus Ticket 02:** 3 + 2 + 1 + 3 = **9 Eisenbarren**. Das stimmt. Die Eisenaxt würde 3 mehr kosten.
- `iron_ingot` hat selbst zwei Rezepte: 9 `iron_nugget` → 1, und 1 `iron_block` → 9. `raw_iron` hat das Rezept 1 `raw_iron_block` → 9. Das ist wichtig, wenn Bernard in Erzadern Roheisenblöcke findet (Frage 7).
- `coal` hat das Rezept `coal_block` → 9. `charcoal` hat kein Crafting-Rezept, entsteht nur im Ofen.
- **Interne Namen:**
  - Erze: `iron_ore`, `deepslate_iron_ore`, `coal_ore`, `deepslate_coal_ore`, `copper_ore`, `deepslate_copper_ore`
  - Rohstoffe: `raw_iron` (904), `raw_iron_block`, `coal` (897), `charcoal` (898), `raw_copper`
  - Gestein: `stone` → `cobblestone`, `deepslate` → `cobbled_deepslate`, außerdem `tuff`
  - Die englischen Anzeigenamen kommen aus `displayName` („Iron Ore“, „Deepslate Iron Ore“, „Raw Iron“, „Coal“, „Charcoal“, „Shield“, „Bucket“).
  - Deutsche Spielnamen stehen nicht in minecraft-data (`language.json` ist nur en_us). Aus der Erinnerung, ungeprüft: „Eisenerz“, „Tiefenschiefer-Eisenerz“, „Steinkohle“ (Erz), „Kohle“, „Holzkohle“, „Roheisen“, „Schild“, „Eimer“, „Truhe“.

## 3. Schmelzen

- **Roheisen → Eisenbarren:** 1 zu 1, 10 s pro Stück im Ofen ([Wiki Smelting](https://minecraft.wiki/w/Smelting)). Ofen-Rezepte stehen nicht in minecraft-data.
- **Brennstoffe** (Wiki Smelting): Kohle 8, Holzkohle 8, Kohleblock 80, Lavaeimer 100 (der leere Eimer bleibt im Brennstofffach), Stamm/Holz 1,5. Aus der Erinnerung: Bretter 1,5, Stock 0,5. Das deckt sich mit `BRENNSTOFFE` in `src/schmelzplan.ts:18-24`.
- **9 Barren brauchen** 90 s und 2 Kohle (oder 6 Stämme). Außerdem 9 Roheisen, also etwa 9 Eisenerz-Blöcke.
- **So macht es der Code heute:**
  - `planeSchmelzen` (`src/schmelzplan.ts:46`) wählt die Zutaten nach Rang (`raw_iron` vor `iron_ore` vor `deepslate_iron_ore`, `:8`) und den Brennstoff in der Reihenfolge Kohle, Holzkohle, Bretter, Stämme, Stöcke.
  - `schmelze` (`src/schmelzen.ts:32`) nimmt einen Ofen im Umkreis von 4 Blöcken oder stellt den eigenen auf und nimmt ihn danach wieder mit.
  - `bediene` (`:64-107`) füllt das Zutaten- und das Brennstofffach nach, holt Fertiges ab und nimmt am Ende Reste zurück. Das Zeitlimit ist `menge × 10 s + 20 s`.
  - Fehlt Roheisen, meldet `schmelzeMitZutaten` es mit Namen (`src/besorgen.ts:85-90`), weil `OFEN_ZUTAT` für `iron_ingot` nichts Sammelbares kennt (`:83`). Ticket 05 trägt hier die Mine ein.
- **mineflayer `openFurnace`** (`nm/mineflayer/lib/plugins/furnace.js`):
  - Fächer: Zutat 0, Brennstoff 1, Ergebnis 2 (`inputItem`/`fuelItem`/`outputItem`).
  - `putInput`/`putFuel` laufen über `bot.transfer`, `takeX` über `bot.putAway`.
  - `fuel` und `progress` kommen aus `craft_progress_bar`, also gibt es erst nach dem ersten Paket Werte. Das Ereignis `update` feuert pro Eigenschaft.
- **Fallen:**
  - `openBlock` wartet auf `windowOpen` mit 20 s Zeitlimit (`nm/mineflayer/lib/promise_utils.js:102`, `plugins/inventory.js:408-413`).
  - Ein Ofen, den Bernard abbaut, wirft seinen Inhalt aus. Deshalb nimmt der Code Reste vorher zurück (`src/schmelzen.ts:93`).
  - Den Ofen zu **Holzkohle für Fackeln** nutzen: `schmelzDingFuer` macht aus `coal` automatisch Holzkohle (`src/besorgen.ts:95-98`).
  - Ofen abbauen geht nur mit Spitzhacke, sonst fällt er nicht heraus (harvestTools, `src/craften.ts:182-187`).

## 4. Werkzeugstufen und „Eisen erfüllt Stein“

- **Heute im Code:** `zaehltFuer` (`src/stufen.ts:44-50`) vergleicht `herstellen[0]` des Dings (z. B. `stone_pickaxe`) mit dem Gegenstand per Regex `^([a-z]+)_(pickaxe|axe|sword|shovel|hoe)$`. Gleiche Werkzeugart und höherer Rang zählen mit. Rang: `wooden 0, golden 0, stone 1, iron 2, diamond 3, netherite 4` (`:41`). Eine `iron_pickaxe` zählt also schon heute für `steinspitzhacke`. Für Ticket 02 reicht dafür ein Unit-Test.
- **Lücke:** `copper` fehlt (Überraschung 4). Nach den harvestTools liegt Kupfer zwischen Stein und Eisen: Es baut Eisen- und Kupfererz ab, aber kein Gold, Diamant oder Redstone. Vorschlag: `copper: 1.5`.
- **harvestTools in minecraft-data 26.1** (`nm/md/pc/26.1/blocks.json`, z. B. `iron_ore` ab `:1203`):

| Block | Härte | Material (md) | Abbaubar mit (Drop) |
|---|---|---|---|
| `iron_ore` | 3 | incorrect_for_wooden_tool | Spitzhacke aus Kupfer, Stein, Eisen, Diamant, Netherit |
| `deepslate_iron_ore` | 4,5 | incorrect_for_wooden_tool | dieselben |
| `coal_ore` | 3 | mineable/pickaxe | jede Spitzhacke, auch Holz und Gold |
| `deepslate_coal_ore` | 4,5 | mineable/pickaxe | jede Spitzhacke |
| `copper_ore` | 3 | incorrect_for_wooden_tool | ab Kupfer/Stein |
| `gold_ore`, `diamond_ore`, `redstone_ore` | – | incorrect_for_wooden_tool | ab Eisen |
| `stone` / `deepslate` | 1,5 / 3 | mineable/pickaxe | jede Spitzhacke |
| `gravel`, `sand` | 0,6 / 0,5 | mineable/shovel | ohne Werkzeug |
| `chest`, `crafting_table` | 2,5 | mineable/axe | ohne Werkzeug |
| `furnace` | 3,5 | mineable/pickaxe | jede Spitzhacke |

- **`digTime` aus prismarine-block** (ms, per Skript): Eisenerz 15000 mit der Hand, 7500 mit Holz (ohne Drop), 4550 mit Stein und mit Eisen. Tiefenschiefer-Eisenerz 6750 mit Stein und mit Eisen. Kohleerz 1150 mit Stein, 750 mit Eisen. Stein 600 mit Stein, 400 mit Eisen. Tiefenschiefer 1150 mit Stein.
- `bot.pathfinder.bestHarvestTool` nimmt das Werkzeug mit der kleinsten `digTime` (`nm/mineflayer-pathfinder/index.js:45-61`). Bei Eisenerz sind Stein- und Eisenspitzhacke wegen des Material-Fehlers gleich schnell, und es gewinnt die erste im Inventar. Beide bauen es ab, also ist das harmlos.
- `src/sammeln.ts:23` prüft das Werkzeug nur mit `endsWith('_pickaxe')`. Für Erz stattdessen `block.canHarvest(item.type)` oder `harvestTools` nutzen (`nm/prismarine-block/index.js:298-301`).

## 5. Kisten

- **API** (`nm/mineflayer/lib/plugins/chest.js`, `inventory.js`):
  - `bot.openContainer(block)` ist dasselbe wie `bot.openChest`. Es prüft den Fenstertyp (`generic_9x3`, bei der Doppelkiste `generic_9x6`) und liefert ein Window.
  - `window.containerItems()` liefert den Kisteninhalt, `window.deposit(itemType, metadata, count)` räumt ein, `window.withdraw(itemType, metadata, count)` holt (`inventory.js:375-406`).
  - `withdraw` wirft „Bot inventory is full“, wenn kein Inventarfach frei ist. `deposit` wirft „destination full“, wenn die Kiste voll ist.
  - Fächer: Kiste 0 bis 26 (bzw. 0 bis 53), danach das Spielerinventar (`window.inventoryStart` = 27 bzw. 54, `nm/prismarine-windows/index.js:14,17`).
- **Fallstricke:**
  - **Kein Rückmeldungs-Warten bei Kisten:** `clickWindow` wendet jeden Klick sofort lokal an (`acceptClick`) und wartet nur bei Inventar, Werkbank und Händler auf den Server (`inventory.js:479-505`). Bei Kisten wartet nichts. Ignoriert der Server einen Klick, stimmt Bernards Sicht nicht mehr. Für den Abgleich (Ticket 04) deshalb vor jeder Aktion `warteAufInventarRuhe` (`src/ruhe.ts`). Danach das Fenster schließen, neu öffnen und `containerItems()` aus dem frischen `window_items` lesen.
  - **Klick-Zähler:** Der Patch (`patches/mineflayer+4.39.0.patch`) führt `stateId` pro Fenster. Ohne den Patch würden Klicks in der Kiste mit dem Zähler des Inventars gesendet. Ob der Server bei Kisten-Klicks einen neuen `stateId` schickt, ist nicht geprüft (Offene Fragen).
  - **Klicks in die Hotbar** warten 500 ms nach dem letzten Abbauen (`DIG_CLICK_TIMEOUT`, `inventory.js:10`, `:578-583`).
  - **Fenster-Timing:** `windowOpen` kommt erst, wenn die Fächer da sind (`inventory.js:719-738`). Zeitlimit 20 s. Ein zweites `openContainer`, während noch ein Fenster offen ist, ersetzt `bot.currentWindow`. Also immer `window.close()` im `finally`.
  - **Die Kiste geht nicht auf**, wenn ein Vollblock (Redstone-Leiter wie Stein oder Erde) direkt darüber liegt oder eine Katze darauf sitzt ([Wiki Chest](https://minecraft.wiki/w/Chest)). Dann läuft das 20-s-Zeitlimit ab.
  - **Abbauen:** Eine abgebaute Kiste wirft ihren Inhalt aus (Wiki). Die Wegfindung baut Kisten nie ab: `blocksCantBreak` enthält `chest` (`nm/mineflayer-pathfinder/lib/movements.js:41-42`).
- **Doppelkiste:** Zwei nebeneinander gesetzte Kisten mit gleicher Blickrichtung verbinden sich automatisch, außer man schleicht beim Setzen (Wiki). Ergebnis: 54 Fächer, und jede Hälfte öffnet dasselbe 9×6-Fenster. Für „weitere Kiste daneben“ (Ticket 04) heißt das: Die zweite Kiste macht die erste zur Doppelkiste. Die Lagerdatei sollte dann eine Doppelkiste mit 54 Fächern führen, nicht zwei Kisten mit je 27. Die Blickrichtung hängt beim Setzen an Bernards Blick (`bot.placeBlock`), also nicht garantiert gleich. Eine dritte Kiste verbindet sich nicht mehr.
- **Abgleich:** Mit `containerItems()` nach Name zu Anzahl summieren und mit dem gemerkten Inhalt vergleichen. Mit `bot.blockAt(pos)?.name === 'chest'` prüfen, ob die Kiste noch steht. Den Kisteninhalt sieht Bernard nur bei offenem Fenster. mineflayer bekommt keine Block-Entity-Daten der Kiste.
- **Werkbank- und Ofensuche heute:** `bot.findBlock({ matching: id, maxDistance: 4 })` für Werkbank (`src/craften.ts:109-111`) und Ofen (`src/schmelzen.ts:27-29`). `findBlock` sucht in einem Oktaeder um Bernard in geladenen Chunks und sieht durch Wände (`nm/mineflayer/lib/plugins/blocks.js:156-205`, Standard `maxDistance` 16).

## 6. Lagerdatei pro Welt

- **Heute:**
  - Die Konfiguration wird einmal in `src/start.ts:7-8` gelesen (`config/bernard.json`, Pfad relativ zu `import.meta.url`).
  - Pro Welt wird nichts gespeichert. Das einzige Schreibmuster sind die Laufberichte: `laufberichtOrdner` in `BernardOptionen` (`src/bernard.ts:35`). Der Standard steht in `src/start.ts:14` (`config/laufberichte`), die Simulation setzt den Ergebnisordner des Laufs (`sim/lauf.ts:71`). Geschrieben wird mit `mkdirSync` und `appendFileSync` (`src/bernard.ts:280-290`).
- **Muster zum Nachbauen:**
  - Eine Option `lagerDatei` (oder `datenOrdner`) in `BernardOptionen`. `start.ts` setzt den Standard neben `config/`, `sim/lauf.ts` den Ergebnisordner.
  - Schreiben als ganze JSON-Datei, über eine temporäre Datei mit `renameSync`, damit ein Absturz sie nicht halb schreibt.
- **Wie die Welt erkannt wird:** Heute gar nicht. Möglichkeiten:
  - `host:port` aus den Optionen. Einfach, aber dieselbe Adresse kann später eine andere Welt sein.
  - `hashedSeed` aus dem Login-Paket. `SpawnInfo` hat `name`, `hashedSeed`, `isFlat` (`nm/md/pc/26.1/protocol.json`, Typ `SpawnInfo`). mineflayer liest `worldState`, speichert `hashedSeed` aber nicht (`nm/mineflayer/lib/plugins/game.js:30-31`, `:101`). Abrufbar ist er über `bot._client.on('login', p => p.worldState.hashedSeed)`. Gleicher Seed heißt aber nicht gleiche Welt.
  - Empfehlung: Der Dateiname hängt an `host:port`, und in der Datei steht `hashedSeed`. Passt der Seed nicht, ist das Lager unbekannt (kein Rückfall).
- **Falle Simulation:** Die flache Testwelt wird vor jedem Lauf geräumt (`sim/lauf.ts:124-131`), die Normalwelt jedes Mal neu erzeugt (`sim/normalwelt.ts:25-27`). Eine Lagerdatei aus `config/` würde auf verschwundene Blöcke zeigen, und nach ADR 0002 wäre das ein Rückfall durch Lagerverlust. Deshalb muss die Lagerdatei in der Simulation im Laufordner liegen. Für den Neustart-Test (Ticket 03) startet man Bernard im selben Lauf ein zweites Mal mit derselben Datei.

## 7. Mine

- **Erzverteilung, Java Edition aktuell** (Wiki, nicht in minecraft-data; ob sich 26.1 von 1.18+ unterscheidet, ist nicht belegt):
  - **Eisen** ([Iron Ore](https://minecraft.wiki/w/Iron_Ore)): drei Durchgänge.
    - Y 80 bis 384, am häufigsten bei 232, 90 Versuche pro Chunk (nur in Bergen nennenswert).
    - Y −24 bis 56, **am häufigsten bei Y 16**, 10 Versuche.
    - Y −64 bis 72 gleichmäßig, kleine Klumpen, 10 Versuche.
    - **Y 16 ist richtig** für Eisen unter normalem Gelände.
    - Ohne Glück fällt 1 Roheisen pro Erz.
    - Große Erzadern unter Y 0 enthalten auch `raw_iron_block` (9 Roheisen per Crafting) und `tuff`.
  - **Kohle** ([Coal Ore](https://minecraft.wiki/w/Coal_Ore)):
    - Y 136 bis 320 gleichmäßig.
    - Y 0 bis 192 als Dreieck mit Spitze bei 96. Auf Y 16 ist die Dichte also etwa ein Sechstel der Spitze.
    - Die Hälfte des Erzes, das an Luft grenzen würde, entsteht nicht.
    - 1 Kohle pro Erz.
  - **Tiefenschiefer** ersetzt Stein unterhalb von etwa Y 8, ganz ab Y 0 (aus der Erinnerung, Wiki „Deepslate“). Auf Y 16 gibt es also Stein → `cobblestone`. Das passt zum Vorrat `stein` (nur `cobblestone`, `src/dinge.ts`). Tiefer unten fiele `cobbled_deepslate`, und das zählt nicht als Bruchstein.
- **Treppe:**
  - Von der Normalwelt-Spawnhöhe Y 71 (`sim/normalwelt.ts:11`) bis Y 16 sind es 55 Stufen.
  - Pro Stufe 3 Blöcke graben: Fuß, Kopf und den Block darüber. Die Wegfindung braucht diese Freiheit, um die Treppe ohne Graben hochzugehen. `getMoveJumpUp` verlangt, dass `(0,2,0)` und `(dir,2)` frei sind (`movements.js:301-305`).
  - Das sind etwa 165 Blöcke. Mit der Steinspitzhacke (0,6 s pro Stein) gut 2 Minuten reines Graben, ohne Laufen.
- **mineflayer-pathfinder** (`nm/mineflayer-pathfinder/lib/movements.js`):
  - **Standardwerte:** `canDig = true`, `digCost`, `placeCost`, `allow1by1towers = true`, `maxDropDown = 4`, `dontCreateFlow = true`, `dontMineUnderFallingBlock = true` (`:23-35`, `:107-108`).
  - **Bernards eigene Einstellungen** (`src/eingriffe.ts:78-87`): `canDig` nur mit `abbauenErlaubt`, `scafoldingBlocks = []`, `allow1by1towers = false`.
  - **Bauen und Graben:** `scafoldingBlocks` sind standardmäßig `dirt` und `cobblestone` (`:75-77`). Gegraben wird bei `getMoveDown` (senkrecht), `DropDown`, `Forward`, `JumpUp` und `Up` (Turm).
  - **`safeToBreak`** (`:252-270`):
    - Kein Abbau neben Flüssigkeit (oben und an den vier Seiten, **nicht unten**).
    - Kein Abbau unter `sand` oder `gravel`. Andere fallende Blöcke wie `red_sand`, `suspicious_gravel` oder Betonpulver fehlen in `gravityBlocks` (`:59-61`).
  - **Was die Wegfindung meidet:** `lava` liegt in `blocksToAvoid` (`:49-53`). `liquids` ist Wasser plus Lava.
  - **Grenzen:**
    - Senkrechtes Graben lässt sich nicht abschalten, außer mit `canDig = false`.
    - `exclusionAreasBreak` sieht nur den Block, nicht die Bewegung.
    - `thinkTimeout` ist 5 s (`index.js:39`), und lange Graben-Wege brechen ab („Took to long to decide path“, siehe `sim/LIESMICH.md:52`).
    - Empfehlung: Treppe und Stollen selbst mit `baueAb` graben, die Wegfindung nur zum Gehen auf gegrabenen Wegen nutzen.
- **Gefahren erkennen:**
  - **Lava und Wasser:** `bot.findBlocks({ matching: [lavaId, waterId], maxDistance: r, count })`. Fließende und stehende Flüssigkeit sind derselbe Block mit Eigenschaft `level`.
    - `findBlocks` sieht durch Wände. „Sichtbar“ nach Spec 013 hieße `bot.canSeeBlock(block)` (`nm/mineflayer/lib/plugins/blocks.js:611`).
    - Vor jedem Abbau die 6 Nachbarn des Zielblocks prüfen, auch **unten**, denn `safeToBreak` prüft unten nicht.
    - Zumauern: einen `cobblestone` mit `platziere` auf die Flüssigkeit setzen. Wasser und Lava sind `replaceables` (`movements.js:71-73`).
  - **Kies und Sand:** Nach jedem Abbau den Block darüber prüfen (`bot.blockAt(pos.offset(0,1,0))`). Liegt dort `gravel`, `sand`, `red_sand` usw., kurz warten und erneut graben, bis Luft ist. Fallender Kies ist kurz eine Entity (`falling_block`).
  - **Löcher:** Vor dem Schritt prüfen, ob unter dem nächsten Feld fester Boden ist (`boundingBox === 'block'`).
  - **Abbauen unter Wasser oder in der Luft** dauert 5-mal länger. `bot.digTime` berücksichtigt das (`nm/prismarine-block/index.js:345-352`).
- **Fackeln und Mob-Spawn** ([Wiki Light](https://minecraft.wiki/w/Light)):
  - Seit 1.18 spawnen die meisten Monster nur bei **Blocklicht 0** (und internem Himmelslicht ≤ 7).
  - Eine Fackel leuchtet mit 14 (`emitLight`, `nm/md/pc/26.1/blocks.json`, `torch` und `wall_torch`). Das Licht nimmt pro Block Taxi-Abstand um 1 ab.
  - In einem 1 Block breiten Gang reicht eine Fackel alle 20 bis 24 Blöcke, damit kein Feld Licht 0 hat. Mit Seitengängen und Ecken lieber alle 10 bis 12 Blöcke.
  - `wall_torch` hat keine Kollision und versperrt die Treppe nicht.
- **Erzsuche:** `bot.findBlocks({ matching: [iron_ore, deepslate_iron_ore, coal_ore, deepslate_coal_ore], maxDistance })`. Gefunden wird nur, was in geladenen Chunks liegt. Die Normalwelt hat `view-distance=6` (`sim/normalwelt.ts:85`), also etwa 96 Blöcke.

## 8. Befehle und Namen

- **Ding-Wörter:** Die Tabelle `WOERTER` in `src/dinge.ts:83` (klein geschrieben, DE und EN, auch mit Leerzeichen wie `'iron ingot'`) und der Eintrag in `DINGE` mit `einzahl`, `mehrzahl`, `kein`, `en`, `passt`, `herstellen`/`schmelzen`. Neue Dinge kommen an beide Stellen.
- **Rückfall:** `dingAufloeser` (`src/dinge.ts:152`) löst auch Item-IDs auf (`iron_pickaxe`, `minecraft:iron_pickaxe`, „iron pickaxe“). Unbekannte Items werden zu `mc:<id>` mit englischem `displayName`. „iron pickaxe“ geht also über die KI schon heute, aber ohne deutschen Namen.
- **Sammelbare Materialien** stehen getrennt an drei Stellen: Typ `Material` (`src/befehle.ts:24`), `MATERIAL_WOERTER` (`:27`) und `MATERIALIEN` (`src/sammeln.ts:25`).
- **Neue Befehle:** feste Sätze in `MUSTER` (`src/befehle.ts:100-107`). Dorthin gehören „wo ist dein lager“ und „where is your base“. „spiel bis zur eisenzeit“ und „iron age“ gibt es schon (`:75-80`). Für „besorg 5 Eisen“ fehlt ein Verb (Überraschung 6).
- Die Zahl- und Füllwörter normalisiert `erkenneBefehl`. Satzzeichen werden entfernt, also wird „wo ist dein Lager?“ zu „wo ist dein lager“ (`:121`).

## 9. Testwelt und Szenarien

- **Startinventar:** Im `ablauf` des Szenarios per RCON, zum Beispiel `await rcon.send('give Bernard iron_ingot 9')` (Muster in `sim/szenarien/schmelzen.ts:62-65`). Vorher leert `sim/lauf.ts:95` das Inventar (`clear`), also nicht im `aufbau` geben. Den Besitz prüft man per `clear Bernard <item> 0`: Das zählt, ohne zu löschen (`schmelzen.ts:12-14`).
- **Kisteninhalt per Server prüfen oder leeren:** `data get block x y z Items` bzw. `data merge block x y z {Items:[]}`. Das sind Vanilla-Befehle und im Repo noch nicht benutzt. Ob die Antwort über RCON vollständig ist, ist ungeprüft.
- **Flache Welt** (`server/server.properties`: `level-type=minecraft:flat`, `difficulty=peaceful`): Boden bei Y −61, darunter nur 2 Erde und Grundgestein bis −64 (`sim/lauf.ts:29`, `:129`). Es gibt kein Erz und keine Tiefe, und es spawnen keine Monster. Taugt für `lager` (Ticket 03/04) und den Tracer aus Ticket 02.
- **Normale Welt** (`sim/normalwelt.ts`): Seed `42`, Spawn −32 71 0, `difficulty=normal`, mit Monstern, bei jedem Lauf frisch erzeugt. `start` gilt dort nicht, alle stehen am Spawn (`sim/lauf.ts:83-86`). Der `aufbau` läuft vor dem Beitritt. `fill` und `setblock` gehen auch dort, aber nur in geladenen Chunks (Spawn-Chunks sind geladen).
- **Für Mine-Tests nötig:**
  - Normalwelt mit Seed 42. Vorher prüfen, ob unter dem Spawn bei Y 16 Eisen in Reichweite liegt. Das hat noch niemand geprüft.
  - Alternative für ein festes Ergebnis: Im `aufbau` Eisenerz an bekannte Stellen auf Y 16 setzen (`fill`/`setblock` unter dem Spawn).
  - Alternative für die flache Welt: einen künstlichen Steinberg mit Erz per `fill` aufbauen und die Zieltiefe konfigurierbar machen. `fill` schafft höchstens 32768 Blöcke pro Befehl (Standard, aus der Erinnerung).
  - Das Lava-Szenario lässt sich in beiden Welten per `setblock … lava` neben dem Stollen bauen.

## Offene Fragen (nur ein Lauf auf dem Server klärt sie)

1. Liegt bei Seed 42 unter dem Spawn bei Y 16 genug Eisen (≥ 9 Erz in 150 Blöcken Stollen)? Zu prüfen mit einem Beobachter-Skript (`findBlocks` auf `iron_ore` im Umkreis) oder per RCON `execute if block`.
2. Nimmt Paper 26.1.2 das späte Abbau-Ende bei Erz (4,55 s statt 1,15 s) immer an, und stört die falsche `digTime` die Wegfindung beim Zurücklaufen?
3. Kisten-Klicks: Schickt der Server nach `deposit` und `withdraw` `set_slot` mit neuem `stateId`, oder hängen Folgeklicks wie beim Craften? Wie viel `warteAufInventarRuhe` ist nötig?
4. Setzt `bot.placeBlock` zwei Kisten so, dass sie sich zur Doppelkiste verbinden? Das hängt an der Blickrichtung beim Setzen.
5. Liefert `data get block … Items` über RCON den Kisteninhalt vollständig (für die Szenario-Prüfung)?
6. Spawnen in der Mine trotz Fackeln Monster (Licht 0 in Seitengängen), und wie oft stirbt Bernard dabei?
7. Wie oft fällt beim Treppengraben in der Normalwelt Kies nach oder trifft Bernard auf Wasser oder Lava? Daran hängen die Zeitlimits von 45 und 75 Minuten.
8. Stimmen die deutschen Spielnamen (Abschnitt 2) mit der deutschen Sprachdatei von 26.1 überein?
