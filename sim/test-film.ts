// Prüft Film-Modus, Armee und Befehls-Sichtbarkeit in der Testwelt mit dem Bot „Tester“ (kein Herrscher, kein OP).
// Aufruf: npx tsx sim/test-film.ts
import mineflayer from 'mineflayer'
import { execSync } from 'node:child_process'

const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
const rc = (c: string) => execSync(`node betrieb/rcon.mjs --test '${c}'`).toString()
const nether = (c: string) => rc(`execute in minecraft:the_nether ${c}`)
const ergebnisse: boolean[] = []
const pruefe = (name: string, ok: boolean, info = '') => { ergebnisse.push(ok); console.log(ok ? '✔' : '✘', name, info) }
const soldaten = () => Number(rc('execute if entity @e[type=zombie,nbt={PersistenceRequired:1b}]').match(/Count: (\d+)/)?.[1] ?? 0)

rc('deop Tester'); rc('kastell besitzer remove Tester'); rc('film aus'); rc('armee weg')
nether('run difficulty normal'); nether('run kill @e[type=zombie]') // auf Friedlich verschwinden Zombies sofort; die Testwelt steht sonst auf Friedlich
const bot = mineflayer.createBot({ host: 'localhost', port: 25568, version: '26.1', username: 'Tester' })
const chat: string[] = []
bot.on('messagestr', m => { chat.push(m) })
await new Promise<void>((res, nein) => { bot.once('spawn', () => res()); setTimeout(() => nein(new Error('kein Spawn')), 60000) })
await warte(2000)

// Befehle: erklärt oder unsichtbar
const vorschlaege = await bot.tabComplete('/')
const sichtbar = (b: string) => vorschlaege.some(v => (typeof v === 'string' ? v : (v as { match: string }).match) === b)
pruefe('Herrscher-Befehle unsichtbar', !sichtbar('kastell') && !sichtbar('film') && !sichtbar('armee') && !sichtbar('farm') && !sichtbar('geheimhaendler'))
pruefe('Spieler-Befehle sichtbar', sichtbar('hilfe') && sichtbar('zeitung') && sichtbar('spawn'))
chat.length = 0; bot.chat('/plugins'); await warte(1000)
pruefe('/plugins gesperrt', chat.some(c => /Unbekannter Befehl/.test(c)), chat[0])
chat.length = 0; bot.chat('/help'); await warte(1000)
pruefe('/help zeigt die Schneedorf-Hilfe', chat.some(c => /Befehle im Schneedorf/.test(c)), chat[0])

// Film-Modus: Arena im Test-Nether, Tester als Eindringling
nether('run forceload add 100 100 150 150')
nether('run fill 100 59 100 150 59 150 netherrack'); nether('run fill 100 60 100 150 68 150 air')
rc('gamemode survival Tester'); nether('run tp Tester 125.5 60 125.5'); await warte(3000)
rc('film an'); await warte(6000)
const n = soldaten()
pruefe('Soldaten rücken an', n >= 3 && n <= 5, `${n} Soldaten`)
const leben = bot.health
await warte(8000)
pruefe('Soldaten greifen an', bot.health < leben || chat.some(c => /Tester/.test(c) && /slain|getötet|erschlagen/i.test(c)), `Leben ${leben} → ${bot.health}`)
const reserve = rc('armee reserve').match(/Reserve: (\d+)/)?.[1]
pruefe('Reserve sinkt', Number(reserve) < 3000, `Reserve ${reserve}`)
rc('film aus'); await warte(3000)
pruefe('Film aus: Soldaten ziehen ab', soldaten() === 0, `${soldaten()} übrig`)

// Aufmarsch (als Herrscher)
rc('kastell besitzer add Tester'); rc('op Tester'); nether('run tp Tester 125.5 60 125.5'); await warte(3000)
bot.chat('/armee aufmarsch 20'); await warte(2000)
pruefe('Aufmarsch: 20 Soldaten stehen', soldaten() === 20, `${soldaten()}`)
bot.chat('/armee weg'); await warte(1000)
pruefe('Aufmarsch abgeräumt', soldaten() === 0)

rc('armee reserve 3000'); nether('run difficulty peaceful'); rc('deop Tester'); rc('kastell besitzer remove Tester')
nether('run forceload remove 100 100 150 150'); rc('execute in minecraft:overworld run tp Tester 0 -56 16')
bot.quit()
console.log(`\n${ergebnisse.filter(Boolean).length}/${ergebnisse.length} bestanden`)
process.exit(ergebnisse.every(Boolean) ? 0 : 1)
