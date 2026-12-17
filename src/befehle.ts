// Erkennt Befehle im Chat (Schnellweg ohne KI).
import { DINGE, dingAusWort, type DingName, type DingSchluessel } from './dinge'
import { tastenAusWasd, type Taste } from './tasten'
import type { Platz } from './setzen'
import type { Benutzziel } from './benutzen'

export type Befehl =
  | { art: 'folgen' }
  | { art: 'stopp' }
  | { art: 'kommHer' }
  | { art: 'sammeln'; menge: number; material: Material; mengeGeraten: boolean }
  | { art: 'inventar' }
  /** ding null = alles; menge 'alle' = alles von diesem Ding */
  | { art: 'geben'; ding: DingSchluessel | null; menge: number | 'alle' }
  | { art: 'craften'; ding: DingSchluessel; menge: number }
  /** „bau“ mit etwas, das kein Gegenstand ist („bau eine Hütte“). Kann Bernard noch nicht. */
  | { art: 'bauen' }
  /** Ein Vorhaben starten: selbstständig bis zu dieser Stufe spielen (5: Enderdrache). */
  | { art: 'vorhaben'; zielstufe: number }
  /** Pausiertes oder unterbrochenes Vorhaben fortsetzen. */
  | { art: 'weiter' }
  /** Das Vorhaben ganz beenden. */
  | { art: 'vergessen' }
  /** Fragen, was Bernard gerade tut und wie weit er ist. */
  | { art: 'status' }
  /** Tasten drücken wie ein Spieler: „w“, „wa 2“, „spring“. */
  | { art: 'tasten'; tasten: Taste[]; sekunden: number }
  /** Sich drehen; positiv = nach rechts. */
  | { art: 'drehen'; grad: number }
  /** Den Kumpel anschauen. */
  | { art: 'anschauen' }
  /** Einen Block setzen (block: Item-Id, ohne = irgendeiner aus dem Inventar). */
  | { art: 'setzen'; block?: string; platz: Platz }
  /** Ein Mob gezielt angreifen („zombie“, „hostile“ = nächstes Monster). */
  | { art: 'angreifen'; ziel: string }
  /** Selbstverteidigung an- oder ausschalten. */
  | { art: 'verteidigen'; an: boolean }
  /** Rechtsklick auf einen Block, ein Lebewesen oder mit dem Item in der Hand; item: vorher in die Hand nehmen. */
  | { art: 'benutzen'; ziel: Benutzziel; item?: string }
  /** Ein Serverbefehl wie „time set day“ (wirkt nur, wenn Bernard Operator ist). */
  | { art: 'serverbefehl'; text: string }
  /** Langfristiges Ziel setzen (leer = keins). */
  | { art: 'ziel'; text: string }

export type Material = 'holz' | 'eichenholz' | 'birkenholz' | 'fichtenholz' | 'stein' | 'erde' | 'sand'

/** Wörter im Chat → Material. */
const MATERIAL_WOERTER: Record<string, Material> = {
  holz: 'holz', wood: 'holz', log: 'holz', logs: 'holz', stamm: 'holz', 'stämme': 'holz',
  eichenholz: 'eichenholz', eiche: 'eichenholz', oak: 'eichenholz',
  birkenholz: 'birkenholz', birke: 'birkenholz', birch: 'birkenholz',
  fichtenholz: 'fichtenholz', fichte: 'fichtenholz', spruce: 'fichtenholz',
  stein: 'stein', steine: 'stein', bruchstein: 'stein', stone: 'stein', cobblestone: 'stein',
  erde: 'erde', dirt: 'erde',
  sand: 'sand',
}

/** Menge, wenn der Kumpel keine nennt (Bernard rät und sagt es an). */
export const STANDARDMENGE = 16

const ZAHLWOERTER: Record<string, number> = {
  ein: 1, eine: 1, einen: 1, einem: 1, a: 1, an: 1, one: 1,
  zwei: 2, two: 2, drei: 3, three: 3, vier: 4, four: 4, 'fünf': 5, fuenf: 5, five: 5,
  sechs: 6, six: 6, sieben: 7, seven: 7, acht: 8, eight: 8, neun: 9, nine: 9, zehn: 10, ten: 10,
}
const ARTIKEL = /^(die|den|das|der|dein|deine|deinen|the|your|some)$/

/** Zerlegt „5 holz“, „eine werkbank“, „die holzspitzhacke“ in Menge (oder null) und Ding. */
function mengeUndDing(rest: string): { menge: number | null; ding: DingName } | null {
  const woerter = rest.split(' ')
  let menge: number | null = null
  if (/^\d+$/.test(woerter[0])) menge = Number(woerter.shift())
  else if (ZAHLWOERTER[woerter[0]] !== undefined) menge = ZAHLWOERTER[woerter.shift()!]
  else if (ARTIKEL.test(woerter[0])) woerter.shift()
  if (/^(stück|stueck|stk)$/.test(woerter[0])) woerter.shift()
  const ding = dingAusWort(woerter.join(' '))
  return ding ? { menge, ding } : null
}

/** „4 bretter“ → Craften, wenn es ein Gegenstand ist, den man herstellen kann; sonst null. */
function gegenstandZumCraften(rest: string): Befehl | null {
  const was = mengeUndDing(rest)
  if (!was || !('herstellen' in DINGE[was.ding] || 'schmelzen' in DINGE[was.ding])) return null
  return { art: 'craften', ding: was.ding, menge: was.menge ?? 1 }
}

const INVENTAR = /^(was hast du( dabei| bei dir| im inventar)?|(zeig )?(dein |mir dein )?inventar|inventory|what do you have|what('s| is) in your inventory)$/
const GEBEN = /^(gib|give)( mir| me) (.+)$/
const ALLES = /^(alles|everything|all deine sachen|all your stuff|all your items)$/
const CRAFTEN = /^(mach|mache|crafte|craft|make|stell)( mir| me)? (.+?)( her)?$/
/** „bau“ craftet nur Gegenstände; alles andere ist Bauen. */
const BAUEN = /^(bau|baue|build)( mir| me)? (.+)$/
const SCHMELZEN = /^(schmelz|schmilz|schmelze|smelt|brenn|brenne)( mir| me)? (.+)$/

/** Wörter für Stufen → Nummer. */
const STUFEN_WOERTER: Record<string, number> = {
  steinzeit: 1, 'stone age': 1, eisenzeit: 2, 'iron age': 2, diamantzeit: 3, 'diamond age': 3,
  nether: 4, end: 5, 'the end': 5,
}
const SPIEL_BIS = /^(spiel|spiele|play)( minecraft)? (bis|until)( zur| zum| the)? (.+)$/
const SPIELENDE = /^((besieg|besiege|töte|toete|kill|defeat|beat)( den| the)? (enderdrachen|ender ?dragon)|beat (the game|minecraft)|spiel (minecraft )?durch)$/

/** „steinzeit“, „stufe 2“, „stage 3“ → Stufe 1 bis 5 (oder null). */
function stufeAusWort(wort: string): number | null {
  const nummer = wort.match(/^(stufe|stage) ([1-5])$/)
  if (nummer) return Number(nummer[2])
  return STUFEN_WOERTER[wort] ?? null
}

const SAMMELN = /^(hol|hole|sammle|sammel|bring|get|collect|gather)( mir| me)? (?:(\d+) )?(?:(?:stück|stueck|stk) )?(\S+)$/

export type Nachricht = {
  absender: string
  text: string
  privat: boolean
  /** Claude hat schon geantwortet: feste Bestätigungen („Ich folge dir.“) entfallen. */
  stumm?: boolean
  /** Antworten nur dem Absender zuflüstern statt in den offenen Chat. */
  fluestern?: boolean
  /** Antworten nicht sagen, sondern hier sammeln (für die Rückmeldung an Claude). */
  bericht?: string[]
}

/** Wörter, die nichts am Befehl ändern („bleib mal da stehen“, „folg mir bitte“). */
const FUELLWOERTER = new Set(['mal', 'bitte', 'doch', 'eben', 'kurz', 'denn', 'ja', 'jetzt', 'please', 'just'])

const MUSTER: Array<[RegExp, Befehl]> = [
  [/^(mach( mit dem vorhaben)? weiter|weiter|continue|keep going|go on|resume)$/, { art: 'weiter' }],
  [/^(vergiss (das vorhaben|es)|hör auf mit dem vorhaben|hoer auf mit dem vorhaben|forget (the plan|it))$/, { art: 'vergessen' }],
  [/^(was (machst|tust) du( gerade| da)?|wie weit bist du|what are you doing|how far are you( along)?|status)$/, { art: 'status' }],
  [/^(folge?|folg) mir$|^follow me$/, { art: 'folgen' }],
  [/^(stopp?|halt|bleib( hier| stehen| da| da stehen| hier stehen)?|stay( here)?)$/, { art: 'stopp' }],
  [/^(komm( her| zu mir)?|come( here)?)$/, { art: 'kommHer' }],
]

/** Liefert den Text ohne Anrede, wenn die Nachricht an Bernard gerichtet ist, sonst null. */
export function anBernard(nachricht: Nachricht, name = 'Bernard'): string | null {
  const text = nachricht.text.trim()
  if (nachricht.privat) return text
  const anrede = new RegExp(`^(hey |hi |hallo )?${name}\\b[\\s,:!]*`, 'i')
  const treffer = text.match(anrede)
  if (!treffer) return null
  return text.slice(treffer[0].length)
}

/** Erkennt einen Befehl im Text (ohne Anrede). Liefert null, wenn der Schnellweg ihn nicht kennt. */
export function erkenneBefehl(text: string): Befehl | null {
  const normal = text.toLowerCase().replace(/[.!?,]+/g, ' ').split(/\s+/).filter(w => w && !FUELLWOERTER.has(w)).join(' ')
  // Feste Sätze zuerst: „mach weiter“ ist kein Craften
  for (const [muster, befehl] of MUSTER) {
    if (muster.test(normal)) return befehl
  }
  if (INVENTAR.test(normal)) return { art: 'inventar' }
  if (SPIELENDE.test(normal)) return { art: 'vorhaben', zielstufe: 5 }
  const spielBis = normal.match(SPIEL_BIS)
  if (spielBis) {
    const zielstufe = stufeAusWort(spielBis[5])
    return zielstufe ? { art: 'vorhaben', zielstufe } : null
  }
  const geben = normal.match(GEBEN)
  if (geben) {
    if (ALLES.test(geben[3])) return { art: 'geben', ding: null, menge: 'alle' }
    const was = mengeUndDing(geben[3])
    return was ? { art: 'geben', ding: was.ding, menge: was.menge ?? 'alle' } : null
  }
  const koerper = koerperBefehl(normal)
  if (koerper) return koerper
  const bauen = normal.match(BAUEN)
  if (bauen) return gegenstandZumCraften(bauen[3]) ?? { art: 'bauen' }
  const craften = normal.match(CRAFTEN) ?? normal.match(SCHMELZEN)
  if (craften) return gegenstandZumCraften(craften[3])
  const sammeln = normal.match(SAMMELN)
  if (sammeln) {
    const material = MATERIAL_WOERTER[sammeln[4]]
    if (!material) return null
    const menge = sammeln[3] ? Number(sammeln[3]) : STANDARDMENGE
    return { art: 'sammeln', menge, material, mengeGeraten: !sammeln[3] }
  }
  return null
}

const RICHTUNGEN: Record<string, Taste[]> = {
  vor: ['forward'], vorwärts: ['forward'], vorwaerts: ['forward'], forward: ['forward'],
  zurück: ['back'], zurueck: ['back'], rückwärts: ['back'], back: ['back'], backward: ['back'],
  links: ['left'], left: ['left'], rechts: ['right'], right: ['right'],
  spring: ['jump'], springe: ['jump'], hüpf: ['jump'], jump: ['jump'],
  sprint: ['forward', 'sprint'], renn: ['forward', 'sprint'], run: ['forward', 'sprint'],
  schleich: ['forward', 'sneak'], sneak: ['forward', 'sneak'],
}
const WASD = /^(w|a|s|d|wa|aw|wd|dw|sa|as|sd|ds|geh vor|geh zurück|geh links|geh rechts|lauf vor|vor|vorwärts|vorwaerts|forward|zurück|zurueck|rückwärts|back|backward|links|left|rechts|right|spring|springe|hüpf|jump|sprint|renn|run|schleich|sneak)( (\d+(?:[.,]\d+)?)( ?(s|sek|sekunden|sec|seconds))?)?$/
const DREHEN = /^(dreh dich|drehe dich|dreh|turn)( (nach|to( the)?))? (links|rechts|left|right|um|around)( (\d+)( ?grad| ?°| degrees)?)?$/
const SETZEN = /^(setz|setze|platzier|platziere|place|put)( (einen|ein|eine|a))? ?(\S+)?( block)?( (vor dich|vor mich|hier|in front|unter dich|unter mich|under you|below))?$/
const ANGREIFEN = /^(greif|greife) (?:(?:den|die|das) )?(\S+) an$|^(attack|töte|toete|kill|hau|schlag)( (den|die|das|the))? (\S+)$|^(greif an|attack|kämpf|kaempf|fight)$/

/** Befehle für Bernards Körper: Tasten, Drehen, Blöcke setzen, Kämpfen. */
function koerperBefehl(normal: string): Befehl | null {
  const wasd = normal.match(WASD)
  if (wasd) {
    const wort = wasd[1].replace(/^(geh|lauf) /, '')
    const tasten = RICHTUNGEN[wort] ?? tastenAusWasd(wort)
    if (!tasten) return null
    const sekunden = wasd[3] ? Number(wasd[3].replace(',', '.')) : tasten.includes('jump') ? 0.4 : 1
    return { art: 'tasten', tasten, sekunden }
  }
  const drehen = normal.match(DREHEN)
  if (drehen) {
    const richtung = drehen[5]
    if (richtung === 'um' || richtung === 'around') return { art: 'drehen', grad: 180 }
    const grad = drehen[7] ? Number(drehen[7]) : 90
    return { art: 'drehen', grad: /links|left/.test(richtung) ? -grad : grad }
  }
  if (/^(schau|guck|look)( mich| at me| mich an| her)( an)?$/.test(normal)) return { art: 'anschauen' }
  const setzen = normal.match(SETZEN)
  if (setzen && (setzen[4] || setzen[5] || setzen[6])) {
    const wort = setzen[4] && !/^(block|blöcke)$/.test(setzen[4]) ? setzen[4] : undefined
    if (wort && /^(vor|unter|hier|dich|mich)$/.test(wort)) return null
    const unten = /unter|under|below/.test(setzen[7] ?? '')
    return { art: 'setzen', block: wort, platz: unten ? { art: 'unten' } : { art: 'vorne' } }
  }
  if (/^(verteidige dich|verteidigen|wehr dich|defend( yourself)?|selbstverteidigung an|kämpf zurück)$/.test(normal)) return { art: 'verteidigen', an: true }
  if (/^(nicht (mehr )?kämpfen|friedlich|sei friedlich|peaceful|don't fight|dont fight|selbstverteidigung aus)$/.test(normal)) return { art: 'verteidigen', an: false }
  const angriff = normal.match(ANGREIFEN)
  if (angriff) return { art: 'angreifen', ziel: angriff[2] ?? angriff[6] ?? 'hostile' }
  return null
}

/** Ob ein Spieler ein Kumpel ist (Groß-/Kleinschreibung egal, wie bei Minecraft-Namen). */
export function istKumpel(spieler: string, kumpel: readonly string[]): boolean {
  return kumpel.some(k => k.toLowerCase() === spieler.toLowerCase())
}
