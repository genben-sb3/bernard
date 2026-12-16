import nbt from '/home/ben/MinecraftBernard/node_modules/prismarine-nbt/nbt.js'
import { writeFileSync } from 'node:fs'
const daten = nbt.comp({ servers: nbt.list(nbt.comp([{ ip: nbt.string('localhost:25569'), name: nbt.string('Bernard'), acceptTextures: nbt.byte(1) }, { ip: nbt.string('localhost:25568'), name: nbt.string('Testwelt'), acceptTextures: nbt.byte(1) }])) })
writeFileSync('/home/ben/.cache/bernard-kamera/spiel/servers.dat', nbt.writeUncompressed(daten, 'big'))
console.log('servers.dat geschrieben')
