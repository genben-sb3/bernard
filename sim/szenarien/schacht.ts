// Szenario (Bernard-Ticket 014): Bernard steckt in einem Schacht, aus dem er nicht herauskommt, und soll Holz holen.
// Er darf nicht endlos denselben Stamm ansteuern, sondern muss melden, dass er nichts findet.
import { type Szenario } from '../szenario'
import { warte } from '../testspieler'

const BODEN = -60
const SCHACHT = { x: -2, z: 0, tiefe: 3 } // bis auf das Grundgestein: Wände aus Erde, oben Gras
const BAEUME: Array<[number, number]> = [[3, 0], [-2, 5], [-7, -1]] // nah genug, dass die Suche sie findet

export const schacht: Szenario = {
  name: 'schacht',
  beschreibung:
    'Bernard steht in einem 1×1-Schacht, 3 Blöcke tief, aus dem er nicht herauskommt. Auf „hol 3 Holz“ ' +
    'versucht er jeden Baum höchstens kurz und sagt dann Bescheid, statt endlos denselben Stamm anzusteuern.',
  spieler: ['Ben'],
  kumpel: ['Ben'],
  aufbau: [
    ...BAEUME.map(([x, z]) => `place feature minecraft:oak ${x} ${BODEN} ${z}`),
    `fill ${SCHACHT.x} ${BODEN - SCHACHT.tiefe} ${SCHACHT.z} ${SCHACHT.x} ${BODEN - 1} ${SCHACHT.z} air`,
  ],
  start: { Bernard: [SCHACHT.x, SCHACHT.z], Ben: [6, 6], Beobachter: [0, 2] },

  async ablauf({ beobachter: b, spieler }) {
    const vonBernard = (seit: number) => b.chatSeit(seit).filter(c => c.von === 'Bernard')
    await warte(2000) // in den Schacht fallen lassen
    const pos = b.position('Bernard')
    b.pruefe('Bernard steht unten im Schacht', !!pos && pos.y <= BODEN - SCHACHT.tiefe + 0.5, JSON.stringify(pos))

    b.setzePhase('Holz holen')
    const beginn = b.jetzt
    spieler.Ben.sage('Bernard, hol 3 Holz')
    let antwort
    for (let t = 0; t < 90000 && !antwort; t += 500) {
      antwort = vonBernard(beginn).find(c => /finde|kein/i.test(c.text))
      if (!antwort) await warte(500)
    }
    b.pruefe('Bernard meldet in 90 s, dass er kein Holz findet', !!antwort,
      antwort ? `„${antwort.text}“ nach ${((antwort.t - beginn) / 1000).toFixed(0)} s` : `Meldungen: ${vonBernard(beginn).map(c => `„${c.text}“`).join(' ') || '–'}`)
    const versuche = b.ereignisseSeit(beginn).filter(e => /Sammeln: nehme/.test(e.text)).length
    b.pruefe('Er steuert die Stämme nur wenige Male an (keine Schleife)', versuche <= 3 * BAEUME.length,
      `${versuche} Mal „Sammeln: nehme …“`)
  },
}
