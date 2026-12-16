"""Erzeugt das Ressourcenpaket für die Zipfelmütze nach plugin/ressourcenpaket/paket/ und eine Vorschau nach vorschau.png.

Aufruf: python3 -I plugin/ressourcenpaket/erzeuge.py
Das Gradle-Build packt den Ordner paket/ als ressourcenpaket.zip ins Plugin.

So funktioniert die Mütze ohne Client-Mod:
- Das Item (Papier mit item_model "bernard:zipfelmuetze" und equippable ohne Rüstungstextur) wird auf dem Kopf
  als 3D-Modell gezeichnet, so wie ein Kürbis. Das Modell ist ein "composite" aus vier Teilen.
- custom_model_data floats wählen die Teile: [0] Bommel vor/zurück, [1] Bommel seitlich (je -3..3),
  [2] Augen (0 = keine, 1..6), [3] Mund (0 = keiner, 1..4). Das Plugin rechnet Physik und Gesicht und schickt
  den anderen Spielern nur die passende Pose.

Koordinaten: Beim Tragen skaliert Minecraft das Modell mit 0,625; mit "head"-Skalierung 1,6 ist eine Modell-Einheit
genau ein Pixel des Kopfes. Der Kopf liegt dann bei 4..12 auf allen Achsen, das Gesicht ist die Nordseite (z = 4),
+x ist die rechte Seite des Spielers, +y oben, +z hinten.
"""
import json
import random
import shutil
from pathlib import Path

from PIL import Image

ORDNER = Path(__file__).parent
PAKET = ORDNER / 'paket'
SKIN = ORDNER.parent.parent / 'skin' / 'claude.png'
NS = 'bernard'
POSEN = range(-3, 4)
random.seed(11)

ROT = (204, 40, 44)
ROT_DUNKEL = (160, 26, 32)
WEISS = (250, 250, 246)
WEISS_SCHATTEN = (222, 222, 214)
AUGE = (54, 38, 32)
GLANZ = (255, 255, 255)
BACKE = (240, 150, 140)
MUND = (120, 46, 40)
ZUNGE = (214, 96, 96)


def rauschen(f, staerke):
    d = random.randint(-staerke, staerke)
    return tuple(max(0, min(255, c + d)) for c in f) + (255,)


# ---------- Texturen ----------
def muetzen_textur():
    """16×16: oben links Rot, oben rechts Dunkelrot, unten links Weiß (Fell), unten rechts Fellschatten."""
    bild = Image.new('RGBA', (16, 16))
    for x in range(16):
        for y in range(16):
            f = [[ROT, ROT_DUNKEL], [WEISS, WEISS_SCHATTEN]][y // 8][x // 8]
            if y < 8 and (x + y) % 3 == 0:
                f = ROT_DUNKEL if x < 8 else ROT  # etwas Filz-Struktur
            bild.putpixel((x, y), rauschen(f, 10 if y < 8 else 6))
    return bild


AUGEN = {  # Zeilen 2..4 des Gesichts, 8 breit; '.' = Haut/Haar aus dem Skin
    1: ['........', '..D..D..', '..D..D..'],  # offen
    2: ['........', '........', '.DD..DD.'],  # zu (Blinzeln)
    3: ['........', '.D....D.', 'D.D..D.D'],  # lachend ^ ^
    4: ['........', '.D..D...', '.D..D...'],  # Blick zur rechten Seite des Spielers (im Bild links)
    5: ['........', '...D..D.', '...D..D.'],  # Blick zur linken Seite
    6: ['........', '.GD..GD.', '.DD..DD.'],  # große Augen mit Glanz (staunen)
}
MUENDER = {  # Zeilen 5..6 des Gesichts
    1: ['BBD..DBB', '...DD...'],  # Lächeln
    2: ['BBDWWDBB', '...ZZ...'],  # halb offen mit Zähnen
    3: ['BBDMMDBB', '..MZZM..'],  # weit offen
    4: ['BB.MM.BB', '...MM...'],  # „o“
}
FARBE = {'D': AUGE, 'G': GLANZ, 'B': BACKE, 'W': GLANZ, 'M': MUND, 'Z': ZUNGE}


def gesicht_textur():
    """32×32: Augen-Varianten (8×3) links untereinander, Münder (8×2) ab x = 16. Hintergrund = Gesicht aus dem Skin,
    damit die aufgemalten Augen und der Mund des Skins verdeckt werden."""
    skin = Image.open(SKIN).convert('RGBA')
    gesicht = [[skin.getpixel((8 + x, 8 + y)) for x in range(8)] for y in range(8)]
    # Die gemalten Züge des Skins durch Haut ersetzen (Nachbarpixel ohne Auge/Mund)
    haut = gesicht[3][3]
    for y in range(2, 7):
        for x in range(8):
            if y >= 3 and gesicht[y][x][:3] != haut[:3]:
                gesicht[y][x] = haut
    bild = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    for k, muster in AUGEN.items():
        for j, zeile in enumerate(muster):
            for i, z in enumerate(zeile):
                bild.putpixel((i, (k - 1) * 3 + j), FARBE[z] + (255,) if z != '.' else gesicht[2 + j][i])
    for k, muster in MUENDER.items():
        for j, zeile in enumerate(muster):
            for i, z in enumerate(zeile):
                bild.putpixel((16 + i, (k - 1) * 2 + j), FARBE[z] + (255,) if z != '.' else gesicht[5 + j][i])
    return bild


def turbo_overlay(groesse=256):
    """Vollbild-Overlay für schnelles Fliegen (wie der Kürbis-Effekt): Dunst, nach außen dichter, mit Streifen.
    Verdeckt, dass Chunks bei hohem Tempo noch laden. Wird auf die Bildschirmgröße gestreckt."""
    import math
    bild = Image.new('RGBA', (groesse, groesse))
    m = (groesse - 1) / 2
    for x in range(groesse):
        for y in range(groesse):
            r = min(1.0, math.hypot(x - m, y - m) / (m * 1.2))
            alpha = int(95 + 140 * r ** 1.8 + random.randint(-6, 6))   # Mitte leicht dunstig, Rand dicht
            blau = int(235 + 20 * r)
            bild.putpixel((x, y), (215 + random.randint(-5, 5), 232, min(255, blau), max(0, min(255, alpha))))
    # Geschwindigkeitsstreifen von innen nach außen
    for _ in range(110):
        w = random.random() * 2 * math.pi
        start, ende = 0.32 + random.random() * 0.25, 1.0
        for t in range(200):
            r = start + (ende - start) * t / 199
            x, y = int(m + math.cos(w) * r * m * 1.45), int(m + math.sin(w) * r * m * 1.45)
            if 0 <= x < groesse and 0 <= y < groesse:
                alt = bild.getpixel((x, y))
                staerke = int(70 + 150 * (r - start) / (ende - start))
                bild.putpixel((x, y), (255, 255, 255, max(alt[3], min(255, staerke))))
    return bild


# ---------- Modelle ----------
UV = {'rot': [0, 0, 8, 8], 'dunkel': [8, 0, 16, 8], 'weiss': [0, 8, 8, 16], 'schatten': [8, 8, 16, 16]}


def box(von, bis, flaeche='rot', oben=None, unten=None):
    faces = {r: {'uv': UV[flaeche], 'texture': '#m'} for r in ('north', 'south', 'east', 'west')}
    faces['up'] = {'uv': UV[oben or flaeche], 'texture': '#m'}
    faces['down'] = {'uv': UV[unten or flaeche], 'texture': '#m'}
    return {'from': [round(v, 3) for v in von], 'to': [round(v, 3) for v in bis], 'faces': faces}


def um(c, g):
    """Box aus Mittelpunkt und Größe."""
    return [c[i] - g[i] / 2 for i in range(3)], [c[i] + g[i] / 2 for i in range(3)]


ANZEIGE = {
    'gui_light': 'front',
    'display': {
        'head': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1.6, 1.6, 1.6]},
        'gui': {'rotation': [20, 150, 0], 'translation': [0, -3, 0], 'scale': [1.0, 1.0, 1.0]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.6, 0.6, 0.6]},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, -2, 0], 'scale': [1.0, 1.0, 1.0]},
        'thirdperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, -1, 0], 'scale': [0.5, 0.5, 0.5]},
        'thirdperson_lefthand': {'rotation': [0, 45, 0], 'translation': [0, -1, 0], 'scale': [0.5, 0.5, 0.5]},
        'firstperson_righthand': {'rotation': [0, 135, 0], 'translation': [0, 0, 0], 'scale': [0.6, 0.6, 0.6]},
        'firstperson_lefthand': {'rotation': [0, 135, 0], 'translation': [0, 0, 0], 'scale': [0.6, 0.6, 0.6]},
    },
}
TEXTUREN = {'m': f'{NS}:item/muetze', 'particle': f'{NS}:item/muetze'}


def basis():
    """Fellrand und Mützenkappe, ohne Zipfel."""
    return [
        box([3.5, 10.5, 3.5], [12.5, 12.5, 12.5], 'weiss', unten='schatten'),
        box([3.75, 12.5, 3.75], [12.25, 14, 12.25], 'rot'),
        box([4.5, 14, 4.5], [11.5, 15.5, 11.5], 'rot', oben='rot'),
    ]


# Zipfel in Ruhe: Mittelpunkt, Größe, Gewicht (wie stark das Glied mitschwingt), Farbe
ZIPFEL = [
    ((8, 16.25, 9.25), (5.5, 1.5, 5.5), 0.15, 'rot'),
    ((8, 16.5, 11.75), (4.0, 1.5, 3.5), 0.35, 'rot'),
    ((8, 15.25, 13.75), (3.0, 2.5, 2.5), 0.6, 'dunkel'),
    ((8, 12.75, 14.5), (2.5, 2.5, 2.5), 0.85, 'rot'),
    ((8, 10.0, 15.0), (3.5, 3.5, 3.5), 1.0, 'weiss'),  # Bommel
]


def zipfel(vor, seite):
    """vor > 0: Bommel schwingt nach hinten oben, vor < 0: zum Kopf hin und nach unten. seite > 0: zur rechten Seite."""
    elemente = []
    for (c, g, w, farbe) in ZIPFEL:
        a, b = vor / 3, seite / 3
        dz = a * w * (2.8 if a > 0 else 1.2)
        dy = a * w * (2.4 if a > 0 else 1.6) + abs(b) * w * 1.0
        dx = b * w * 3.2
        x, y, z = c[0] + dx, c[1] + dy, c[2] + dz
        if y - g[1] / 2 < 12.5:  # unterhalb der Kappe nicht in den Kopf (hinten z > 12.6)
            z = max(z, 12.6 + g[2] / 2)
        von, bis = um((x, y, z), g)
        elemente.append(box(von, bis, farbe, unten='schatten' if farbe == 'weiss' else 'dunkel'))
    return elemente


def flach(zeilen_von, zeilen_bis, uv):
    """Eine flache Fläche direkt vor dem Gesicht (Zeilen des Gesichts von oben gezählt)."""
    return {'from': [4, 12 - zeilen_bis, 3.92], 'to': [12, 12 - zeilen_von, 3.92],
            'faces': {'north': {'uv': uv, 'texture': '#g'}}}


def modell(elemente, texturen=None):
    return {'parent': f'{NS}:item/zipfelmuetze/anzeige', 'textures': texturen or TEXTUREN, 'elements': elemente}


def bereich(eintraege, index, rueckfall):
    return {'type': 'minecraft:range_dispatch', 'property': 'minecraft:custom_model_data', 'index': index,
            'entries': [{'threshold': t - 0.5, 'model': m} for t, m in eintraege], 'fallback': rueckfall}


def ref(name):
    return {'type': 'minecraft:model', 'model': f'{NS}:item/zipfelmuetze/{name}'}


def schreibe(pfad, daten):
    pfad.parent.mkdir(parents=True, exist_ok=True)
    pfad.write_text(json.dumps(daten, indent=1, ensure_ascii=False) + '\n')


def erzeuge():
    if PAKET.exists():
        shutil.rmtree(PAKET)
    schreibe(PAKET / 'pack.mcmeta', {'pack': {
        'description': 'Bernard-Server: Zipfelmütze mit Bommel-Physik und Gesicht',
        'min_format': 84, 'max_format': 84}})
    tex = PAKET / 'assets' / NS / 'textures' / 'item'
    tex.mkdir(parents=True)
    muetzen_textur().save(tex / 'muetze.png')
    gesicht_textur().save(tex / 'gesicht.png')

    misc = PAKET / 'assets' / NS / 'textures' / 'misc'
    misc.mkdir(parents=True)
    turbo_overlay().save(misc / 'turbo_blur.png')

    mod = PAKET / 'assets' / NS / 'models' / 'item' / 'zipfelmuetze'
    schreibe(mod / 'anzeige.json', ANZEIGE)
    schreibe(mod / 'basis.json', modell(basis()))
    for v in POSEN:
        for s in POSEN:
            schreibe(mod / f'zipfel_{v}_{s}.json', modell(zipfel(v, s)))
    gesicht_tex = {'g': f'{NS}:item/gesicht', 'particle': f'{NS}:item/gesicht'}
    for k in AUGEN:
        schreibe(mod / f'augen_{k}.json', modell([flach(2, 5, [0, (k - 1) * 1.5, 4, (k - 1) * 1.5 + 1.5])], gesicht_tex))
    for k in MUENDER:
        schreibe(mod / f'mund_{k}.json', modell([flach(5, 7, [8, (k - 1) * 1.0, 12, (k - 1) * 1.0 + 1.0])], gesicht_tex))

    leer = {'type': 'minecraft:empty'}
    zipfel_wahl = bereich([(v, bereich([(s, ref(f'zipfel_{v}_{s}')) for s in POSEN], 1, ref(f'zipfel_{v}_0')))
                           for v in POSEN], 0, ref('zipfel_0_0'))
    schreibe(PAKET / 'assets' / NS / 'items' / 'zipfelmuetze.json', {'model': {
        'type': 'minecraft:composite',
        'models': [
            ref('basis'),
            zipfel_wahl,
            bereich([(k, ref(f'augen_{k}')) for k in AUGEN], 2, leer),
            bereich([(k, ref(f'mund_{k}')) for k in MUENDER], 3, leer),
        ]}})
    anzahl = sum(1 for _ in PAKET.rglob('*') if _.is_file())
    print(f'{anzahl} Dateien in {PAKET}')


# ---------- Vorschau: eigene kleine Orthografie, damit man die Form ohne Spiel prüfen kann ----------
S = 14  # Bildpunkte pro Pixel


def vorschau(datei, posen=((0, 0), (3, 0), (-3, 0), (0, 3)), augen=1, mund=2):
    skin = Image.open(SKIN).convert('RGBA')
    muetze = Image.open(PAKET / 'assets' / NS / 'textures' / 'item' / 'muetze.png')
    gesicht = Image.open(PAKET / 'assets' / NS / 'textures' / 'item' / 'gesicht.png')
    texturen = {'#m': muetze, '#g': gesicht}

    def kopf_boxen():
        # Kopf als Box mit Skin-Texturen: (von, bis, {richtung: (bild, (x, y, b, h))})
        return [([4, 4, 4], [12, 12, 12], {'north': (skin, (8, 8, 8, 8)), 'south': (skin, (24, 8, 8, 8)),
                                           'east': (skin, (0, 8, 8, 8)), 'west': (skin, (16, 8, 8, 8))})]

    def elemente(v, s):
        el = basis() + zipfel(v, s)
        el += modell([flach(2, 5, [0, (augen - 1) * 1.5, 4, (augen - 1) * 1.5 + 1.5])])['elements']
        el += modell([flach(5, 7, [8, (mund - 1) * 1.0, 12, (mund - 1) * 1.0 + 1.0])])['elements']
        boxen = []
        for e in el:
            fl = {}
            for r, f in e['faces'].items():
                bild = texturen[f['texture']]
                u0, v0, u1, v1 = [c * bild.width / 16 for c in f['uv']]
                fl[r] = (bild, (u0, v0, u1 - u0, v1 - v0))
            boxen.append((e['from'], e['to'], fl))
        return boxen

    # Ansichten: (Name, Richtung der sichtbaren Fläche, Bildschirm-u aus (x, z), Abstand zum Betrachter)
    ansichten = [
        ('vorne', 'north', lambda x, z: 22 - x, lambda von, bis: von[2]),
        ('rechts', 'east', lambda x, z: 22 - z, lambda von, bis: -bis[0]),
        ('hinten', 'south', lambda x, z: x + 6, lambda von, bis: -bis[2]),
    ]
    breite = 28
    gesamt = Image.new('RGBA', (len(ansichten) * breite * S, len(posen) * 26 * S), (110, 170, 230, 255))
    for zi, (v, s) in enumerate(posen):
        boxen = kopf_boxen() + elemente(v, s)
        for ai, (name, richtung, u_von, tiefe) in enumerate(ansichten):
            bild = Image.new('RGBA', (breite * S, 26 * S), (110, 170, 230, 255))
            for von, bis, fl in sorted(boxen, key=lambda b: -tiefe(b[0], b[1])):  # Fernes zuerst
                if richtung not in fl:
                    continue
                if richtung in ('north', 'south'):
                    a, b = u_von(von[0], 0), u_von(bis[0], 0)
                else:
                    a, b = u_von(0, von[2]), u_von(0, bis[2])
                links, rechts = min(a, b), max(a, b)
                oben, unten = 24 - bis[1], 24 - von[1]
                quelle, (qx, qy, qb, qh) = fl[richtung]
                w, h = max(1, round((rechts - links) * S)), max(1, round((unten - oben) * S))
                stueck = quelle.crop((int(qx), int(qy), int(qx + max(qb, 1)), int(qy + max(qh, 1)))).resize((w, h), Image.NEAREST)
                bild.alpha_composite(stueck, (round(links * S), round(oben * S)))
            gesamt.alpha_composite(bild, (ai * breite * S, zi * 26 * S))
    gesamt.save(datei)


if __name__ == '__main__':
    erzeuge()
    vorschau(ORDNER / 'vorschau.png')
    print('Vorschau:', ORDNER / 'vorschau.png', '(Zeilen: Ruhe, Bommel hinten, Bommel vorn/unten, Bommel rechts)')
