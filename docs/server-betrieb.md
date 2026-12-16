# Server-Betrieb: zwei Eingänge, Online-Modus, playit.gg

## Aufbau

| Teil | Adresse | Wofür |
|---|---|---|
| Spieler-Eingang (`proxy-tor/`, Velocity) | `0.0.0.0:25570` | Online-Modus: Mojang prüft jedes Konto. Niemand kann sich als BoyBen2026 ausgeben. |
| Bot-Eingang (`proxy-bots/`, Velocity) | `127.0.0.1:25569` | Ohne Prüfung, aber nur von diesem PC erreichbar. Hier meldet sich Claude an. |
| Paper-Server (`server-spiel/`) | `127.0.0.1:25567` | Nimmt nur Verbindungen über die Eingänge an (Velocity-Weiterleitung mit gemeinsamem Geheimnis). |
| RCON | `127.0.0.1:25577` | Nur lokal, langes zufälliges Passwort in `server-spiel/server.properties`. |
| Ressourcenpaket | `0.0.0.0:25580` | Liefert die Zipfelmütze aus (nur Lesen). |

Geprüft: Ein falscher „BoyBen2026“ fliegt am Spieler-Eingang raus („not logged into your Minecraft account“), direkt am
Paper-Server ebenfalls („requires you to connect with Velocity“), und der Bot-Eingang ist aus dem Netz nicht erreichbar.

- Claude gehorcht nur BoyBen2026 (`kumpel` in `config/bernard.json`).
- ViaVersion lässt neuere Clients (26.2–26.4) auf den 26.1.2-Server.

## Starten und stoppen

```sh
./betrieb/starte-server.sh    # Paper, dann beide Eingänge (alles mit nice -n 10)
npm run bernard               # Claude (Windy-Snow) über den Bot-Eingang
./betrieb/stoppe-server.sh
```

## Öffentlich über playit.gg

| Was | Öffentliche Adresse | Tunnel |
|---|---|---|
| Spiel | `cried-shuffling.tun.ply.gg` (ohne Port, per SRV-Eintrag) | Minecraft Java → `127.0.0.1:25570` |
| Sprachchat (Simple Voice Chat) | `cried-corrective.tun.ply.gg:5952` | UDP → `127.0.0.1:24454` |

- Der Agent liegt in `~/.local/share/playit/` und heißt im Dashboard „Claude Server“. `./betrieb/starte-server.sh` startet ihn mit.
- In der kostenlosen Version gehen nur Minecraft-Java- und UDP-Tunnel. playit lässt auf Minecraft-Tunneln nur Minecraft-Verkehr durch.
- Deshalb liegt das **Ressourcenpaket auf GitHub** (github.com/genben-sb3/bernard-ressourcenpaket). Jede Version hat einen eigenen Release-Tag mit Prüfsumme. Nach einer Änderung an Mütze oder Gesicht: `./betrieb/paket-veroeffentlichen.sh`, dann den Server neu starten.
- Alle Spieler kommen über den Tunnel scheinbar von 127.0.0.1. Deshalb erlaubt GriefPrevention bis zu 100 Spieler pro IP. Gebannt wird über das Mojang-Konto, nicht über die IP.
- Sprachchat braucht beim Spieler die Mod „Simple Voice Chat“. Ohne Mod kann man normal spielen, nur nicht sprechen.

## Testwelt

`server-test/` ist eine flache Schneewelt, nur lokal (`127.0.0.1:25568`). Dort steht der Spawn-Entwurf „Winterdorf-Platz“
(`spawn/baue_spawn.py`, Fotos in `spawn/fotos/`). Der Spawn lässt sich mit
`python3 -I spawn/baue_spawn.py <server-ordner> <x> <boden-y> <z>` auch in einer anderen Welt bauen.
