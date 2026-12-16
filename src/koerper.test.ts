import { describe, expect, it } from 'vitest'
import { Vec3 } from 'vec3'
import { erkenneBefehl } from './befehle'
import { gedreht, himmelsrichtung, tastenAusWasd } from './tasten'
import { vorDenFuessen } from './setzen'
import { abklingzeit, waffenwert } from './verteidigung'

describe('Körperbefehle im Chat', () => {
  it.each([
    ['w', { art: 'tasten', tasten: ['forward'], sekunden: 1 }],
    ['wa 3', { art: 'tasten', tasten: ['forward', 'left'], sekunden: 3 }],
    ['s 2 sek', { art: 'tasten', tasten: ['back'], sekunden: 2 }],
    ['spring', { art: 'tasten', tasten: ['jump'], sekunden: 0.4 }],
    ['renn 2', { art: 'tasten', tasten: ['forward', 'sprint'], sekunden: 2 }],
    ['dreh dich um', { art: 'drehen', grad: 180 }],
    ['dreh dich nach links', { art: 'drehen', grad: -90 }],
    ['turn right 45', { art: 'drehen', grad: 45 }],
    ['setz einen block vor dich', { art: 'setzen', block: undefined, platz: { art: 'vorne' } }],
    ['setz cobblestone unter dich', { art: 'setzen', block: 'cobblestone', platz: { art: 'unten' } }],
    ['verteidige dich', { art: 'verteidigen', an: true }],
    ['sei friedlich', { art: 'verteidigen', an: false }],
    ['greif den zombie an', { art: 'angreifen', ziel: 'zombie' }],
    ['töte die spinne', { art: 'angreifen', ziel: 'spinne' }],
    ['attack', { art: 'angreifen', ziel: 'hostile' }],
  ])('%s', (text, befehl) => {
    expect(erkenneBefehl(text)).toEqual(befehl)
  })

  it('verwechselt normale Sätze nicht mit Tasten', () => {
    expect(erkenneBefehl('was')).toBeNull()
    expect(erkenneBefehl('setz dich')).toBeNull()
    expect(erkenneBefehl('besiege den enderdrachen')).toEqual({ art: 'vorhaben', zielstufe: 5 })
  })
})

describe('Richtungen', () => {
  it('kennt WASD-Kombinationen', () => {
    expect(tastenAusWasd('wd')).toEqual(['forward', 'right'])
    expect(tastenAusWasd('wx')).toBeNull()
  })
  it('dreht nach rechts: Norden → Osten', () => {
    expect(himmelsrichtung(0)).toBe('north')
    expect(himmelsrichtung(gedreht(0, 90))).toBe('east')
    expect(himmelsrichtung(gedreht(0, -90))).toBe('west')
  })
  it('findet den Block vor den Füßen', () => {
    expect(vorDenFuessen(new Vec3(0.5, 64, 0.5), 0)).toEqual(new Vec3(0, 64, -1)) // Norden
    expect(vorDenFuessen(new Vec3(0.5, 64, 0.5), -Math.PI / 2)).toEqual(new Vec3(1, 64, 0)) // Osten
    expect(vorDenFuessen(new Vec3(0.5, 64, 0.9), Math.PI)).toEqual(new Vec3(0, 64, 2)) // ragt nach Süden in den nächsten Block
  })
})

describe('Waffen', () => {
  it('nimmt das beste Schwert vor der Axt', () => {
    expect(waffenwert('diamond_sword')).toBeGreaterThan(waffenwert('iron_sword'))
    expect(waffenwert('wooden_sword')).toBeGreaterThan(waffenwert('netherite_axe'))
    expect(waffenwert('stick')).toBe(-1)
    expect(abklingzeit('iron_sword')).toBe(650)
  })
})
