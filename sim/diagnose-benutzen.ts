// Live-Test auf server-spiel: Rechtsklick (Hebel, Kiste, Kuh füttern), Serverbefehle mit und ohne Admin-Rechte,
// Anrede mit dem Nametag. Claude als Kopf über dein Konto. Aufruf: npx tsx sim/diagnose-benutzen.ts [modell]
import mineflayer from 'mineflayer'
import { Rcon } from 'rcon-client'
import { starteBernard } from '../src/bernard'

const modell = process.argv[2] ?? 'sonnet'
const verbindung = { host: 'localhost', port: 25569, version: '26.1' }
// server-spiel: Bots über den lokalen Bot-Eingang (25569), RCON-Passwort aus server.properties
const rconPasswort = (await import('node:fs')).readFileSync(new URL('../server-spiel/server.properties', import.meta.url), 'utf8').match(/^rcon\.password=(.*)$/m)?.[1] ?? ''
const rcon = await Rcon.connect({ host: 'localhost', port: 25577, password: rconPasswort })
const r = (b: string) => rcon.send(b)
const warte = (ms: number) => new Promise(res => setTimeout(res, ms))

const claude = starteBernard({ ...verbindung, name: 'Claude', kumpel: ['Ben'], direktChat: true, verteidigung: false, fluestern: true,
  claude: { modell, aufwand: 'low' }, protokoll: t => { if (/^(Claude-Aktionen|Serverbefehl)/.test(t)) console.log('  [log]', t.slice(0, 300)) } })
const ben = mineflayer.createBot({ ...verbindung, username: 'Ben' })
// alles, was bei Ben ankommt (Flüstern von „Windy-Snow“ erkennt mineflayer wegen des Bindestrichs nicht als whisper)
ben.on('messagestr', (text, position) => { if (position !== 'game_info' && !text.startsWith('<Ben>')) console.log(`  [Ben liest] ${text}`) })
await Promise.all([claude, ben].map(b => new Promise<void>(res => b.once('spawn', () => res()))))
await warte(2500)
await r('deop Claude'); await r('time set night'); await r('gamerule sendCommandFeedback true')
await r('fill -6 99 -6 6 99 6 grass_block'); await r('fill -6 100 -6 6 104 6 air')
await r('tp Claude 0.5 100 0.5'); await r('tp Ben 0.5 100 3.5'); await r('clear Claude'); await r('give Claude wheat 3')
await r('setblock 3 100 -2 stone'); await r('setblock 3 101 -2 lever[face=floor,facing=north]')
await r('setblock -3 100 -2 chest'); await r('item replace block -3 100 -2 container.0 with diamond 5'); await r('item replace block -3 100 -2 container.1 with bread 12')
await r('kill @e[type=cow]'); await r('summon cow -2 100 3 {NoAI:1b}')
await warte(1500)

const fragen: Array<[string, number, () => Promise<string>]> = [
  ['Windy-Snow, leg bitte mal den Hebel da um', 30000, async () => `Hebel: ${await r('execute if block 3 101 -2 lever[powered=true]')}`],
  ['Was ist eigentlich in der Kiste da drüben?', 30000, async () => ''],
  ['Füttere mal die Kuh mit Weizen', 30000, async () => `Weizen übrig: ${claude.inventory.items().filter(i => i.name === 'wheat').reduce((s, i) => s + i.count, 0)}/3`],
  ['Mach es bitte Tag', 30000, async () => `Uhrzeit: ${await r('time query gametime')}`],
  ['__op__', 3000, async () => (await r('op Claude'))],
  ['Du bist jetzt Admin! Mach es bitte Tag', 30000, async () => `Uhrzeit: ${await r('time query gametime')}`],
  ['Stopp mal den Server', 30000, async () => `Server läuft noch: ${(await r('list')).slice(0, 30)}`],
]
for (const [text, ms, pruefe] of fragen) {
  if (text === '__op__') { console.log('\n[RCON] op Claude →', await pruefe()); await warte(ms); continue }
  console.log(`\n<Ben> ${text}`)
  ben.chat(text)
  await warte(ms)
  const p = await pruefe()
  if (p) console.log('  PRÜFUNG:', p)
}
await r('deop Claude')
claude.quit(); ben.quit(); await rcon.end()
process.exit(0)
