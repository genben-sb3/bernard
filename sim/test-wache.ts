// Prüft Leibwache, Streitkolben-Zielhilfe und marschierende Armee in der Testwelt.
// Voraussetzung: Testwelt läuft, Wache1–3 stehen dort in ki_bots. Startet selbst 3 Wachen (src/wachen.ts) mit Herr „Tester“.
// Aufruf: npx tsx sim/test-wache.ts
import mineflayer from 'mineflayer'
import { spawn, execSync } from 'node:child_process'

const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
const rc = (c: string) => execSync(`node betrieb/rcon.mjs --test '${c}'`).toString()
const nether = (c: string) => rc(`execute in minecraft:the_nether ${c}`)
const ergebnisse: boolean[] = []
const pruefe = (name: string, ok: boolean, info = '') => { ergebnisse.push(ok); console.log(ok ? '✔' : '✘', name, info) }
const verbinde = async (name: string) => {
  const b = mineflayer.createBot({ host: 'localhost', port: 25568, version: '26.1', username: name })
  await new Promise<void>((res, nein) => { b.once('spawn', () => res()); setTimeout(() => nein(new Error(`${name}: kein Spawn`)), 60000) })
  return b
}

// Arena im Test-Nether (dort ist die Schwierigkeit für Soldaten auf Normal)
nether('run difficulty normal'); nether('run forceload add 100 100 150 150')
nether('run fill 100 59 100 150 59 150 netherrack'); nether('run fill 100 60 100 150 68 150 air'); nether('run kill @e[type=zombie]')
rc('kastell besitzer add Tester'); rc('film aus')
const herr = await verbinde('Tester')
herr.chat('/cheats an'); await warte(4500)
const opfer = await verbinde('Opfer')
rc('gamemode survival Opfer'); rc('gamemode survival Tester')
nether('run tp Tester 110.5 60 110.5'); nether('run tp Opfer 130.5 60 130.5'); await warte(2000)

const wachen = spawn('npx', ['tsx', 'src/wachen.ts'], { env: { ...process.env, WACHEN: '3', WACHEN_PORT: '25568', WACHEN_HERR: 'Tester' }, stdio: 'ignore' })
await warte(30000)
const nah = Object.values(herr.entities).filter(e => e.type === 'player' && /^Wache/.test(e.username ?? '') && e.position.distanceTo(herr.entity.position) < 8)
pruefe('Wachen stehen beim Herrn', nah.length === 3, `${nah.length} von 3 in der Nähe`)

// Angriff auf Befehl (ohne Film-Modus)
rc('effect give Opfer minecraft:instant_health 1 5'); await warte(1000)
let gestorben = false
opfer.once('death', () => { gestorben = true })
const lebenVorher = opfer.health
rc('wache ziel Opfer'); await warte(12000)
pruefe('Wache greift auf Befehl an', gestorben || opfer.health < lebenVorher, `Leben ${lebenVorher} → ${opfer.health}, gestorben: ${gestorben}`)
rc('wache frei'); await warte(1000)

// Streitkolben: knapp daneben schlagen trifft trotzdem
rc('effect clear Opfer'); rc('effect give Opfer minecraft:instant_health 1 5'); nether('run tp Opfer 112.5 60 114.5'); await warte(2000)
rc('wache ausruestung Tester'); await warte(1000)
const kolben = herr.inventory.items().find(i => i.name === 'mace')
pruefe('Streitkolben bekommen', !!kolben)
if (kolben) {
  await herr.equip(kolben, 'hand')
  await herr.lookAt(opfer.entity.position.offset(1.2, 1.4, 0)); await warte(300) // bewusst daneben gezielt
  const vor = opfer.health
  herr.swingArm('right'); await warte(1200)
  pruefe('Zielhilfe trifft trotz Fehlzielen', opfer.health < vor || !opfer.entity, `Leben ${vor} → ${opfer.health}`)
}

// Armee: Aufmarsch, folgen, springen
rc('op Tester'); await warte(500)
herr.chat('/armee aufmarsch 10'); await warte(2000)
herr.chat('/armee folgen'); nether('run tp Tester 140.5 60 110.5'); await warte(12000)
const soldaten = Object.values(herr.entities).filter(e => e.name === 'zombie')
const imMittel = soldaten.reduce((s, e) => s + e.position.distanceTo(herr.entity.position), 0) / Math.max(1, soldaten.length)
pruefe('Armee folgt', soldaten.length === 10 && imMittel < 14, `${soldaten.length} Soldaten, im Mittel ${imMittel.toFixed(1)} Blöcke entfernt`)
herr.chat('/armee halt'); await warte(1000)
const yVorher = soldaten.map(e => e.position.y)
herr.chat('/armee springen'); await warte(250)
pruefe('Armee springt', soldaten.some((e, i) => e.position.y > yVorher[i] + 0.3))
herr.chat('/armee weg')

wachen.kill(); rc('deop Tester'); rc('kastell besitzer remove Tester'); nether('run difficulty peaceful'); nether('run forceload remove 100 100 150 150')
herr.quit(); opfer.quit()
console.log(`\n${ergebnisse.filter(Boolean).length}/${ergebnisse.length} bestanden`)
process.exit(ergebnisse.every(Boolean) ? 0 : 1)
