"""Erweitert den Spawn „Winterdorf-Platz“ per RCON um Dinge, die man tun kann.

Aufruf: python3 -I spawn/baue_erweiterung.py [server-ordner] [mitte-x] [boden-y] [mitte-z] [--pruefen]
Standard: server-test, Mitte 0/-57/0. Gleiche Mitte wie bei baue_spawn.py (der Boden-y ist der oberste feste Block).
--pruefen: nur nachsehen, ob die Bauplätze frei sind, nichts bauen.

Neu (alles im Ring zwischen Platz und Mauer, die Wege bleiben frei):
- Zeitungskiosk „Schneedorf-Bote“ am Platz, nah beim Ankunftspunkt (Lesepult = Zeitung)
- Parkour-Turm im Südosten (Start- und Zieldruckplatte, Zeitmessung im Plugin)
- Eisbahn im Südwesten
- Schneeballarena im Nordwesten (Rechtsklick auf Schnee gibt Schneebälle)
- Angelteich im Nordosten mit Steg
- Schild zu den Geschenken unter dem Baum (einmal am Tag, im Dezember Adventskalender)
- Geheimer Basar unter der Willkommenshütte: Ducken + Rechtsklick aufs Bücherregal öffnet einen Leiterschacht.
  Unten vier geheime Händler mit verrückten Angeboten.
Am Ende stellt es mit Plugin-Befehlen die Händler auf und legt Geheimtür, Parkour und Arena fest.
"""
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from rcon import Bauer  # noqa: E402

argumente = [a for a in sys.argv[1:] if not a.startswith('--')]
NUR_PRUEFEN = '--pruefen' in sys.argv
ORDNER = Path(__file__).resolve().parent.parent / (argumente[0] if argumente else 'server-test')
MX, G, MZ = (int(argumente[i]) if len(argumente) > i else d for i, d in ((1, 0), (2, -57), (3, 0)))
random.seed(2612)


bau = Bauer(ORDNER.name, MX, G, MZ)
cmd, setb, fill, fehler, props = bau.cmd, bau.setb, bau.fill, bau.fehler, bau.props


def schild(x, y, z, zeilen, art='spruce_sign[rotation=0]'):
    text = ','.join('"' + t + '"' for t in (zeilen + ['', '', '', ''])[:4])
    cmd(f'setblock {MX + x} {G + y} {MZ + z} {art}{{front_text:{{messages:[{text}],color:"black"}}}}')


# ---------- Bauplätze: (Name, x1, z1, x2, z2, y-oben). Darüber muss Luft sein (ab y=1). ----------
PLAETZE = [
    ('Kiosk', -9, 18, -3, 24, 6),
    ('Parkour', 21, 13, 35, 27, 13),
    ('Eisbahn', -36, 14, -18, 30, 5),
    ('Arena', -33, -28, -19, -16, 4),
    ('Angelteich', 14, -34, 30, -22, 5),
]

cmd(f'forceload add {MX - 48} {MZ - 48} {MX + 48} {MZ + 48}')

belegt = []
for (name, x1, z1, x2, z2, oben) in PLAETZE:
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if math.hypot(x, z) > 42.5:
                continue  # hinter der Mauer bauen wir nichts
            for y in range(1, oben + 1):
                if 'passed' in cmd(f'execute unless block {MX + x} {G + y} {MZ + z} #minecraft:air').lower() and \
                        'passed' in cmd(f'execute unless block {MX + x} {G + y} {MZ + z} minecraft:snow').lower():
                    belegt.append((name, x, y, z))
if belegt:
    print(f'{len(belegt)} Blöcke stehen schon auf den Bauplätzen, z. B.:')
    for b in belegt[:12]:
        print('  ', b)
if NUR_PRUEFEN:
    cmd(f'forceload remove {MX - 48} {MZ - 48} {MX + 48} {MZ + 48}')
    sys.exit(0)
if belegt and '--trotzdem' not in sys.argv:
    print('Abbruch (mit --trotzdem wird drübergebaut).')
    cmd(f'forceload remove {MX - 48} {MZ - 48} {MX + 48} {MZ + 48}')
    sys.exit(1)

# ---------- Zeitungskiosk ----------
KX, KZ = -6, 21
for (x, z) in ((KX - 2, KZ - 2), (KX + 2, KZ - 2), (KX - 2, KZ + 2), (KX + 2, KZ + 2)):
    fill(x, 1, z, x, 3, z, 'spruce_log')
fill(KX - 1, 1, KZ + 2, KX + 1, 2, KZ + 2, 'spruce_planks')
fill(KX + 2, 1, KZ - 1, KX + 2, 1, KZ + 1, 'spruce_planks')
fill(KX - 2, 1, KZ - 1, KX - 2, 1, KZ + 1, 'spruce_planks')
for x in range(KX - 3, KX + 4):
    for z in range(KZ - 3, KZ + 4):
        setb(x, 4, z, 'blue_wool' if (x + z) % 2 else 'white_wool')
        if random.random() < 0.5:
            setb(x, 5, z, 'snow[layers=1]')
setb(KX, 1, KZ - 1, 'lectern[facing=south]')
setb(KX - 1, 1, KZ + 1, 'barrel[facing=up]')
setb(KX + 1, 1, KZ + 1, 'spruce_stairs[facing=south]')
setb(KX, 3, KZ, 'lantern[hanging=true]')
fill(KX - 1, 3, KZ + 2, KX + 1, 3, KZ + 2, 'spruce_planks')
schild(KX, 3, KZ + 3, ['Schneedorf-', 'Bote', 'Zeitung: Pult', 'rechtsklicken'], 'spruce_wall_sign[facing=south]')

# ---------- Schild zu den Geschenken ----------
setb(0, 1, 5, 'spruce_fence')
schild(0, 2, 5, ['Geschenke!', 'Rechtsklick auf', 'ein Paket, jeden', 'Tag ein neues'], 'spruce_sign[rotation=0]')

# ---------- Parkour-Turm (Südosten): Spirale um einen Eisturm ----------
PX, PZ, PR = 28, 20, 5
fill(PX, 1, PZ, PX, 11, PZ, 'spruce_log')
for y in range(2, 12, 3):
    for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        setb(PX + dx, y, PZ + dz, 'lantern[hanging=true]' if y > 2 else 'air')
setb(PX, 12, PZ, 'packed_ice')
setb(PX, 13, PZ, 'sea_lantern')
SPRUNG = ['packed_ice', 'spruce_planks', 'snow_block', 'blue_ice', 'stripped_spruce_log', 'packed_ice']
start_winkel, SCHRITT, SPRUENGE = 200, 28, 21
punkte = []
for i in range(SPRUENGE):
    w = math.radians(start_winkel + SCHRITT * (i + 1))
    x, z = PX + round(math.cos(w) * PR), PZ + round(math.sin(w) * PR)
    if punkte and (x, z) == (punkte[-1][0], punkte[-1][2]):
        continue
    punkte.append((x, 1 + (i + 1) // 2, z))
# Startplattform direkt neben dem ersten Sprungblock (der liegt einen Block hoch: einfach hinaufhüpfen)
sx, sz = punkte[0][0] - 1, punkte[0][2]
fill(sx - 2, 0, sz - 1, sx, 0, sz + 1, 'polished_andesite')
setb(sx, 1, sz, 'stone_pressure_plate')
START = (sx, 1, sz)
schild(sx - 2, 1, sz + 1, ['Parkour', 'Platte = Start', 'Bestzeiten:', '/spawnspiel'], 'spruce_sign[rotation=4]')
vorher = None
for (x, y, z) in punkte:
    if vorher and (x, z) == (vorher[0], vorher[2]):
        continue
    setb(x, y, z, random.choice(SPRUNG))
    vorher = (x, y, z)
# Ziel: Plattform am Ende der Spirale
zx, zy, zz = punkte[-1]
w = math.radians(start_winkel + SCHRITT * (SPRUENGE + 1))
zx2, zz2 = PX + round(math.cos(w) * (PR + 1)), PZ + round(math.sin(w) * (PR + 1))
fill(zx2 - 1, zy + 1, zz2 - 1, zx2 + 1, zy + 1, zz2 + 1, 'gold_block')
setb(zx2, zy + 2, zz2, 'light_weighted_pressure_plate')
ZIEL = (zx2, zy + 2, zz2)
for (dx, dz) in ((-1, -1), (1, 1)):
    setb(zx2 + dx, zy + 2, zz2 + dz, 'lantern')
setb(zx2 + 1, zy + 2, zz2 - 1, 'red_banner[rotation=4]')

# ---------- Eisbahn (Südwesten) ----------
EX, EZ, ERX, ERZ = -27, 22, 8, 6
for x in range(-ERX - 1, ERX + 2):
    for z in range(-ERZ - 1, ERZ + 2):
        d = (x / (ERX + 0.5)) ** 2 + (z / (ERZ + 0.5)) ** 2
        if math.hypot(EX + x, EZ + z) > 42:
            continue
        if d <= 1:
            setb(EX + x, 0, EZ + z, 'packed_ice' if random.random() < 0.85 else 'blue_ice')
        elif d <= 1.35:
            setb(EX + x, 0, EZ + z, 'spruce_planks')
            if (x + z) % 3 == 0:
                setb(EX + x, 1, EZ + z, 'spruce_fence')
# Eisskulptur in der Mitte und Laternen
fill(EX, 1, EZ, EX, 3, EZ, 'packed_ice')
setb(EX, 4, EZ, 'blue_ice')
setb(EX, 5, EZ, 'sea_lantern')
for (dx, dz) in ((-ERX - 1, 0), (ERX + 1, 0), (0, -ERZ - 1), (0, ERZ + 1)):
    if math.hypot(EX + dx, EZ + dz) <= 42:
        fill(EX + dx, 1, EZ + dz, EX + dx, 2, EZ + dz, 'spruce_fence')
        setb(EX + dx, 3, EZ + dz, 'lantern')
schild(EX + ERX + 2, 1, EZ - 2, ['Eisbahn', 'Schlittern', 'erlaubt!', ''], 'spruce_sign[rotation=4]')

# ---------- Schneeballarena (Nordwesten) ----------
AX1, AZ1, AX2, AZ2 = -32, -27, -20, -17
for x in range(AX1, AX2 + 1):
    for z in range(AZ1, AZ2 + 1):
        rand = x in (AX1, AX2) or z in (AZ1, AZ2)
        if rand and not (x == AX2 and abs(z - (AZ1 + AZ2) // 2) <= 1):  # Eingang im Osten
            setb(x, 1, z, 'snow_block')
            if (x + z) % 4 == 0:
                setb(x, 2, z, 'snow_block')
# Schneeburgen als Deckung
for (bx, bz) in ((-29, -24), (-23, -20), (-29, -20), (-23, -24), (-26, -22)):
    fill(bx, 1, bz, bx + 1, 1, bz, 'snow_block')
    setb(bx, 2, bz, 'snow_block')
for (x, z) in ((AX1, AZ1), (AX2, AZ1), (AX1, AZ2), (AX2, AZ2)):
    fill(x, 2, z, x, 3, z, 'spruce_fence')
    setb(x, 4, z, 'lantern')
schild(AX2 + 1, 1, AZ1 + 3, ['Schneeball-', 'schlacht!', 'Rechtsklick auf', 'Schnee'], 'spruce_sign[rotation=4]')
ARENA = (AX1, 1, AZ1, AX2, 6, AZ2)

# ---------- Angelteich (Nordosten) ----------
TX, TZ, TRX, TRZ = 22, -28, 6, 4
for x in range(-TRX - 2, TRX + 3):
    for z in range(-TRZ - 2, TRZ + 3):
        d = (x / (TRX + 0.5)) ** 2 + (z / (TRZ + 0.5)) ** 2
        if d <= 1:
            fill(TX + x, -3, TZ + z, TX + x, -3, TZ + z, 'gravel')
            fill(TX + x, -2, TZ + z, TX + x, 0, TZ + z, 'water')
            if d > 0.75 and random.random() < 0.35:
                setb(TX + x, 0, TZ + z, 'ice')
        elif d <= 1.5:
            setb(TX + x, 0, TZ + z, random.choice(['snow_block', 'snow_block', 'gravel', 'stone']))
# Steg von Süden
setb(TX, 0, TZ + TRZ + 1, 'spruce_planks')
for z in range(TZ + TRZ, TZ, -1):
    setb(TX, 1, z, 'spruce_slab[type=bottom]')
setb(TX - 1, 1, TZ + TRZ + 1, 'spruce_stairs[facing=east]')
setb(TX + 1, 1, TZ + TRZ + 1, 'barrel[facing=up]')
fill(TX + 2, 1, TZ + TRZ + 1, TX + 2, 2, TZ + TRZ + 1, 'spruce_fence')
setb(TX + 2, 3, TZ + TRZ + 1, 'lantern')
schild(TX - 2, 1, TZ + TRZ + 2, ['Angelteich', 'Bring deine', 'Angel mit!', ''], 'spruce_sign[rotation=8]')

# ---------- Geheimer Basar unter der Willkommenshütte ----------
HX, HZ = 34, -7          # Mitte der Hütte (wie baue_spawn.py)
TUER_X, TUER_Z = HX - 3, HZ + 1   # zwischen Bett und Werkbank, an der Westwand
setb(TUER_X, 1, TUER_Z, 'bookshelf')
setb(TUER_X, 2, TUER_Z, 'bookshelf')
# Raum: innen x 25..37, z -12..-2, y -7..-3; Boden y=-8, Decke y=-2
RX1, RX2, RZ1, RZ2 = 25, 37, -12, -2
fill(RX1 - 1, -9, RZ1 - 1, RX2 + 1, -1, RZ2 + 1, 'polished_deepslate')
fill(RX1, -7, RZ1, RX2, -3, RZ2, 'air')
fill(RX1, -8, RZ1, RX2, -8, RZ2, 'dark_oak_planks')
fill(RX1, -2, RZ1, RX2, -2, RZ2, 'dark_oak_planks')
for x in range(RX1, RX2 + 1, 3):
    fill(x, -2, RZ1, x, -2, RZ2, 'stripped_dark_oak_log[axis=z]')
# Wände mit Bücherregalen und Holz
for y in range(-7, -2):
    for x in range(RX1, RX2 + 1):
        for z in (RZ1 - 1, RZ2 + 1):
            setb(x, y, z, 'bookshelf' if y in (-6, -5) and x % 2 else 'dark_oak_planks')
    for z in range(RZ1, RZ2 + 1):
        for x in (RX1 - 1, RX2 + 1):
            setb(x, y, z, 'bookshelf' if y in (-6, -5) and z % 2 else 'dark_oak_planks')
# Teppich-Weg und Deko
fill(RX1 + 1, -7, (RZ1 + RZ2) // 2, RX2 - 1, -7, (RZ1 + RZ2) // 2, 'purple_carpet')
fill((RX1 + RX2) // 2, -7, RZ1 + 1, (RX1 + RX2) // 2, -7, RZ2 - 1, 'purple_carpet')
for (x, z) in ((RX1 + 1, RZ1 + 1), (RX2 - 1, RZ1 + 1), (RX1 + 1, RZ2 - 1), (RX2 - 1, RZ2 - 1), ((RX1 + RX2) // 2, (RZ1 + RZ2) // 2)):
    setb(x, -3, z, 'lantern[hanging=true]')
for (x, z) in ((RX1, RZ1 + 4), (RX2, RZ2 - 4), (RX1 + 6, RZ1), (RX2 - 6, RZ2)):
    setb(x, -7, z, 'amethyst_block')
    setb(x, -6, z, 'amethyst_cluster[facing=up]')
for (x, z) in ((RX1, RZ2), (RX2, RZ1)):
    setb(x, -7, z, 'chest[facing=east]' if x == RX1 else 'chest[facing=west]')
    setb(x, -6, z, 'candle[candles=3,lit=true]')
setb((RX1 + RX2) // 2 + 2, -7, (RZ1 + RZ2) // 2 + 2, 'enchanting_table')
# Leiterschacht: von der Tür (y=0) bis zum Boden, an einer Säule entlang
SAEULE_X = TUER_X - 1
for y in range(-7, 0):
    setb(SAEULE_X, y, TUER_Z, 'dark_oak_log' if y < -2 else 'polished_deepslate')
    setb(TUER_X, y, TUER_Z, 'ladder[facing=east]')
# Händler-Nischen in den vier Ecken (Teppich, Laterne darüber, Namensschild macht das Plugin)
HAENDLER = {
    'jupp': (RX1 + 1, RZ1 + 1, -45),
    'rosi': (RX2 - 1, RZ1 + 1, 45),
    'zora': (RX1 + 1, RZ2 - 1, -135),
    'hugo': (RX2 - 1, RZ2 - 1, 135),
}
FARBEN = {'jupp': 'cyan', 'rosi': 'red', 'zora': 'magenta', 'hugo': 'lime'}
for hid, (x, z, blick) in HAENDLER.items():
    setb(x, -7, z, f'{FARBEN[hid]}_carpet')

# ---------- Plugin: Händler, Geheimtür, Parkour, Arena ----------
for hid, (x, z, blick) in HAENDLER.items():
    # Blickwinkel in Minecraft: 0 = Süden, 90 = Westen, 180 = Norden, -90 = Osten. Sie schauen zur Raummitte.
    mx, mz = (RX1 + RX2) / 2 - x, (RZ1 + RZ2) / 2 - z
    yaw = math.degrees(math.atan2(-mx, mz))
    cmd(f'geheimhaendler setzen {hid} {MX + x + 0.5} {G - 7} {MZ + z + 0.5} {yaw:.0f}')
cmd(f'geheimtuer setzen {MX + TUER_X} {G} {MZ + TUER_Z} {MX + TUER_X} {G + 2} {MZ + TUER_Z} minecraft:ladder[facing=east]')
cmd(f'spawnspiel parkour start {MX + START[0]} {G + START[1]} {MZ + START[2]}')
cmd(f'spawnspiel parkour ziel {MX + ZIEL[0]} {G + ZIEL[1]} {MZ + ZIEL[2]}')
cmd(f'spawnspiel arena {MX + ARENA[0]} {G + ARENA[1]} {MZ + ARENA[2]} {MX + ARENA[3]} {G + ARENA[4]} {MZ + ARENA[5]}')

cmd(f'forceload remove {MX - 48} {MZ - 48} {MX + 48} {MZ + 48}')
print(f'Erweiterung gebaut um {MX} {G} {MZ}. Fehler: {len(fehler)}')
for f in fehler[:20]:
    print(' ', f)
print(f'Parkour-Start {MX + START[0]} {G + START[1]} {MZ + START[2]}, Ziel {MX + ZIEL[0]} {G + ZIEL[1]} {MZ + ZIEL[2]}')
print(f'Geheimtür (Bücherregal) bei {MX + TUER_X} {G + 1} {MZ + TUER_Z}')
