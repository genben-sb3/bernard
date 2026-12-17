// Setzt die Wyvern-Zitadelle (plugins/WorldEdit/schematics/wyvern.schem) per WorldEdit über das Nether-Dach, mit einem Bot als OP.
// Aufruf: [PASTE_NAME=Claude] npx tsx sim/kastell-einfuegen.ts [--test]   (live nur mit einem KI-Bot-Namen, sonst wirft Grim ihn raus)
// Vorher in CoreProtect worldedit: false setzen, sonst reicht der Speicher nicht.
import mineflayer from 'mineflayer'
import { execSync } from 'node:child_process'
const test = process.argv.includes('--test')
const warte = (ms: number) => new Promise(res => setTimeout(res, ms))
const rc = (c: string) => execSync(`node betrieb/rcon.mjs ${test ? '--test' : ''} '${c}'`).toString()
const N = process.env.PASTE_NAME ?? 'Tester'
const [X, Y, Z] = [-205, 140, -156]
const bot = mineflayer.createBot({ host: 'localhost', port: test ? 25568 : 25569, version: '26.1', username: process.env.PASTE_NAME ?? 'Tester', checkTimeoutInterval: 600000 })
bot.on('messagestr', (m, pos) => { if (pos === 'system' && !/joined|Skins|ViaVersion|Dorfzeitung/.test(m)) console.log('»', m.slice(0, 160)) })
await new Promise<void>(res => bot.once('spawn', () => res()))
await warte(1500)
rc(`op ${N}`); rc(`gamemode creative ${N}`)
rc(`execute in minecraft:the_nether run forceload add ${X} ${Z}`)
rc(`execute in minecraft:the_nether run setblock ${X} ${Y - 1} ${Z} barrier`)
rc(`execute in minecraft:the_nether run tp ${N} ${X + 0.5} ${Y} ${Z + 0.5}`); await warte(5000)
for (const c of ['//schem load wyvern.schem', '//paste -a']) { bot.chat(c); await warte(c.includes('paste') ? 150000 : 8000) }
rc(`execute in minecraft:the_nether run setblock ${X} ${Y - 1} ${Z} air`)
rc(`execute in minecraft:the_nether run forceload remove ${X} ${Z}`)
if (!process.env.PASTE_OP_BLEIBT) rc(`deop ${N}`); rc(`gamemode survival ${N}`); rc(`execute in minecraft:overworld run tp ${N} -31.5 64 16.5`)
bot.quit(); process.exit(0)
