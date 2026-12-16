import { describe, expect, it } from 'vitest'
import { pruefeServerbefehl } from './serverbefehle'

describe('pruefeServerbefehl', () => {
  it('lässt normale Admin-Befehle durch und entfernt den Schrägstrich', () => {
    expect(pruefeServerbefehl('/time set day')).toEqual({ ok: true, befehl: 'time set day' })
    expect(pruefeServerbefehl('give Ben diamond 3')).toEqual({ ok: true, befehl: 'give Ben diamond 3' })
    expect(pruefeServerbefehl('  /weather   clear ')).toEqual({ ok: true, befehl: 'weather clear' })
  })

  it('sperrt Befehle, die den Server oder Rechte betreffen, auch mit Namensraum oder hinter execute', () => {
    for (const b of ['stop', '/op Ben', 'minecraft:ban Ben', 'deop Ben', 'whitelist off', 'execute as Ben run op Ben', 'reload confirm']) {
      expect(pruefeServerbefehl(b).ok, b).toBe(false)
    }
  })

  it('sperrt schädliche Befehle gegen alle, erlaubt sie gezielt', () => {
    expect(pruefeServerbefehl('kill @e').ok).toBe(false)
    expect(pruefeServerbefehl('kill @a').ok).toBe(false)
    expect(pruefeServerbefehl('clear @a').ok).toBe(false)
    expect(pruefeServerbefehl('kill @e[type=player]').ok).toBe(false)
    expect(pruefeServerbefehl('kill @e[type=zombie,distance=..20]').ok).toBe(true)
    expect(pruefeServerbefehl('gamemode creative Ben').ok).toBe(true)
    expect(pruefeServerbefehl('tp Ben 0 80 0').ok).toBe(true)
  })

  it('lehnt Leeres und Überlanges ab', () => {
    expect(pruefeServerbefehl('/').ok).toBe(false)
    expect(pruefeServerbefehl('say ' + 'x'.repeat(300)).ok).toBe(false)
  })
})
