"""Lädt den offiziellen Minecraft-Client 26.1.2 (Bibliotheken, Asset-Index) nach /home/ben/.cache/bernard-kamera/client und startet ihn offline
auf dem virtuellen Bildschirm, direkt verbunden mit dem Spielserver. Nur zum Ansehen der Zipfelmütze."""
import hashlib, json, os, subprocess, sys, urllib.request
from pathlib import Path

BASIS = Path('/home/ben/.cache/bernard-kamera/client')
SPIEL = Path('/home/ben/.cache/bernard-kamera/spiel')
ver = json.load(urllib.request.urlopen('https://piston-meta.mojang.com/v1/packages/80bb32e704c07fb2c44066a2c1774cb460d7e22b/26.1.2.json'))

def lade(url, ziel, sha1=None):
    ziel = Path(ziel)
    if ziel.exists() and (not sha1 or hashlib.sha1(ziel.read_bytes()).hexdigest() == sha1):
        return ziel
    ziel.parent.mkdir(parents=True, exist_ok=True)
    daten = urllib.request.urlopen(url).read()
    if sha1 and hashlib.sha1(daten).hexdigest() != sha1:
        raise SystemExit(f'Prüfsumme falsch: {url}')
    ziel.write_bytes(daten)
    return ziel

def erlaubt(regeln):
    if not regeln:
        return True
    ok = False
    for r in regeln:
        passt = all(r.get('os', {}).get(k) in (None, v) for k, v in {'name': 'linux', 'arch': 'x86_64'}.items()) and 'features' not in r
        if passt:
            ok = r['action'] == 'allow'
    return ok

klassen = []
for lib in ver['libraries']:
    if not erlaubt(lib.get('rules')):
        continue
    art = lib.get('downloads', {}).get('artifact')
    if art:
        klassen.append(str(lade(art['url'], BASIS / 'libraries' / art['path'], art['sha1'])))
cl = ver['downloads']['client']
klassen.append(str(lade(cl['url'], BASIS / 'client-26.1.2.jar', cl['sha1'])))
idx = ver['assetIndex']
lade(idx['url'], BASIS / 'assets' / 'indexes' / f"{idx['id']}.json", idx['sha1'])
SPIEL.mkdir(parents=True, exist_ok=True)
optionen = SPIEL / 'options.txt'
if not optionen.exists():  # Begrüßungsbildschirme überspringen
    optionen.write_text('onboardAccessibility:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\ntutorialStep:none\nnarrator:0\nrenderDistance:8\npauseOnLostFocus:false\nguiScale:2\nsoundCategory_master:0.0\n')
print(len(klassen), 'Bibliotheken bereit; Main:', ver['mainClass'], flush=True)
if '--nur-laden' in sys.argv:
    raise SystemExit
java = '/home/ben/MinecraftBernard/.tools/java/bin/java'
befehl = [java, '-Xmx2G', '-cp', ':'.join(klassen), ver['mainClass'],
          '--username', 'Kamera', '--version', '26.1.2', '--gameDir', str(SPIEL),
          '--assetsDir', str(BASIS / 'assets'), '--assetIndex', idx['id'], '--accessToken', '0',
          '--userType', 'legacy', '--versionType', 'release', '--width', '1280', '--height', '720',
          '--quickPlayMultiplayer', os.environ.get('KAMERA_SERVER', 'localhost:25569')]  # Testwelt: KAMERA_SERVER=localhost:25568
os.execvpe(java, befehl, {**os.environ, 'DISPLAY': ':77', 'LIBGL_ALWAYS_SOFTWARE': '1'})
