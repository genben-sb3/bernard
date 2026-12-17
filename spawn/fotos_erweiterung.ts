// Fotografiert die Spawn-Erweiterung in der Testwelt mit dem echten Client (sim/kamera). Aufruf: npx tsx spawn/fotos_erweiterung.ts
import { Rcon } from 'rcon-client'
import { execSync } from 'node:child_process'
import { readFileSync, mkdirSync } from 'node:fs'

const props = readFileSync(new URL('../server-test/server.properties', import.meta.url), 'utf8')
const rcon = await Rcon.connect({ host: '127.0.0.1', port: 25578, password: props.match(/^rcon\.password=(.*)$/m)![1] })
const r = (b: string) => rcon.send(b)
const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
mkdirSync('/tmp/mc-bilder', { recursive: true })
const foto = (n: string) => { execSync(`python3 -I sim/kamera/bildschirm.py /tmp/mc-bilder/erw_${n}.png`); console.log('Foto', n) }
const G = -57
/** Kamera an (x, augenY, z), Blick auf (zx, zy, zz). */
const kamera = async (x: number, augen: number, z: number, zx: number, zy: number, zz: number, ms = 3000) => {
  const dx = zx - x, dz = zz - z
  const gier = -Math.atan2(dx, dz) * 180 / Math.PI, neigung = -Math.atan2(zy - augen, Math.hypot(dx, dz)) * 180 / Math.PI
  await r(`tp Kamera ${x} ${augen - 1.62} ${z} ${gier.toFixed(1)} ${neigung.toFixed(1)}`); await warte(ms)
}
await r('gamemode spectator Kamera'); await r('weather clear'); await r('time set 6000'); await r('gamerule advance_time false')

await kamera(0.5, G + 45, 0.5, 0.5, G, 0.6, 6000); foto('1_von_oben')
await kamera(-5.5, G + 3, 11, -5, G + 2, 18); foto('2_kiosk')
await kamera(14, G + 8, 8, 28, G + 6, 20); foto('3_parkour')
await kamera(-14, G + 6, 12, -27, G, 22); foto('4_eisbahn')
await kamera(-14, G + 6, -12, -26, G + 1, -22); foto('5_arena')
await kamera(22, G + 6, -16, 22, G, -28); foto('6_teich')
await kamera(33, G + 2.6, -4, 31, G + 2, -6); foto('7_regal')
await kamera(31.5, G - 4, -6.5, 26, G - 6, -10); foto('8_basar')
await kamera(36, G - 4, -3, 26, G - 6, -11); foto('9_basar2')
await r('gamerule advance_time true')
await rcon.end(); process.exit(0)
