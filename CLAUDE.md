# MinecraftBernard

Mineflayer-Bot „Claude“ (Windy-Snow) plus Paper-Plugin für den Server „Schneedorf“. Code und Doku auf Deutsch.

- `CONTEXT.md`: Glossar. Begriffe daraus benutzen.
- `docs/server-plugin.md`: Plugin-Module, Bauen, Server-Fallen. Lesen, bevor du am Plugin oder an Redstone arbeitest:
  Kolben laufen nur in Grundstücken (GriefPrevention), Grim verwirft Klicks von Test-Bots ohne `/cheats an`.
- `docs/server-betrieb.md`: Server und Claude starten/stoppen, RCON, playit, Testwelt.
- `docs/claude-als-kopf.md`: wie der Bot Claude aufruft.

Prüfen:
- `npm run check`: Typen, Vitest, Plugin-Build. Läuft auch als Pre-commit-Hook (`betrieb/hooks`).
- `npm run test:welt`: Plugin in der echten Testwelt (dauert Minuten).
- Neues Plugin einspielen: Jar nach `server-spiel/plugins/`, dann `betrieb/neustart-paper.sh` (danach `betrieb/starte-claude.sh` und `betrieb/starte-wachen.sh`).
- RCON: `node betrieb/rcon.mjs [--test] "<befehl>"`. Auf Server warten: `betrieb/warte-auf-port.sh <port> [an|aus]`.
- Die Testwelt ist flach mit Boden bei y=−64. Was unter dem Spawn liegt, lässt sich dort nicht bauen.
