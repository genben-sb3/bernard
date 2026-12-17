"""Baut Lonedges Kerker (Schatzkammer) über dem Nether-Dach und den tödlichen Blasen-Aufzug von unten hinauf.

Aufruf: python3 -I spawn/baue_kerker.py [server-ordner] [aufzug-x] [höhlenboden-y] [aufzug-z]
Standard: server-test, Aufzug bei -120 / 85 / 0 (in server-spiel liegt dort eine Höhle mit Boden y 85).

- Aufzug: Seelensand im Höhlenboden, Wassersäule bis in den Vorraum (y 131), eingepackt in eine Netherrack-Säule mit
  einer Karmesintür als Einstieg unten. Das Plugin tötet jeden, der nicht auf der Kastell-Liste steht, sobald er hineingeht.
- Kerker: Vorraum (Aufzug, Leitstein zum Kastell, Tresortrichter, Eisentür) und Tresor mit 120 Doppeltruhen.
  Rundherum innen Obsidian, dann Lava, außen Weinender Obsidian. Das Plugin füllt die Truhen (/kastell kerker).
Liegt im Kasten des Kastells, ist also für Fremde ohnehin unzerstörbar.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from rcon import Bauer  # noqa: E402

ORDNER = sys.argv[1] if len(sys.argv) > 1 else 'server-test'
AX, BODEN, AZ = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((2, -120), (3, 85), (4, 0)))
bau = Bauer(ORDNER)
N = 'execute in minecraft:the_nether run '


def setb(x, y, z, block):
    bau.cmd(f'{N}setblock {x} {y} {z} {block}')


def fill(x1, y1, z1, x2, y2, z2, block, extra=''):
    bau.cmd(f'{N}fill {x1} {y1} {z1} {x2} {y2} {z2} {block} {extra}'.strip())


# Räume (Innenmaße), alles relativ zum Aufzug: der Vorraum liegt über ihm, der Tresor östlich daneben
F = 130                                   # Fußboden des Kerkers
VX1, VX2, VZ1, VZ2, VY2 = AX - 2, AX + 2, AZ - 2, AZ + 2, F + 4         # Vorraum innen (y F+1 .. VY2)
TX1, TX2, TZ1, TZ2, TY2 = AX + 4, AX + 28, AZ - 4, AZ + 4, F + 6        # Tresor innen
TUER_X = AX + 3                           # Wand zwischen Vorraum und Tresor
X1, X2, Z1, Z2 = VX1 - 3, TX2 + 3, TZ1 - 3, TZ2 + 3                      # Außenkante
bau.cmd(f'{N}forceload add {X1} {Z1} {X2} {Z2}')
bau.cmd(f'{N}forceload add {AX} {AZ}')

# ---------- Hülle: außen Weinender Obsidian, dann Lava, innen Obsidian ----------
for (x1, x2, z1, z2, y2) in ((VX1, VX2, VZ1, VZ2, VY2), (TX1, TX2, TZ1, TZ2, TY2)):
    fill(x1 - 3, F - 2, z1 - 3, x2 + 3, y2 + 3, z2 + 3, 'crying_obsidian')
for (x1, x2, z1, z2, y2) in ((VX1, VX2, VZ1, VZ2, VY2), (TX1, TX2, TZ1, TZ2, TY2)):
    fill(x1 - 2, F - 1, z1 - 2, x2 + 2, y2 + 2, z2 + 2, 'lava')
for (x1, x2, z1, z2, y2) in ((VX1, VX2, VZ1, VZ2, VY2), (TX1, TX2, TZ1, TZ2, TY2)):
    fill(x1 - 1, F, z1 - 1, x2 + 1, y2 + 1, z2 + 1, 'obsidian')
for (x1, x2, z1, z2, y2) in ((VX1, VX2, VZ1, VZ2, VY2), (TX1, TX2, TZ1, TZ2, TY2)):
    fill(x1, F + 1, z1, x2, y2, z2, 'air')
    fill(x1, F, z1, x2, F, z2, 'polished_blackstone_bricks')
# Zwischen den Räumen keine Lava, nur die Obsidianwand mit der Tür
fill(TUER_X - 1, F, AZ - 2, TUER_X + 1, VY2, AZ + 2, 'obsidian')
fill(TUER_X - 1, F + 1, AZ - 1, TUER_X - 1, F + 3, AZ + 1, 'air')
fill(TUER_X + 1, F + 1, AZ - 1, TUER_X + 1, F + 3, AZ + 1, 'air')
setb(TUER_X, F + 1, AZ, 'iron_door[facing=east,half=lower,hinge=left,open=false]')
setb(TUER_X, F + 2, AZ, 'iron_door[facing=east,half=upper,hinge=left,open=false]')
fill(TUER_X - 1, F, AZ - 1, TUER_X + 1, F, AZ + 1, 'polished_blackstone_bricks')

# ---------- Vorraum ----------
setb(VX2, F + 1, AZ - 1, 'hopper[facing=down]')            # Tresortrichter: Banner darauf werfen
setb(VX2, F + 2, AZ - 1, 'air')
setb(VX1, F + 1, VZ1, 'lodestone')                         # Ducken + Rechtsklick: hinauf ins Kastell
for (x, z) in ((VX1, VZ2), (VX2, VZ2)):
    setb(x, F + 1, z, 'soul_lantern')
setb(AX, VY2, AZ + 1, 'soul_lantern[hanging=true]')
bau.cmd(f'{N}setblock {VX2} {F + 2} {AZ - 2} crimson_wall_sign[facing=west]{{front_text:{{messages:["","Nur für","Lonedge",""],color:"red",has_glowing_text:true}}}}')

# ---------- Tresor: 120 Doppeltruhen ----------
def doppelreihe(x_von, x_bis, z, blick):
    """Doppeltruhen von x_von bis x_bis (gerade Anzahl Blöcke), 3 hoch, Front in Richtung blick (north/south)."""
    for y in range(F + 1, F + 4):
        for x in range(x_von, x_bis + 1, 2):
            west, ost = ('right', 'left') if blick == 'south' else ('left', 'right')
            setb(x, y, z, f'chest[facing={blick},type={west}]')
            setb(x + 1, y, z, f'chest[facing={blick},type={ost}]')


doppelreihe(TX1 + 2, TX1 + 23, TZ1, 'south')     # Nordwand
doppelreihe(TX1 + 2, TX1 + 23, TZ2, 'north')     # Südwand
fill(TX1 + 4, F + 1, AZ, TX1 + 21, F + 3, AZ, 'gilded_blackstone')   # Mittelinsel: Rückwand
doppelreihe(TX1 + 4, TX1 + 21, AZ - 1, 'north')
doppelreihe(TX1 + 4, TX1 + 21, AZ + 1, 'south')
for x in range(TX1 + 2, TX2, 6):
    setb(x, TY2, AZ - 2, 'soul_lantern[hanging=true]')
    setb(x, TY2, AZ + 2, 'soul_lantern[hanging=true]')
fill(TX2, F + 1, AZ - 1, TX2, F + 3, AZ + 1, 'netherite_block')

# ---------- Todesaufzug ----------
SAEULE_OBEN = 122                                   # bis unters Bedrock-Dach
fill(AX - 1, BODEN + 1, AZ - 1, AX + 1, SAEULE_OBEN, AZ + 1, 'netherrack')
fill(AX - 1, 123, AZ - 1, AX + 1, F - 1, AZ + 1, 'obsidian')     # durchs Dach und die Hülle: dicht
setb(AX, BODEN, AZ, 'soul_sand')
fill(AX, BODEN + 1, AZ, AX, F, AZ, 'bubble_column[drag=false]')   # Blasensäule nach oben
# Einstieg: eine Karmesintür in der Säule (eine Öffnung ohne Tür ließe das Wasser in die Höhle laufen)
setb(AX + 1, BODEN + 1, AZ, 'crimson_door[facing=west,half=lower,hinge=left,open=false]')
setb(AX + 1, BODEN + 2, AZ, 'crimson_door[facing=west,half=upper,hinge=left,open=false]')
setb(AX, F + 1, AZ, 'air')

bau.cmd(f'{N}forceload remove {X1} {Z1} {X2} {Z2}')
bau.cmd(f'{N}forceload remove {AX} {AZ}')

# ---------- Plugin ----------
for befehl in (
        f'kastell einrichten aufzug {AX} {BODEN + 1} {AZ} {F}',
        f'kastell einrichten kerker {X1} {F - 2} {Z1} {X2} {TY2 + 3} {Z2}',
        f'kastell einrichten tresortuer {TUER_X} {F + 1} {AZ}',
        f'kastell einrichten tresortrichter {VX2} {F + 1} {AZ - 1}',
        f'kastell einrichten geheimgang {VX1} {F + 1} {VZ1}',
        f'kastell einrichten vorraum {AX - 0.5} {F + 1} {AZ + 1.5} -90',
        'kastell kerker'):
    print(bau.cmd(befehl).replace('§', '')[:120])
print(f'Kerker gebaut. Einstieg in den Aufzug bei {AX + 1} {BODEN + 1} {AZ}. Fehler: {len(bau.fehler)}')
for f in bau.fehler[:10]:
    print(' ', f)
