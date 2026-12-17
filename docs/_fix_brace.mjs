import fs from 'node:fs';
const p = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/data/DramaCatalogDb.kt';
let s = fs.readFileSync(p, 'utf8');
let n = 0;
// 1) fecha a interface DramaCatalogDao que ficou sem } (Lote C comeu a chave)
const a = /(suspend fun clear\(\)\r?\n\r?\n) *@Entity\(tableName = "drama_episodes"/;
if (s.match(a)) { s = s.replace(a, '$1@Entity(tableName = "drama_episodes"'); n++; }
else console.log('1: padrao nao achado');
// 2) essa única linha de @Entity é a única misalinhada (o resto do bloco já está certo)
if (s.includes('\n    @Entity(tableName = "drama_episodes"')) { s = s.replace('\n    @Entity(tableName = "drama_episodes"', '\n@Entity(tableName = "drama_episodes"'); n++; }
fs.writeFileSync(p, s);
console.log('correções aplicadas:', n);