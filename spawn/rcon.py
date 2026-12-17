"""RCON für die Bauskripte: verbindet sich mit dem Server in einem Ordner (Port und Passwort aus server.properties).

    from rcon import Bauer
    bau = Bauer('server-test', mx, g, mz)   # Mitte und Boden-y; setb/fill rechnen relativ dazu
    bau.setb(0, 1, 0, 'stone'); bau.fehler   # Liste der fehlgeschlagenen Befehle
"""
import re
import socket
import struct
from pathlib import Path

# Antworten, an denen man einen fehlgeschlagenen Befehl erkennt (auch Blöcke außerhalb der Welt)
FEHLERWOERTER = ('Unknown', 'Incorrect', 'Invalid', 'Expected', 'Could not', 'Unbekannt', 'not loaded', 'Cannot',
                 'Incomplete', 'Nur für', "Can't find", 'outside of the world', 'Position is out of')
HARMLOS = ('Could not set the block', 'No blocks were filled')  # Block war schon so: kein Fehler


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
        return self._lies(laenge)[8:-2].decode(errors='replace')

    def _lies(self, n):
        b = b''
        while len(b) < n:
            b += self.s.recv(n - len(b))
        return b


class Bauer:
    def __init__(self, ordner, mx=0, g=0, mz=0):
        self.ordner = Path(__file__).resolve().parent.parent / ordner
        self.props = (self.ordner / 'server.properties').read_text()
        self.rcon = Rcon(int(re.search(r'^rcon\.port=(\d+)', self.props, re.M)[1]),
                         re.search(r'^rcon\.password=(.*)$', self.props, re.M)[1])
        self.mx, self.g, self.mz = mx, g, mz
        self.fehler = []

    def welt(self):
        return re.search(r'^level-name=(.*)$', self.props, re.M)[1]

    def cmd(self, c):
        antwort = self.rcon.sende(2, c)
        if not any(h in antwort for h in HARMLOS) and any(w in antwort for w in FEHLERWOERTER):
            self.fehler.append(f'{c[:100]} → {antwort[:140]}')
        return antwort

    def setb(self, x, y, z, block):
        self.cmd(f'setblock {self.mx + x} {self.g + y} {self.mz + z} {block}')

    def fill(self, x1, y1, z1, x2, y2, z2, block, extra=''):
        self.cmd(f'fill {self.mx + x1} {self.g + y1} {self.mz + z1} {self.mx + x2} {self.g + y2} {self.mz + z2} {block} {extra}'.strip())
