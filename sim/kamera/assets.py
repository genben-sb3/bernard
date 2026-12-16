"""Lädt alle Asset-Objekte außer Sounds (die braucht der stumme Testclient nicht)."""
import hashlib, json, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
B = Path('/home/ben/.cache/bernard-kamera/client/assets')
idx = json.load(open(next((B / 'indexes').glob('*.json'))))['objects']
noetig = {k: v for k, v in idx.items() if not k.startswith(('minecraft/sounds/', 'minecraft/music/', 'minecraft/records/'))}
def hol(v):
    h = v['hash']; z = B / 'objects' / h[:2] / h
    if z.exists(): return 0
    z.parent.mkdir(parents=True, exist_ok=True)
    d = urllib.request.urlopen(f'https://resources.download.minecraft.net/{h[:2]}/{h}').read()
    assert hashlib.sha1(d).hexdigest() == h
    z.write_bytes(d); return len(d)
with ThreadPoolExecutor(16) as p: groesse = sum(p.map(hol, noetig.values()))
print(len(noetig), 'von', len(idx), 'Objekten,', groesse // 1_000_000, 'MB geladen')
