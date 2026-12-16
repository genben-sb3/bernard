// Filmt Claude mit dem echten Client (siehe sim/kamera/LIESMICH.md). Aufruf: npx tsx sim/kamera/szene.ts
import mineflayer from 'mineflayer'
import { Rcon } from 'rcon-client'
import { execSync } from 'node:child_process'
const v = { host: 'localhost', port: 25569, version: '26.1' }
const warte = (ms: number) => new Promise(r => setTimeout(r, ms))
// server-spiel: Bots über den lokalen Bot-Eingang (25569), RCON-Passwort aus server.properties
const rconPasswort = (await import('node:fs')).readFileSync(new URL('../../server-spiel/server.properties', import.meta.url), 'utf8').match(/^rcon\.password=(.*)$/m)?.[1] ?? ''
const rcon = await Rcon.connect({ host: 'localhost', port: 25577, password: rconPasswort })
const r = (b: string) => rcon.send(b)
const foto = (name: string) => { execSync(`python3 -I /tmp/mc-launch/bildschirm.py /tmp/mc-bilder/${name}.png 240,0,1040,720`); console.log('Foto', name) }
await r('time set noon'); await r('weather clear'); await r('gamemode spectator Kamera'); await r('gamerule sendCommandFeedback false')
await r('fill -4 99 -4 4 99 4 grass_block'); await r('fill -4 100 -4 4 104 4 air')
const claude = mineflayer.createBot({ ...v, username: 'Claude' })
await new Promise<void>(res => claude.once('spawn', () => res()))
await r('tp Claude 0.5 100 0.5 180 0'); await warte(1500)   // Blick nach Norden (-z)
const blick = async (x: number, z: number) => {
  const dx = 0.5 - x, dz = 0.5 - z, augen = 100.05 + 1.62, ziel = 101.72
  const gier = -Math.atan2(dx, dz) * 180 / Math.PI, neigung = -Math.atan2(ziel - augen, Math.hypot(dx, dz)) * 180 / Math.PI
  await r(`tp Kamera ${x} 100.05 ${z} ${gier.toFixed(1)} ${neigung.toFixed(1)}`); await warte(1200)
}
await blick(0.5, -0.9); foto('vorne')
await blick(1.9, 0.5); foto('rechts')
await blick(0.5, 1.9); foto('hinten')
await blick(-0.6, -0.6); foto('schraeg')
// Reden: Mund bewegt sich
claude.chat('Hallo! Ich bin Claude und ich hab eine neue Zipfelmuetze, schaut mal wie der Bommel wackelt!')
await warte(150); foto('reden1'); await warte(200); foto('reden2'); await warte(250); foto('reden3')
// Schnell drehen: Bommel schlenkert
await warte(3000)
await blick(-0.9, 1.4)
for (let i = 0; i < 3; i++) { await claude.look(Math.PI + 0.9, 0, true); await warte(200); await claude.look(Math.PI - 0.9, 0, true); await warte(120) }
foto('schlenkern1'); await warte(100); foto('schlenkern2')
await warte(4000); foto('ruhe_hinten_schraeg')
// Anfahren und Springen von der Seite
await r('tp Claude 0.5 100 3.5 180 0'); await blick(3.2, 0.5); await warte(800)
claude.setControlState('forward', true); claude.setControlState('jump', true)
await warte(350); foto('springen1'); await warte(250); foto('springen2')
claude.clearControlStates()
claude.quit(); await rcon.end(); process.exit(0)
