"""Legt das Biom bernard:kastell (Schnee, Wasser verdampft nicht) über die Zitadelle im Nether.

Aufruf: python3 -I spawn/kastell_biom.py [server-ordner]   (Standard server-test)
Der Bereich ist der Kasten der Zitadelle über dem Nether-Dach, in Würfeln von 32 Blöcken (fillbiome kann höchstens 32768).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from rcon import Bauer  # noqa: E402

X1, Y1, Z1, X2, Y2, Z2 = -208, 128, -160, 207, 511, 159
bau = Bauer(sys.argv[1] if len(sys.argv) > 1 else 'server-test')
n = 0
for cx in range(X1 // 16, X2 // 16 + 1, 8):  # stückweise laden, sonst wären 500 Chunks gleichzeitig geladen
    for cz in range(Z1 // 16, Z2 // 16 + 1, 8):
        x1, z1 = cx * 16, cz * 16
        x2, z2 = min(x1 + 127, X2), min(z1 + 127, Z2)
        bau.cmd(f'execute in minecraft:the_nether run forceload add {x1} {z1} {x2} {z2}')
        for x in range(x1, x2 + 1, 32):
            for z in range(z1, z2 + 1, 32):
                for y in range(Y1, Y2 + 1, 32):
                    bau.cmd(f'execute in minecraft:the_nether run fillbiome {x} {y} {z} {min(x + 31, x2)} {min(y + 31, Y2)} {min(z + 31, z2)} bernard:kastell')
                    n += 1
        bau.cmd(f'execute in minecraft:the_nether run forceload remove {x1} {z1} {x2} {z2}')
print(f'{n} Stücke, Fehler: {len(bau.fehler)}')
for f in bau.fehler[:5]:
    print(' ', f)
