// Selbstverteidigung: Bernard schlägt feindliche Mobs in seiner Nähe und jeden zurück, der ihn angreift
// (außer seinen Kumpeln). Auf Befehl greift er auch gezielt ein Mob an und verfolgt es.
import type { Bot } from 'mineflayer'
import type { Entity } from 'prismarine-entity'
import pathfinderPkg from 'mineflayer-pathfinder'
import { istKumpel } from './befehle'

const { goals } = pathfinderPkg

/** Ab diesem Abstand schlägt Bernard zu. */
export const SCHLAGWEITE = 3.0
/** Feindliche Mobs in diesem Umkreis wehrt er von selbst ab. */
export const WACHUMKREIS = 5
const ZURUECKSCHLAGEN_MS = 8000
const VERFOLGEN_HOECHSTENS = 24

/** Rangfolge der Waffen: zuerst Schwerter, dann Äxte, jeweils das beste Material. */
const MATERIALIEN = ['netherite', 'diamond', 'iron', 'stone', 'golden', 'wooden']
export function waffenwert(name: string): number {
  const m = name.match(/^(\w+?)_(sword|axe)$/)
  if (!m) return -1
  const material = MATERIALIEN.indexOf(m[1])
  if (material < 0) return -1
  return (m[2] === 'sword' ? 100 : 50) - material
}

/** Wie lange Bernard zwischen zwei Schlägen wartet, damit jeder Schlag voll trifft (1.9+). */
export function abklingzeit(waffe: string | undefined): number {
  if (!waffe) return 260
  if (waffe.endsWith('_sword')) return 650
  if (waffe.endsWith('_axe')) return /wooden|stone/.test(waffe) ? 1300 : 1000
  return 260
}

export type Verteidigung = {
  /** Selbstverteidigung an/aus. Gezielte Angriffe gehen immer. */
  an: boolean
  /** Greift ein Wesen gezielt an und verfolgt es. Liefert, wenn es tot, weg oder der Angriff abgebrochen ist. */
  greifeAn(ziel: Entity): Promise<'besiegt' | 'entkommen' | 'abgebrochen'>
  /** Bricht einen gezielten Angriff ab. */
  stopp(): void
  /** Findet das nächste Wesen, das zu `wort` passt („zombie“, „spider“, „feind“ …). */
  finde(wort: string): Entity | null
}

export function starteVerteidigung(bot: Bot, kumpel: readonly string[], an: boolean,
  protokoll?: (text: string) => void): Verteidigung {
  const angreifer = new Map<number, number>() // Entity-Id → wann sie zuletzt getroffen hat
  let ziel: Entity | null = null
  let jagd: { ziel: Entity; fertig: (e: 'besiegt' | 'entkommen' | 'abgebrochen') => void } | null = null
  let letzterSchlag = 0

  const darfAngreifen = (e: Entity) => e !== bot.entity && !(e.type === 'player' && istKumpel(e.username ?? '', kumpel))
  const feindlich = (e: Entity) => e.type === 'hostile' || (e as { kind?: string }).kind === 'Hostile mobs'
  const lebt = (e: Entity) => e.isValid && (e.health === undefined || e.health > 0)

  bot.on('entityHurt', (getroffen: Entity, quelle?: Entity) => {
    if (getroffen !== bot.entity) return
    let taeter = quelle
    if (!taeter) { // ältere Server melden die Quelle nicht: der nächste, der gerade zugeschlagen hat
      taeter = Object.values(bot.entities)
        .filter(e => e !== bot.entity && (e.type === 'player' || feindlich(e)) && e.position.distanceTo(bot.entity.position) < 5)
        .sort((a, b) => a.position.distanceTo(bot.entity.position) - b.position.distanceTo(bot.entity.position))[0]
    }
    if (taeter && darfAngreifen(taeter)) {
      angreifer.set(taeter.id, Date.now())
      protokoll?.(`Angegriffen von ${taeter.username ?? taeter.name}`)
    }
  })

  const waffeNehmen = async () => {
    const beste = bot.inventory.items().filter(i => waffenwert(i.name) >= 0).sort((a, b) => waffenwert(b.name) - waffenwert(a.name))[0]
    if (beste && bot.heldItem?.name !== beste.name) await bot.equip(beste, 'hand').catch(() => {})
  }

  const naechstesZiel = (): Entity | null => {
    const jetzt = Date.now()
    let bestes: Entity | null = null
    let besterAbstand = Infinity
    for (const e of Object.values(bot.entities)) {
      if (!darfAngreifen(e) || !lebt(e)) continue
      const abstand = e.position.distanceTo(bot.entity.position)
      const hatAngegriffen = jetzt - (angreifer.get(e.id) ?? 0) < ZURUECKSCHLAGEN_MS
      if (!(hatAngegriffen && abstand < 8) && !(feindlich(e) && abstand < WACHUMKREIS)) continue
      if (abstand < besterAbstand) { bestes = e; besterAbstand = abstand }
    }
    return bestes
  }

  const tick = async () => {
    if (!bot.entity || bot.health <= 0) return
    if (jagd) {
      if (!lebt(jagd.ziel)) return beendeJagd('besiegt')
      if (jagd.ziel.position.distanceTo(bot.entity.position) > VERFOLGEN_HOECHSTENS) return beendeJagd('entkommen')
      ziel = jagd.ziel
    } else if (v.an) {
      if (!ziel || !lebt(ziel) || ziel.position.distanceTo(bot.entity.position) > 8) ziel = naechstesZiel()
    } else ziel = null
    if (!ziel) return
    const abstand = ziel.position.distanceTo(bot.entity.position)
    if (abstand > SCHLAGWEITE) return
    const jetzt = Date.now()
    if (jetzt - letzterSchlag < abklingzeit(bot.heldItem?.name)) return
    letzterSchlag = jetzt
    await waffeNehmen()
    await bot.lookAt(ziel.position.offset(0, ziel.height * 0.8, 0), true)
    bot.attack(ziel)
    protokoll?.(`Schlag gegen ${ziel.username ?? ziel.name} (${abstand.toFixed(1)} Blöcke, ${bot.heldItem?.name ?? 'Hand'})`)
  }

  const beendeJagd = (ergebnis: 'besiegt' | 'entkommen' | 'abgebrochen') => {
    if (!jagd) return
    const j = jagd
    jagd = null
    ziel = null
    if (bot.pathfinder.goal) bot.pathfinder.setGoal(null)
    j.fertig(ergebnis)
  }

  let laeuft = false
  const timer = setInterval(() => {
    if (laeuft) return
    laeuft = true
    tick().catch(fehler => protokoll?.(`Kampf: ${fehler instanceof Error ? fehler.message : fehler}`)).finally(() => { laeuft = false })
  }, 100)
  bot.once('end', () => clearInterval(timer))

  const v: Verteidigung = {
    an,
    greifeAn(neuesZiel) {
      beendeJagd('abgebrochen')
      return new Promise(fertig => {
        jagd = { ziel: neuesZiel, fertig }
        bot.pathfinder.setGoal(new goals.GoalFollow(neuesZiel, 2), true)
      })
    },
    stopp() { beendeJagd('abgebrochen') },
    finde(wort) {
      // Ein Spielername (nie ein Kumpel): nur für Filmszenen; ob es wirkt, entscheidet der Server (Film-Modus)
      const spieler = Object.values(bot.entities).find(e => e.type === 'player' && e !== bot.entity
        && (e.username ?? '').toLowerCase() === wort.toLowerCase() && darfAngreifen(e) && lebt(e))
      if (spieler) return spieler
      const w = wort.toLowerCase().replace(/^minecraft:/, '').replace(/s$/, '')
      const alle = /^(feind|monster|mob|hostile|enemy|nearest_hostile|gegner)$/.test(w)
      return Object.values(bot.entities)
        .filter(e => darfAngreifen(e) && lebt(e) && e.type !== 'player' && e.type !== 'object' && e.type !== 'orb' && e.type !== 'projectile')
        .filter(e => alle ? feindlich(e) : (e.name ?? '').toLowerCase().includes(w) || (e.displayName ?? '').toLowerCase().includes(w))
        .filter(e => e.position.distanceTo(bot.entity.position) < 32)
        .sort((a, b) => a.position.distanceTo(bot.entity.position) - b.position.distanceTo(bot.entity.position))[0] ?? null
    },
  }
  return v
}
