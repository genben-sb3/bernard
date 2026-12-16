"""Zeichnet Claudes Skin (64×64, klassische Arme) nach skin/claude.png und eine Vorschau nach skin/vorschau.png.

Aufruf: python3 skin/zeichne_skin.py
Idee: ein fröhlicher Typ in Claude-Farben. Breites Lächeln mit Zähnen, rosa Bäckchen, glänzende Augen, braune Haare,
rote Zipfelmütze mit Bommel, gestrickter Terrakotta-Pulli mit Norweger-Band, Jeans und helle Sneaker.
"""
import random
from pathlib import Path

from PIL import Image

ORDNER = Path(__file__).parent
random.seed(7)  # gleiche Struktur bei jedem Lauf

HAUT = (246, 204, 166)
HAUT_SCHATTEN = (228, 182, 144)
BACKE = (240, 150, 140)
AUGE = (54, 38, 32)
GLANZ = (255, 255, 255)
MUND = (120, 46, 40)
ZUNGE = (214, 96, 96)
HAAR = (112, 70, 42)
HAAR_HELL = (138, 90, 54)
TERRA = (224, 122, 88)
TERRA_DUNKEL = (186, 92, 62)
TERRA_HELL = (240, 152, 116)
CREME = (246, 240, 228)
CREME_DUNKEL = (222, 212, 196)
JEANS = (80, 118, 172)
JEANS_DUNKEL = (62, 94, 142)
SOHLE = (190, 186, 180)

bild = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
px = bild.load()


def farbe(f, rauschen=6):
    """Etwas Struktur, damit es nicht flach wirkt."""
    d = random.randint(-rauschen, rauschen)
    return tuple(max(0, min(255, c + d)) for c in f) + (255,)


def flaeche(x, y, b, h, f, rauschen=6):
    for i in range(b):
        for j in range(h):
            px[x + i, y + j] = farbe(f, rauschen)


def setze(x, y, f):
    px[x, y] = tuple(f) + (255,)


def quader(x, y, b, h, t, f, rauschen=6, oben=None, unten=None):
    """Füllt alle sechs Seiten eines Teils (Breite b, Höhe h, Tiefe t) ab der Ecke x, y im Skin-Raster."""
    flaeche(x + t, y, b, t, oben or f, rauschen)            # oben
    flaeche(x + t + b, y, b, t, unten or f, rauschen)       # unten
    flaeche(x, y + t, t, h, f, rauschen)                    # rechts
    flaeche(x + t, y + t, b, h, f, rauschen)                # vorne
    flaeche(x + t + b, y + t, t, h, f, rauschen)            # links
    flaeche(x + 2 * t + b, y + t, b, h, f, rauschen)        # hinten


# ---------- Kopf (0,0): Gesicht und Haare ----------
quader(0, 0, 8, 8, 8, HAUT, 4, oben=HAAR, unten=HAUT_SCHATTEN)
flaeche(24, 8, 8, 8, HAAR, 6)            # Hinterkopf
flaeche(24, 15, 8, 1, HAAR_HELL, 4)      # Haarspitzen im Nacken
flaeche(0, 8, 5, 7, HAAR, 6)             # rechte Seite: hinten Haare
flaeche(19, 8, 5, 7, HAAR, 6)            # linke Seite: hinten Haare
flaeche(0, 8, 8, 2, HAAR, 6)             # über den Ohren
flaeche(16, 8, 8, 2, HAAR, 6)
setze(5, 12, HAUT_SCHATTEN)              # Ohren
setze(18, 12, HAUT_SCHATTEN)
# Gesicht vorne: x 8..15, y 8..15
flaeche(8, 8, 8, 2, HAAR, 6)             # Stirnfransen (unter der Mütze)
setze(8, 10, HAAR); setze(15, 10, HAAR)  # Koteletten
# lachende Augen „^ ^“
for x in (8, 13):
    setze(x + 1, 11, AUGE)
    setze(x, 12, AUGE); setze(x + 2, 12, AUGE)
# Bäckchen
setze(8, 13, BACKE); setze(9, 13, BACKE); setze(14, 13, BACKE); setze(15, 13, BACKE)
# breites Lächeln: Mundwinkel oben, Zähne, Zunge
setze(10, 13, MUND); setze(13, 13, MUND)
setze(11, 13, GLANZ); setze(12, 13, GLANZ)
setze(11, 14, ZUNGE); setze(12, 14, ZUNGE)
setze(10, 14, HAUT_SCHATTEN); setze(13, 14, HAUT_SCHATTEN)

# ---------- Hut-Ebene (32,0): rote Zipfelmütze ----------
# Aus: Die Mütze ist jetzt ein echtes Item mit 3D-Modell (plugin/), der Skin zeigt nur die Haare.
MIT_MUETZE = False
if MIT_MUETZE:
    ROT = (204, 40, 44)
    ROT_DUNKEL = (160, 26, 32)
    ROT_HELL = (228, 70, 70)
    WEISS = (250, 250, 246)
    WEISS_SCHATTEN = (226, 226, 220)
    flaeche(40, 0, 8, 8, ROT, 8)             # oben
    for i in range(8):                       # Falte Richtung Zipfel (nach hinten)
        setze(40 + i, 6, ROT_DUNKEL)
        if i % 3 == 0:
            setze(40 + i, 2, ROT_HELL)
    for x0 in (32, 40, 48, 56):              # alle vier Seiten
        flaeche(x0, 8, 8, 1, ROT, 8)
        flaeche(x0, 9, 8, 1, WEISS, 4)       # flauschiger Rand
        for i in range(0, 8, 3):
            setze(x0 + i, 9, WEISS_SCHATTEN)
    # Zipfel hängt hinten herunter (Rückseite der Hut-Ebene: x 56..63, y 8..15), mit Bommel
    ZIPFEL = [
        '..RRRRR.',
        '...RRRR.',
        '....RRD.',
        '....RD..',
        '...WWW..',
        '...WWW..',
    ]
    for j, zeile in enumerate(ZIPFEL):
        for i, z in enumerate(zeile):
            if z != '.':
                setze(56 + i, 9 + j, {'R': ROT, 'D': ROT_DUNKEL, 'W': WEISS}[z])
    setze(59, 14, WEISS_SCHATTEN)

# ---------- Körper und Arme: gestrickter Pulli ----------
STRICK_HELL = (232, 132, 98)
def strick(x, y, b, h):
    """Strickmuster: Maschen als kleine V-Reihen, jede zweite Spalte etwas dunkler (Rippen)."""
    for i in range(b):
        for j in range(h):
            f = TERRA if (x + i) % 2 == 0 else TERRA_DUNKEL
            if (x + i + j) % 2 == 0 and (x + i) % 2 == 0:
                f = STRICK_HELL
            px[x + i, y + j] = farbe(f, 4)

def rippen(x, y, b, h=1):
    """Bündchen: senkrechte Rippen."""
    for i in range(b):
        for j in range(h):
            px[x + i, y + j] = farbe(TERRA_DUNKEL if (x + i) % 2 else STRICK_HELL, 3)

def bordüre(x, y, b):
    """Norweger-Band: Zacken in Creme zwischen zwei Linien."""
    for i in range(b):
        setze(x + i, y, CREME)
        setze(x + i, y + 1, CREME if (x + i) % 2 == 0 else TERRA_DUNKEL)
        setze(x + i, y + 2, CREME if (x + i) % 2 == 1 else TERRA_DUNKEL)
        setze(x + i, y + 3, CREME)

def strick_quader(x, y, b, h, t):
    strick(x + t, y, b, t); strick(x + t + b, y, b, t)
    strick(x, y + t, t, h); strick(x + t, y + t, b, h)
    strick(x + t + b, y + t, t, h); strick(x + 2 * t + b, y + t, b, h)

strick_quader(16, 16, 8, 12, 4)
rippen(21, 20, 6)                        # runder Kragen vorne
rippen(33, 20, 6)                        # und hinten
for x0, b in ((16, 4), (20, 8), (28, 4), (32, 8)):
    bordüre(x0, 23, b)                   # Band über die Brust, ringsum
    rippen(x0, 30, b, 2)                 # Bündchen unten
for i in range(0, 8, 2):                 # Punkte unter dem Band
    setze(21 + i, 28, CREME)
    setze(33 + i, 28, CREME)

def arm(x, y):
    strick_quader(x, y, 4, 12, 4)
    flaeche(x + 8, y, 4, 4, HAUT, 4)     # Handfläche unten
    bordüre(x, y + 4 + 2, 16)            # Band am Oberarm
    rippen(x, y + 4 + 8, 16, 2)          # Bündchen
    flaeche(x, y + 4 + 10, 16, 2, HAUT, 4)  # Hand

arm(40, 16)
arm(32, 48)

# ---------- Beine: Jeans und Sneaker ----------
def bein(x, y):
    quader(x, y, 4, 12, 4, JEANS, 5, oben=JEANS, unten=SOHLE)
    flaeche(x + 4, y + 4 + 4, 1, 3, JEANS_DUNKEL, 3)  # Naht vorne
    flaeche(x, y + 4 + 9, 16, 2, CREME, 4)            # Sneaker
    flaeche(x, y + 4 + 11, 16, 1, SOHLE, 3)           # Sohle
    setze(x + 5, y + 4 + 9, TERRA); setze(x + 6, y + 4 + 9, TERRA)  # Schnürsenkel

bein(0, 16)
bein(16, 48)
# Hosen-Ebene: hochgekrempelter Saum
flaeche(0, 44, 16, 1, JEANS_DUNKEL, 3)
flaeche(0, 60, 16, 1, JEANS_DUNKEL, 3)

bild.save(ORDNER / 'claude.png')


# ---------- Vorschau: Vorder- und Rückansicht, 12-fach vergrößert ----------
def ausschnitt(x, y, b, h):
    return bild.crop((x, y, x + b, y + h))


def figur(vorne):
    f = Image.new('RGBA', (16, 32), (0, 0, 0, 0))
    if vorne:
        teile = [((8, 8), (4, 0)), ((40, 8), (4, 0)), ((20, 20), (4, 8)), ((20, 36), (4, 8)),
                 ((44, 20), (0, 8)), ((44, 36), (0, 8)), ((36, 52), (12, 8)), ((52, 52), (12, 8)),
                 ((4, 20), (4, 20)), ((4, 36), (4, 20)), ((20, 52), (8, 20)), ((4, 52), (8, 20))]
        groessen = [(8, 8), (8, 8), (8, 12), (8, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12)]
    else:
        teile = [((24, 8), (4, 0)), ((56, 8), (4, 0)), ((32, 20), (4, 8)), ((32, 36), (4, 8)),
                 ((52, 20), (12, 8)), ((52, 36), (12, 8)), ((44, 52), (0, 8)), ((60, 52), (0, 8)),
                 ((12, 20), (8, 20)), ((12, 36), (8, 20)), ((28, 52), (4, 20)), ((12, 52), (4, 20))]
        groessen = [(8, 8), (8, 8), (8, 12), (8, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12), (4, 12)]
    for ((sx, sy), ziel), (b, h) in zip(teile, groessen):
        stueck = ausschnitt(sx, sy, b, h)
        f.alpha_composite(stueck, ziel)
    return f


vorschau = Image.new('RGBA', (16 * 2 + 8, 32), (110, 170, 230, 255))
vorschau.alpha_composite(figur(True), (2, 0))
vorschau.alpha_composite(figur(False), (22, 0))
vorschau.resize((vorschau.width * 12, vorschau.height * 12), Image.NEAREST).save(ORDNER / 'vorschau.png')
print('skin/claude.png und skin/vorschau.png geschrieben')
