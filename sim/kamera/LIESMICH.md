# Kamera: Claude im echten Minecraft-Client ansehen

Für Dinge, die nur der echte Client zeigt (Skin, Zipfelmütze, Gesicht). Läuft ohne Bildschirm und ohne Root:
ein lokal entpacktes Xvfb, der offizielle Client 26.1.2 offline als Spieler „Kamera“, Bilder direkt aus dem
Bildspeicher von Xvfb. Alles Heruntergeladene liegt in `~/.cache/bernard-kamera`.

```sh
# einmalig: Xvfb holen (ohne Installation) und Client-Dateien laden
mkdir -p ~/.cache/bernard-kamera/xvfb && (cd ~/.cache/bernard-kamera/xvfb && apt-get download xvfb && dpkg -x xvfb_*.deb root)
python3 -I sim/kamera/starte_client.py --nur-laden && python3 -I sim/kamera/assets.py
node sim/kamera/servers.mjs      # Serverliste: Ressourcenpaket automatisch annehmen

# jedes Mal: virtueller Bildschirm, Client, Szene
/home/ben/.cache/bernard-kamera/xvfb/root/usr/bin/Xvfb :77 -screen 0 1280x720x24 -fbdir /home/ben/.cache/bernard-kamera/xvfb/fb +extension GLX -nolisten tcp &
python3 -I sim/kamera/starte_client.py &      # Bot-Eingang localhost:25569; Testwelt: KAMERA_SERVER=localhost:25568
npx tsx sim/kamera/szene.ts                   # Bilder nach /tmp/mc-bilder/
```

- `tp … facing` rechnet von den Füßen aus. Die Szene berechnet Blickrichtung und Neigung deshalb selbst.
- Der Client braucht die Asset-Objekte außer Sounds, sonst stürzt er beim Laden ab.
