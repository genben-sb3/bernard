// Startet Bernard mit der Konfiguration aus config/bernard.json und der Persönlichkeit aus config/persoenlichkeit.md.
// Ohne Abschnitt "ki" versteht Bernard nur die festen Befehle.
import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { starteBernard, type BernardOptionen } from './bernard'

const datei = (name: string) => new URL(`../config/${name}`, import.meta.url)
const optionen: BernardOptionen = JSON.parse(readFileSync(datei('bernard.json'), 'utf8'))
if (existsSync(datei('persoenlichkeit.md'))) optionen.persoenlichkeit = readFileSync(datei('persoenlichkeit.md'), 'utf8').trim()
// Wissen für Claude: jede Datei in config/wissen/ (Anleitungen, Fakten), hinten an die Systemanweisung
if (existsSync(datei('wissen'))) {
  optionen.wissen = readdirSync(datei('wissen')).filter(n => n.endsWith('.md')).sort()
    .map(n => readFileSync(new URL(`wissen/${n}`, datei('')), 'utf8').trim()).join('\n\n')
}
// Gedächtnis und langfristiges Ziel überleben Neustarts
optionen.sitzungsDatei ??= fileURLToPath(datei('claude-sitzung.json'))
optionen.zielDatei ??= fileURLToPath(datei('claude-ziel.txt'))
// API-Schlüssel (z. B. für Groq) nie in die Datei schreiben, sondern als Umgebungsvariable setzen
if (optionen.ki && process.env.BERNARD_KI_KEY) optionen.ki.apiKey = process.env.BERNARD_KI_KEY
optionen.protokoll ??= process.env.BERNARD_PROTOKOLL ? text => console.log(text) : undefined
// Laufberichte landen neben der Konfiguration, wenn dort nichts anderes steht
optionen.laufberichtOrdner ??= fileURLToPath(datei('laufberichte'))

const bot = starteBernard(optionen)
bot.once('spawn', () => console.log(`${optionen.name} ist da. Kumpel: ${optionen.kumpel.join(', ')}. ` +
  (optionen.claude ? `Kopf: Claude (${optionen.claude.modell ?? 'sonnet'}) über dein Claude-Konto.`
    : optionen.ki ? `KI: ${optionen.ki.modell} unter ${optionen.ki.url}` : 'Ohne KI.')))
bot.on('kicked', grund => console.error('Rausgeworfen:', grund))
bot.on('error', fehler => console.error('Fehler:', fehler.message))
