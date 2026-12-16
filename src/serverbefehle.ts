// Serverbefehle („/time set day“): Was Claude als Operator (Admin) ausführen darf, und wie die Antwort des Servers
// zurückkommt. Hat er keine Rechte, antwortet der Server einfach mit einer Fehlermeldung, die Claude dann liest.
import type { Bot } from 'mineflayer'

/** Befehle, die Claude nie ausführt, auch nicht als Admin: Server stoppen, Leute sperren, Rechte vergeben … */
const GESPERRT = new Set(['stop', 'restart', 'reload', 'ban', 'ban-ip', 'pardon', 'pardon-ip', 'op', 'deop', 'whitelist',
  'kick', 'save-off', 'debug', 'jfr', 'perf', 'transfer', 'lp', 'luckperms', 'pex', 'permissions', 'plugman', 'rl',
  'stopsound', 'publish', 'setidletimeout'])
/** Befehle, die anderen schaden können: nicht mit @a oder einem ungefilterten @e. */
const SCHAEDLICH = new Set(['kill', 'clear', 'damage', 'effect', 'gamemode', 'tp', 'teleport', 'spreadplayers', 'ride', 'item'])

export type Pruefung = { ok: true; befehl: string } | { ok: false; grund: string }

/** Prüft einen Serverbefehl und bringt ihn in Form (ohne führenden Schrägstrich). */
export function pruefeServerbefehl(text: string): Pruefung {
  const befehl = text.trim().replace(/^\/+/, '').replace(/\s+/g, ' ')
  if (!befehl) return { ok: false, grund: 'leerer Befehl' }
  if (befehl.length > 256) return { ok: false, grund: 'zu lang' }
  // Bei /execute zählt, was hinter „run“ steht, auch verschachtelt
  const teile = befehl.split(/ run /)
  for (const teil of teile) {
    const wort = teil.split(' ')[0].toLowerCase().replace(/^(minecraft|bukkit|paper|spigot):/, '')
    if (GESPERRT.has(wort)) return { ok: false, grund: `/${wort} ist gesperrt` }
    if (SCHAEDLICH.has(wort) && (/@a\b/.test(teil) || /@e(?!\[[^\]]*type=(?!player))/.test(teil))) {
      return { ok: false, grund: `/${wort} mit @a oder @e ohne Typ trifft alle` }
    }
  }
  return { ok: true, befehl }
}

/** Schickt den Befehl und sammelt die Antworten des Servers (Systemnachrichten) für kurze Zeit. */
export function fuehreServerbefehlAus(bot: Bot, befehl: string, warteMs = 1500): Promise<string[]> {
  return new Promise(fertig => {
    const antworten: string[] = []
    const hoere = (text: string, position: string) => {
      if (position === 'system' || position === 'game_info') antworten.push(text)
    }
    bot.on('messagestr', hoere)
    bot.chat('/' + befehl)
    setTimeout(() => {
      bot.off('messagestr', hoere)
      fertig(antworten.slice(0, 6).map(a => a.slice(0, 200)))
    }, warteMs)
  })
}

/** OP-Stufe des Bots (0 = normaler Spieler, 2+ = darf Befehle wie /give, /tp, /time). Der Server meldet sie als Entity-Status 24–28. */
export function beobachteOpStufe(bot: Bot): () => number {
  let stufe = 0
  bot._client.on('entity_status', (paket: { entityId: number; entityStatus: number }) => {
    if (bot.entity && paket.entityId === bot.entity.id && paket.entityStatus >= 24 && paket.entityStatus <= 28) {
      stufe = paket.entityStatus - 24
    }
  })
  return () => stufe
}
