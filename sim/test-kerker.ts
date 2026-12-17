// Prüft Lonedges Kerker und den Todesaufzug in der Testwelt (nach spawn/baue_kerker.py). Aufruf: npx tsx sim/test-kerker.ts
import mineflayer from 'mineflayer'
import { Vec3 } from 'vec3'
import { execSync } from 'node:child_process'

const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
const rc = (c: string) => execSync(`node betrieb/rcon.mjs --test '${c}'`).toString()
const nether = (c: string) => rc(`execute in minecraft:the_nether ${c}`)
const ergebnisse: boolean[] = []
const pruefe = (name: string, ok: boolean, info = '') => { ergebnisse.push(ok); console.log(ok ? '✔' : '✘', name, info) }
const [AX, BODEN, AZ] = [-120, 85, 0]

const bot = mineflayer.createBot({ host: 'localhost', port: 25568, version: '26.1', username: 'Tester' })
const chat: string[] = []
bot.on('messagestr', m => { chat.push(m) })
await new Promise<void>((res, nein) => { bot.once('spawn', () => res()); setTimeout(() => nein(new Error('kein Spawn')), 60000) })
await warte(1500)
bot.chat('/cheats an'); rc('gamemode survival Tester'); rc('kastell besitzer remove Tester'); await warte(500)
nether(`run forceload add ${AX - 5} ${AZ - 10} ${AX + 35} ${AZ + 10}`)

// 1. Fremder geht in den Aufzug: tot
nether(`run setblock ${AX + 1} ${BODEN + 1} ${AZ} crimson_door[facing=west,half=lower,hinge=left,open=false]`) // falls ein früherer Lauf sie offen ließ
nether(`run setblock ${AX + 1} ${BODEN + 2} ${AZ} crimson_door[facing=west,half=upper,hinge=left,open=false]`)
nether(`run tp Tester ${AX + 2.5} ${BODEN + 1} ${AZ + 0.5} 90 0`); await warte(2500)
let tot = false
bot.once('death', () => { tot = true })
await bot.activateBlock(bot.blockAt(new Vec3(AX + 1, BODEN + 1, AZ))!); await warte(500) // Tür auf
bot.setControlState('forward', true); await warte(1500); bot.setControlState('forward', false)
await warte(1500)
const log = execSync('grep -c "Tester ist im Todesaufzug gestorben" server-test/konsole.log || true').toString().trim()
pruefe('Fremder stirbt im Aufzug', tot || bot.health === 0 || Number(log) > 0, `Tod erkannt: ${tot}, im Log: ${log}`)
if (bot.health === 0 || tot) { bot.respawn?.(); await warte(3000) }

// 2. Besitzer fährt hinauf in den Vorraum
rc('kastell besitzer add Tester'); rc('effect give Tester minecraft:fire_resistance 60 0 true')
nether(`run tp Tester ${AX + 1.5} ${BODEN + 1} ${AZ + 0.5} 90 0`); await warte(2500)
bot.setControlState('forward', true); await warte(1000); bot.setControlState('forward', false)
let hoch = false
for (let i = 0; i < 30 && !hoch; i++) { await warte(500); hoch = bot.entity.position.y > 130 }
pruefe('Besitzer fährt in den Kerker', hoch, `y=${bot.entity.position.y.toFixed(1)}`)

// 3. Banner auf den Tresortrichter werfen öffnet die Tür
nether(`run tp Tester ${AX + 0.5} 131 ${AZ - 0.5} -90 30`); await warte(2000)
bot.chat('/kastell banner'); await warte(1000)
const banner = bot.inventory.items().find(i => i.name === 'black_banner')
pruefe('Banner bekommen', !!banner)
if (banner) {
  await bot.lookAt(new Vec3(AX + 2.5, 131.9, AZ - 0.5)); await warte(300)
  await bot.tossStack(banner); await warte(1500)
  pruefe('Tür öffnet sich', /passed/i.test(nether(`if block ${AX + 3} 131 ${AZ} minecraft:iron_door[open=true]`)))
  pruefe('Banner kommt zurück', bot.inventory.items().some(i => i.name === 'black_banner'))
  await warte(6000)
  pruefe('Tür schließt wieder', /passed/i.test(nether(`if block ${AX + 3} 131 ${AZ} minecraft:iron_door[open=false]`)))
}

// 4. Truhen voll
const truhe = nether(`run data get block ${AX + 6} 131 ${AZ - 4} Items[0]`)
pruefe('Tresortruhen gefüllt', /count: 64/.test(truhe), truhe.trim().split('\n').pop()?.slice(0, 90))
const zahl = rc('kastell kerker')
pruefe('240 Truhenhälften', /240 Truhenh/.test(zahl), zahl.trim().split('\n').pop())

// 5. Leitstein bringt ins Kastell
nether(`run tp Tester ${AX - 0.5} 131 ${AZ - 0.5} 135 40`); await warte(2000)
bot.setControlState('sneak', true); await warte(400)
await bot.activateBlock(bot.blockAt(new Vec3(AX - 2, 131, AZ - 2))!); await warte(3000)
bot.setControlState('sneak', false)
pruefe('Leitstein bringt ins Kastell', bot.entity.position.y > 250, `y=${bot.entity.position.y.toFixed(1)}`)

nether(`run forceload remove ${AX - 5} ${AZ - 10} ${AX + 35} ${AZ + 10}`)
rc('kastell besitzer remove Tester'); rc('execute in minecraft:overworld run tp Tester 0 -56 16')
bot.quit()
console.log(`\n${ergebnisse.filter(Boolean).length}/${ergebnisse.length} bestanden`)
process.exit(ergebnisse.every(Boolean) ? 0 : 1)
