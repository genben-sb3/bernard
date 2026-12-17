// Prüft das Kastell (Wyvern-Zitadelle über dem Nether-Dach) in der Testwelt mit dem Bot „Tester“.
// Voraussetzung: Testwelt läuft mit Plugin und Datapack bernard-nether, die Zitadelle ist eingefügt. Aufruf: npx tsx sim/test-kastell.ts
import mineflayer from 'mineflayer'
import { Vec3 } from 'vec3'
import { execSync } from 'node:child_process'

const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
const rc = (c: string) => execSync(`node betrieb/rcon.mjs --test '${c}'`).toString()
const nether = (c: string) => rc(`execute in minecraft:the_nether run ${c}`)
const ergebnisse: boolean[] = []
const pruefe = (name: string, ok: boolean, info = '') => { ergebnisse.push(ok); console.log(ok ? '✔' : '✘', name, info) }

const bot = mineflayer.createBot({ host: 'localhost', port: 25568, version: '26.1', username: 'Tester' })
const chat: string[] = []
bot.on('messagestr', m => { chat.push(m) })
await new Promise<void>((res, nein) => {
  bot.once('spawn', () => res())
  setTimeout(() => nein(new Error('Tester ist nach 60 s nicht im Spiel')), 60000)
})
await warte(1500)
bot.chat('/cheats an'); await warte(500)
nether('forceload add -230 -40 10 10')

// Einrichten als OP im Kreativmodus: Ankunft auf der Insel, Geheimgang-Block tief unten im Nether
rc('op Tester'); rc('gamemode creative Tester')
nether('tp Tester 0.5 278 -24.5 180 0'); await warte(3000)
chat.length = 0; bot.chat('/kastell ankunft'); await warte(1000)
pruefe('Ankunft gesetzt', chat.some(c => /Ankunft/.test(c)), chat.join(' | '))
nether('fill -2 105 -2 2 105 2 glass'); nether('fill -2 106 -2 2 109 2 air'); nether('setblock 0 110 0 crying_obsidian')
nether('tp Tester 0.5 106 2.5 180 -60'); await warte(2500)
await bot.lookAt(new Vec3(0.5, 110.5, 0.5)); await warte(300)
chat.length = 0; bot.chat('/kastell geheimgang'); await warte(1000)
pruefe('Geheimgang gesetzt', chat.some(c => /Geheimgang gesetzt/.test(c)), chat.join(' | '))
rc('deop Tester'); rc('gamemode survival Tester'); rc('kastell besitzer add Tester'); await warte(500)

// Besitzer: Ducken + Rechtsklick auf den Geheimgang bringt hinauf
bot.setControlState('sneak', true); await warte(500)
await bot.activateBlock(bot.blockAt(new Vec3(0, 110, 0))!); await warte(3000)
bot.setControlState('sneak', false)
pruefe('Geheimgang bringt Besitzer hinauf', bot.entity.position.y > 270, `y=${bot.entity.position.y.toFixed(1)}`)

// Schätze
const schaetze = rc('kastell schaetze')
pruefe('Truhen gefüllt', /(\d+) leere Truhen/.test(schaetze) && Number(schaetze.match(/(\d+) leere/)![1]) > 50, schaetze.trim().split('\n').pop())

// Ab jetzt kein Besitzer mehr
rc('kastell besitzer remove Tester'); await warte(500)
const unten = bot.blockAt(bot.entity.position.offset(0, -1, 0).floored())!
const vorher = unten.name
try { await bot.dig(unten, true) } catch { /* abgebrochen ist hier richtig */ }
await warte(1000)
pruefe('Fremde können nichts abbauen', bot.blockAt(unten.position)?.name === vorher, `${vorher} → ${bot.blockAt(unten.position)?.name}`)

// Von außen hineinlaufen geht nicht
nether('fill -222 277 -25 -200 277 -24 glass'); nether('tp Tester -215.5 278 -24.5 -90 0'); await warte(2500)
bot.setControlState('forward', true); bot.setControlState('sprint', true); await warte(4000)
bot.setControlState('forward', false); bot.setControlState('sprint', false); await warte(500)
pruefe('Fremde kommen nicht hinein', bot.entity.position.x < -205, `x=${bot.entity.position.x.toFixed(1)}`)

// Geheimgang für Fremde: ein ganz normaler Block
nether('tp Tester 0.5 106 2.5 180 -60'); await warte(2500)
bot.setControlState('sneak', true); await warte(500)
await bot.activateBlock(bot.blockAt(new Vec3(0, 110, 0))!); await warte(2500)
bot.setControlState('sneak', false)
pruefe('Geheimgang wirkt nicht für Fremde', bot.entity.position.y < 120, `y=${bot.entity.position.y.toFixed(1)}`)

nether('forceload remove -230 -40 10 10'); rc('spawn Tester')
bot.quit()
console.log(`\n${ergebnisse.filter(Boolean).length}/${ergebnisse.length} bestanden`)
process.exit(ergebnisse.every(Boolean) ? 0 : 1)
