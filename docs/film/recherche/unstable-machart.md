# Unstable SMP: Wie die Videos gemacht werden (Machart-Recherche)

Stand: 17.12.2026. Ziel ist ein praktischer Produktionsleitfaden für eine eigene gescriptete Minecraft-Filmserie
auf dem eigenen Paper-Server. Schwesterdokumente: [unstable-storyline.md](unstable-storyline.md) (Handlung) und
[unstable-mechaniken.md](unstable-mechaniken.md) (Server-Mechaniken).

**Quellenlage.** Die vier Hauptdarsteller geben praktisch **keine Interviews**. Ein chinesischer Artikel stellt fest,
dass es auf keiner Plattform Behind-the-Scenes-Interviews mit ihnen gibt und dass sie ihre Privatsphäre bewusst
schützen ([gcores][gcores]). Die Belege kommen deshalb aus Primärquellen am Rand:

- Videobeschreibungen und Credits, direkt von YouTube gelesen
- zwei Recruiting-Tweets von FlameFrags
- ein Behind-the-Scenes-Video der Nebendarstellerin Kenadian
- ein First-Person-Video eines Statisten
- Fan-Wikis: [Unstable Universe Wiki][wUU] per MediaWiki-API, außerdem [NamuWiki][namu]
- der [gcores-Artikel][gcores]
- eigene Auswertung der Metadaten aller 166 Episoden (Länge, Aufrufe, Datum), abgefragt am 17.12.2026

Keine Quelle gefunden habe ich für Shader, die konkrete Replay-Software oder Tick-genaue Kameraarbeit. Reddit und
TV Tropes blockten den Abruf.

Kennzeichnung:

- **[bestätigt]**: Primärquelle, also Creator-Beschreibung, Creator-Tweet oder BTS-Mitschnitt von Beteiligten.
- **[Wiki]**: Fan-Wiki oder Presse, plausibel, aber nicht vom Creator selbst.
- **[abgeleitet]**: meine Schlussfolgerung aus Material, Thumbnails oder Transkripten.

---

## 0. Eckdaten

| Punkt | Inhalt | Status |
|---|---|---|
| Format | Offen „staged“: In jeder Beschreibung steht sinngemäß *„a staged Minecraft server where Spoke, Wemmbu, FlameFrags, and ParrotX2 aim to tell the best stories possible“*. Dazu der Hinweis, dass viele Mechaniken und Glitches nur auf diesem Server existieren ([Spoke Ep. 1][yt1]). | [bestätigt] |
| Start | 21.04.2024 mit *How to Destroy the Unstable SMP* (Spoke). Bis zum 11.12.2026 sind es 166 Episoden ([Episode Order][wEp]). | [Wiki] |
| Besetzung | Zuerst Spoke, Parrot und Wemmbu. FlameFrags kam ab Staffel 2 (03.05.2025) dazu ([wUU][wUU], [namu][namu]). | [Wiki] |
| Struktur | Ensemble-Erzählung. Jeder Creator lädt auf **seinem eigenen Kanal** seine POV-Folgen hoch. Die Upload-Reihenfolge ist die Timeline. Oft folgt dasselbe Ereignis aus einer zweiten Perspektive ([namu][namu]). | [Wiki] |
| Drehorte | „Lore-mäßig ein Server, gedreht auf mehreren getrennten Servern, je Protagonist einer“, vermutlich damit sich die Drehs nicht stören ([wUU][wUU]) | [Wiki] |
| Herkunft | Alle vier waren vorher Hauptmitglieder des Lifesteal SMP und bringen dessen Netzwerk an Gast-Creatorn mit ([namu][namu]) | [Wiki] |

---

## 1. Pre-Production

### 1.1 Drehbuch und Planung

- **Es gibt ausgeschriebene Skripte mit Textzeilen.** In Kenadians BTS-Video ([BTS][bts]) sagen Darsteller „I'll go
  consult the script“, „It's my line“, „Line, I forgot the line“ und „It is taking a million takes“. Ein Darsteller
  übt seine Zeile vorher: „this is why I practiced“. Ein anderer improvisiert: „No, we just make it up as we go.“
  Gutes Improvisieren bleibt drin: „Oh my god, that's staying.“ / „This is going in the video.“ **[bestätigt]**
- **Mischform aus Skript und Spiel.** Echte PvP-Sequenzen wie bei FlameFrags laufen offenbar weitgehend frei. Das
  Wiki erwähnt, dass Wemmbu bei einem Event-Dreh LettuceK versehentlich tötete ([2v1000][w2v1000]). Ein Statist
  berichtet, dass die Hauptfiguren „plot armor“ haben, für Statisten aber Hardcore gilt ([Statist][extra]).
  **[bestätigt/Wiki]**
- **Wer schreibt?** Jeder Hauptdarsteller verantwortet seinen eigenen POV-Strang ([namu][namu]). gcores berichtet,
  dass FlameFrags lange eine Stelle für einen Vollzeit-Drehbuchautor ausgeschrieben hatte. Tye Dacey (vorher
  Planung und Testing großer MC-„Zivilisations“-Projekte) hilft laut gcores bei Spokes Folgen mit Vorplanung,
  Spieldesign und Tests ([gcores][gcores]). **[Wiki/Presse]**
- **Langfristige Planung.** Spoke streut laut NamuWiki schon früh Hinweise auf Handlung, die erst zwei Jahre später
  aufgelöst wird ([namu][namu]). Die POV-Stränge laufen parallel und beeinflussen sich gegenseitig. Sie müssen also
  zwischen den vier Teams abgestimmt sein. **[Wiki/abgeleitet]**
- **Recruiting von Profis.** FlameFrags suchte am 30.09.2025 einen „full time editor … experienced in Minecraft &
  storytelling content … long term gig with training included“ ([Tweet 1][tw1]). Am 03.05.2026 suchte er für „the
  Unstable SMP & I“ „devs, recording / editing assistants, event managers … with prior Minecraft production and/or
  storytelling experience“ ([Tweet 2][tw2]). Hinter der Serie steht also ein Team mit festen Rollen. **[bestätigt]**

### 1.2 Darsteller, Statisten, Fans

- **Nebendarsteller** sind befreundete Creator wie Wifies, Kenadian, Derapchu, LettuceK, Mapicc, TheobaldTheBird
  und ClownPierce. Sie stehen in jeder Beschreibung als „People in this video“ oder „features“
  ([Parrot Ep.][yt7], [Spoke][yt56]). **[bestätigt]**
- **Statisten kommen seit Staffel 2 über den offiziellen Discord „Unstable Events“** (discord.gg/unstableevents,
  MC-Server unstableevents.net). Das Wiki führt den Discord seit 11.06.2025, öffentlich seit 25.06.2025. Teilnehmer
  verifizieren ihren Java-Account im Spiel ([Unstable Events][wEv], [wUU][wUU]). **[Wiki]**
- **Event-Typen** laut Wiki, mit Discord-Ping-Kürzel ([wEv][wEv]):
  - *Mocap Events (m)*: Spieler laufen an einem Ort herum und werden aufgenommen. Das ist Füllmaterial für Intros
    und Massenszenen.
  - *Recording Events (e)*: kanonische Szenen in echten Folgen. Die erste war Spokes „Galactic Empire“
    ([I Manipulated 1000 Players][yt56], 22.07.2025).
  - *Beta Testing*: Admins (Horace, Lukas) lassen Server und Mechaniken von einigen Spielern testen.
  - *Plot Build Events*: Fans bauen auf einem separaten SMP. Gute Bauten können in Videos landen.
  - *Thumbnail Events*: Statisten stellen Szenen für Thumbnails.
- **Spoiler-Schutz:** Für Statisten werden während der Drehs Einstellungen geändert, zum Beispiel sehen alle Blöcke
  gleich aus oder es laden nur 4 Chunks ([wEv][wEv]). Statisten-Namen werden oft zufällig vergeben
  ([wUU][wUU]). **[Wiki]**
- **Ablauf aus Statistensicht** ([Statist][extra], 6 Min., ca. 845k Aufrufe) **[bestätigt, First-Person]**:
  1. Discord-Ping „everyone record join up“.
  2. Stundenlang in der Warteschlange.
  3. Ausrüstung und Holz werden verteilt („improve your gear from last time“).
  4. Sammeln in einer Box („astral dimension“), dann Teleport ans Set.
  5. Spoke gibt per Voice Regieanweisungen, etwa „do not attack the guy in diamond armor, just focus on the base“,
     „circle around him“ oder „if he turns around, start quick dropping him“.
  6. Hardcore ist an.
  7. Der Statist kennt das Skript nicht und merkt erst hinterher, dass es ein Unstable-Dreh war.
- **Größenordnung:** Spokes Folge hatte zuerst den Titel „1017 Players VS Hardcore Minecraft SMP“. *2 Minecraft
  Pros VS 1000 Players* hatte laut Wiki die meisten Event-Spieler ([wSpoke][wManip], [w2v1000][w2v1000]). Titel mit
  10.000 oder 50.000 Spielern sind Erzählbehauptung. Wahrscheinlich wurden mehrere Event-Wellen aufgenommen und im
  Schnitt vervielfacht. **[Wiki / abgeleitet]**
- **Gegenleistung für Fans:** Sie sind im Kanon dabei und werden gelistet („Thank you … & the players who played
  on the event!“, „& UU TRUSTED“) ([Flame 2v1000][ytF85], [Flame 10k][ytF160]). Manche bekommen die Folge vorab
  zu sehen (Derapchu: „Parrot let me watch his video early“, [wEp][wEp]). **[bestätigt]**

### 1.3 Sets und Bauten

- **Fast alle großen Bauten** stammen von **Team Horace** (Horace_Altman). Das Team baute auch die bekannte ARG
  *Searching For A World That Doesn't Exist*. In der Serie gibt es dazu sogar einen Running Gag über ausgebeutete
  Bauleute ([namu][namu], [Horace][wHorace]). gcores bestätigt, dass alle Bauten von externen Teams oder aus dem
  Events-Discord stammen ([gcores][gcores]). **[Wiki/Presse]**
- **Spezialterrain** wie Great Sea, Far Lands, Mist und Underworld baut ebenfalls Horaces Team ([wUU][wUU]).
  **[Wiki]**
- **Konstruktionen mit Credit:** Gefängnisse von avatardotpng ([Parrot][yt7]), der Tresor von Kenadian
  ([Wemmbu Ep. 3][yt3]) und die Anti-Portal-Maschine von Nullwave ([Wemmbu][ytW154]). Spoke dankt in Ep. 1 Technik-
  und Redstone-Leuten (RaysWorks, Igna778, JKM115, cubicmetre, myreneario7216; [yt1][yt1]). **[bestätigt]**
- **Erfundene Mechaniken** sind Plugin- oder Datapack-Effekte, keine Vanilla-Mechaniken. Den Hinweis darauf
  schreiben die Creator selbst in die Beschreibungen ([yt1][yt1]). Ausnahme: Für *I Broke into Minecraft's Most
  Secure Prison* gilt laut Wiki „every mechanic technically possible in vanilla“ ([wPrison][wPrison]).
  **[bestätigt/Wiki]**
- **Sichtbare HUD-Details** kommen aus Ressourcenpaket und Plugin. Die Hardcore-Herzen sind ein Texturpaket, die
  Bans sind echt im Sinne der Story. Todesnachrichten sind nur in der Nähe sichtbar und ab Staffel 2 von einem
  Wither-Sound begleitet. Proximity-Voice reicht 52 Blöcke ([wUU][wUU]). **[Wiki]**

---

## 2. Dreh

### 2.1 Was belegt ist

- **Dreh in Takes mit Regie über Voice.** Aus Kenadians BTS ([bts][bts]) **[bestätigt]**:
  - Countdown „Three, two, one, go“.
  - Wiederholungen: „Replace the glass. Do it again.“ / „Sorry, that was the wrong reaction … continue from here.“
  - Kontrolle des Bildausschnitts: „How does that look from your point of view?“
  - Hinweise zur Sprechweise: „That was too much inflection“, „say this with the same energy as Jack Black“.
  - Wer nicht spricht, schaltet auf Push-to-Talk, damit Lacher nicht im Ton landen („I've had to mute to avoid
    laughing“).
- **Creative-Werkzeuge am Set** ([bts][bts]) **[bestätigt]**:
  - Darsteller sind im Creative-Modus.
  - Verweilende Tränke werden gespritzt, damit dauerhaft Partikelwolken sichtbar sind.
  - Mobs und Babyvillager werden per Befehl gespawnt und verkleidet: „what's the command so I can disguise all the
    ones I make?“
  - Namensschilder sind *Text Displays*.
  - Die Tickrate ist verändert („the tick rate is insane“).
  - Eine Figur namens „stage crew“ räumt auf und baut um.
  - Für Figurenstimmen wird über einen Voice-Changer nachgedacht.
- **Fan-BTS als Material.** Nach Drehs laden Statisten Bloopers auf YouTube und TikTok hoch ([namu][namu]). Ein Beispiel
  sind Wifies' „Bloopers (Director POV)“ ([wEp][wEp]). Die Videos landen teils auf privat. **[Wiki]**
- **Replay-Aufnahmen:** Laut NamuWiki schneiden alle vier Hauptdarsteller selbst. Ein paar Assistenz-Editoren
  kümmern sich **nur um das Replay-Mod-Material** ([namu][namu]). FlameFrags sucht „recording / editing
  assistants“ ([tw2][tw2]). **[Wiki + bestätigt indirekt]**
- **Zusätzliche POV-Aufnahmen von Nebendarstellern** werden eingeschnitten, zum Beispiel JumperWhos POV in Parrots
  Gefängnisfolge ([wPrison][wPrison]). **[Wiki]**

### 2.2 Was ich ableite (nicht belegt)

- **Freie Kamera und Kamerafahrten** wie Überflüge, Orbit-Shots um Armeen und Establishing-Shots über Bauten stammen
  sehr wahrscheinlich aus Replay-Aufnahmen. In Frage kommen Replay Mod oder Flashback, die eigentliche Aufnahme ist
  First-Person. Welche Software genau benutzt wird, ist **nicht belegt**. **[abgeleitet]**
- **Großbild-Thumbnails** sind Renderings mit volumetrischem Licht, Tiefenunschärfe und Farbabstimmung (siehe §3.4).
  Im Video selbst sieht man überwiegend unauffälliges Vanilla-artiges Bild. Shader-Einsatz in den Folgen ist nicht
  belegt. **[abgeleitet]**
- **Getrennte Drehserver pro Creator** (s.o.) und separate Event- bzw. Testserver legen nahe: Set bauen auf dem
  Bau-Server, in einer Server-Kopie drehen, Event-Szenen auf dem Event-Server aufnehmen. Unstable Events läuft auf
  Java 1.21.6 bis 1.21.11, manche Beta-Tests nur auf 1.21.9 ([wEv][wEv]). Das spricht für Proxy und ViaVersion.
  **[abgeleitet]**
- **Kämpfe:** Hauptfiguren kämpfen echt, aber mit Absprachen. Typisch ist ein einzelner Kampfschwerpunkt pro Szene
  plus Voiceover-Erklärung („I have a special combat style where I use cobwebs“) ([Flame Ep.][trF39]). Die Erzählung
  rechtfertigt im Nachhinein, warum die Kämpfe so ausgehen. **[abgeleitet aus Transkript]**

### 2.3 Fan-Nachbauten der Technik (zur Orientierung, nicht offiziell)

- **UnstableCore** (Paper-Plugin für 1.21.x, Fan-Projekt): Orbital Strike, Pearl Cannon, Chunk-Bans mit Shulkern,
  **Citizens-Kampfbots in Stufe 1–5 mit Mace- und Elytra-Taktik**, `/fakeplayers`, `/nick`, `/skin`,
  Underworld-Dimension, Far Lands, Todesnachrichten nur in Nähe. Benötigt Citizens und ProtocolLib
  ([Modrinth][core]). Für 26.1 ist die Kompatibilität ungeprüft. **[bestätigt, Fan-Projekt]**
- Client-Modpacks, die den Look nachbauen: [Unstable SMP Recreation][recr] u. a. **[Fan]**

---

## 3. Schnitt und Verpackung

### 3.1 Länge (eigene Auswertung der YouTube-Metadaten, 17.12.2026)

| Abschnitt | Folgen | Median-Länge | Median-Aufrufe |
|---|---|---|---|
| Staffel 1 (04/2024–01/2025) | 27 | **216 min** (ab Ep. 5 meist 3–4 h) | 9,3 Mio |
| Staffel 2 (02/2025–02/2026) | 88 | **54 min** | 6,3 Mio |
| „Season 2+“ (ab 02/2026) | 51 | **78 min**, davon 16 Folgen ≥ 2 h, seit 09/2026 mehrfach ≈ 4 h | 7,1 Mio |

NamuWiki bestätigt den Trend: Frühe Folgen dauerten über 3 h, in Staffel 2 rund 1 h, dann wieder 2–4 h. Eine
4-Stunden-Folge kam in einem Monat auf 27 Mio Aufrufe ([namu][namu]). Wemmbus *How I Saved the World's Largest
Minecraft Server* (239 min) steht bei 35,9 Mio. Lange Laufzeit und gutes Abschneiden schließen sich hier offenbar
nicht aus. Eine Analyse erklärt das mit Watchtime: YouTube belohnt lange Sehdauer ([Analyse Wemmbu][anaW]).
**[bestätigt (Metadaten)/Wiki]**

### 3.2 Aufbau einer Folge (aus Transkripten von 4 Folgen + Analysevideo)

1. **Cold Open mitten in der Handlung, 10–30 s.** **[bestätigt, Transkripte]**
   - Parrot: „This is Paragon, the perfect Minecraft prison … built for one sole purpose, to trap me forever.“
     ([trParagon][trP])
   - FlameFrags: „I'm currently falling 80 blocks onto a dripstone trap …“ ([trF39][trF39])
   - Wemmbu zeigt zuerst Kampf-Ausschnitte und schneidet dann zurück: „But to understand why … we need to go back
     to before the battle even began.“ ([trW86][trW86])
2. **Voiceover in der ersten Person und Vergangenheitsform** trägt die Erzählung, zum Beispiel „Over the past few
   weeks, I've recruited hundreds of players…“ ([Spoke][trS56]). Dazwischen läuft Live-Dialog aus dem Proximity
   Voice im Spiel. Die Zeitsprünge sind erzählt („I spent the next few days prepping potions…“). **[bestätigt]**
3. **Eskalation in Phasen.** Jeder Versuch ist größer und riskanter als der vorige. Paragon hat fünf
   Fluchtversuche mit steigender Komplexität ([Analyse $100K][ana100]). **[Analyse]**
4. **Ein wiederkehrendes Objekt als emotionaler Anker.** In Paragon ist das ein Fernrohr: früh eingeführt, in der
   Mitte zurückgeholt, am Ende Auflösung ([ana100][ana100], bestätigt im Transkript [trP][trP]). **[Analyse+bestätigt]**
5. **Ein übermächtiger, klug wirkender Gegenspieler** („tracking every item in your inventory“). **[Analyse]**
6. **Das Finale ist emotional, nicht nur Action**, dazu ein Cliffhanger oder Hinweis auf die nächste POV-Folge.
   **[Analyse/abgeleitet]**
7. **Kapitelmarken** in der Beschreibung sind verbreitet, zum Beispiel 10 Kapitel in Spokes Ep. 1 ([vh1][vh1]).
   **[bestätigt]**
8. **Untertitel:** Es gibt nur YouTube-Auto-Untertitel, keine offiziellen Untertitel ([namu][namu]). **[Wiki]**
9. **Ton:** Viel Minecraft-OST (C418, Lena Raine; „Creator Safe Music, used courtesy of Mojang Studios“).
   **[bestätigt]**
   - Musikbibliotheken: Epidemic Sound, Storyblocks, Artlist, Soundstripe, Envato.
   - CC-BY-Soundtracks mit genauer Lizenzliste, etwa Enderal oder Wemmbus Google-Doc mit allen CC-4.0-Lizenzen.
   - **Eigene Themes** bei Haus-Komponisten: AZALI (Wemmbu), Nombra101 und NourOSTs (FlameFrags), Tsynphonia
     (Parrot) ([Belege][ytW154], [ytF160][ytF160], [yt112][yt112], [ytW164][ytW164]).
   - Spoke nutzte für eine Kriegsfolge fast den ganzen Hollow-Knight-OST ([ytS166][ytS166]).
   - Jede Figur hat damit ein eigenes musikalisches Leitmotiv. NamuWiki führt eine OST-Liste ([namu][namu]).

### 3.3 Titel

Auswertung aller 166 Titel ([wEp][wEp]) **[bestätigt, eigene Zählung]**:

| Muster | Anzahl | Beispiele |
|---|---|---|
| „I …“ (Ich-Erzählung, Perfekt) | 72 | *I Became King of the Unstable SMP*, *I Faked My Death on a Hardcore Minecraft SMP* |
| Zahl / „VS“ | 34 | *2 Minecraft Pros VS 1000 Players*, *1000 Players Simulate THE PURGE in Minecraft* |
| Suche / Flucht / Jagd | 18 | *Escaping Paragon: The Perfect Minecraft Prison*, *Searching for a Vault that Doesn't Exist* |
| „Unstable SMP: …“ (Arc-Finale, Kriege) | 13 | *Unstable SMP: Civil War FINALE* |
| „How I …“ | 11 | *How I SURVIVED the Unstable SMP* |

- 117 von 166 Titeln enthalten das Wort „Minecraft“, gern mit Superlativ: „Minecraft's Most Secure / Largest /
  Deadliest …“.
- Einzelne Wörter stehen in Großbuchstaben zur Betonung, etwa „DESTROYED“ oder „REVENGE“.
- Die Zahlen werden immer größer: 100, dann 1000, 2500, 10.000 und schließlich 50.000 Spieler.
- Es gibt Paradox-Titel: *Hunting a Minecraft Player Who Doesn't Exist*.
- Titel werden nach dem Upload geändert. Spokes Folge hieß zuerst *1017 Players VS Hardcore Minecraft SMP*
  ([wManip][wManip]).
- Die Beschreibung enthält bei Parrot SEO-Text („a new and original Minecraft idea like HermitCraft or
  Lifesteal …“), die Mitgliederliste und den Staged-Disclaimer ([yt112][yt112]).

### 3.4 Thumbnails (5 Stück gesichtet) **[abgeleitet]**

- **Kein Text.** Stattdessen stehen ein oder zwei Figuren groß im Vordergrund, dahinter ein riesiges Set oder eine
  Armee als Kulisse.
- Gerendert, nicht als Screenshot: Wolken, Gegenlicht, Partikel, Unschärfe, satte Farben.
- **Farbcodierte Fraktionen** stehen sich symmetrisch gegenüber, etwa blau gegen rot.
- Armeen im Hintergrund wirken wie **vervielfältigte identische Modelle**. Das passt dazu, dass man sie im
  Renderprogramm dupliziert, statt 1000 Spieler zu posieren.
- Belegt ist: Thumbnails entstehen teils auf **Thumbnail Events** mit Fans ([wEv][wEv]). FlameFrags nennt einen
  Thumbnail-Credit, minutetech ([ytF39][ytF39]). **[bestätigt]**

### 3.5 Upload-Rhythmus und Abstimmung zwischen den Kanälen

- **Kein fester Plan, kein Zeitslot.** Pro POV kommt etwa alle 3–5 Wochen eine Folge ([namu][namu]). Meine Messung:
  - Median-Abstand Spoke 25 Tage, Parrot 22, FlameFrags 13 (zuletzt 20), Wemmbu 13.
  - **Serienweit erscheint alle 4–6 Tage eine Folge.** **[bestätigt (Metadaten)]**
- **Gleiche Ereignisse aus mehreren Perspektiven in kurzem Abstand** **[bestätigt (Daten), Wiki]**:
  - *Orbital Strike Cannon vs Unstable SMP* (Wemmbu, 20.08.2025) und *Minecraft Pro VS Orbital Strike Cannon*
    (Flame, 21.08.2025).
  - Wemmbus Fake-Tod (13.09.2025), danach Flame mit *Hunting a Player Who Faked His Death* (27.09.2025).
  - *2 VS 1000* (Flame, 01.11.2025) und *2 Pros VS 1000* (Wemmbu, 08.11.2025).
  - Doppelte Uploads am selben Tag, etwa am 21.01.2025, 03.05.2025 und 28.05.2025.
  - Kriegsfinale als Kette über alle vier Kanäle (Okt.–Dez. 2026).
- **Disclaimer als Strategie:** Jede Folge trägt den Staged-Hinweis. Nach einer Analyse ist das ein Grund, warum
  das Publikum das Scripting akzeptiert: „people didn't hate scripted content, they just hated being lied to“
  ([anaW][anaW]). **[bestätigt + Analyse]**
- **Zweitverwertung:** Supercuts ganzer Arcs (Wemmbu, Spoke), Bloopers von Nebendarstellern ([wEp][wEp]).

---

## 4. Checkliste für das eigene Setup

Rahmen: ein Linux-PC mit 6 Kernen, auf dem Paper 26.1 läuft (Spiel- und Testwelt, siehe `docs/server-betrieb.md`).
Dazu eine Handvoll Spieler, Claude als KI-Bot-Darsteller und Simple Voice Chat, das schon installiert ist. Die
Unstable-Methoden sind auf diese Größe heruntergebrochen.

### 4.1 Pre-Production

- [ ] **Serienbibel**: Welt, Regeln (z. B. ein Leben), Fraktionen, Farbcodes und Leitmotive pro Figur.
      Vorlage: [unstable-storyline.md](unstable-storyline.md), §4.
- [ ] **Bogenplan für 3–5 Folgen**, rückwärts vom emotionalen Ende geplant. Pro Folge gehören dazu: ein Cold-Open-Moment,
      3–5 Eskalationsstufen, ein Anker-Objekt und ein Cliffhanger, der zur nächsten POV-Folge führt.
- [ ] **Skript als Tabelle** mit Spalten für Szene, Ort, Figuren, Zeilen, Aktion, Kameraplan, Requisiten und
      Befehle. Zeilen nur für Schlüsselmomente schreiben, den Rest stichwortartig vorgeben und improvisieren lassen
      (so wie bei Unstable).
- [ ] **Claude als Darsteller:** Szene, Figur und Zeilen als Kontext übergeben. Den Bot nur Schlüsselzeilen
      sprechen lassen und für Bewegung Wegpunkte oder Befehle vorgeben, nichts frei entscheiden lassen. Im Chat
      oder Flüstermodus muss klar sein, dass gedreht wird.
- [ ] **Voiceover-Skript getrennt** schreiben, in der ersten Person und Vergangenheitsform. Es wird **nach** dem Dreh
      über die Aufnahmen gesprochen.
- [ ] **Sets** in der Testwelt `server-test` bauen und testen. Vor dem Dreh einen Weltstand sichern, damit man
      Takes zurücksetzen kann (Gegenstück zu „Replace the glass, do it again“).
- [ ] **Statisten** sind Freunde, Klassenkameraden oder ein kleiner Discord. Dafür gelten:
      - feste Termine
      - ein **Kit-Befehl**
      - ein Sammelraum („Box“), aus dem per Teleport ans Set geholt wird
      - **kein Skript, nur Regieanweisungen per Voice** (das reicht laut Statistenvideo)
      - Credit in der Beschreibung
- [ ] **Recht:** Minderjährige Mitspieler und Stimmen nur mit Einverständnis. Musik nur aus der Mojang-Liste
      „Creator Safe“, der YouTube Audio Library oder CC-BY mit Lizenzliste in der Beschreibung. Den
      **„staged“-Disclaimer** übernehmen.

### 4.2 Dreh

- [ ] **Aufnahme doppelt:** Jeder Darsteller nimmt seine First-Person-Ansicht mit OBS auf, den Ton separat oder als
      Spur. Zusätzlich zeichnet **ein Kameraclient** eine **Replay-Datei** auf (Flashback oder Replay Mod; welche
      Version 26.1 unterstützt, vor dem Dreh prüfen). Kamerafahrten und Freecam kommen später aus dem Replay.
      Der Kameraclient kann ein Zuschauer-Account im Spectator-Modus sein.
- [ ] **Voice im Replay:** Prüfen, ob Simple Voice Chat im gewählten Replay-Tool mit aufgezeichnet wird. Sonst den
      Discord- oder SVC-Ton per OBS separat aufnehmen und über einen **Synchron-Klatscher** anlegen, etwa ein
      Glockenschlag oder Feuerwerk zu Take-Beginn.
- [ ] **Regie-Routine wie im BTS:** Countdown „3, 2, 1, los“, wer nicht spricht, schaltet auf Push-to-Talk, nach
      jedem Take fragen, ob es aus allen POVs gut aussah, und gute Improvisationen behalten.
- [ ] **Set-Werkzeuge** (alle serverseitig, passend zur Projektregel ohne Client-Mod):
      - `/tick freeze` und `/tick step` zum Einfrieren von Massenszenen
      - Gamerules wie `doDaylightCycle false`, `doWeatherCycle false` und `doMobSpawning false`, damit die Takes
        zusammenpassen
      - Text Displays als Namensschilder
      - Partikel per Befehl statt Trankwolken
      - die `/nametag`-Funktion des eigenen Plugins
- [ ] **Kämpfe:** Choreografie in Beats, etwa Annäherung, Treffer und Wende. Der Ausgang ist abgesprochen, die
      Einzelschläge sind frei. Wichtige Kämpfe mehrfach drehen und das Beste schneiden. Die Hauptfigur hat
      „plot armor“ (Resistenz-Effekt oder `/effect`), Statisten können echt sterben.
- [ ] **Eine Kameraeinstellung pro Ort vorplanen:** Establishing-Shot (Replay-Flug), Halbtotale und
      First-Person-Gegenschnitt.

### 4.3 Große Armeen bei begrenzter CPU

Unstable füllt Massenszenen mit **echten Fans in Event-Wellen** und vervielfacht sie im Schnitt und im Thumbnail.
Das ist zum Teil belegt und zum Teil abgeleitet. Für 6 Kerne heißt das:

- [ ] **Nah vorne echte Akteure, hinten Kulissen:** Spieler, Claude und wenige Bots stehen vorne. Dahinter stehen
      **KI-lose Statisten**: Entities mit `NoAI:1`, `Silent:1` und `Invulnerable:1`, Rüstungsständer mit Rüstung und
      Köpfen, Citizens-NPCs mit Skin und ohne Pfadfindung. Falls es in 26.1 die **Mannequin-Entität** mit
      Spieler-Skin gibt (eingeführt in 1.21.9), lohnt ein Test.
- [ ] **Bewegung billig vortäuschen:**
      - Mobs mit `NoAI` per Befehl oder Teleport-Schritten um ein paar Blöcke bewegen.
      - Statistenreihen nur im Hintergrund wackeln lassen.
      - Die Kamera bewegt sich statt der Menge (Replay-Fahrt an einer statischen Armee entlang).
- [ ] **Reserven:** Bots, die nicht im Bild sind, ausloggen. Spawn- und View-Distance am Set senken,
      `simulation-distance` gering halten und nur die Set-Chunks laden.
- [ ] **Mehrfachbelichtung (Compositing):**
      - Dieselbe Kamerafahrt aus dem Replay mehrmals rendern, dazwischen die gleiche kleine Gruppe an anderen
        Positionen aufstellen.
      - Mit `/tick freeze` und fester Tageszeit bleiben Licht und Wolken identisch.
      - Die Ebenen im Schnittprogramm mit Masken übereinanderlegen. Kdenlive oder DaVinci Resolve laufen beide
        unter Linux.
- [ ] **Off-Screen-Erzählung:** „10.000 Spieler“ erzählt man per Voiceover und Totale. Die Kämpfe zeigt man an
      wenigen Stellen nah. So macht es Unstable auch: Die Zahl im Titel ist Behauptung.
- [ ] **Schwere Jobs nacheinander und mit `nice -n 10`** laufen lassen: Rendern, Bots, Server und Client nicht
      gleichzeitig unter Volllast.

### 4.4 Schnitt und Verpackung

- [ ] **Cold Open** mit dem stärksten Moment, unter 30 s, danach „to understand why … we need to go back“.
- [ ] Das **Voiceover** trägt die Handlung, dazwischen O-Ton-Dialog. Die Länge richtet sich nach der Story. Für den
      Anfang sind 20–40 min realistisch, Unstable liegt im Median bei 54–78 min.
- [ ] **Leitmotiv-Musik pro Figur** und Minecraft-OST für Ruhe und Atmosphäre. Kapitelmarken in die Beschreibung.
- [ ] **Deutsche Untertitel selbst erstellen.** Unstable liefert keine, das ist für eine deutsche Serie ein
      möglicher Vorteil.
- [ ] **Titel** in der Ich-Form oder mit Zahl/VS plus Superlativ. Beispiel: „Ich wurde Herrscher des Nethers“,
      „1 Ritter gegen 100 Piglins“.
- [ ] **Thumbnail ohne Text:** 1–2 Figuren groß vorne, Set oder Armee dahinter, Fraktionsfarben. Rendern mit
      Blender oder Mine-imator (abgeleitet). Armeen duplizieren statt posieren.
- [ ] **Beschreibung:** Mitwirkende, Musik-Credits mit Lizenzen, Staged-Disclaimer, Hinweis auf „Mechaniken nur auf
      diesem Server“.
- [ ] **Rhythmus:** Lieber verlässlich alle 2–4 Wochen. Wenn mehrere Leute eigene POV-Kanäle haben, dasselbe
      Ereignis aus zwei Sichten im Abstand von 1–14 Tagen veröffentlichen.
- [ ] **Zweitverwertung:** Bloopers, Shorts vom Cold Open, später ein Supercut des Arcs.

---

## Quellen

[gcores]: https://www.gcores.com/articles/220961
[wUU]: https://unstable-universe-mc.fandom.com/wiki/Unstable_Universe
[wEp]: https://unstable-universe-mc.fandom.com/wiki/Episode_Order
[wEv]: https://unstable-universe-mc.fandom.com/wiki/Unstable_Events
[wHorace]: https://unstable-universe-mc.fandom.com/wiki/Horace_Altman
[wManip]: https://unstable-universe-mc.fandom.com/wiki/I_Manipulated_1000_Players_on_the_Unstable_SMP
[w2v1000]: https://unstable-universe-mc.fandom.com/wiki/2_Minecraft_Pros_VS_1000_Players
[wPrison]: https://unstable-universe-mc.fandom.com/wiki/I_Broke_into_Minecraft%27s_Most_Secure_Prison
[namu]: https://namu.wiki/w/Unstable%20SMP
[tw1]: https://x.com/FlameFrags/status/1973166744777924632
[tw2]: https://x.com/lumibonYT/status/2050875584268341441
[bts]: https://www.youtube.com/watch?v=ZmY6Me2HtvU
[extra]: https://www.youtube.com/watch?v=Nop-G2HlDB0
[anaW]: https://www.youtube.com/watch?v=ZmhgKVXKvec
[ana100]: https://www.youtube.com/watch?v=axxeYo5YW5I
[yt1]: https://www.youtube.com/watch?v=wG9dbWNsems
[yt3]: https://www.youtube.com/watch?v=s4Qm81fKfyk
[yt7]: https://www.youtube.com/watch?v=6dtNsa-MGs8
[yt56]: https://www.youtube.com/watch?v=09kYLH4QQ24
[yt112]: https://www.youtube.com/watch?v=2WusTNLmBpE
[ytF39]: https://www.youtube.com/watch?v=Vhnn_sG7xUk
[ytF85]: https://www.youtube.com/watch?v=YCxuX6G7FcA
[ytF160]: https://www.youtube.com/watch?v=ZT-k42SC7L0
[ytW154]: https://www.youtube.com/watch?v=5hG_nAYEC2g
[ytW164]: https://www.youtube.com/watch?v=rRcSULCJcAI
[ytS166]: https://www.youtube.com/watch?v=FZcTjE_PdBU
[trP]: https://www.youtube.com/watch?v=CNzhqZu3DIs
[trF39]: https://www.youtube.com/watch?v=Vhnn_sG7xUk
[trW86]: https://www.youtube.com/watch?v=YFmakMh8sWU
[trS56]: https://www.youtube.com/watch?v=09kYLH4QQ24
[vh1]: https://videohighlight.com/v/wG9dbWNsems
[core]: https://modrinth.com/mod/unstablecore
[recr]: https://modrinth.com/mod/unstablesmp

- Fan-Wiki: [Unstable Universe][wUU], [Episode Order][wEp], [Unstable Events][wEv], [Horace_Altman][wHorace],
  [I Manipulated 1000 Players][wManip], [2 Pros VS 1000][w2v1000], [Most Secure Prison][wPrison]
  (gelesen per `api.php?action=parse&prop=wikitext`)
- Presse/Wiki: [gcores 220961][gcores] (chinesisch), [NamuWiki][namu] (koreanisch)
- Creator: FlameFrags-Tweets [30.09.2025][tw1] und [03.05.2026 (Retweet)][tw2], Videobeschreibungen
  ([Spoke Ep. 1][yt1], [Wemmbu Ep. 3][yt3], [Parrot Prison][yt7], [Spoke 1000][yt56], [Parrot King][yt112],
  [Flame Immortal][ytF39], [Flame 2v1000][ytF85], [Flame 10k][ytF160], [Wemmbu Saved][ytW154],
  [Wemmbu Nether][ytW164], [Spoke End vs Nether][ytS166])
- BTS/Statist: [Kenadian BTS & Bloopers][bts] (01.06.2025), [„joining unstable smp without the script“][extra]
- Analysen: [How Wemmbu Broke Scripted Minecraft Content][anaW], [How This Minecraft YouTuber Made $100K (Parrot)][ana100]
- Transkripte (YouTube-Auto-Untertitel, per youtube-transcript-api): [Paragon][trP], [Flame Immortal][trF39],
  [Wemmbu 2v1000][trW86], [Spoke 1000][trS56], [50,000 Player War](https://www.youtube.com/watch?v=-YEo4K3UcRk)
- Fan-Tools: [UnstableCore][core], [Unstable SMP Recreation][recr]
- Metadaten (Länge, Aufrufe) aller 166 Folgen: YouTube-Watch-Seiten (`videoDetails.lengthSeconds`), 17.12.2026
