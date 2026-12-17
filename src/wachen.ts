// Lonedges Leibwache: 10 Bot-Spieler (ohne KI-Kopf), die ihrem Herrn überallhin folgen und auf Befehl kämpfen.
// Befehle kommen vom Plugin (Leibwache.java) als Systemnachricht „[wache] ziel <name> | frei | halt | folgen | mob <uuid>“.
// Aufruf: npx tsx src/wachen.ts   (Dauerbetrieb: betrieb/starte-wachen.sh)
import mineflayer, { type Bot } from 'mineflayer'
import pathfinderPkg from 'mineflayer-pathfinder'
import { readFileSync } from 'node:fs'
import type { Entity } from 'prismarine-entity'

const { pathfinder, goals, Movements } = pathfinderPkg
const konfig = JSON.parse(readFileSync(new URL('../config/bernard.json', import.meta.url), 'utf8')) as { host: string; port: number; version: string; kumpel: string[] }
const HERR = process.env.WACHEN_HERR ?? konfig.kumpel[0]
const PORT = Number(process.env.WACHEN_PORT ?? konfig.port) // Testwelt: WACHEN_PORT=25568
const ANZAHL = Number(process.env.WACHEN ?? 10)
const warte = (ms: number) => new Promise(res => setTimeout(res, ms))

type Zustand = { ziel: string | null; mob: string | null; halt: boolean; letzterSchlag: number }

/** Platz im Ring um den Herrn: jede Wache hat ihren festen Winkel. */
function ringPlatz(i: number) {
  const winkel = (i / ANZAHL) * 2 * Math.PI
  return { dx: Math.cos(winkel) * 3, dz: Math.sin(winkel) * 3 }
}

function starteWache(i: number) {
  const name = `Wache${i + 1}`
  const bot: Bot = mineflayer.createBot({ host: konfig.host, port: PORT, version: konfig.version, username: name })
  bot.loadPlugin(pathfinder)
  const z: Zustand = { ziel: null, mob: null, halt: false, letzterSchlag: 0 }

  bot.once('spawn', () => {
    const bewegung = new Movements(bot)
    bewegung.canDig = false // Wachen reißen nichts ab
    bewegung.allowParkour = true
    bot.pathfinder.setMovements(bewegung)
    console.log(`${name} ist im Dienst.`)
  })

  bot.on('messagestr', (text, position) => {
    if (position !== 'system' || !text.startsWith('[wache] ')) return
    const [befehl, wert] = text.slice(8).split(' ')
    if (befehl === 'ziel') { z.ziel = wert; z.halt = false }
    else if (befehl === 'frei') { z.ziel = null; z.mob = null }
    else if (befehl === 'mob') z.mob = wert
    else if (befehl === 'halt') { z.halt = true; bot.pathfinder.setGoal(null) }
    else if (befehl === 'folgen') z.halt = false
  })

  const finde = (pruefe: (e: Entity) => boolean) => Object.values(bot.entities).find(e => e !== bot.entity && pruefe(e))

  // Takt: kämpfen, sonst im Ring um den Herrn stehen
  const takt = setInterval(() => {
    if (!bot.entity) return
    if (bot.health < 10) {
      const apfel = bot.inventory.items().find(it => it.name === 'golden_apple')
      if (apfel && !bot.usingHeldItem) bot.equip(apfel, 'hand').then(() => bot.consume()).catch(() => {})
      return
    }
    const gegner = (z.ziel ? finde(e => e.type === 'player' && e.username?.toLowerCase() === z.ziel!.toLowerCase()) : undefined)
      ?? (z.mob ? finde(e => e.uuid === z.mob) : undefined)
    if (gegner && gegner.position.distanceTo(bot.entity.position) < 64) {
      const schwert = bot.inventory.items().find(it => it.name.endsWith('_sword'))
      if (schwert && bot.heldItem?.name !== schwert.name) bot.equip(schwert, 'hand').catch(() => {})
      bot.pathfinder.setGoal(new goals.GoalFollow(gegner, 1.5), true)
      const abstand = gegner.position.distanceTo(bot.entity.position)
      if (abstand < 3.4 && Date.now() - z.letzterSchlag > 620) { // volle Abklingzeit des Schwerts
        bot.lookAt(gegner.position.offset(0, gegner.height * 0.8, 0), true).then(() => bot.attack(gegner)).catch(() => {})
        z.letzterSchlag = Date.now()
      }
      return
    }
    if (z.mob) z.mob = null // Mob ist weg oder tot
    if (z.halt) return
    const herr = finde(e => e.type === 'player' && e.username === HERR)
    if (!herr) return
    const { dx, dz } = ringPlatz(i)
    bot.pathfinder.setGoal(new goals.GoalNear(herr.position.x + dx, herr.position.y, herr.position.z + dz, 1), true)
  }, 250)

  bot.on('kicked', grund => console.error(`${name} rausgeworfen:`, JSON.stringify(grund).slice(0, 160)))
  bot.on('error', fehler => console.error(`${name}:`, fehler.message))
  bot.on('end', () => {
    clearInterval(takt)
    console.log(`${name} getrennt, neuer Versuch in 30 s`)
    setTimeout(() => starteWache(i), 30_000)
  })
}

// Nacheinander einloggen: der Server lässt pro Adresse nur alle 4 Sekunden eine Anmeldung zu
for (let i = 0; i < ANZAHL; i++) {
  starteWache(i)
  await warte(5_000)
}
