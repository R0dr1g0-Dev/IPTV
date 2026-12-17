import fs from 'node:fs';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';
const p = proj + 'app/src/main/java/com/romeu/meuappiptv/data/DramaflixModels.kt';
let s = fs.readFileSync(p, 'utf8');
const antes = s;
// CRLF-aware: apaga linhas de anotação penduradas (sem função depois)
s = s.replace(/@[^\r\n]*\r\n[ \t]*\r\n(?=[ \t]*(?:\/\/|@))/g, '');   // anotação + branco + comentário/anotação
s = s.replace(/@[^\r\n]*\r\n(?=[ \t]*\r\n\})/g, '');                  // anotação + branco + fim da interface
if (s !== antes) { fs.writeFileSync(p, s); console.log('pendurados removidos'); }
else console.log('nada alterado');
// conferência final: nenhuma anotação seguida de branco+} ou branco+comentário
const bad = [...s.matchAll(/@(?:Query|Insert|Update|Delete)[^\r\n]*\r\n[ \t]*\r\n/g)];
console.log('pendurados restantes:', bad.length);