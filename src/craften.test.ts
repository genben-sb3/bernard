import { describe, expect, it } from 'vitest'
import type { Bot } from 'mineflayer'
import { Vec3 } from 'vec3'
import { stelleAuf } from './craften'

/** Halbe Breite der Spieler-Hitbox */
const HALB = 0.3

/**
 * Eine kleine Welt: Boden aus Stein auf y = 63, darüber Luft, außer an den Stellen in `stein`.
 * placeBlock verhält sich wie der Server: Ein Block, der in Bernards Hitbox ragt, wird nicht gesetzt.
 */
function welt(position: Vec3, stein: Vec3[], abgelehnt: Vec3[] = []) {
  const gesetzt = new Map<string, string>()
  const schluessel = (p: Vec3) => `${p.x},${p.y},${p.z}`
  for (const p of stein) gesetzt.set(schluessel(p), 'stone')
  const blockAt = (p: Vec3) => {
    const name = gesetzt.get(schluessel(p)) ?? (p.y <= 63 ? 'stone' : 'air')
    return { name, position: p, boundingBox: name === 'air' ? 'empty' : 'block' }
  }
  const imWeg = (p: Vec3) =>
    p.x < position.x + HALB && p.x + 1 > position.x - HALB &&
    p.z < position.z + HALB && p.z + 1 > position.z - HALB &&
    p.y < position.y + 1.8 && p.y + 1 > position.y
  const bot = {
    username: 'Bernard',
    players: {},
    entity: { position },
    inventory: { items: () => [{ name: 'crafting_table' }, { name: 'stone_pickaxe' }] },
    heldItem: null as { name: string } | null,
    equip: async (item: { name: string }) => { bot.heldItem = item },
    blockAt,
    canDigBlock: () => true,
    // Wie mineflayer: die Abbauzeit hängt am Gegenstand in der Hand. Stein mit der Hand 7,5 s, mit Spitzhacke 0,6 s
    digTime: () => (bot.heldItem?.name.endsWith('_pickaxe') ? 600 : 7500),
    dig: async (block: { position: Vec3 }) => { gesetzt.set(schluessel(block.position), 'air') },
    placeBlock: async (referenz: { position: Vec3 }, flaeche: Vec3) => {
      const ziel = referenz.position.plus(flaeche)
      if (imWeg(ziel) || abgelehnt.some(a => a.equals(ziel))) throw new Error(`Server refused to place crafting_table at ${ziel}: the block is still air`)
      gesetzt.set(schluessel(ziel), 'crafting_table')
    },
  }
  const luft = (p: Vec3) => gesetzt.set(schluessel(p), 'air')
  return { bot: bot as unknown as Bot, imWeg, luft }
}

describe('stelleAuf', () => {
  it('stellt nicht in die eigene Hitbox, wenn Bernard am Rand seines Feldes steht (stufe1-Messlauf)', async () => {
    // Bernard bei (-27.30, 64, 5.94): Fußfeld (-28, 64, 5), die Hitbox ragt in (-28, 64, 6)
    const { bot, imWeg } = welt(new Vec3(-27.301, 64, 5.94), [new Vec3(-27, 64, 5), new Vec3(-29, 64, 5)])
    const gesetzt = await stelleAuf(bot, 'crafting_table')
    expect(gesetzt?.name).toBe('crafting_table')
    expect(imWeg(gesetzt!.position)).toBe(false)
  })

  it('versucht den nächsten Platz, wenn der Server das Setzen ablehnt', async () => {
    // Bernard mitten im Feld (0, 64, 0); der erste Platz (1, 64, 0) wird abgelehnt
    const { bot } = welt(new Vec3(0.5, 64, 0.5), [], [new Vec3(1, 64, 0)])
    const gesetzt = await stelleAuf(bot, 'crafting_table')
    expect(gesetzt?.name).toBe('crafting_table')
    expect(gesetzt!.position.equals(new Vec3(1, 64, 0))).toBe(false)
  })

  it('meldet keinen Platz statt zu werfen, wenn jedes Setzen abgelehnt wird', async () => {
    const ringsum = [[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [-1, -1], [1, -1], [-1, 1]]
      .flatMap(([x, z]) => [new Vec3(x, 64, z), new Vec3(x, 65, z)])
    const { bot } = welt(new Vec3(0.5, 64, 0.5), [], ringsum)
    await expect(stelleAuf(bot, 'crafting_table')).resolves.toBeNull()
  })

  it('gräbt sich im Loch mit der Spitzhacke eine Nische, auch wenn er gerade etwas anderes hält (stufe1-Messlauf)', async () => {
    // Bernard steht in einem zwei Blöcke tiefen Loch bei (-28, 62, 5), ringsum Stein, in der Hand nichts
    const { bot, luft } = welt(new Vec3(-27.301, 62, 5.5), [])
    luft(new Vec3(-28, 62, 5))
    luft(new Vec3(-28, 63, 5))
    const gesetzt = await stelleAuf(bot, 'crafting_table')
    expect(gesetzt?.name).toBe('crafting_table')
  })
})
