// Bernards Körper direkt steuern: Tasten drücken wie ein Spieler (WASD, Springen, Sprinten, Schleichen) und sich drehen.
import type { Bot } from 'mineflayer'
import type { Abbruch } from './auftrag'

export type Taste = 'forward' | 'back' | 'left' | 'right' | 'jump' | 'sprint' | 'sneak'
export const TASTEN: readonly Taste[] = ['forward', 'back', 'left', 'right', 'jump', 'sprint', 'sneak']
export const MAX_SEKUNDEN = 10

/** „w“, „wa“, „sd“ … → Tasten. Unbekannte Buchstaben: null. */
export function tastenAusWasd(wasd: string): Taste[] | null {
  const zuordnung: Record<string, Taste> = { w: 'forward', a: 'left', s: 'back', d: 'right' }
  const tasten: Taste[] = []
  for (const z of wasd.toLowerCase()) {
    const t = zuordnung[z]
    if (!t) return null
    if (!tasten.includes(t)) tasten.push(t)
  }
  return tasten.length ? tasten : null
}

/** Hält die Tasten so lange gedrückt (höchstens MAX_SEKUNDEN) und lässt sie dann los. */
export async function druecke(bot: Bot, tasten: Taste[], sekunden: number, abbruch: Abbruch) {
  bot.pathfinder.setGoal(null)
  bot.clearControlStates()
  for (const t of tasten) bot.setControlState(t, true)
  const ende = Date.now() + Math.min(Math.max(sekunden, 0.1), MAX_SEKUNDEN) * 1000
  while (Date.now() < ende && !abbruch.abgebrochen) await new Promise(r => setTimeout(r, 50))
  for (const t of tasten) bot.setControlState(t, false)
}

/** Neue Blickrichtung (Yaw, Bogenmaß) nach einer Drehung um `grad`; positiv = nach rechts. */
export function gedreht(yaw: number, grad: number) {
  return yaw - (grad * Math.PI) / 180
}

export async function drehe(bot: Bot, grad: number) {
  await bot.look(gedreht(bot.entity.yaw, grad), 0, true)
}

/** Himmelsrichtung, in die ein Yaw zeigt (Minecraft: Yaw 0 = Norden, wachsend nach Westen). */
export function himmelsrichtung(yaw: number): 'north' | 'west' | 'south' | 'east' {
  const viertel = ((Math.round(yaw / (Math.PI / 2)) % 4) + 4) % 4
  return (['north', 'west', 'south', 'east'] as const)[viertel]
}
