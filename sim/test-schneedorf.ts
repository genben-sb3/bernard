// Prüft die Schneedorf-Funktionen des Plugins in der Testwelt mit einem echten Spieler-Bot „Tester“.
// Voraussetzung: server-test läuft mit dem Plugin und spawn/baue_erweiterung.py wurde dort ausgeführt.
// Aufruf: npx tsx sim/test-schneedorf.ts
import mineflayer from 'mineflayer'
import { Vec3 } from 'vec3'
import { Rcon } from 'rcon-client'
import { readFileSync } from 'node:fs'

const props = readFileSync(new URL('../server-test/server.properties', import.meta.url), 'utf8')
const rcon = await Rcon.connect({ host: '127.0.0.1', port: 25578, password: props.match(/^rcon\.password=(.*)$/m)![1] })
const r = async (b: string) => (await rcon.send(b)).replace(/§./g, '')
const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
const G = -57
const ergebnisse: [string, boolean, string][] = []
const pruefe = (name: string, ok: boolean, info = '') => { ergebnisse.push([name, ok, info]); console.log(ok ? '✔' : '✘', name, info) }

const bot = mineflayer.createBot({ host: 'localhost', port: 25568, version: '26.1', username: 'Tester' })
const chat: string[] = []
bot.on('messagestr', m => { chat.push(m) })
await new Promise<void>((res, nein) => {
  bot.once('spawn', () => res())
  bot.once('kicked', grund => nein(new Error('Tester wurde rausgeworfen: ' + JSON.stringify(grund))))
  setTimeout(() => nein(new Error('Tester ist nach 60 s nicht im Spiel')), 60000)
})
await warte(1500)
await r('gamemode survival Tester'); await r('clear Tester')
bot.chat('/cheats an'); await warte(800) // Grim hält den Bot sonst für einen Cheater und verwirft Klicks (Tester steht in cheats_erlaubt der Testwelt)

// 1. Zufalls-Verzauberung im 2×2-Feld
await r('give Tester diamond_sword'); await warte(800)
const schwert = bot.inventory.items().find(i => i.name === 'diamond_sword')!
await bot.clickWindow(schwert.slot, 0, 0); await bot.clickWindow(1, 0, 0); await warte(800)
const vorschau = bot.inventory.slots[0]
pruefe('Ergebnisfeld zeigt Vorschau', vorschau?.name === 'diamond_sword', JSON.stringify(vorschau?.customLore ?? vorschau?.nbt ?? null).slice(0, 80))
await bot.clickWindow(0, 0, 0); await warte(500)
await bot.clickWindow(20, 0, 0); await warte(800)
const verzaubert = bot.inventory.slots[20]
const ench = (verzaubert?.enchants as unknown as { enchantments?: unknown[] } | unknown[] | undefined)
const anzahl = Array.isArray(ench) ? ench.length : ench?.enchantments?.length ?? 0
pruefe('Schwert ist verzaubert', anzahl === 1, JSON.stringify(ench))
pruefe('Craftingfeld leer', !bot.inventory.slots[1] && !bot.inventory.slots[0])

// 2. Geschenk unter dem Baum
await r(`tp Tester 3.5 ${G + 1} 2.5 90 30`); await warte(1500)
chat.length = 0
await bot.activateBlock(bot.blockAt(new Vec3(2, G + 1, 1))!); await warte(2000)
pruefe('Geschenk', chat.some(c => /Türchen|Tagesgeschenk/.test(c)), chat.join(' | '))
chat.length = 0
await bot.activateBlock(bot.blockAt(new Vec3(2, G + 1, 1))!); await warte(2000)
pruefe('Geschenk nur einmal am Tag', chat.some(c => /schon/.test(c)), chat.join(' | '))

// 3. Zeitung: Kleinanzeige und Lesepult
chat.length = 0
bot.chat('/zeitung anzeige Verkaufe Schnee, fast neu'); await warte(1000)
pruefe('Kleinanzeige', chat.some(c => /Anzeige steht/.test(c)), chat.join(' | '))
console.log(await r('zeitung meldung kolumne Testkolumne von der Redaktion'))

// 4. Geheimtür
await r(`tp Tester 33.5 ${G + 1} -5.5 90 20`); await warte(1500)
const regal = bot.blockAt(new Vec3(31, G + 1, -6))!
pruefe('Bücherregal steht', regal.name === 'bookshelf', regal.name)
await bot.lookAt(regal.position.offset(0.5, 0.5, 0.5))
bot.setControlState('sneak', true); await warte(300)
await bot.activateBlock(regal); await warte(600)
pruefe('Tür geht auf (Leiter)', bot.blockAt(new Vec3(31, G + 1, -6))?.name === 'ladder' && bot.blockAt(new Vec3(31, G, -6))?.name === 'ladder')
bot.setControlState('sneak', false)
await warte(7500)
pruefe('Tür geht wieder zu', bot.blockAt(new Vec3(31, G + 1, -6))?.name === 'bookshelf')

// 5. Geheimer Händler (in der Testwelt kurz an die Oberfläche geholt, unten fehlt der Boden)
await r(`geheimhaendler setzen jupp 10.5 ${G + 1} 26.5 0`)
await r(`tp Tester 10.5 ${G + 1} 28.5 180 0`); await r('give Tester cobblestone 32'); await warte(2000)
const jupp = Object.values(bot.entities).find(e => e.name === 'villager' && e.position.distanceTo(bot.entity.position) < 5)
pruefe('Jupp steht da', !!jupp)
if (jupp) {
  // Das Handelsfenster kommt als Bukkit-Händler; mineflayer erkennt es nicht als Dorfbewohner, also direkt die Pakete lesen
  const angebote = new Promise<string[]>(res => bot._client.once('trade_list', (p: { trades: { inputItem1: { itemCount: number }, outputItem: { itemCount: number } }[] }) =>
    res(p.trades.map(t => `${t.inputItem1.itemCount} → ${t.outputItem.itemCount}`))))
  await bot.activateEntity(jupp)
  const liste = await Promise.race([angebote, warte(5000).then(() => [] as string[])])
  pruefe('Händler zeigt 5 Angebote', liste.length === 5, liste.join('; '))
  bot.closeWindow(bot.currentWindow ?? (null as never))
}
const jetzt = new Date().toLocaleDateString('sv-SE', { timeZone: 'Europe/Berlin' })
const gekauft = readFileSync(new URL('../server-test/plugins/BernardServer/geheimhaendler.yml', import.meta.url), 'utf8')
pruefe('Entdeckung gespeichert', gekauft.includes('entdeckt') && gekauft.includes(jetzt), gekauft.replace(/\n/g, ' ').slice(0, 160))
console.log(await r('geheimhaendler setzen jupp 26.5 -64 -10.5 -45'))

// 6. Parkour: auf Start- und Zielplatte stellen
chat.length = 0
await r(`tp Tester 24.5 ${G + 1} 16.5`); await warte(1500)
await r(`tp Tester 27.5 ${G + 13} 26.5`); await warte(1500)
pruefe('Parkour-Ziel', chat.some(c => /Rekord|Ziel/.test(c)), chat.join(' | '))

const zeitung = readFileSync(new URL(`../server-test/plugins/BernardServer/zeitung/${jetzt}.yml`, import.meta.url), 'utf8')
pruefe('Zeitung hat Einträge', /anzeigen/.test(zeitung) && /kolumne/.test(zeitung), zeitung.replace(/\n/g, ' ').slice(0, 300))

bot.quit(); await rcon.end()
console.log(`\n${ergebnisse.filter(e => e[1]).length}/${ergebnisse.length} bestanden`)
process.exit(ergebnisse.every(e => e[1]) ? 0 : 1)
