// Rechtsklick wie ein Spieler: auf einen Block (Hebel, Knopf, Tür, Kiste, Bett …), auf ein Lebewesen (füttern, scheren,
// handeln, aufsteigen) oder mit dem Item in der Hand (essen, trinken, werfen). Liefert, was dabei herauskam.
import type { Bot } from 'mineflayer'
import type { Block } from 'prismarine-block'
import type { Entity } from 'prismarine-entity'
import { Vec3 } from 'vec3'
import pathfinderPkg from 'mineflayer-pathfinder'
import type { Abbruch } from './auftrag'

const { goals } = pathfinderPkg

export type Benutzziel =
  | { art: 'block'; name?: string; x?: number; y?: number; z?: number }
  | { art: 'wesen'; name: string }
  | { art: 'hand' }

const SUCHWEITE = 32
const BEHAELTER = /(^|_)(chest|barrel|shulker_box|hopper|dispenser|dropper)$/
const OEFEN = /^(furnace|blast_furnace|smoker)$/

/** Ob ein Block- oder Wesensname zu dem passt, was Claude meint ("door" passt zu "oak_door", "Ben" zu "ben"). */
export function passtZuName(name: string, gesucht: string): boolean {
  const n = name.toLowerCase().replace(/^minecraft:/, '')
  const g = gesucht.toLowerCase().replace(/^minecraft:/, '').trim().replace(/ /g, '_')
  return n === g || n.endsWith('_' + g) || n.startsWith(g + '_') || (g.length >= 4 && n.includes(g))
}

/** "3× oak_log, 1× diamond" aus einer Item-Liste, gleiche Items zusammengezählt. */
export function beschreibeItems(items: { name: string; count: number }[], hoechstens = 12): string {
  const summen = new Map<string, number>()
  for (const i of items) summen.set(i.name, (summen.get(i.name) ?? 0) + i.count)
  const teile = [...summen].map(([name, anzahl]) => `${anzahl}× ${name}`)
  if (!teile.length) return 'leer'
  return teile.length > hoechstens ? `${teile.slice(0, hoechstens).join(', ')} und ${teile.length - hoechstens} weitere` : teile.join(', ')
}

/** Was sich an einem Block durch den Rechtsklick geändert hat, z. B. "open: false → true". */
export function zustandsAenderung(vorher: Record<string, unknown>, nachher: Record<string, unknown>): string {
  return Object.keys(nachher).filter(k => String(vorher[k]) !== String(nachher[k]))
    .map(k => `${k}: ${String(vorher[k])} → ${String(nachher[k])}`).join(', ')
}

export async function benutze(bot: Bot, ziel: Benutzziel, item: string | undefined, abbruch: Abbruch): Promise<string> {
  if (item) {
    const ding = bot.inventory.items().find(i => passtZuName(i.name, item))
    if (!ding) return `Ich hab kein ${item} dabei.`
    await bot.equip(ding, 'hand')
  }
  if (ziel.art === 'hand') return benutzeHand(bot)
  if (ziel.art === 'wesen') return benutzeWesen(bot, ziel.name, abbruch)
  return benutzeBlock(bot, ziel, abbruch)
}

async function benutzeHand(bot: Bot): Promise<string> {
  const hand = bot.heldItem
  if (!hand) return 'Ich hab nichts in der Hand.'
  if (bot.registry.foodsByName[hand.name]) {
    if (bot.food >= 20 && !/golden_apple|chorus|potion/.test(hand.name)) return 'Ich bin satt, essen geht gerade nicht.'
    await bot.consume()
    return `${hand.name} gegessen. Hunger jetzt ${bot.food}/20.`
  }
  bot.activateItem()
  await new Promise(r => setTimeout(r, /potion|bucket|bow|crossbow|shield|trident|spear/.test(hand.name) ? 1600 : 200))
  bot.deactivateItem()
  return `${hand.name} benutzt.`
}

async function hinZu(bot: Bot, ort: Vec3, abstand: number, abbruch: Abbruch): Promise<boolean> {
  if (bot.entity.position.distanceTo(ort) <= abstand + 1) return true
  try {
    await bot.pathfinder.goto(new goals.GoalNear(ort.x, ort.y, ort.z, abstand))
  } catch {
    return false
  }
  return !abbruch.abgebrochen
}

async function benutzeBlock(bot: Bot, ziel: Extract<Benutzziel, { art: 'block' }>, abbruch: Abbruch): Promise<string> {
  let block: Block | null = null
  if (ziel.x !== undefined && ziel.y !== undefined && ziel.z !== undefined) {
    block = bot.blockAt(new Vec3(Math.floor(ziel.x), Math.floor(ziel.y), Math.floor(ziel.z)))
    if (block && ziel.name && !passtZuName(block.name, ziel.name)) return `Bei ${ziel.x} ${ziel.y} ${ziel.z} ist ${block.name}, kein ${ziel.name}.`
  } else if (ziel.name) {
    const gesucht = ziel.name
    block = bot.findBlock({ matching: b => !!b && passtZuName(b.name, gesucht), maxDistance: SUCHWEITE })
  }
  if (!block || block.name === 'air') return `Ich sehe hier kein ${ziel.name ?? 'solchen Block'}.`
  const ort = block.position
  if (!(await hinZu(bot, ort, 2, abbruch))) return abbruch.abgebrochen ? '' : `Ich komme nicht zu ${block.name} bei ${ort}.`
  block = bot.blockAt(ort) ?? block
  await bot.lookAt(ort.offset(0.5, 0.5, 0.5), true)

  if (BEHAELTER.test(block.name) || OEFEN.test(block.name)) {
    const fenster = OEFEN.test(block.name) ? await bot.openFurnace(block) : await bot.openContainer(block)
    const inhalt = beschreibeItems(fenster.containerItems())
    fenster.close()
    return `In ${block.name} bei ${ort}: ${inhalt}.`
  }
  if (block.name.endsWith('_bed')) {
    try {
      await bot.sleep(block)
      return 'Ich liege im Bett. Gute Nacht!'
    } catch (fehler) {
      return `Schlafen geht nicht: ${fehler instanceof Error ? fehler.message : fehler}`
    }
  }
  const vorher = block.getProperties()
  await bot.activateBlock(block)
  await new Promise(r => setTimeout(r, 300))
  const nachher = bot.blockAt(ort)
  const aenderung = nachher ? zustandsAenderung(vorher, nachher.getProperties()) : ''
  return `Rechtsklick auf ${block.name} bei ${ort}${aenderung ? ` (${aenderung})` : ''}.`
}

function findeWesen(bot: Bot, name: string): Entity | null {
  const ich = bot.entity
  const passend = Object.values(bot.entities).filter(e => e !== ich && e.position.distanceTo(ich.position) <= SUCHWEITE &&
    [e.username, e.name, e.displayName].some(n => typeof n === 'string' && passtZuName(n, name)))
  passend.sort((a, b) => a.position.distanceTo(ich.position) - b.position.distanceTo(ich.position))
  return passend[0] ?? null
}

async function benutzeWesen(bot: Bot, name: string, abbruch: Abbruch): Promise<string> {
  const wesen = findeWesen(bot, name)
  if (!wesen) return `Ich sehe hier kein ${name}.`
  if (!(await hinZu(bot, wesen.position, 2, abbruch))) return abbruch.abgebrochen ? '' : `Ich komme nicht zu ${name}.`
  const wer = wesen.username ?? wesen.name ?? name
  if (wesen.name === 'villager' || wesen.name === 'wandering_trader') {
    const haendler = await bot.openVillager(wesen)
    const angebote = haendler.trades.slice(0, 8).map((t, i) =>
      `${i + 1}. ${t.inputItem1.count}× ${t.inputItem1.name}${t.inputItem2 ? ` + ${t.inputItem2.count}× ${t.inputItem2.name}` : ''} → ${t.outputItem.count}× ${t.outputItem.name}${t.tradeDisabled ? ' (ausverkauft)' : ''}`)
    haendler.close()
    return angebote.length ? `${wer} handelt: ${angebote.join('; ')}` : `${wer} hat nichts zu handeln.`
  }
  await bot.lookAt(wesen.position.offset(0, wesen.height * 0.7, 0), true)
  await bot.activateEntity(wesen)
  await new Promise(r => setTimeout(r, 300))
  if ((bot.entity as Entity & { vehicle?: Entity }).vehicle) return `Ich sitze jetzt auf ${wer}.`
  return `Rechtsklick auf ${wer}${bot.heldItem ? ` mit ${bot.heldItem.name}` : ''}.`
}
