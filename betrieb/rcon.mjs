// Schickt Befehle an einen Server per RCON (nur lokal). Port und Passwort kommen aus dessen server.properties.
// Aufruf: node betrieb/rcon.mjs [--test] "list" "gpreload"     (--test: Testwelt server-test statt server-spiel)
import { readFileSync } from 'node:fs'
import { Rcon } from 'rcon-client'
const args = process.argv.slice(2)
const ordner = args.includes('--test') ? 'server-test' : 'server-spiel'
const props = readFileSync(new URL(`../${ordner}/server.properties`, import.meta.url), 'utf8')
const wert = name => {
  const w = props.match(new RegExp(`^${name.replace('.', '\\.')}=(.*)$`, 'm'))?.[1]?.trim()
  if (!w) throw new Error(`${name} fehlt in ${ordner}/server.properties`)
  return w
}
const rcon = await Rcon.connect({ host: '127.0.0.1', port: Number(wert('rcon.port')), password: wert('rcon.password') })
for (const befehl of args.filter(a => a !== '--test')) console.log('>', befehl, '\n ', (await rcon.send(befehl)).replace(/§./g, ''))
await rcon.end()
