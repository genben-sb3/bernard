// Blöcke in die Welt setzen: vor sich, unter sich (hochbauen) oder an Koordinaten.
import type { Bot } from 'mineflayer'
import type { Block } from 'prismarine-block'
import { Vec3 } from 'vec3'
import pathfinderPkg from 'mineflayer-pathfinder'
import type { Abbruch } from './auftrag'
import { EingriffVerboten, platziere } from './eingriffe'

const { goals } = pathfinderPkg

export type Platz =
  | { art: 'vorne' }
  | { art: 'unten' }
  | { art: 'koordinaten'; x: number; y: number; z: number }

export type Setzergebnis =
  | { art: 'gesetzt'; block: string; wo: Vec3 }
  | { art: 'keinBlock' }
  | { art: 'besetzt' }
  | { art: 'keinHalt' }
  | { art: 'verboten'; grund: string }
  | { art: 'abgebrochen' }

/** Die Blockposition direkt vor den Füßen, in Blickrichtung (auf die nächste Achse gerundet). */
export function vorDenFuessen(position: Vec3, yaw: number): Vec3 {
  const dx = -Math.sin(yaw)
  const dz = -Math.cos(yaw)
  const schritt = Math.abs(dx) > Math.abs(dz) ? new Vec3(Math.sign(dx), 0, 0) : new Vec3(0, 0, Math.sign(dz))
  let ziel = position.floored().plus(schritt)
  if (beruehrt(position, ziel)) ziel = ziel.plus(schritt) // Bernard ragt mit dem Körper schon hinein
  return ziel
}

/** Ob Bernards Körper (0,6 Blöcke breit, 1,8 hoch) den Block an `ziel` berührt. */
export function beruehrt(position: Vec3, ziel: Vec3): boolean {
  const r = 0.3
  return position.x + r > ziel.x && position.x - r < ziel.x + 1 &&
    position.z + r > ziel.z && position.z - r < ziel.z + 1 &&
    position.y + 1.8 > ziel.y && position.y < ziel.y + 1
}

const NACHBARN = [new Vec3(0, -1, 0), new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(0, 1, 0)]

function frei(block: Block | null) {
  return !!block && block.boundingBox === 'empty' && block.name !== 'lava'
}

/** Ein Block, den man setzen kann: `wunsch` (Item-Id, z. B. "cobblestone") oder sonst irgendein Block im Inventar. */
export function waehleBlock(bot: Bot, wunsch?: string) {
  const bloecke = bot.inventory.items().filter(i => bot.registry.blocksByName[i.name] && !/_sapling$|^torch$/.test(i.name))
  if (!wunsch || /^(block|any|egal|irgendein)$/i.test(wunsch)) {
    const bevorzugt = ['cobblestone', 'dirt', 'stone', 'cobbled_deepslate', 'netherrack']
    return bloecke.find(i => bevorzugt.includes(i.name)) ?? bloecke[0] ?? null
  }
  const name = wunsch.toLowerCase().replace(/^minecraft:/, '').replace(/ /g, '_')
  return bot.inventory.items().find(i => i.name === name) ?? bloecke.find(i => i.name.includes(name)) ?? null
}

export async function setzeBlock(bot: Bot, platz: Platz, wunsch: string | undefined, abbruch: Abbruch): Promise<Setzergebnis> {
  const item = waehleBlock(bot, wunsch)
  if (!item) return { art: 'keinBlock' }
  try {
    if (platz.art === 'unten') return await hochbauen(bot, item.name, abbruch)
    const ziel = platz.art === 'vorne'
      ? vorDenFuessen(bot.entity.position, bot.entity.yaw)
      : new Vec3(Math.floor(platz.x), Math.floor(platz.y), Math.floor(platz.z))
    if (!frei(bot.blockAt(ziel))) return { art: 'besetzt' }
    if (bot.entity.position.distanceTo(ziel.offset(0.5, 0.5, 0.5)) > 4.2) {
      await bot.pathfinder.goto(new goals.GoalNear(ziel.x, ziel.y, ziel.z, 3))
      if (abbruch.abgebrochen) return { art: 'abgebrochen' }
    }
    await kommZurRuhe(bot)
    const fuss = bot.entity.position.floored()
    if (fuss.x === ziel.x && fuss.z === ziel.z && ziel.y === fuss.y) return await hochbauen(bot, item.name, abbruch)
    if (beruehrt(bot.entity.position, ziel)) return { art: 'besetzt' } // dort steht Bernard selbst
    const referenz = NACHBARN.map(n => bot.blockAt(ziel.plus(n))).find(b => b && b.boundingBox === 'block')
    if (!referenz) return { art: 'keinHalt' }
    await bot.equip(item, 'hand')
    await bot.lookAt(ziel.offset(0.5, 0.5, 0.5), true)
    await platziere(bot, referenz, ziel.minus(referenz.position))
    return { art: 'gesetzt', block: item.name, wo: ziel }
  } catch (fehler) {
    if (fehler instanceof EingriffVerboten) return { art: 'verboten', grund: fehler.grund }
    throw fehler
  }
}

/** Springen und den Block unter sich setzen (eine Stufe hochbauen). */
/** Wartet, bis Bernard nach dem Laufen nicht mehr rutscht (höchstens 1 s). */
async function kommZurRuhe(bot: Bot) {
  const ende = Date.now() + 1000
  while (Date.now() < ende) {
    const v = bot.entity.velocity
    if (bot.entity.onGround && Math.abs(v.x) < 0.01 && Math.abs(v.z) < 0.01) return
    await new Promise(r => setTimeout(r, 50))
  }
}

async function hochbauen(bot: Bot, name: string, abbruch: Abbruch): Promise<Setzergebnis> {
  await kommZurRuhe(bot)
  const unten = bot.blockAt(bot.entity.position.floored().offset(0, -1, 0))
  if (!unten || unten.boundingBox !== 'block') return { art: 'keinHalt' }
  if (!frei(bot.blockAt(unten.position.offset(0, 3, 0)))) return { art: 'besetzt' } // kein Platz über dem Kopf
  bot.pathfinder.setGoal(null)
  await bot.equip(bot.inventory.items().find(i => i.name === name)!, 'hand')
  await bot.look(bot.entity.yaw, -Math.PI / 2, true)
  const startY = bot.entity.position.y
  for (let versuch = 1; ; versuch++) {
    bot.setControlState('jump', true)
    const ende = Date.now() + 1000
    // bis zum höchsten Punkt des Sprungs: dann ist die Hitbox sicher über dem Block
    while (Date.now() < ende && !(bot.entity.position.y > startY + 1.1 && bot.entity.velocity.y <= 0.05)) await new Promise(r => setTimeout(r, 20))
    bot.setControlState('jump', false)
    if (abbruch.abgebrochen) return { art: 'abgebrochen' }
    try {
      await platziere(bot, unten, new Vec3(0, 1, 0))
      return { art: 'gesetzt', block: name, wo: unten.position.offset(0, 1, 0) }
    } catch (fehler) {
      if (fehler instanceof EingriffVerboten || versuch >= 3) throw fehler
      await kommZurRuhe(bot)
    }
  }
}
