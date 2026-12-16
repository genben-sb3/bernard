// Schickt Befehle an den Spielserver (RCON, nur lokal). Aufruf: node betrieb/rcon.mjs "list" "gpreload"
import { readFileSync } from 'node:fs'
import { Rcon } from 'rcon-client'
const passwort = readFileSync(new URL('../server-spiel/server.properties', import.meta.url), 'utf8').match(/^rcon\.password=(.*)$/m)[1]
const rcon = await Rcon.connect({ host: '127.0.0.1', port: 25577, password: passwort })
for (const befehl of process.argv.slice(2)) console.log('>', befehl, '\n ', (await rcon.send(befehl)).replace(/§./g, ''))
await rcon.end()
