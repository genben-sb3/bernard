// Fotografiert den Spawn der Testwelt mit dem echten Client (sim/kamera). Aufruf: npx tsx spawn/fotos.ts
import mineflayer from 'mineflayer'
import { Rcon } from 'rcon-client'
import { execSync } from 'node:child_process'
import { readFileSync, mkdirSync } from 'node:fs'

const props = readFileSync(new URL('../server-test/server.properties', import.meta.url), 'utf8')
const rcon = await Rcon.connect({ host: '127.0.0.1', port: 25578, password: props.match(/^rcon\.password=(.*)$/m)![1] })
const r = (b: string) => rcon.send(b)
const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
mkdirSync('/tmp/mc-bilder', { recursive: true })
const foto = (n: string) => { execSync(`python3 -I sim/kamera/bildschirm.py /tmp/mc-bilder/spawn_${n}.png`); console.log('Foto', n) }
const G = -57
/** Kamera an (x, augenY, z), Blick auf (zx, zy, zz). */
const kamera = async (x: number, augen: number, z: number, zx: number, zy: number, zz: number, ms = 2500) => {
  const dx = zx - x, dz = zz - z
  const gier = -Math.atan2(dx, dz) * 180 / Math.PI, neigung = -Math.atan2(zy - augen, Math.hypot(dx, dz)) * 180 / Math.PI
  await r(`tp Kamera ${x} ${augen - 1.62} ${z} ${gier.toFixed(1)} ${neigung.toFixed(1)}`); await warte(ms)
}
await r('gamemode spectator Kamera'); await r('weather clear'); await r('time set 6000'); await r('gamerule advance_time false')
const windy = mineflayer.createBot({ host: 'localhost', port: 25568, version: '26.1', username: 'Claude' })
await new Promise<void>(res => windy.once('spawn', () => res()))
await r('sr createcustom claude https://textures.minecraft.net/texture/f982ab6aa40a3a50e70cbb43c1ef322495fd3e0a21ab505bd229f302b186ad2 classic')
await warte(4000); await r('skin set claude Claude'); await warte(1500); await r('nametag Claude Windy-Snow')
await r(`tp Claude 2.5 ${G + 1} 10.5 0 0`); await warte(2000)

await kamera(0.5, G + 24, 30, 0.5, G + 4, -2, 4000); foto('1_luftbild')
await kamera(0.5, G + 2.62, 14.5, 0.5, G + 9, 0); foto('2_ankunft')
await kamera(-16.5, G + 2.8, -2.5, -10, G + 2.2, -10); foto('3_markt')
await kamera(0.5, G + 4, -20, 0.5, G + 5, -40); foto('4_huette')
await kamera(2.5, G + 2.4, 13.2, 2.5, G + 2.1, 10.5); windy.chat('Hey, willkommen im Schneedorf! ^^'); await warte(500); foto('5_windy')
await r('time set 13800'); await warte(1500)
await kamera(0.5, G + 3.5, 22, 0.5, G + 9, 0, 3500); foto('6_abend')
await r('gamerule advance_time true')
windy.quit(); await rcon.end(); process.exit(0)
