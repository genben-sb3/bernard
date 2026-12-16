// Live-Test für Claude als Kopf: startet Bernard (als „Claude“) mit Claude über dein Konto und einen Testspieler Ben,
// der ein paar Sätze schreibt. Braucht den flachen Testserver (server/) mit RCON.
// Aufruf: npx tsx sim/diagnose-claude.ts [modell]
import mineflayer from 'mineflayer'
import { Rcon } from 'rcon-client'
import { starteBernard } from '../src/bernard'

const modell = process.argv[2] ?? 'haiku'
const verbindung = { host: 'localhost', port: 25565, version: '26.1' }
const rcon = await Rcon.connect({ host: 'localhost', port: 25575, password: 'bernard-test' })
const befehl = (b: string) => rcon.send(b)
const warte = (ms: number) => new Promise(r => setTimeout(r, ms))

const claude = starteBernard({ ...verbindung, name: 'Claude', kumpel: ['Ben'], direktChat: true, verteidigung: true,
  claude: { modell, aufwand: 'low' }, protokoll: t => { if (!t.startsWith('Zustand') && !t.startsWith('Weg')) console.log('  [log]', t) } })
const ben = mineflayer.createBot({ ...verbindung, username: 'Ben' })
ben.on('chat', (von, text) => { if (von !== 'Ben') console.log(`<${von}> ${text}`) })
await Promise.all([new Promise<void>(r => claude.once('spawn', () => r())), new Promise<void>(r => ben.once('spawn', () => r()))])
await warte(1500)
await befehl('tp Ben 0 -60 0'); await befehl('tp Claude 3 -60 0')
await befehl('clear Claude'); await befehl('give Claude cobblestone 16'); await befehl('give Claude iron_sword 1')
await befehl('fill -20 -60 -20 20 -50 20 air'); await befehl('fill -20 -61 -20 20 -61 20 grass_block')
await warte(1500)
const pos = () => claude.entity.position.floored().toString()

const schritte: Array<[string, number]> = [
  ['Hi Claude! Wer bist du und was kannst du hier?', 25000],
  ['Lauf 2 Sekunden vorwärts und setz dann einen Block vor dich', 30000],
  ['Bau dich eine Stufe hoch, setz einen Block unter dich', 25000],
  ['geh mal kurz ein Stück nach links', 15000],
  ['dreh dich um und schau mich an', 15000],
  ['folg mir', 10000],
  ['ok bleib stehen', 10000],
]
for (const [text, ms] of schritte) {
  console.log(`\n<Ben> ${text}   (Claude bei ${pos()})`)
  ben.chat(text)
  await warte(ms)
  console.log(`  → Claude jetzt bei ${pos()}, Blick ${claude.entity.yaw.toFixed(2)}`)
}
const steine = claude.inventory.items().filter(i => i.name === 'cobblestone').reduce((s, i) => s + i.count, 0)
console.log('Cobblestone übrig:', steine, '(16 am Anfang, also', 16 - steine, 'gesetzt)')

const lebt = async (tag: string) => !/No entity|failed/i.test(await befehl(`execute if entity @e[tag=${tag}]`))
console.log('\n--- Selbstverteidigung: Zombie neben Claude ---')
await befehl('difficulty easy'); await befehl('time set night')
const p = claude.entity.position
await befehl(`summon zombie ${p.x + 2} ${p.y} ${p.z} {Tags:["testzombie"]}`)
await warte(12000)
console.log('Testzombie lebt noch:', await lebt('testzombie'), ' Claude-Gesundheit:', claude.health)
await befehl('kill @e[type=!player,type=!item]')

console.log('\n--- Gezielter Angriff per Chat ---')
const q = claude.entity.position
await befehl(`summon skeleton ${q.x + 9} ${q.y} ${q.z} {NoAI:1b,Tags:["testskelett"]}`)
await warte(1000)
ben.chat('Claude, siehst du das Skelett? Mach es platt!')
await warte(25000)
console.log('Testskelett lebt noch:', await lebt('testskelett'))
await befehl('kill @e[type=!player,type=!item]'); await befehl('difficulty peaceful'); await befehl('time set day')
claude.quit(); ben.quit(); await rcon.end()
process.exit(0)
