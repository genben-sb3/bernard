// Bernard: verbindet sich als Spieler mit dem Server und führt Befehle seiner Kumpel aus.
import mineflayer, { type Bot } from 'mineflayer'
import pathfinderPkg from 'mineflayer-pathfinder'
import { GoalHinterher } from './ziele'
import { anBernard, erkenneBefehl, istKumpel, type Befehl, type Material, type Nachricht } from './befehle'
import { halteAn, type Abbruch } from './auftrag'
import { besorge, nichtGefundenText } from './besorgen'
import { bewegungen } from './eingriffe'
import { dingAufloeser, dingFuer, kein, mehrzahl, mitMenge } from './dinge'
import { texte, waehleSprache, type Sprache, type Spracheinstellung, type Texte, type Wobei } from './texte'
import { antwortZumGeben, beschreibeInventar, gib, type Geben } from './inventar'
import { verstehe, type KiEinstellungen } from './ki'
import { sammle, type Sammelergebnis } from './sammeln'
import { aktuelleStufe, bisZu, STUFEN } from './stufen'
import { inventarVon, merkeInventar, Vorhaben } from './vorhaben'
import { erstelleLaufbericht } from './laufbericht'
import { brauchtRueckmeldung, ClaudeKopf, systemanweisung as claudeSystem, type ClaudeAntwort, type ClaudeEinstellungen, type Schritt } from './claude'
import { drehe, druecke, himmelsrichtung } from './tasten'
import { setzeBlock, type Setzergebnis } from './setzen'
import { starteVerteidigung } from './verteidigung'
import { benutze } from './benutzen'
import { beobachteOpStufe, fuehreServerbefehlAus, pruefeServerbefehl } from './serverbefehle'
import { appendFileSync, existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const { pathfinder, goals } = pathfinderPkg

export type BernardOptionen = {
  host: string
  port: number
  version: string
  name: string
  kumpel: string[]
  /** Optional: bekommt interne Abläufe mit (z. B. für die Simulation). */
  protokoll?: (text: string) => void
  /** Optional: KI für Sätze, die der Schnellweg nicht kennt. */
  ki?: KiEinstellungen
  /** Bernards Persönlichkeit für die KI (aus config/persoenlichkeit.md). */
  persoenlichkeit?: string
  /** Ordner für Laufberichte (eine Datei pro Vorhaben). Ohne: kein Laufbericht. */
  laufberichtOrdner?: string
  /** Optional: Nach so vielen Millisekunden Echtzeit endet jedes Vorhaben („Zeitlimit“). */
  zeitlimitMs?: number
  /** Antwortsprache: wie der Befehl (Standard), oder fest Deutsch/Englisch. */
  sprache?: Spracheinstellung
  /** Claude als Kopf über dein Claude-Konto (claude -p). Hat Vorrang vor "ki". */
  claude?: ClaudeEinstellungen
  /** Selbstverteidigung beim Start an (Standard: an). */
  verteidigung?: boolean
  /** Kumpel müssen ihn nicht mit Namen ansprechen: jede Chatnachricht eines Kumpels geht an ihn. */
  direktChat?: boolean
  /** Zusätzliches Wissen für Claude (z. B. aus config/wissen/*.md). */
  wissen?: string
  /** Hier merkt sich Claude die Gesprächssitzung über Neustarts. */
  sitzungsDatei?: string
  /** Hier steht Claudes langfristiges Ziel. */
  zielDatei?: string
  /** Antworten nur dem Kumpel zuflüstern, der etwas gesagt hat, statt in den offenen Chat. */
  fluestern?: boolean
}

/** Befehle, die als Auftrag laufen und ein Vorhaben unterbrechen. */
type Auftragsbefehl = Exclude<Befehl, { art: 'status' | 'weiter' | 'vergessen' | 'stopp' | 'vorhaben' | 'bauen' | 'verteidigen' | 'ziel' }>
const KEIN_AUFTRAG = new Set(['status', 'weiter', 'vergessen', 'stopp', 'vorhaben', 'bauen', 'verteidigen', 'ziel'])
/** Aktionen, die nichts am Weg ändern: Folgen läuft dabei einfach weiter. */
const SANFT = new Set(['anschauen', 'inventar', 'verteidigen', 'drehen', 'ziel', 'status'])

const TASTEN = ['forward', 'back', 'left', 'right', 'jump', 'sprint', 'sneak'] as const
const KI_DENKPAUSE_MS = 3000
const KI_MELDEN_HOECHSTENS_MS = 5 * 60 * 1000


export function starteBernard(optionen: BernardOptionen): Bot {
  const bot = mineflayer.createBot({
    host: optionen.host,
    port: optionen.port,
    username: optionen.name,
    version: optionen.version,
  })
  bot.loadPlugin(pathfinder)

  bot.once('spawn', () => {
    bot.pathfinder.setMovements(bewegungen(bot)) // unterwegs nichts abbauen, nichts platzieren
  })
  const verteidigung = starteVerteidigung(bot, optionen.kumpel, optionen.verteidigung ?? true, optionen.protokoll)
  const opStufe = beobachteOpStufe(bot)
  /** Der Name über seinem Kopf: Mit /nametag kann er anders sein als der Anmeldename. */
  const eigenerName = () => Object.values(bot.players).find(p => p.uuid === bot._client.uuid)?.username ?? bot.username
  const kopf = optionen.claude
    ? new ClaudeKopf(optionen.claude, claudeSystem(optionen.name, optionen.persoenlichkeit ?? 'Friendly, curious, helpful, a bit playful.', optionen.wissen),
      optionen.protokoll, optionen.sitzungsDatei)
    : null
  /** Wem er gerade folgt; bleibt, bis jemand „stopp“ sagt (auch während er redet oder kurz etwas anderes tut). */
  let folgtKumpel: string | null = null
  let langzeitZiel = optionen.zielDatei && existsSync(optionen.zielDatei) ? readFileSync(optionen.zielDatei, 'utf8').trim() : ''

  const protokoll = optionen.protokoll
  if (protokoll) {
    const pos = () => bot.entity.position.floored().toString()
    bot.on('path_update', r => protokoll(`Weg: ${r.status}, ${r.path.length} Schritte, ${Math.round(r.time)} ms, von ${pos()}`))
    bot.on('path_reset', grund => protokoll(`Weg zurückgesetzt: ${grund} bei ${pos()}`))
    bot.on('path_stop', () => protokoll(`Weg gestoppt bei ${pos()}`))
    bot.on('goal_reached', () => protokoll(`Ziel erreicht bei ${pos()}`))
    bot.on('forcedMove', () => protokoll(`Server-Korrektur auf ${bot.entity.position.toString()}`))
    setInterval(() => {
      if (!bot.entity) return
      const v = bot.entity.velocity
      const tasten = TASTEN.filter(t => bot.getControlState(t)).join('+') || '-'
      protokoll(`Zustand: pos ${bot.entity.position.toString()}, boden ${bot.entity.onGround}, ` +
        `v ${v.x.toFixed(2)}/${v.y.toFixed(2)}/${v.z.toFixed(2)}, tasten ${tasten}, ` +
        `bewegt ${bot.pathfinder.isMoving()}, ziel ${bot.pathfinder.goal?.constructor.name ?? '-'}`)
    }, 1000)
  }

  const spracheFuer = (nachricht: Nachricht) => waehleSprache(optionen.sprache ?? 'wie-befehl', nachricht.text)
  let letzteSprache: Sprache = optionen.sprache === 'en' ? 'en' : 'de'
  let laufendeAufgabe: Abbruch | null = null
  let vorhaben: Vorhaben | null = null
  const inventarVorDemTod = merkeInventar(bot)
  const brichAb = () => {
    if (laufendeAufgabe) laufendeAufgabe.abgebrochen = true
    laufendeAufgabe = null
    bot.pathfinder.setGoal(null)
    if (bot.targetDigBlock) bot.stopDigging()
    verteidigung.stopp()
    bot.clearControlStates()
  }

  /** Führt einen gewöhnlichen Befehl aus. Liefert, wann er erledigt ist (undefined: läuft dauerhaft, wie Folgen). */
  const fuehreAus = (befehl: Auftragsbefehl, nachricht: Nachricht, aufgabe: Abbruch): Promise<unknown> | undefined => {
    const sprache = spracheFuer(nachricht)
    const t = texte(sprache)
    const kumpel = nachricht.absender
    const ziel = bot.players[kumpel]?.entity
    switch (befehl.art) {
      case 'folgen':
        if (!ziel) return Promise.resolve(keinSichtkontakt(bot, nachricht, t))
        folgtKumpel = kumpel
        bot.pathfinder.setGoal(new GoalHinterher(ziel), true)
        bestaetige(bot, nachricht, t.folgen)
        return undefined
      case 'kommHer':
        if (!ziel) return Promise.resolve(keinSichtkontakt(bot, nachricht, t))
        bestaetige(bot, nachricht, t.kommHer)
        return bot.pathfinder.goto(new goals.GoalNear(ziel.position.x, ziel.position.y, ziel.position.z, 2)).catch(() => halteAn(bot, aufgabe))
      case 'sammeln':
        bestaetige(bot, nachricht, t.holeAnsage(mitMenge(befehl.material, befehl.menge, sprache)))
        return sammleUndMelde(bot, befehl.material, befehl.menge, aufgabe, nachricht, sprache, optionen.protokoll)
      case 'inventar':
        return Promise.resolve(antworte(bot, nachricht, beschreibeInventar(bot, sprache)))
      case 'geben': {
        if (!ziel) return Promise.resolve(keinSichtkontakt(bot, nachricht, t))
        const sag = (ergebnis: Geben) => { if (!aufgabe.abgebrochen) antworte(bot, nachricht, antwortZumGeben(ergebnis, befehl.ding, befehl.menge, sprache)) }
        return gib(bot, ziel, befehl.ding, befehl.menge, aufgabe, sag, optionen.protokoll)
          .then(ergebnis => { if (ergebnis.art !== 'gegeben') sag(ergebnis) })
          .catch(fehler => meldeFehler(bot, nachricht, aufgabe, 'geben', t, fehler, optionen.protokoll))
      }
      case 'craften': {
        const vorher = bot.inventory.items().filter(i => dingFuer(befehl.ding).passt(i.name)).reduce((s, i) => s + i.count, 0)
        return besorge(bot, befehl.ding, vorher + befehl.menge,
          { abbruch: aufgabe, melde: text => antworte(bot, nachricht, text), protokoll: optionen.protokoll, sprache })
          .then(async ergebnis => {
            if (aufgabe.abgebrochen) return
            if (ergebnis.art === 'fertig') {
              if (ergebnis.unterwegs) await zurueckZu(bot, nachricht.absender, aufgabe)
              if (!aufgabe.abgebrochen) antworte(bot, nachricht, t.fertigGecraftet(mitMenge(befehl.ding, ergebnis.anzahl, sprache)))
            } else if (ergebnis.art === 'fehlt') antworte(bot, nachricht, t.fehlenMir(ergebnis.text))
            else if (ergebnis.art === 'nichtGefunden') antworte(bot, nachricht, nichtGefundenText(ergebnis, sprache))
            else if (ergebnis.art === 'keinPlatz') antworte(bot, nachricht, t.keinPlatzAufstellen)
          })
          .catch(fehler => meldeFehler(bot, nachricht, aufgabe, 'craften', t, fehler, optionen.protokoll))
      }
      case 'tasten':
        return druecke(bot, befehl.tasten, befehl.sekunden, aufgabe)
      case 'drehen':
        return drehe(bot, befehl.grad)
      case 'anschauen':
        if (!ziel) return Promise.resolve(keinSichtkontakt(bot, nachricht, t))
        return bot.lookAt(ziel.position.offset(0, ziel.height, 0), true)
      case 'setzen':
        return setzeBlock(bot, befehl.platz, befehl.block, aufgabe)
          .then(ergebnis => {
            optionen.protokoll?.(`Setzen: ${JSON.stringify(ergebnis)}`)
            if (!aufgabe.abgebrochen) sagSetzen(bot, nachricht, ergebnis, befehl.block, sprache)
          })
          .catch(fehler => meldeFehler(bot, nachricht, aufgabe, 'setzen', t, fehler, optionen.protokoll))
      case 'angreifen': {
        const gegner = verteidigung.finde(befehl.ziel)
        if (!gegner) return Promise.resolve(antworte(bot, nachricht, sprache === 'en' ? `I don't see any ${befehl.ziel} nearby.` : `Ich sehe hier kein ${befehl.ziel}.`))
        return verteidigung.greifeAn(gegner).then(ergebnis => {
          if (aufgabe.abgebrochen) return
          if (ergebnis === 'besiegt') antworte(bot, nachricht, sprache === 'en' ? 'Got it!' : 'Erledigt!')
          else if (ergebnis === 'entkommen') antworte(bot, nachricht, sprache === 'en' ? 'It got away.' : 'Das ist mir entwischt.')
        })
      }
      case 'benutzen':
        return benutze(bot, befehl.ziel, befehl.item, aufgabe)
          .then(bericht => { if (bericht && !aufgabe.abgebrochen) antworte(bot, nachricht, bericht) })
          .catch(fehler => meldeFehler(bot, nachricht, aufgabe, 'benutzen', t, fehler, optionen.protokoll))
      case 'serverbefehl': {
        const pruefung = pruefeServerbefehl(befehl.text)
        if (!pruefung.ok) return Promise.resolve(antworte(bot, nachricht, `Den Befehl mache ich nicht: ${pruefung.grund}.`))
        optionen.protokoll?.(`Serverbefehl (OP-Stufe ${opStufe()}): /${pruefung.befehl}`)
        return fuehreServerbefehlAus(bot, pruefung.befehl).then(antworten =>
          antworte(bot, nachricht, `/${pruefung.befehl} → ${antworten.length ? antworten.join(' / ') : 'keine Antwort vom Server'}`))
      }
    }
  }

  /** Führt Claudes Aktionen nacheinander aus und hält fest, wie jede ausging. null: abgebrochen (ein neuer Befehl kam). */
  const fuehreFolgeAus = async (befehle: Befehl[], nachricht: Nachricht): Promise<Schritt[] | null> => {
    const nurSanft = befehle.every(b => SANFT.has(b.art))
    const aufgabe: Abbruch = { abgebrochen: false }
    if (!nurSanft) {
      brichAb()
      vorhaben?.unterbrich()
      laufendeAufgabe = aufgabe
    }
    const schritte: Schritt[] = []
    for (const befehl of befehle) {
      if (aufgabe.abgebrochen) return null
      const schritt: Schritt = { aktion: JSON.stringify(befehl), status: 'erledigt', meldungen: [] }
      schritte.push(schritt)
      // Was Bernard sonst sagen würde, geht an Claude; Bestätigungen („Ich folge dir.“) entfallen ganz
      const fuerClaude: Nachricht = { ...nachricht, stumm: true, bericht: schritt.meldungen }
      if (KEIN_AUFTRAG.has(befehl.art)) { behandle(befehl, fuerClaude); continue }
      const laeuft = fuehreAus(befehl as Auftragsbefehl, fuerClaude, aufgabe)
      if (!laeuft) { schritt.status = 'laeuft'; return schritte } // dauerhaft (Folgen): der Rest der Folge entfällt
      try { await laeuft } catch (fehler) {
        schritt.status = 'fehlgeschlagen'
        schritt.fehler = fehler instanceof Error ? fehler.message : String(fehler)
      }
    }
    if (aufgabe.abgebrochen) return null
    if (laufendeAufgabe === aufgabe) { laufendeAufgabe = null; vorhaben?.nachBefehl() }
    if (!nurSanft) folgeWieder()
    return schritte
  }

  /** Nach einer Aufgabe wieder hinterher, wenn er vorher jemandem gefolgt ist. */
  const folgeWieder = () => {
    const ziel = folgtKumpel ? bot.players[folgtKumpel]?.entity : undefined
    if (ziel && !laufendeAufgabe) bot.pathfinder.setGoal(new GoalHinterher(ziel), true)
  }

  const starteVorhaben = (zielstufe: number, nachricht: Nachricht) => {
    if (aktuelleStufe(inventarVon(bot)) >= zielstufe) return antworte(bot, nachricht, `Bis ${bisZu(zielstufe)} bin ich schon.`)
    brichAb()
    vorhaben?.beende('abgebrochen')
    antworte(bot, nachricht, zielstufe === STUFEN.length ? 'Okay, auf zum Enderdrachen!' : `Okay, ich spiele bis ${bisZu(zielstufe)}.`)
    const neues: Vorhaben = new Vorhaben(bot, zielstufe, {
      melde: text => antworte(bot, nachricht, text),
      protokoll: optionen.protokoll,
      laufbericht: starteLaufbericht(bot, zielstufe, optionen),
      zeitlimitMs: optionen.zeitlimitMs,
      beiEnde: () => { if (vorhaben === neues) vorhaben = null },
    })
    vorhaben = neues
    neues.starte()
  }

  let letzterKumpel: string | null = null
  const verarbeite = (eingang: Nachricht) => {
    if (eingang.absender === bot.username || eingang.absender === eigenerName()) return
    if (!istKumpel(eingang.absender, optionen.kumpel)) return
    const nachricht = optionen.fluestern ? { ...eingang, fluestern: true } : eingang
    const text = anBernard(nachricht, optionen.name) ?? anBernard(nachricht, eigenerName())
      ?? (optionen.direktChat ? nachricht.text.trim() : null)
    if (!text) return
    nachrichtNr++ // macht noch laufende KI-Anfragen ungültig
    zuletztAktiv = Date.now()
    letzterKumpel = nachricht.absender
    letzteSprache = spracheFuer(nachricht)
    // Mit Claude als Kopf versteht Claude alles selbst; die festen Befehle nur, wenn ausdrücklich gewünscht
    const befehl = kopf && !optionen.claude?.schnellweg ? null : erkenneBefehl(text)
    if (!befehl) {
      void frageKi(text, nachricht, nachrichtNr)
      return
    }
    behandle(befehl, nachricht)
  }

  let nachrichtNr = 0
  let kiZuletztGemeldet = 0
  /** Sätze, die der Schnellweg nicht kennt, versteht die KI (wenn eingerichtet). */
  const frageKi = async (text: string, nachricht: Nachricht, nr: number) => {
    if (kopf) return frageClaude(kopf, text, nachricht, nr)
    const t = texte(spracheFuer(nachricht))
    if (!optionen.ki) return antworte(bot, nachricht, t.verstehNicht)
    const start = Date.now()
    const denkt = setTimeout(() => { if (nr === nachrichtNr) antworte(bot, nachricht, t.moment) }, KI_DENKPAUSE_MS)
    const lage = {
      kumpel: nachricht.absender,
      inventar: beschreibeInventar(bot),
      gegenstaende: gegenstaendeAlsIds(bot),
      persoenlichkeit: optionen.persoenlichkeit ?? 'Freundlich, hilfsbereit, antwortet kurz.',
    }
    const ergebnis = await verstehe(text, lage, optionen.ki, dingAufloeser(bot))
    clearTimeout(denkt)
    optionen.protokoll?.(`KI: „${text}“ → ${JSON.stringify(ergebnis)} nach ${Date.now() - start} ms`)
    if (nr !== nachrichtNr) return // inzwischen kam eine neuere Nachricht
    switch (ergebnis.art) {
      case 'befehl':
        return behandle(ergebnis.befehl, nachricht)
      case 'sagen':
        return antworte(bot, nachricht, ergebnis.text)
      case 'fehler':
        if (ergebnis.grund === 'nichtErreichbar' && Date.now() - kiZuletztGemeldet > KI_MELDEN_HOECHSTENS_MS) {
          kiZuletztGemeldet = Date.now()
          return antworte(bot, nachricht, t.kiWeg)
        }
        return antworte(bot, nachricht, t.verstehNicht)
    }
  }

  /** Chat mit Claude: Claude antwortet und steuert seinen Körper. Danach bekommt er das Ergebnis seiner Aktionen
   *  zurück und darf nachbessern, höchstens `claude.runden` Mal pro Chatnachricht. */
  const frageClaude = async (claude: ClaudeKopf, text: string, nachricht: Nachricht, nr: number,
    erste?: () => Promise<ClaudeAntwort>) => {
    const t = texte(spracheFuer(nachricht))
    if (!erste && /^(vergiss (alles|das gespräch)|neues gespräch|forget everything|new chat)$/i.test(text.trim())) {
      claude.vergiss()
      return antworte(bot, nachricht, spracheFuer(nachricht) === 'en' ? 'Okay, fresh start!' : 'Okay, alles vergessen!')
    }
    const runden = optionen.claude?.runden ?? 3
    let anfrage = erste ?? ((): Promise<ClaudeAntwort> => claude.frage(text,
      { name: bot.username, absender: nachricht.absender, privat: nachricht.privat, welt: weltFuerClaude(nachricht.absender) }, dingAufloeser(bot)))
    for (let runde = 0; ; runde++) {
      const start = Date.now()
      const denkt = runde === 0 && !erste ? setTimeout(() => { if (nr === nachrichtNr) antworte(bot, nachricht, t.moment) }, KI_DENKPAUSE_MS * 2) : undefined
      const ergebnis = await anfrage()
      clearTimeout(denkt)
      optionen.protokoll?.(`Claude (Runde ${runde}): „${text}“ → ${JSON.stringify(ergebnis)} nach ${Date.now() - start} ms`)
      if (ergebnis.art === 'fehler') {
        if (Date.now() - kiZuletztGemeldet > KI_MELDEN_HOECHSTENS_MS) {
          kiZuletztGemeldet = Date.now()
          console.error('Claude-Fehler:', ergebnis.detail)
          antworte(bot, nachricht, t.kiWeg)
        }
        return
      }
      for (const zeile of ergebnis.sagen) antworte(bot, nachricht, zeile)
      if (nr !== nachrichtNr) return // inzwischen kam eine neuere Nachricht: nur reden, nichts mehr tun
      if (!ergebnis.befehle.length && !ergebnis.hinweise.length) return
      const schritte = ergebnis.befehle.length ? await fuehreFolgeAus(ergebnis.befehle, nachricht) : []
      if (!schritte || nr !== nachrichtNr) return
      optionen.protokoll?.(`Claude-Aktionen: ${JSON.stringify(schritte)}`)
      if (!brauchtRueckmeldung(schritte, ergebnis.hinweise)) return
      if (runde >= runden) { // keine Runde mehr: was es zu berichten gibt, direkt sagen
        for (const meldung of schritte.flatMap(s => s.meldungen)) antworte(bot, nachricht, meldung)
        return
      }
      const welt = weltFuerClaude(nachricht.absender)
      anfrage = () => claude.berichte(schritte, ergebnis.hinweise, welt, dingAufloeser(bot))
    }
  }

  /** Was Claude über seinen Körper und die Umgebung erfährt. */
  const weltFuerClaude = (absender: string) => {
    const p = bot.entity.position
    const runde = (v: { x: number; y: number; z: number }) => ({ x: Math.round(v.x), y: Math.round(v.y), z: Math.round(v.z) })
    const umgebung = Object.values(bot.entities)
      .filter(e => e !== bot.entity && e.type !== 'object' && e.type !== 'orb' && e.position.distanceTo(p) < 24)
      .sort((a, b) => a.position.distanceTo(p) - b.position.distanceTo(p)).slice(0, 10)
      .map(e => `${e.username ?? e.name} (${e.type}) ${e.position.distanceTo(p).toFixed(1)} blocks away`)
    const spieler = bot.players[absender]?.entity
    return {
      position: runde(p), facing: himmelsrichtung(bot.entity.yaw), health: `${Math.round(bot.health)}/20`, food: `${bot.food}/20`,
      dimension: bot.game.dimension, time: bot.time.isDay ? 'day' : 'night',
      standingOn: bot.blockAt(p.offset(0, -1, 0))?.name, inFrontOfFeet: bot.blockAt(p.floored().offset(Math.round(-Math.sin(bot.entity.yaw)), 0, Math.round(-Math.cos(bot.entity.yaw))))?.name,
      holding: bot.heldItem?.name ?? 'nothing', inventory: gegenstaendeAlsIds(bot) || 'empty',
      nametag: eigenerName(), operator: opStufe() >= 2 ? `yes, level ${opStufe()} (admin: commands work)` : 'no (normal player, commands fail)',
      selfDefence: verteidigung.an ? 'on' : 'off', currentTask: laufendeAufgabe ? 'busy' : vorhaben ? vorhaben.beschreibe() : 'idle',
      following: folgtKumpel ?? 'nobody', longTermGoal: langzeitZiel || 'none yet',
      speaker: spieler ? { position: runde(spieler.position), distance: Number(spieler.position.distanceTo(p).toFixed(1)) } : 'not in sight',
      nearby: umgebung,
    }
  }

  /** Verteilt einen erkannten Befehl (vom Schnellweg oder von der KI). */
  const behandle = (befehl: Befehl, nachricht: Nachricht) => {
    switch (befehl.art) {
      case 'bauen': // unterbricht nichts, Bernard kann es noch nicht; mit Claude als Kopf fragt er ihn
        if (kopf) return void frageKi(nachricht.text, nachricht, nachrichtNr)
        return antworte(bot, nachricht, texte(spracheFuer(nachricht)).bauenNochNicht)
      case 'status': // unterbricht nichts
        return antworte(bot, nachricht, vorhaben ? vorhaben.beschreibe() : 'Ich hab gerade nichts vor.')
      case 'weiter':
        if (!vorhaben) return antworte(bot, nachricht, 'Ich hab gerade nichts vor.')
        brichAb()
        antworte(bot, nachricht, `Okay, ich mach weiter bis ${bisZu(vorhaben.zielstufe)}.`)
        return vorhaben.setzeFort()
      case 'vergessen':
        if (!vorhaben) return antworte(bot, nachricht, 'Ich hab gerade nichts vor.')
        antworte(bot, nachricht, 'Okay, ich vergesse das Vorhaben.')
        return vorhaben.beende('vergessen')
      case 'verteidigen':
        verteidigung.an = befehl.an
        if (!befehl.an) verteidigung.stopp()
        return bestaetige(bot, nachricht, spracheFuer(nachricht) === 'en'
          ? (befehl.an ? 'Self-defence on.' : 'Okay, I won\'t fight.') : (befehl.an ? 'Selbstverteidigung an.' : 'Okay, ich kämpfe nicht.'))
      case 'stopp':
        folgtKumpel = null
        brichAb()
        bot.clearControlStates()
        vorhaben?.pausiere()
        return bestaetige(bot, nachricht, vorhaben ? 'Okay, ich bleib hier, bis du „mach weiter“ sagst.' : texte(spracheFuer(nachricht)).stopp)
      case 'vorhaben':
        return starteVorhaben(befehl.zielstufe, nachricht)
      case 'ziel':
        langzeitZiel = befehl.text
        if (optionen.zielDatei) writeFileSync(optionen.zielDatei, langzeitZiel + '\n')
        return bestaetige(bot, nachricht, langzeitZiel ? `Neues Ziel: ${langzeitZiel}` : 'Okay, kein Ziel mehr.')
      default: {
        brichAb() // ein neuer Befehl ersetzt den laufenden
        vorhaben?.unterbrich() // und das Vorhaben wartet darunter
        const aufgabe: Abbruch = { abgebrochen: false }
        laufendeAufgabe = aufgabe
        void fuehreAus(befehl, nachricht, aufgabe)?.finally(() => {
          if (laufendeAufgabe !== aufgabe || aufgabe.abgebrochen) return // ein neuerer Befehl hat übernommen
          laufendeAufgabe = null
          vorhaben?.nachBefehl()
        })
      }
    }
  }

  bot.on('chat', (absender, text) => verarbeite({ absender, text, privat: false }))
  bot.on('whisper', (absender, text) => verarbeite({ absender, text, privat: true }))
  // ---------- Ereignisse an Claude: Geschenke, Leerlauf ----------

  /** Der Kumpel, um den es gerade geht: dem er folgt, sonst der nächste, der online ist. */
  const kumpelInDerNaehe = (): string | null => {
    if (folgtKumpel && bot.players[folgtKumpel]) return folgtKumpel
    const da = optionen.kumpel.map(k => Object.values(bot.players).find(p => p.username.toLowerCase() === k.toLowerCase())).filter(p => p?.entity)
    da.sort((a, b) => a!.entity!.position.distanceTo(bot.entity.position) - b!.entity!.position.distanceTo(bot.entity.position))
    return da[0]?.username ?? null
  }

  const ereignisAnClaude = (text: string) => {
    const kumpel = kumpelInDerNaehe()
    if (!kopf || !kumpel) return
    const nachricht: Nachricht = { absender: kumpel, text: '', privat: false, fluestern: optionen.fluestern }
    zuletztAktiv = Date.now()
    void frageClaude(kopf, text, nachricht, nachrichtNr, () => kopf.ereignis(text, weltFuerClaude(kumpel), dingAufloeser(bot)))
  }

  // Items, die ein Kumpel in seiner Nähe fallen lässt: hinlaufen und aufheben; danach Claude Bescheid geben
  let geschenke: string[] = []
  let geschenkMeldung: ReturnType<typeof setTimeout> | undefined
  bot.on('itemDrop', (item) => {
    if (!kopf || laufendeAufgabe && !folgtKumpel) return
    const nah = optionen.kumpel.some(k => {
      const e = bot.players[k]?.entity
      return e && e.position.distanceTo(item.position) < 5
    })
    if (!nah || item.position.distanceTo(bot.entity.position) > 12) return
    setTimeout(() => { // Geworfenes kann man erst nach 2 s aufheben
      if (!bot.entities[item.id]) return
      bot.pathfinder.setGoal(new goals.GoalNear(item.position.x, item.position.y, item.position.z, 0.5))
      setTimeout(() => folgeWieder(), 4000)
    }, 2100)
  })
  bot.on('playerCollect', (sammler, item) => {
    if (sammler !== bot.entity || !kopf) return
    const ding = (item as unknown as { getDroppedItem?: () => { name: string; count: number } | null }).getDroppedItem?.()
    if (!ding) return
    geschenke.push(`${ding.count}× ${ding.name}`)
    clearTimeout(geschenkMeldung)
    geschenkMeldung = setTimeout(() => { // mehrere Items zusammenfassen
      const liste = geschenke.join(', ')
      geschenke = []
      const kumpel = kumpelInDerNaehe()
      if (kumpel && bot.players[kumpel]?.entity && bot.players[kumpel]!.entity!.position.distanceTo(bot.entity.position) < 8) {
        ereignisAnClaude(`[event] ${kumpel} dropped items for you and you picked them up: ${liste}`)
      }
    }, 1500)
  })

  // Nicht nur rumstehen: Spieler anschauen, ein bisschen herumlaufen, im Leerlauf zum langfristigen Ziel
  let zuletztAktiv = Date.now()
  let ruhePunkt = bot.entity?.position?.clone()
  let naechsterSchlender = Date.now() + 20_000
  let leerlaufGefragt = 0
  const leerlaufMs = (optionen.claude?.leerlauf_minuten ?? 5) * 60_000
  setInterval(() => {
    if (!bot.entity) return
    if (laufendeAufgabe || folgtKumpel || vorhaben) { zuletztAktiv = Date.now(); ruhePunkt = bot.entity.position.clone(); return }
    if (bot.pathfinder.isMoving()) return // schlendert gerade, der Ruhepunkt bleibt
    const naechster = bot.nearestEntity(e => e.type === 'player' && e.position.distanceTo(bot.entity.position) < 12)
    if (naechster) void bot.lookAt(naechster.position.offset(0, naechster.height * 0.9, 0))
    if (Date.now() > naechsterSchlender && ruhePunkt) {
      naechsterSchlender = Date.now() + 25_000 + Math.random() * 35_000
      const ziel = ruhePunkt.offset((Math.random() - 0.5) * 10, 0, (Math.random() - 0.5) * 10)
      bot.pathfinder.setGoal(new goals.GoalNear(ziel.x, ziel.y, ziel.z, 1))
    }
    if (kopf && leerlaufMs > 0 && Date.now() - zuletztAktiv > leerlaufMs && Date.now() - leerlaufGefragt > leerlaufMs && kumpelInDerNaehe()) {
      leerlaufGefragt = Date.now()
      ereignisAnClaude(langzeitZiel
        ? `[idle] You have had nothing to do for ${Math.round((Date.now() - zuletztAktiv) / 60000)} minutes. Your long-term goal: ${langzeitZiel}. Take the next small step (actions), or say nothing.`
        : '[idle] You have had nothing to do for a while and no long-term goal. Pick a small, useful goal near your friend (set_goal) and start, or say nothing.')
    }
  }, 4000)

  bot.on('death', () => {
    brichAb()
    if (vorhaben) return vorhaben.nachTod(inventarVorDemTod()) // respawnt von selbst und macht weiter
    if (optionen.fluestern) { if (letzterKumpel) bot.whisper(letzterKumpel, texte(letzteSprache).gestorben) }
    else bot.chat(texte(letzteSprache).gestorben)
  })
  return bot
}

async function sammleUndMelde(bot: Bot, material: Material, menge: number, aufgabe: Abbruch,
  nachricht: Nachricht, sprache: Sprache, protokoll?: (text: string) => void) {
  const t = texte(sprache)
  let ergebnis: Sammelergebnis
  try {
    ergebnis = await sammle(bot, material, menge, aufgabe, protokoll)
  } catch (fehler) {
    protokoll?.(`Sammeln fehlgeschlagen: ${fehler instanceof Error ? fehler.stack : fehler}`)
    if (!aufgabe.abgebrochen) antworte(bot, nachricht, t.schief('sammeln'))
    return
  }
  if (aufgabe.abgebrochen || ergebnis.art === 'abgebrochen') return
  if (ergebnis.art === 'werkzeugFehlt') return antworte(bot, nachricht, t.brauchtWerkzeug(mehrzahl(material, sprache), ergebnis.werkzeug))

  // Zurück zum Kumpel, dann melden
  const kumpel = bot.players[nachricht.absender]?.entity
  if (kumpel) {
    await bot.pathfinder.goto(new goals.GoalNear(kumpel.position.x, kumpel.position.y, kumpel.position.z, 2)).catch(() => {})
  }
  if (aufgabe.abgebrochen) return
  if (ergebnis.art === 'fertig') antworte(bot, nachricht, t.fertigGesammelt(mitMenge(material, ergebnis.anzahl, sprache)))
  else antworte(bot, nachricht, t.nichtsMehrDa(kein(material, sprache), mitMenge(material, ergebnis.anzahl, sprache)))
}

function gegenstaendeAlsIds(bot: Bot) {
  const summen = new Map<string, number>()
  for (const item of bot.inventory.items()) summen.set(item.name, (summen.get(item.name) ?? 0) + item.count)
  return [...summen].map(([name, anzahl]) => `${name} ×${anzahl}`).join(', ')
}

/** Legt den Laufbericht eines Vorhabens an: eine Datei mit einem JSON-Eintrag pro Zeile. */
function starteLaufbericht(bot: Bot, zielstufe: number, optionen: BernardOptionen) {
  const ordner = optionen.laufberichtOrdner
  if (!ordner) return undefined
  mkdirSync(ordner, { recursive: true })
  const datei = join(ordner, `laufbericht-${new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')}-stufe${zielstufe}.jsonl`)
  optionen.protokoll?.(`Laufbericht: ${datei}`)
  const laufbericht = erstelleLaufbericht(eintrag => appendFileSync(datei, JSON.stringify(eintrag) + '\n'),
    () => ({ spielzeit: Number(bot.time.age), echtzeit: new Date() }))
  laufbericht.start(zielstufe, inventarVon(bot))
  return laufbericht
}

/** Zurück zum Kumpel, z. B. bevor Bernard meldet, dass er fertig ist. */
async function zurueckZu(bot: Bot, kumpel: string, aufgabe: Abbruch) {
  const ziel = bot.players[kumpel]?.entity
  if (!ziel) return
  await bot.pathfinder.goto(new goals.GoalNear(ziel.position.x, ziel.position.y, ziel.position.z, 2)).catch(() => halteAn(bot, aufgabe))
}

function meldeFehler(bot: Bot, nachricht: Nachricht, aufgabe: Abbruch, wobei: Wobei, t: Texte, fehler: unknown,
  protokoll?: (text: string) => void) {
  protokoll?.(`${wobei} fehlgeschlagen: ${fehler instanceof Error ? fehler.stack : fehler}`)
  if (aufgabe.abgebrochen) return
  // Claude bekommt den echten Grund mit, damit er nachbessern kann; im Chat bleibt es bei der kurzen Meldung
  const grund = nachricht.bericht && fehler instanceof Error ? ` (${fehler.message.slice(0, 200)})` : ''
  antworte(bot, nachricht, t.schief(wobei) + grund)
}

function keinSichtkontakt(bot: Bot, nachricht: Nachricht, t: Texte) {
  antworte(bot, nachricht, t.keinSichtkontakt(nachricht.absender))
}

function sagSetzen(bot: Bot, nachricht: Nachricht, ergebnis: Setzergebnis, block: string | undefined, sprache: Sprache) {
  const en = sprache === 'en'
  switch (ergebnis.art) {
    case 'keinBlock': return antworte(bot, nachricht, en ? `I have no ${block ?? 'blocks'} to place.` : `Ich hab kein ${block ?? 'Block'} zum Setzen.`)
    case 'besetzt': return antworte(bot, nachricht, en ? 'Something is already there.' : 'Da ist schon was.')
    case 'keinHalt': return antworte(bot, nachricht, en ? 'Nothing to attach the block to.' : 'Da hält der Block nicht.')
    case 'verboten': return antworte(bot, nachricht, ergebnis.grund)
  }
}

/** Eine Bestätigung, die entfällt, wenn Claude schon selbst etwas gesagt hat. */
function bestaetige(bot: Bot, nachricht: Nachricht, text: string) {
  if (!nachricht.stumm) antworte(bot, nachricht, text)
}

function antworte(bot: Bot, nachricht: Nachricht, text: string) {
  if (nachricht.bericht) nachricht.bericht.push(text)
  else if (nachricht.privat || nachricht.fluestern) bot.whisper(nachricht.absender, text)
  else bot.chat(text)
}
