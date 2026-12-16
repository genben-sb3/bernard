#!/usr/bin/env bash
# Stoppt Eingänge und Spielserver (der Server speichert die Welt vorher).
cd "$(dirname "$0")/.."
pkill -f -- "-Dbernard.eingang=proxy-" && echo "Eingänge gestoppt"
# Den playit-Tunnel lassen wir laufen; stoppen mit: pkill -f "playit --secret"
node -e "
const fs=require('fs'); const {Rcon}=require('rcon-client');
const pw=fs.readFileSync('server-spiel/server.properties','utf8').match(/^rcon\.password=(.*)$/m)[1];
Rcon.connect({host:'127.0.0.1',port:25577,password:pw}).then(r=>r.send('stop').then(()=>r.end())).then(()=>console.log('Server stoppt …')).catch(()=>console.log('Server lief nicht'))"
