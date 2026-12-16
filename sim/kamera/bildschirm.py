"""Liest den Bildschirm des virtuellen X-Servers (XWD-Datei von Xvfb -fbdir) und speichert ihn als PNG."""
import struct, sys
from PIL import Image
daten = open('/home/ben/.cache/bernard-kamera/xvfb/fb/Xvfb_screen0', 'rb').read()
h = struct.unpack('>25I', daten[:100])
kopf, breite, hoehe, bpp, zeile, farben = h[0], h[4], h[5], h[11], h[12], h[19]
start = kopf + farben * 12
bild = Image.frombuffer('RGBX', (breite, hoehe), daten[start:start + zeile * hoehe], 'raw', 'BGRX', zeile, 1).convert('RGB')
x0, y0, x1, y1 = [int(v) for v in sys.argv[2].split(',')] if len(sys.argv) > 2 else (0, 0, breite, hoehe)
bild.crop((x0, y0, x1, y1)).save(sys.argv[1])
