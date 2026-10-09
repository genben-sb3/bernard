# 014: Kein Endlos-Kreisen um einen unerreichbaren Stamm

**Status:** erledigt · **Blockiert von:** – · **Version:** 1 · **Priorität:** vor Spec 013, verfälscht sonst die Messläufe zu Stufe 1 (Ticket 07)

## Problem
Im Messlauf zu Stufe 1 mit Ticket 012 hatte Bernard nach 671 s alles außer Holz. Danach hing er 19 Minuten bis zum Zeitlimit in einer Schleife: 797 Mal „Sammeln: nehme dark_oak_log bei (-21, 64, 1)“, gleich darauf „Stamm … ist zu hoch“, und von vorn. Er stand in einem Schacht, den er beim Steinsammeln selbst gegraben hatte.

Ursache: `goto` aus mineflayer-pathfinder meldet „kein Weg“ mit 0 Schritten als Erfolg. `zumStamm` kam deshalb ohne Fehler zurück. Der Fall „zu hoch“ beendete nur die Säule, und der Stamm kam nie auf die Liste „unerreichbar“. Darum meldete `sammle` auch nie „nichts gefunden“, und das Weiterziehen aus Vorhaben-Ticket 05 griff nicht.

## Umgesetzt
- `zumStamm` prüft nach dem Weg selbst, ob Bernard angekommen ist.
- Erreicht Bernard von einer Säule keinen einzigen Stamm, ist das ein Fehlschlag, und die ganze Säule gilt als unerreichbar.
- Szenario `schacht`: Bernard steckt in einem 1×1-Schacht, 3 tief. Auf „hol 3 Holz“ versucht er jeden der drei Bäume einmal und meldet nach 3 s „Ich finde hier kein Holz mehr“. Vorher waren es 60 Versuche in 90 s ohne Meldung.

## Noch offen (eigenes Ticket, wenn gewünscht)
- Beim Steinsammeln gräbt Bernard senkrecht nach unten und kommt aus dem Schacht nicht mehr heraus, weil er unterwegs nichts baut und nichts abbaut. Weiterziehen hilft ihm dann auch nicht. Er sollte entweder keinen solchen Schacht graben oder sich heraus graben bzw. bauen können.
- Das `goto`-Verhalten betrifft jede Stelle, die `bot.pathfinder.goto` benutzt. Hier ist es nur beim Baumfällen abgefangen.
