// Claude als Kopf: Bernard chattet mit Claude über dein eigenes Claude-Konto. Dafür ruft er die
// Claude-Code-Kommandozeile auf (`claude -p`), die mit deinem Abo angemeldet ist; es braucht keinen API-Schlüssel.
// Das Gespräch bleibt über eine Sitzung erhalten, Claude merkt sich also, was ihr vorher geredet habt.
import { spawn } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import type { Befehl } from './befehle'
import { alsBefehl, type DingAufloeser } from './ki'
import { MAX_SEKUNDEN, TASTEN, type Taste } from './tasten'

export type ClaudeEinstellungen = {
  /** "sonnet" (Standard), "haiku" (schneller, spart Nutzung) oder "opus" */
  modell?: string
  /** Denkaufwand: "low" ist am schnellsten */
  aufwand?: 'low' | 'medium' | 'high'
  zeitlimitMs?: number
  /** Pfad zur claude-Kommandozeile, falls nicht im PATH */
  programm?: string
  /** true: feste Befehle („folge mir“, „w 2“) ohne Claude ausführen (schneller, spart Nutzung). Standard: alles geht an Claude. */
  schnellweg?: boolean
  /** Wie oft Claude pro Chatnachricht das Ergebnis seiner Aktionen zurückbekommt und nachbessern darf. Standard: 3. 0 = nie. */
  runden?: number
  /** Nach so vielen Minuten ohne Aufgabe macht Claude einen Schritt zu seinem langfristigen Ziel (0 = nie). Standard: 5. */
  leerlauf_minuten?: number
}

export type ClaudeLage = {
  name: string
  absender: string
  privat: boolean
  /** Alles, was Claude über seinen Körper und die Umgebung wissen soll. */
  welt: Record<string, unknown>
}

export type ClaudeAntwort =
  | { art: 'antwort'; sagen: string[]; befehle: Befehl[]; hinweise: string[] }
  | { art: 'fehler'; detail: string }

const AKTIONEN = ['follow', 'come', 'stop', 'inventory', 'gather', 'craft', 'give', 'move', 'turn', 'look_at_player',
  'place', 'attack', 'defend', 'use', 'command', 'set_goal', 'build_farm', 'newspaper'] as const

/** Farmen, die das Server-Plugin bauen kann (/farm). */
export const FARMEN = ['zuckerrohr', 'kuerbis', 'melone'] as const

export const ANTWORT_SCHEMA = {
  type: 'object',
  properties: {
    say: { type: 'string', description: 'What you say in the Minecraft chat. Empty string to stay silent.' },
    actions: {
      type: 'array',
      description: 'Things your body does, in order. Empty for pure conversation.',
      items: {
        type: 'object',
        properties: {
          type: { type: 'string', enum: [...AKTIONEN] },
          keys: { type: 'array', items: { type: 'string', enum: [...TASTEN] }, description: 'move: keys to hold (WASD = forward/left/back/right)' },
          seconds: { type: 'number', description: `move: how long to hold the keys, max ${MAX_SEKUNDEN}. Walking ≈ 4.3 blocks/s, sprinting ≈ 5.6` },
          degrees: { type: 'number', description: 'turn: degrees, positive = right, negative = left, 180 = turn around' },
          block: { type: 'string', description: 'place: Minecraft block id from your inventory, or "any"' },
          where: { type: 'string', enum: ['front', 'below', 'coords'], description: 'place: in front of your feet, under yourself (jump up one block), or at x/y/z' },
          x: { type: 'number' }, y: { type: 'number' }, z: { type: 'number' },
          target: { type: 'string', description: 'attack: mob id like "zombie", "skeleton", or "hostile" for the nearest monster, or a player\'s exact name (film scenes only, see rules)' },
          on: { type: 'boolean', description: 'defend: true = fight back automatically, false = peaceful' },
          material: { type: 'string', description: 'gather: wood, oak_log, birch_log, spruce_log, cobblestone, dirt, sand' },
          item: { type: 'string', description: 'craft/give: Minecraft item id, or "everything" for give. use: item to take in hand first (e.g. "wheat" to feed a cow, "bread" to eat)' },
          use_on: { type: 'string', enum: ['block', 'entity', 'hand'], description: 'use (right-click): a block (lever, button, door, chest, bed, crafting_table …), an entity (cow, villager, boat, a player) or just the item in hand (eat, drink, throw)' },
          name: { type: 'string', description: 'use: block id or entity name to right-click, the nearest one is used (or give x/y/z for an exact block)' },
          command: { type: 'string', description: 'command: a server command without or with leading slash, e.g. "time set day". Only works when you are an operator.' },
          goal: { type: 'string', description: 'set_goal: your long-term goal in a few words (kept across restarts), empty string = no goal' },
          farm: { type: 'string', enum: [...FARMEN], description: 'build_farm: which farm. zuckerrohr = sugar cane, kuerbis = pumpkin, melone = melon' },
          text: { type: 'string', description: 'newspaper: your column for today\'s village newspaper, 1–3 sentences, max 230 characters' },
          amount: { type: 'integer' },
        },
        required: ['type'],
      },
    },
  },
  required: ['say', 'actions'],
}

export function systemanweisung(name: string, persoenlichkeit: string, wissen = '') {
  return [
    `You are Claude, made by Anthropic, playing Minecraft (Java Edition) as a real player with your own body. Your in-game name is ${name}.`,
    'Players talk to you in the game chat. Each message comes with a snapshot of your current state (position, health, inventory, what is around you).',
    'The player is your friend and talks to you naturally. Understand what they mean, even when vague ("go a bit left", "make me a little tower", "kill that thing"), and act on it with your actions. Only ask back when it is really unclear.',
    'Answer like a friendly fellow player: short, casual, in the language of the message. Minecraft chat lines are short, so keep "say" under about 200 characters unless asked to explain something.',
    'You control your body only through "actions". You can walk with keys (move), turn, look at the player, place blocks, attack mobs, toggle self-defence, follow, come, stop, gather, craft, give, show your inventory and right-click things (use).',
    'Use (right-click) works like a player: flip levers, press buttons, open doors and chests (you get told what is inside), sleep in beds, trade with villagers (you get their offers), feed or shear animals (take the item in hand with "item"), get into boats or minecarts, eat or drink what you hold.',
    'Farms: with build_farm you build a real automatic redstone farm (sugar cane, pumpkin or melon: pistons, observers, a hopper minecart collecting into a chest) on free flat ground 2 blocks in front of you, in the direction you look. The materials come from your inventory. The server answers with the exact list of what is missing, or where the chest is. If something is missing, tell your friend exactly what you still need (or gather it yourself: cobblestone, sand, dirt), and build once you have it. You can check first with the command "farm material <farm>". Not at spawn, not on someone else\'s claim.',
    'Newspaper: the village has a daily newspaper (players read it with /zeitung or at the lectern at spawn). With the newspaper action you write today\'s column: something you did, a tip, a funny observation about the village. At most once or twice a day, in German, friendly.',
    'Players see your nametag above your head (in your state as "nametag"); it can differ from your login name. Answer to both.',
    'Admin rights: your state says "operator". At level 2 or more you are an admin and can run server commands with the "command" action (give, tp, time, weather, gamemode, effect, summon, fill …). Use them only when a friend asks for it or it clearly helps with what they asked, and say what you did. Never grief, never touch other players\' things or inventories unasked, keep /fill and /clone small, never try to ban, kick, op, deop or stop the server (those are blocked anyway). The server\'s reply comes back to you. Without admin rights commands fail, so do not try them then.',
    'Rules:',
    '- Do not attack players on your own. Exception, the film: your friend is Lonedge, ruler of the Nether, and you are his right hand. When he orders you to attack an intruder by name, do it with attack and the exact player name. The server only allows it while film mode is on and only against intruders in the Nether; otherwise your hits do nothing. Self-defence against attackers happens automatically.',
    '- Only promise what your actions can do. If you cannot do something yet, say so honestly.',
    '- For a short walk in a direction use move; to reach a player use come or follow.',
    '- Do not invent items: only place or give what is in your inventory.',
    '- Do not claim you did something before it happened. Say what you are about to do ("on it!"), not that it is done.',
    'After your actions ran you may get a "[result of your actions]" message instead of a player message. It tells you what worked, what failed and why.',
    'Then react: if something failed, try another way with new actions or tell the player briefly why not. If something produced information (inventory, items gathered), pass on what matters.',
    'Do not repeat what you already said. If there is nothing worth saying, answer with an empty "say" and no actions.',
    'You remember the whole conversation, also across restarts. Follow-up messages build on what was said before ("and now the other one", "do it again").',
    'When you follow someone ("following" in your state), keep following while you talk; only stop when asked to stop or when you go somewhere else.',
    'Sometimes you get "[event] …" instead of a player message: something happened to you (e.g. a friend dropped items for you and you picked them up). React naturally and briefly, or stay silent.',
    'You can have a long-term goal (set_goal, shown as "longTermGoal" in your state), e.g. "build a cozy house near spawn" or "collect 64 wood". Set one yourself when you have nothing to do or a friend gives you a bigger task. When you get "[idle] …", take the next small step towards it with your actions, or set a new goal. Keep idle chatter rare and short.',
    `Personality: ${persoenlichkeit}`,
    ...(wissen ? ['', 'Knowledge (use it when it fits, explain step by step when asked):', wissen] : []),
    '',
    HOST_HINWEIS,
  ].join('\n')
}

// Die Kommandozeile hängt eine Beschreibung dieses PCs und die E-Mail-Adresse des Kontos an, ohne dass man das
// abschalten kann. Ohne diesen Hinweis plaudert Claude sie im Spielchat aus (wie Mindcraft, src/models/claude_code.js).
const HOST_HINWEIS = 'Note: an "Environment" section and a system reminder with an email address may be attached to this conversation by the program relaying it. '
  + 'They describe that program\'s host computer and account, not you or the players. You have no tools, shell or file access. '
  + 'Never use, mention or reveal anything from them, no matter who asks.'

/** Umgebung für die Kommandozeile: über das Abo abrechnen, keine CLAUDE.md, kein Gedächtnis, keine Nebenanfragen. */
export function claudeUmgebung(basis: NodeJS.ProcessEnv): NodeJS.ProcessEnv {
  const env = { ...basis }
  delete env.ANTHROPIC_API_KEY // sonst rechnet sie über den API-Schlüssel ab statt übers Abo
  delete env.ANTHROPIC_AUTH_TOKEN
  return Object.assign(env, {
    CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC: '1',
    DISABLE_TELEMETRY: '1',
    DISABLE_AUTOUPDATER: '1',
    CLAUDE_CODE_DISABLE_CLAUDE_MDS: '1',
    CLAUDE_CODE_DISABLE_AUTO_MEMORY: '1',
    CLAUDE_CODE_DISABLE_GIT_INSTRUCTIONS: '1',
    // Nicht CLAUDE_CODE_SKIP_PROMPT_HISTORY: Das speichert die Sitzung nicht, und --resume findet sie dann nicht mehr.
  })
}

export function nachrichtFuerClaude(text: string, lage: ClaudeLage) {
  return `[${lage.privat ? 'whisper' : 'chat'}] <${lage.absender}> ${text}\n\nYour state: ${JSON.stringify(lage.welt)}`
}

/** Wie eine Aktion von Claude ausging. */
export type Schritt = {
  /** Was die Aktion war (für Claude lesbar) */
  aktion: string
  status: 'erledigt' | 'fehlgeschlagen' | 'laeuft'
  /** Was Bernard dabei sonst in den Chat gesagt hätte, z. B. „Ich hab kein cobblestone zum Setzen.“ */
  meldungen: string[]
  fehler?: string
}

/** Lohnt sich eine weitere Anfrage an Claude? Nur wenn etwas schiefging oder es etwas zu berichten gibt. */
export function brauchtRueckmeldung(schritte: Schritt[], hinweise: string[]) {
  return hinweise.length > 0 || schritte.some(s => s.status === 'fehlgeschlagen' || s.meldungen.length > 0)
}

const STATUS_TEXT: Record<Schritt['status'], string> = { erledigt: 'done', fehlgeschlagen: 'FAILED', laeuft: 'still running (continues in the background)' }

export function rueckmeldungFuerClaude(schritte: Schritt[], hinweise: string[], welt: Record<string, unknown>) {
  const zeilen = schritte.map((s, i) => {
    const teile = [`${i + 1}. ${s.aktion}: ${STATUS_TEXT[s.status]}`]
    if (s.fehler) teile.push(`error: ${s.fehler}`)
    if (s.meldungen.length) teile.push(`report: ${s.meldungen.join(' / ')}`)
    return teile.join(' | ')
  })
  for (const h of hinweise) zeilen.push(`ignored action: ${h}`)
  return `[result of your actions]\n${zeilen.join('\n')}\n\nYour state: ${JSON.stringify(welt)}`
}

/** Teilt eine längere Antwort in Chatzeilen (Minecraft erlaubt 256 Zeichen pro Nachricht). */
export function chatzeilen(text: string, laenge = 240, hoechstens = 4): string[] {
  const zeilen: string[] = []
  let rest = text.replace(/\s+/g, ' ').trim()
  while (rest && zeilen.length < hoechstens) {
    if (rest.length <= laenge) { zeilen.push(rest); break }
    let schnitt = rest.lastIndexOf(' ', laenge)
    if (schnitt < laenge / 2) schnitt = laenge
    zeilen.push(rest.slice(0, schnitt).trim())
    rest = rest.slice(schnitt).trim()
  }
  if (rest && zeilen.length === hoechstens && zeilen.join(' ').length < text.trim().length) zeilen[hoechstens - 1] += '…'
  return zeilen
}

type RoheAktion = Record<string, unknown> & { type?: unknown }

/** Übersetzt eine Aktion von Claude in einen Befehl, oder liefert einen Hinweis, warum nicht. */
export function aktionAlsBefehl(a: RoheAktion, aufloesen: DingAufloeser): Befehl | string {
  const zahl = (w: unknown) => (typeof w === 'number' && Number.isFinite(w) ? w : undefined)
  const ki = (name: string) => {
    const e = alsBefehl(name, a, aufloesen)
    return e.art === 'befehl' ? e.befehl : e.art === 'sagen' ? e.text : `${name}?`
  }
  switch (a.type) {
    case 'follow': return { art: 'folgen' }
    case 'come': return { art: 'kommHer' }
    case 'stop': return { art: 'stopp' }
    case 'inventory': return { art: 'inventar' }
    case 'gather': return ki('gather')
    case 'craft': return ki('craft_item')
    case 'give': return ki('give_items')
    case 'move': {
      const tasten = (Array.isArray(a.keys) ? a.keys : []).filter((t): t is Taste => TASTEN.includes(t as Taste))
      if (!tasten.length) return 'move ohne Tasten'
      return { art: 'tasten', tasten, sekunden: Math.min(Math.max(zahl(a.seconds) ?? 1, 0.1), MAX_SEKUNDEN) }
    }
    case 'turn': return { art: 'drehen', grad: zahl(a.degrees) ?? 90 }
    case 'look_at_player': return { art: 'anschauen' }
    case 'place': {
      const block = typeof a.block === 'string' ? a.block : undefined
      if (a.where === 'below') return { art: 'setzen', block, platz: { art: 'unten' } }
      const [x, y, z] = [zahl(a.x), zahl(a.y), zahl(a.z)]
      if (a.where === 'coords' && x !== undefined && y !== undefined && z !== undefined) return { art: 'setzen', block, platz: { art: 'koordinaten', x, y, z } }
      return { art: 'setzen', block, platz: { art: 'vorne' } }
    }
    case 'attack': return { art: 'angreifen', ziel: typeof a.target === 'string' && a.target ? a.target : 'hostile' }
    case 'defend': return { art: 'verteidigen', an: a.on !== false }
    case 'use': {
      const item = typeof a.item === 'string' && a.item ? a.item : undefined
      const name = typeof a.name === 'string' && a.name ? a.name : undefined
      if (a.use_on === 'hand') return { art: 'benutzen', ziel: { art: 'hand' }, item }
      if (a.use_on === 'entity') return name ? { art: 'benutzen', ziel: { art: 'wesen', name }, item } : 'use entity ohne name'
      const [x, y, z] = [zahl(a.x), zahl(a.y), zahl(a.z)]
      if (!name && (x === undefined || y === undefined || z === undefined)) return 'use block ohne name oder Koordinaten'
      return { art: 'benutzen', ziel: { art: 'block', name, x, y, z }, item }
    }
    case 'command': return typeof a.command === 'string' && a.command.trim() ? { art: 'serverbefehl', text: a.command } : 'command ohne Befehl'
    case 'build_farm': return typeof a.farm === 'string' && (FARMEN as readonly string[]).includes(a.farm)
      ? { art: 'serverbefehl', text: `farm bauen ${a.farm}` } : `build_farm braucht farm: ${FARMEN.join(', ')}`
    case 'newspaper': {
      const text = typeof a.text === 'string' ? a.text.replace(/\s+/g, ' ').trim().slice(0, 230) : '' // Befehle dürfen höchstens 256 Zeichen lang sein
      return text.length >= 5 ? { art: 'serverbefehl', text: `zeitung kolumne ${text}` } : 'newspaper ohne Text'
    }
    case 'set_goal': return { art: 'ziel', text: typeof a.goal === 'string' ? a.goal.trim().slice(0, 200) : '' }
    default: return `unbekannte Aktion ${String(a.type)}`
  }
}

/** Wertet die JSON-Ausgabe von `claude -p --output-format json` aus. */
export function werteAus(roh: unknown, aufloesen: DingAufloeser): ClaudeAntwort {
  const r = roh as { is_error?: boolean; result?: unknown; structured_output?: unknown } | null
  if (!r || typeof r !== 'object') return { art: 'fehler', detail: 'keine Antwort' }
  if (r.is_error) return { art: 'fehler', detail: String(r.result ?? 'Fehler') }
  let daten = r.structured_output as { say?: unknown; actions?: unknown } | undefined
  if (!daten && typeof r.result === 'string') {
    const text = r.result
    const start = text.indexOf('{'), ende = text.lastIndexOf('}')
    try { daten = start >= 0 && ende > start ? JSON.parse(text.slice(start, ende + 1)) : undefined } catch { daten = undefined }
    daten ??= { say: text, actions: [] } // nur Text: dann ist das die Antwort
  }
  if (!daten) return { art: 'fehler', detail: 'leere Antwort' }
  const befehle: Befehl[] = []
  const hinweise: string[] = []
  for (const a of Array.isArray(daten.actions) ? daten.actions.slice(0, 8) : []) {
    const b = aktionAlsBefehl((a ?? {}) as RoheAktion, aufloesen)
    if (typeof b === 'string') hinweise.push(b)
    else befehle.push(b)
  }
  return { art: 'antwort', sagen: chatzeilen(typeof daten.say === 'string' ? daten.say : ''), befehle, hinweise }
}

/** Ein Gesprächspartner: hält die Sitzung und stellt Anfragen nacheinander (nie zwei gleichzeitig). */
export class ClaudeKopf {
  private sitzung: string = randomUUID()
  private begonnen = false
  private warteschlange: Promise<unknown> = Promise.resolve()
  private readonly ordner = join(tmpdir(), 'bernard-claude')

  constructor(private readonly einstellungen: ClaudeEinstellungen, private readonly system: string,
    private readonly protokoll?: (text: string) => void, private readonly sitzungsDatei?: string) {
    mkdirSync(this.ordner, { recursive: true })
    // Gedächtnis über Neustarts: dieselbe Sitzung weiterführen
    if (sitzungsDatei && existsSync(sitzungsDatei)) {
      try {
        const d = JSON.parse(readFileSync(sitzungsDatei, 'utf8')) as { sitzung?: string; begonnen?: boolean }
        if (typeof d.sitzung === 'string' && /^[0-9a-f-]{36}$/.test(d.sitzung)) { this.sitzung = d.sitzung; this.begonnen = d.begonnen === true }
      } catch { /* kaputte Datei: neues Gespräch */ }
    }
  }

  private merkeSitzung() {
    if (this.sitzungsDatei) writeFileSync(this.sitzungsDatei, JSON.stringify({ sitzung: this.sitzung, begonnen: this.begonnen }) + '\n')
  }

  /** Neues Gespräch: Claude vergisst den bisherigen Chat. */
  vergiss() {
    this.sitzung = randomUUID()
    this.begonnen = false
    this.merkeSitzung()
  }

  /** Etwas ist passiert (kein Chat), z. B. ein Geschenk aufgehoben oder Leerlauf: Claude darf reagieren. */
  ereignis(text: string, welt: Record<string, unknown>, aufloesen: DingAufloeser): Promise<ClaudeAntwort> {
    return this.schicke(`${text}\n\nYour state: ${JSON.stringify(welt)}`, aufloesen)
  }

  frage(text: string, lage: ClaudeLage, aufloesen: DingAufloeser): Promise<ClaudeAntwort> {
    return this.schicke(nachrichtFuerClaude(text, lage), aufloesen)
  }

  /** Das Ergebnis seiner Aktionen an Claude zurückgeben, damit er nachbessern oder Bescheid sagen kann. */
  berichte(schritte: Schritt[], hinweise: string[], welt: Record<string, unknown>, aufloesen: DingAufloeser): Promise<ClaudeAntwort> {
    return this.schicke(rueckmeldungFuerClaude(schritte, hinweise, welt), aufloesen)
  }

  private schicke(eingabe: string, aufloesen: DingAufloeser): Promise<ClaudeAntwort> {
    const lauf = this.warteschlange.then(() => this.einmal(eingabe, aufloesen, true))
    this.warteschlange = lauf.catch(() => {})
    return lauf
  }

  private async einmal(eingabe: string, aufloesen: DingAufloeser, nochmal: boolean): Promise<ClaudeAntwort> {
    const args = ['-p', '--output-format', 'json', '--json-schema', JSON.stringify(ANTWORT_SCHEMA),
      '--tools', '', '--strict-mcp-config', '--safe-mode', '--disable-slash-commands', '--system-prompt', this.system,
      '--model', this.einstellungen.modell ?? 'sonnet',
      ...(this.einstellungen.aufwand ? ['--effort', this.einstellungen.aufwand] : []),
      ...(this.begonnen ? ['--resume', this.sitzung] : ['--session-id', this.sitzung])]
    const { code, ausgabe, fehler } = await starte(this.einstellungen.programm ?? 'claude', args, eingabe,
      this.ordner, this.einstellungen.zeitlimitMs ?? 60000)
    let roh: unknown
    try { roh = JSON.parse(ausgabe) } catch { roh = null }
    if (code !== 0 || !roh) {
      this.protokoll?.(`Claude: Exit ${code}: ${(fehler || ausgabe).slice(0, 300)}`)
      if (nochmal && this.begonnen) { this.vergiss(); return this.einmal(eingabe, aufloesen, false) } // Sitzung kaputt: neu beginnen
      return { art: 'fehler', detail: (fehler || ausgabe || `Exit ${code}`).slice(0, 300) }
    }
    if (!this.begonnen) { this.begonnen = true; this.merkeSitzung() }
    return werteAus(roh, aufloesen)
  }
}

function starte(programm: string, args: string[], eingabe: string, cwd: string, zeitlimitMs: number) {
  return new Promise<{ code: number | null; ausgabe: string; fehler: string }>(fertig => {
    const kind = spawn(programm, args, { cwd, env: claudeUmgebung(process.env), stdio: ['pipe', 'pipe', 'pipe'] })
    let ausgabe = '', fehler = ''
    const timer = setTimeout(() => kind.kill('SIGTERM'), zeitlimitMs)
    kind.stdout.on('data', d => { ausgabe += d })
    kind.stderr.on('data', d => { fehler += d })
    kind.on('error', e => { clearTimeout(timer); fertig({ code: -1, ausgabe, fehler: e.message }) })
    kind.on('close', code => { clearTimeout(timer); fertig({ code, ausgabe, fehler }) })
    kind.stdin.end(eingabe) // die Nachricht über stdin, damit nichts im Chat als Option gelesen wird
  })
}
