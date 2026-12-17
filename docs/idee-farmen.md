# Idee: Riesige Farmen zu kaufen (noch nicht gebaut)

Von BoyBen2026, 16.12.2026.

## Was

Im Markt gibt es fertig gebaute **riesige Farmen für nützliche Güter**, die man danach tauschen oder an den Markt
verkaufen kann. Gekauft wird ein **Bauplan als Item**, das man im Inventar tragen kann. Rechtsklick zeigt den Umriss,
Schleichen + Rechtsklick baut die Farm. Die Technik dafür (Bauwerke, Bauplan, Umriss, Platzprüfung) steckt schon im
Plugin (`Bauwerke.java`). Es fehlen nur die Farmen selbst.

## Wie sie funktionieren

**Echte Vanilla-Farmen** (Beobachter, Kolben, Trichter, Kisten), so wie man sie selbst bauen würde. Ideen:
- Zuckerrohr
- Melone und Kürbis
- später vielleicht Eisen

Jede Farm wird zuerst in der Testwelt (`server-test/`) gebaut und mit Zeitraffer (`/tick sprint`, hohe
`randomTickSpeed`) gemessen. In den Markt kommt nur, was nachweislich läuft. Gespeichert wird mit
`/bauwerk speichern <id> x1 y1 z1 x2 y2 z2`. Die Datei kommt nach `plugin/src/main/resources/bauwerke/`, und der
Eintrag in `Bauwerke.ANGEBOT`.

## Preis: sehr hoch

**Preis = 2 × (Materialwert + Ertrag bei 20 Stunden Laufzeit, wenn man alles verkauft)**

- **Materialwert:** jeder Block der Farm zum Marktpreis, automatisch aus der Struktur gezählt.
- **Ertrag:** gemessene Items pro Stunde × Verkaufspreis × 20 Stunden. 20 Stunden sind etwa eine Woche Spielen;
  Farmen laufen nur, wenn jemand in der Nähe ist.
- **Mal 2,** weil man sie fertig gebaut bekommt.
- Im Markt zeigt das Fenster beim Drüberfahren, was die Farm macht, wie viel sie pro Stunde schafft, wie groß sie ist
  und wie sich der Preis zusammensetzt.

## Verworfen

- Enderperlen-Kanone: bringt nichts.
- Orbitalschlag-Kanone: eine echte Redstone-Version ist zu empfindlich, um sie verlässlich zu bauen.
