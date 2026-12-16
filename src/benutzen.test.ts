import { describe, expect, it } from 'vitest'
import { beschreibeItems, passtZuName, zustandsAenderung } from './benutzen'

describe('passtZuName', () => {
  it('findet Blöcke und Wesen über Teilnamen', () => {
    expect(passtZuName('oak_door', 'door')).toBe(true)
    expect(passtZuName('lever', 'lever')).toBe(true)
    expect(passtZuName('minecraft:chest', 'chest')).toBe(true)
    expect(passtZuName('trapped_chest', 'chest')).toBe(true)
    expect(passtZuName('Ben', 'ben')).toBe(true)
    expect(passtZuName('crafting_table', 'crafting table')).toBe(true)
  })

  it('verwechselt keine kurzen Namen', () => {
    expect(passtZuName('oak_log', 'oa')).toBe(false)
    expect(passtZuName('cow', 'mooshroom')).toBe(false)
    expect(passtZuName('chest_minecart', 'cart')).toBe(true)
  })
})

describe('beschreibeItems', () => {
  it('zählt gleiche Items zusammen', () => {
    expect(beschreibeItems([{ name: 'oak_log', count: 3 }, { name: 'diamond', count: 1 }, { name: 'oak_log', count: 2 }])).toBe('5× oak_log, 1× diamond')
    expect(beschreibeItems([])).toBe('leer')
  })
})

describe('zustandsAenderung', () => {
  it('nennt, was sich am Block geändert hat', () => {
    expect(zustandsAenderung({ open: false, facing: 'north' }, { open: true, facing: 'north' })).toBe('open: false → true')
    expect(zustandsAenderung({ powered: true }, { powered: true })).toBe('')
  })
})
