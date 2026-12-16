// Live-Test: Bekommt Claude das Ergebnis seiner Aktionen zurück und reagiert darauf? Und flüstert er nur, wenn „fluestern“ an ist?
// Braucht den flachen Testserver (server/) mit RCON.
// Aufruf: npx tsx sim/diagnose-rueckmeldung.ts [modell]
import mineflayer from 'mineflayer'
import { Rcon } from 'rcon-client'
import { starteBernard } from '../src/bernard'

const modell = process.argv[2] ?? 'sonnet'
const verbindung = { host: 'localhost', port: 25565, version: '26.1' }
const rcon = await Rcon.connect({ host: 'localhost', port: 25575, password: 'bernard-test' })
const befehl = (b: string) => rcon.send(b)
const warte = (ms: number) => new Promise(r => setTimeout(r, ms))

const claude = starteBernard({ ...verbindung, name: 'Claude', kumpel: ['Ben'], direktChat: true, verteidigung: false, fluestern: true,
  claude: { modell, aufwand: 'low' }, protokoll: t => { if (/^Claude/.test(t)) console.log('  [log]', t.slice(0, 400)) } })
const ben = mineflayer.createBot({ ...verbindung, username: 'Ben' })
const zuschauer = mineflayer.createBot({ ...verbindung, username: 'Zuschauer' })
let oeffentlich = 0, gefluestert = 0
ben.on('chat', (von, text) => { if (von === 'Claude') { oeffentlich++; console.log(`  ÖFFENTLICH <${von}> ${text}`) } })
ben.on('whisper', (von, text) => { if (von === 'Claude') { gefluestert++; console.log(`  geflüstert <${von}> ${text}`) } })
let zuschauerSah = 0
zuschauer.on('chat', von => { if (von === 'Claude') zuschauerSah++ })
await Promise.all([claude, ben, zuschauer].map(b => new Promise<void>(r => b.once('spawn', () => r()))))
await warte(1500)
await befehl('tp Ben 0 -60 0'); await befehl('tp Claude 3 -60 0'); await befehl('tp Zuschauer -3 -60 0')
await befehl('clear Claude'); await befehl('give Claude cobblestone 5')
await befehl('fill -20 -60 -20 20 -50 20 air'); await befehl('fill -20 -61 -20 20 -61 20 grass_block')
await warte(1500)

const schritte: Array<[string, number]> = [
  // die flache Welt hat keine Bäume: Das Sammeln scheitert erst beim Ausführen, Claude muss das melden
  ['hol mir bitte 3 Holz', 60000],
  // mitten in der Luft: Das Setzen scheitert, der echte Grund geht an Claude zurück
  ['setz einen Bruchstein genau bei x 10, y -55, z 10', 45000],
]
for (const [text, ms] of schritte) {
  console.log(`\n<Ben> ${text}`)
  ben.chat(text)
  await warte(ms)
}
const steine = claude.inventory.items().filter(i => i.name === 'cobblestone').reduce((s, i) => s + i.count, 0)
console.log(`\nCobblestone: ${steine}/5. Geflüstert: ${gefluestert}, öffentlich: ${oeffentlich}, Zuschauer sah: ${zuschauerSah} (erwartet 0)`)
claude.quit(); ben.quit(); zuschauer.quit(); await rcon.end()
process.exit(0)
