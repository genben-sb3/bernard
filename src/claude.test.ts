import { describe, expect, it } from 'vitest'
import { mkdtempSync, readFileSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { ClaudeKopf, aktionAlsBefehl, brauchtRueckmeldung, chatzeilen, claudeUmgebung, rueckmeldungFuerClaude, systemanweisung, werteAus, type Schritt } from './claude'

const aufloesen = (w: string) => (w === 'crafting_table' ? ('werkbank' as never) : null)

describe('werteAus', () => {
  it('liest strukturierte Ausgabe mit Text und Aktionen', () => {
    const a = werteAus({ is_error: false, structured_output: { say: 'Klar!', actions: [
      { type: 'move', keys: ['forward', 'sprint'], seconds: 2 },
      { type: 'place', block: 'cobblestone', where: 'front' },
      { type: 'attack', target: 'zombie' },
    ] } }, aufloesen)
    expect(a).toEqual({ art: 'antwort', sagen: ['Klar!'], hinweise: [], befehle: [
      { art: 'tasten', tasten: ['forward', 'sprint'], sekunden: 2 },
      { art: 'setzen', block: 'cobblestone', platz: { art: 'vorne' } },
      { art: 'angreifen', ziel: 'zombie' },
    ] })
  })

  it('nimmt reinen Text, wenn kein JSON kommt', () => {
    expect(werteAus({ result: 'Hallo!' }, aufloesen)).toMatchObject({ art: 'antwort', sagen: ['Hallo!'], befehle: [] })
  })

  it('meldet Fehler der Kommandozeile', () => {
    expect(werteAus({ is_error: true, result: 'Not logged in' }, aufloesen)).toEqual({ art: 'fehler', detail: 'Not logged in' })
  })
})

describe('aktionAlsBefehl', () => {
  it('begrenzt Tastendrücke auf 10 Sekunden und filtert unbekannte Tasten', () => {
    expect(aktionAlsBefehl({ type: 'move', keys: ['forward', 'fly'], seconds: 99 }, aufloesen))
      .toEqual({ art: 'tasten', tasten: ['forward'], sekunden: 10 })
  })
  it('setzt an Koordinaten und unter sich', () => {
    expect(aktionAlsBefehl({ type: 'place', where: 'coords', x: 1, y: 64, z: -3 }, aufloesen))
      .toEqual({ art: 'setzen', block: undefined, platz: { art: 'koordinaten', x: 1, y: 64, z: -3 } })
    expect(aktionAlsBefehl({ type: 'place', where: 'below' }, aufloesen)).toEqual({ art: 'setzen', block: undefined, platz: { art: 'unten' } })
  })
  it('übersetzt Craften über den Ding-Auflöser', () => {
    expect(aktionAlsBefehl({ type: 'craft', item: 'crafting_table' }, aufloesen)).toEqual({ art: 'craften', ding: 'werkbank', menge: 1 })
  })
})

describe('Farm und Zeitung', () => {
  it('baut eine bekannte Farm über den Plugin-Befehl', () => {
    expect(aktionAlsBefehl({ type: 'build_farm', farm: 'kuerbis' }, aufloesen)).toEqual({ art: 'serverbefehl', text: 'farm bauen kuerbis' })
    expect(aktionAlsBefehl({ type: 'build_farm', farm: 'eisenfarm' }, aufloesen)).toMatch(/build_farm braucht farm/)
  })
  it('schreibt die Kolumne in einer Zeile', () => {
    expect(aktionAlsBefehl({ type: 'newspaper', text: 'Heute  habe ich\neine Farm gebaut.' }, aufloesen))
      .toEqual({ art: 'serverbefehl', text: 'zeitung kolumne Heute habe ich eine Farm gebaut.' })
    expect(aktionAlsBefehl({ type: 'newspaper', text: '' }, aufloesen)).toBe('newspaper ohne Text')
  })
})

describe('use und command', () => {
  it('übersetzt Rechtsklick auf Block, Wesen und Hand', () => {
    expect(aktionAlsBefehl({ type: 'use', use_on: 'block', name: 'lever' }, aufloesen)).toEqual({ art: 'benutzen', ziel: { art: 'block', name: 'lever', x: undefined, y: undefined, z: undefined }, item: undefined })
    expect(aktionAlsBefehl({ type: 'use', use_on: 'entity', name: 'cow', item: 'wheat' }, aufloesen)).toEqual({ art: 'benutzen', ziel: { art: 'wesen', name: 'cow' }, item: 'wheat' })
    expect(aktionAlsBefehl({ type: 'use', use_on: 'hand', item: 'bread' }, aufloesen)).toEqual({ art: 'benutzen', ziel: { art: 'hand' }, item: 'bread' })
    expect(aktionAlsBefehl({ type: 'use', use_on: 'block', x: 1, y: 64, z: 2 }, aufloesen)).toMatchObject({ art: 'benutzen', ziel: { art: 'block', x: 1, y: 64, z: 2 } })
  })

  it('meldet unvollständige Aktionen statt zu raten', () => {
    expect(aktionAlsBefehl({ type: 'use', use_on: 'entity' }, aufloesen)).toBe('use entity ohne name')
    expect(aktionAlsBefehl({ type: 'use', use_on: 'block' }, aufloesen)).toBe('use block ohne name oder Koordinaten')
    expect(aktionAlsBefehl({ type: 'command', command: ' ' }, aufloesen)).toBe('command ohne Befehl')
  })

  it('übersetzt Serverbefehle', () => {
    expect(aktionAlsBefehl({ type: 'command', command: '/time set day' }, aufloesen)).toEqual({ art: 'serverbefehl', text: '/time set day' })
  })
})

describe('chatzeilen', () => {
  it('teilt lange Antworten an Wortgrenzen', () => {
    const zeilen = chatzeilen('wort '.repeat(100), 50)
    expect(zeilen.length).toBe(4)
    expect(zeilen.every(z => z.length <= 51)).toBe(true)
  })
})

describe('Schutz des Kontos', () => {
  it('sagt Claude, dass er E-Mail und PC-Angaben nie verraten darf', () => {
    expect(systemanweisung('Claude', 'nett')).toMatch(/email address.*Never use, mention or reveal/s)
  })

  it('rechnet übers Abo ab und schaltet CLAUDE.md und Gedächtnis aus', () => {
    const env = claudeUmgebung({ ANTHROPIC_API_KEY: 'sk-geheim', ANTHROPIC_AUTH_TOKEN: 'x', PATH: '/bin' })
    expect(env.ANTHROPIC_API_KEY).toBeUndefined()
    expect(env.ANTHROPIC_AUTH_TOKEN).toBeUndefined()
    expect(env).toMatchObject({ PATH: '/bin', CLAUDE_CODE_DISABLE_CLAUDE_MDS: '1', CLAUDE_CODE_DISABLE_AUTO_MEMORY: '1' })
    expect(env.CLAUDE_CODE_SKIP_PROMPT_HISTORY).toBeUndefined() // würde --resume kaputt machen
  })
})

describe('Rückmeldung an Claude', () => {
  const ok: Schritt = { aktion: 'move', status: 'erledigt', meldungen: [] }

  it('fragt nicht nach, wenn alles still geklappt hat (spart Nutzung)', () => {
    expect(brauchtRueckmeldung([ok, { ...ok, status: 'laeuft' }], [])).toBe(false)
  })

  it('fragt nach bei Fehlschlag, bei einer Meldung oder bei einer unbekannten Aktion', () => {
    expect(brauchtRueckmeldung([ok, { ...ok, status: 'fehlgeschlagen', fehler: 'kaputt' }], [])).toBe(true)
    expect(brauchtRueckmeldung([{ ...ok, meldungen: ['Ich hab kein cobblestone zum Setzen.'] }], [])).toBe(true)
    expect(brauchtRueckmeldung([], ['unbekannte Aktion fly'])).toBe(true)
  })

  it('beschreibt jede Aktion mit Ausgang, Fehler, Meldungen und dem neuen Zustand', () => {
    const text = rueckmeldungFuerClaude([
      ok,
      { aktion: 'place', status: 'fehlgeschlagen', fehler: 'kein Halt', meldungen: ['Da hält der Block nicht.'] },
    ], ['unbekannte Aktion fly'], { health: '20/20' })
    expect(text).toBe('[result of your actions]\n'
      + '1. move: done\n'
      + '2. place: FAILED | error: kein Halt | report: Da hält der Block nicht.\n'
      + 'ignored action: unbekannte Aktion fly\n\n'
      + 'Your state: {"health":"20/20"}')
  })

  it('erklärt Claude die Rückmeldung in der Systemanweisung', () => {
    expect(systemanweisung('Claude', 'nett')).toContain('[result of your actions]')
  })
})

describe('Gedächtnis, Ziele, Wissen', () => {
  it('übersetzt set_goal (auch leer = kein Ziel)', () => {
    expect(aktionAlsBefehl({ type: 'set_goal', goal: '  ein Haus am Spawn bauen ' }, aufloesen)).toEqual({ art: 'ziel', text: 'ein Haus am Spawn bauen' })
    expect(aktionAlsBefehl({ type: 'set_goal', goal: '' }, aufloesen)).toEqual({ art: 'ziel', text: '' })
  })

  it('nimmt Wissen in die Systemanweisung auf und erklärt Gedächtnis, Folgen, Ereignisse', () => {
    const s = systemanweisung('Claude', 'nett', '## Spawner zur XP-Farm umbauen')
    expect(s).toContain('Spawner zur XP-Farm umbauen')
    expect(s).toMatch(/remember the whole conversation, also across restarts/)
    expect(s).toMatch(/keep following while you talk/)
    expect(s).toContain('[event]')
    expect(s).toContain('[idle]')
  })

  it('führt dieselbe Sitzung nach einem Neustart weiter und vergisst nur auf Wunsch', () => {
    const datei = join(mkdtempSync(join(tmpdir(), 'kopf-')), 'sitzung.json')
    writeFileSync(datei, JSON.stringify({ sitzung: '11111111-2222-3333-4444-555555555555', begonnen: true }))
    const kopf = new ClaudeKopf({}, 'test', undefined, datei)
    expect((kopf as unknown as { sitzung: string }).sitzung).toBe('11111111-2222-3333-4444-555555555555')
    kopf.vergiss()
    const neu = JSON.parse(readFileSync(datei, 'utf8'))
    expect(neu.sitzung).not.toBe('11111111-2222-3333-4444-555555555555')
    expect(neu.begonnen).toBe(false)
  })

  it('ignoriert eine kaputte Sitzungsdatei', () => {
    const datei = join(mkdtempSync(join(tmpdir(), 'kopf-')), 'sitzung.json')
    writeFileSync(datei, 'kaputt')
    expect(() => new ClaudeKopf({}, 'test', undefined, datei)).not.toThrow()
  })
})
