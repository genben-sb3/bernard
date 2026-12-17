"""Kleiner RCON-Helfer für die Bauwerk-Skripte: python3 -I bauwerke/rcon.py <server-ordner> "befehl" ..."""
import re, socket, struct, sys
from pathlib import Path

class Rcon:
    def __init__(self, ordner):
        props = (Path(__file__).resolve().parent.parent / ordner / 'server.properties').read_text()
        self.s = socket.create_connection(('127.0.0.1', int(re.search(r'^rcon\.port=(\d+)', props, re.M)[1])))
        self.id = 0
        self.sende(3, re.search(r'^rcon\.password=(.*)$', props, re.M)[1])

    def sende(self, art, text):
        self.id += 1
        d = struct.pack('<ii', self.id, art) + text.encode() + b'\0\0'
        self.s.sendall(struct.pack('<i', len(d)) + d)
        n = struct.unpack('<i', self._lies(4))[0]
        return self._lies(n)[8:-2].decode(errors='replace')

    def _lies(self, n):
        b = b''
        while len(b) < n:
            b += self.s.recv(n - len(b))
        return b

    def __call__(self, befehl):
        return self.sende(2, befehl)

if __name__ == '__main__':
    r = Rcon(sys.argv[1])
    for b in sys.argv[2:]:
        print('>', b, '\n ', r(b))
