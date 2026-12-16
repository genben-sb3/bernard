"""Baut den Spawn „Winterdorf-Platz“ per RCON in eine Welt.

Aufruf: python3 -I spawn/baue_spawn.py [server-ordner] [mitte-x] [boden-y] [mitte-z]
Standard: server-test, Mitte 0/-57/0 (Oberfläche der flachen Schneewelt). Der Boden-y ist der oberste feste Block.

Aufbau: Tannenbaum mit Schmuck und Stern in der Mitte, gepflasterter runder Platz mit Bänken und Schneeflecken,
vier Marktstände auf den Diagonalen (einer mit Markthändler), vier Laternenwege, Willkommenshütte im Osten, Portal im
Norden, Ringmauer, zwei Schneemänner. Darunter ein Fundament, darüber wird freigeräumt (für hügelige Welten).
Am Ende stehen die Werte für die Spawn-Einstellungen des Plugins (config.yml, Abschnitt spawn).
"""
import math
import random
import re
import socket
import struct
import sys
from pathlib import Path

ORDNER = Path(__file__).resolve().parent.parent / (sys.argv[1] if len(sys.argv) > 1 else 'server-test')
MX, G, MZ = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((2, 0), (3, -57), (4, 0)))
random.seed(26)


class Rcon:
    def __init__(self, port, passwort):
        self.s = socket.create_connection(('127.0.0.1', port))
        self.id = 0
        self.sende(3, passwort)

    def sende(self, art, text):
        self.id += 1
        daten = struct.pack('<ii', self.id, art) + text.encode() + b'\0\0'
        self.s.sendall(struct.pack('<i', len(daten)) + daten)
        laenge = struct.unpack('<i', self._lies(4))[0]
        antwort = self._lies(laenge)
        return antwort[8:-2].decode(errors='replace')

    def _lies(self, n):
        b = b''
        while len(b) < n:
            b += self.s.recv(n - len(b))
        return b


props = (ORDNER / 'server.properties').read_text()
rcon = Rcon(int(re.search(r'^rcon\.port=(\d+)', props, re.M)[1]), re.search(r'^rcon\.password=(.*)$', props, re.M)[1])
fehler = []


def cmd(c):
    antwort = rcon.sende(2, c)
    if 'Could not set the block' not in antwort and any(w in antwort for w in ('Unknown', 'Incorrect', 'Invalid', 'Expected', 'Could not', 'Unbekannt', 'not loaded', 'Cannot', 'Incomplete')):
        fehler.append(f'{c[:90]} → {antwort[:120]}')
    return antwort


def setb(x, y, z, block):
    cmd(f'setblock {MX + x} {G + y} {MZ + z} {block}')


def fill(x1, y1, z1, x2, y2, z2, block, extra=''):
    cmd(f'fill {MX + x1} {G + y1} {MZ + z1} {MX + x2} {G + y2} {MZ + z2} {block} {extra}'.strip())


# Seit 26.x gibt es keine dauerhaft geladenen Spawn-Chunks: den Bauplatz für die Dauer des Baus laden
cmd(f'forceload add {MX - 56} {MZ - 56} {MX + 56} {MZ + 56}')

# ---------- Gelände: freiräumen und Fundament (in 16er-Stücken, fill kann höchstens 32768 Blöcke) ----------
ZONE = 46
for x0 in range(-ZONE, ZONE + 1, 16):
    for z0 in range(-ZONE, ZONE + 1, 16):
        x1, z1 = min(x0 + 15, ZONE), min(z0 + 15, ZONE)
        fill(x0, 1, z0, x1, 40, z1, 'air')
        fill(x0, -8, z0, x1, -1, z1, 'stone', 'replace air')
        fill(x0, -8, z0, x1, -1, z1, 'stone', 'replace water')
        fill(x0, -8, z0, x1, -1, z1, 'stone', 'replace lava')
        fill(x0, 0, z0, x1, 0, z1, 'snow_block')

# ---------- Platz pflastern ----------
R = 22
PFLASTER = ['stone_bricks'] * 5 + ['polished_andesite'] * 3 + ['cracked_stone_bricks', 'cobblestone', 'andesite']
for x in range(-R, R + 1):
    for z in range(-R, R + 1):
        d = math.hypot(x, z)
        if d <= R + 0.4:
            rand = d > R - 1.1
            setb(x, 0, z, 'polished_andesite' if rand else random.choice(PFLASTER))
            if not rand and d > 4 and random.random() < 0.12:
                setb(x, 1, z, 'snow[layers=1]')
# Beet um den Baum
for x in range(-3, 4):
    for z in range(-3, 4):
        if math.hypot(x, z) <= 3.4:
            setb(x, 0, z, 'podzol')
for x in range(-4, 5):
    for z in range(-4, 5):
        if 3.4 < math.hypot(x, z) <= 4.5:
            setb(x, 0, z, 'spruce_planks')

# ---------- Tannenbaum ----------
HOEHE = 17
fill(0, 1, 0, 0, HOEHE - 1, 0, 'spruce_log')
SCHMUCK = ['red_wool', 'ochre_froglight', 'pearlescent_froglight', 'gold_block', 'shroomlight', 'red_wool', 'verdant_froglight']
for y in range(3, HOEHE + 1):
    stufe = (y - 3) % 4                      # Etagen: jede Etage beginnt breiter
    r = max(0.0, (HOEHE - y) * 0.36 + (1.4 - stufe * 0.45))
    for x in range(-7, 8):
        for z in range(-7, 8):
            d = math.hypot(x, z)
            if d <= r + 0.3 and not (x == 0 and z == 0 and y < HOEHE):
                aussen = d > r - 1.0
                block = random.choice(SCHMUCK) if aussen and random.random() < 0.13 else 'spruce_leaves[persistent=true]'
                setb(x, y, z, block)
# Stern
setb(0, HOEHE + 1, 0, 'glowstone')
for dx, dy, dz in ((1, 1, 0), (-1, 1, 0), (0, 2, 0), (0, 0, 0)):
    setb(dx, HOEHE + dy, dz, 'gold_block')
setb(0, HOEHE + 1, 1, 'gold_block')
setb(0, HOEHE + 1, -1, 'gold_block')
# Geschenke unter dem Baum
for (x, z, farbe) in ((2, 1, 'red'), (-2, -1, 'lime'), (1, -2, 'light_blue'), (-1, 2, 'yellow')):
    setb(x, 1, z, f'{farbe}_shulker_box')

# ---------- Bänke im Kreis ----------
for winkel in range(0, 360, 30):
    if winkel % 90 == 0:
        continue  # dort laufen die Wege
    a = math.radians(winkel)
    x, z = round(math.sin(a) * 8.5), round(math.cos(a) * 8.5)
    richtung = 'south' if abs(z) > abs(x) and z < 0 else 'north' if abs(z) > abs(x) else 'east' if x < 0 else 'west'
    setb(x, 1, z, f'spruce_stairs[facing={ {"north": "south", "south": "north", "east": "west", "west": "east"}[richtung]}]')

# ---------- Laternenwege ----------
for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
    for s in range(R - 1, 41):
        for q in (-1, 0, 1):
            x, z = (dx * s + (0 if dx else q)), (dz * s + (0 if dz else q))
            setb(x, 0, z, 'dirt_path' if q == 0 or random.random() < 0.7 else 'coarse_dirt')
        if s % 6 == 2:
            for seite in (-2, 2):
                x, z = (dx * s + (0 if dx else seite)), (dz * s + (0 if dz else seite))
                fill(x, 1, z, x, 3, z, 'spruce_fence')
                setb(x, 4, z, 'lantern')
# Laternen am Platzrand
for winkel in range(45, 360, 90):
    a = math.radians(winkel)
    x, z = round(math.sin(a) * 20), round(math.cos(a) * 20)
    fill(x, 1, z, x, 3, z, 'spruce_fence')
    setb(x, 4, z, 'lantern')

# ---------- Marktstände auf den Diagonalen ----------
def stand(cx, cz, nach_innen):
    # nach_innen: (sx, sz) Richtung zur Platzmitte; die Theke zeigt dorthin
    sx, sz = nach_innen
    quer = (sz, sx)  # senkrecht dazu
    ecken = [(cx + quer[0] * q + sx * t, cz + quer[1] * q + sz * t) for q in (-2, 2) for t in (-1, 1)]
    for (x, z) in ecken:
        fill(x, 1, z, x, 3, z, 'spruce_log')
    for q in range(-2, 3):
        x, z = cx + quer[0] * q + sx, cz + quer[1] * q + sz
        setb(x, 1, z, 'barrel[facing=up]' if q % 2 else 'spruce_planks')
        if q in (-1, 1):
            setb(x, 2, z, random.choice(['pumpkin', 'melon', 'hay_block', 'lantern']))
    for q in range(-3, 4):
        for t in range(-2, 3):
            x, z = cx + quer[0] * q + sx * t, cz + quer[1] * q + sz * t
            setb(x, 4, z, 'red_wool' if (q + 10) % 2 else 'white_wool')
            if random.random() < 0.5:
                setb(x, 5, z, 'snow[layers=1]')


for (sx, sz) in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
    cx, cz = -sx * 14, -sz * 14
    innen = (1 if cx < 0 else -1, 0) if abs(cx) >= abs(cz) else (0, 1 if cz < 0 else -1)
    stand(cx, cz, innen)

# ---------- Willkommenshütte am Ostweg ----------
HZ = -7   # Mitte der Hütte (z), sie steht am Ostweg
HX = 34  # Mitte der Hütte (x)
fill(HX + (-4), 0, HZ - 4, HX + (4), 0, HZ + 4, 'spruce_planks')
fill(HX + (-4), 1, HZ - 4, HX + (4), 4, HZ + 4, 'spruce_planks')
fill(HX + (-3), 1, HZ - 3, HX + (3), 4, HZ + 3, 'air')
for (x, z) in ((-4, HZ - 4), (4, HZ - 4), (-4, HZ + 4), (4, HZ + 4)):
    fill(HX + (x), 0, z, HX + (x), 5, z, 'spruce_log')
for y in range(0, 6):  # Satteldach von West nach Ost
    fill(HX + (-5 + y), 5 + y, HZ - 5, HX + (-5 + y), 5 + y, HZ + 5, 'spruce_stairs[facing=east]')
    fill(HX + (5 - y), 5 + y, HZ - 5, HX + (5 - y), 5 + y, HZ + 5, 'spruce_stairs[facing=west]')
    fill(HX + (-4 + y), 5 + y, HZ - 4, HX + (4 - y), 5 + y, HZ - 4, 'spruce_planks')
    fill(HX + (-4 + y), 5 + y, HZ + 4, HX + (4 - y), 5 + y, HZ + 4, 'spruce_planks')
fill(HX + (0), 10, HZ - 5, HX + (0), 10, HZ + 5, 'spruce_slab')
for y in range(0, 5):
    fill(HX + (-5 + y), 6 + y, HZ - 5, HX + (-5 + y), 6 + y, HZ + 5, 'snow[layers=2]')
    fill(HX + (5 - y), 6 + y, HZ - 5, HX + (5 - y), 6 + y, HZ + 5, 'snow[layers=2]')
setb(HX + (0), 1, HZ + 4, 'spruce_door[facing=south,half=lower]')
setb(HX + (0), 2, HZ + 4, 'spruce_door[facing=south,half=upper]')
for (x, z) in ((-2, HZ + 4), (2, HZ + 4), (-4, HZ), (4, HZ), (-2, HZ - 4), (2, HZ - 4)):
    setb(HX + (x), 2, z, 'glass_pane')
    setb(HX + (x), 3, z, 'glass_pane')
setb(HX + (0), 1, HZ - 3, 'campfire[lit=true,signal_fire=false]')
fill(HX + (-1), 1, HZ - 4, HX + (1), 4, HZ - 4, 'bricks')
setb(HX + (-2), 1, HZ - 2, 'spruce_stairs[facing=east]')
setb(HX + (2), 1, HZ - 2, 'spruce_stairs[facing=west]')
setb(HX + (-3), 1, HZ + 2, 'crafting_table')
setb(HX + (3), 1, HZ + 2, 'chest[facing=west]')
setb(HX + (-3), 1, HZ - 1, 'red_bed[facing=south,part=head]')
setb(HX + (-3), 1, HZ, 'red_bed[facing=south,part=foot]')
setb(HX + (0), 4, HZ, 'lantern[hanging=true]')
setb(HX + (2), 3, HZ + 5, 'lantern[hanging=false]')
setb(HX + (-2), 3, HZ + 5, 'lantern[hanging=false]')
setb(HX + (2), 2, HZ + 5, 'spruce_fence')
setb(HX + (-2), 2, HZ + 5, 'spruce_fence')
setb(HX + (2), 1, HZ + 5, 'spruce_fence')
setb(HX + (-2), 1, HZ + 5, 'spruce_fence')

# ---------- Begrüßungstafel am Südrand des Platzes (dort landen Neue) ----------
fill(-2, 1, 20, 2, 3, 20, 'spruce_planks')
schilder = [
    (-1, ['', 'Willkommen', 'im Schneedorf!', '']),
    (0, ['Frag', 'Windy-Snow,', 'wenn du Hilfe', 'brauchst :)']),
    (1, ['Bau mit,', 'sei nett,', 'kein Griefing', '']),
]
for (x, zeilen) in schilder:
    text = ','.join('"' + z + '"' for z in zeilen)
    cmd(f'setblock {MX + x} {G + 2} {MZ + 19} spruce_wall_sign[facing=north]{{front_text:{{messages:[{text}],color:"black",has_glowing_text:false}}}}')

# ---------- Portal im Norden: echter Obsidianrahmen, das Plugin zeigt das Menü statt in den Nether zu schicken ----------
PZ = -41
fill(-4, 0, PZ - 1, 4, 0, PZ + 1, 'polished_blackstone_bricks')
fill(-3, 0, PZ, 3, 6, PZ, 'obsidian')          # Rahmen, die Unterkante liegt im Boden: man läuft ebenerdig hinein
fill(-2, 1, PZ, 2, 5, PZ, 'air')
fill(-2, 1, PZ, 2, 5, PZ, 'nether_portal[axis=x]')
for x in (-4, 4):
    fill(x, 1, PZ, x, 5, PZ, 'amethyst_block')
    setb(x, 6, PZ, 'lantern')
fill(-3, 7, PZ, 3, 7, PZ, 'purpur_slab')
schild_text = ','.join('"' + z + '"' for z in ['', 'Portal', 'Homes oder', 'zufälliger Ort'])
cmd(f'setblock {MX + 5} {G + 2} {MZ + PZ + 1} spruce_sign[rotation=8]{{front_text:{{messages:[{schild_text}],color:"black"}}}}')

# ---------- Ringmauer ----------
for winkel10 in range(0, 3600, 4):
    a = math.radians(winkel10 / 10)
    for r in (43.6, 44.4):
        x, z = round(math.sin(a) * r), round(math.cos(a) * r)
        fill(x, 1, z, x, 6, z, 'stone_bricks')
        setb(x, 7, z, 'stone_brick_wall' if winkel10 % 40 < 20 else 'air')
        setb(x, 8, z, 'snow[layers=2]' if winkel10 % 40 < 20 else 'air')
for winkel in range(0, 360, 30):  # Laternen an der Mauer
    a = math.radians(winkel)
    x, z = round(math.sin(a) * 43), round(math.cos(a) * 43)
    setb(x, 5, z, 'lantern')

# ---------- Markthändler und Verzaubern ----------
cmd(f'summon villager {MX - 14 + 0.5} {G + 1} {MZ - 14 + 0.5} {{NoAI:1b,Invulnerable:1b,Silent:1b,PersistenceRequired:1b,CustomName:"Markt",CustomNameVisible:1b,VillagerData:{{profession:"minecraft:cartographer",level:5,type:"minecraft:snow"}},Rotation:[45f,0f]}}')
zeilen = ','.join('"' + z + '"' for z in ['Verzaubern', 'ist gratis!', '/verzaubern', 'Item in die Hand'])
setb(14, 1, -12, 'enchanting_table')
cmd(f'setblock {MX + 14} {G + 2} {MZ - 11} spruce_sign[rotation=8]{{front_text:{{messages:[{zeilen}],color:"black"}}}}')

# ---------- Schneemänner ----------
for (x, z) in ((6, 15), (-6, 15)):
    cmd(f'summon snow_golem {MX + x + 0.5} {G + 1} {MZ + z + 0.5} {{NoAI:1b,Silent:1b,Rotation:[180f,0f]}}')

cmd(f'forceload remove {MX - 56} {MZ - 56} {MX + 56} {MZ + 56}')
cmd(f'setworldspawn {MX} {G + 1} {MZ + 16} 180 0')
cmd('gamerule respawn_radius 0')
print(f'Spawn gebaut um {MX} {G} {MZ}. Fehler: {len(fehler)}')
for f in fehler[:15]:
    print(' ', f)

print(f"""
Einstellungen für plugins/BernardServer/config.yml:
spawn:
  welt: {re.search(r'^level-name=(.*)$', props, re.M)[1]}
  x: {MX}
  y: {G + 1}
  z: {MZ}
  radius: 48
  portal: [{MX - 2}, {G + 1}, {MZ + PZ}, {MX + 2}, {G + 5}, {MZ + PZ}]""")
