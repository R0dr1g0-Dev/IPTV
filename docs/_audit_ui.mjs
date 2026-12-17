// _audit_ui.mjs — raio-X de UI: emojis soltos, gradientes genéricos, texto cinza
// (contraste em preto), sombras/elevations, tamanhos de ícone ad-hoc.
import fs from 'node:fs';
import path from 'node:path';
const jt = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/';
const todos = [];
(function walk(d) { for (const e of fs.readdirSync(d, { withFileTypes: true })) { const f = path.join(d, e.name); if (e.isDirectory()) walk(f); else if (e.name.endsWith('.kt')) todos.push(f); } })(jt);
const EMOJI = /[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}\u{2190}-\u{21FF}\u{2B00}-\u{2BFF}]/u;
const res = { emoji: [], grad: [], sombra: [], cinza: [], elev: [] };
for (const f of todos) {
  const lines = fs.readFileSync(f, 'utf8').split('\n');
  lines.forEach((L, i) => {
    const n = path.basename(f) + ':' + (i + 1);
    if (EMOJI.test(L) && !/^\s*(\/\/|\*)/.test(L)) res.emoji.push(n + ' :: ' + L.trim().slice(0, 90));
    if (/Brush\.(linear|vertical|radix|horizontal)Gradient/.test(L)) res.grad.push(n + ' :: ' + L.trim().slice(0, 80));
    if (/\.shadow\(|shadowElevation/.test(L)) res.sombra.push(n + ' :: ' + L.trim().slice(0, 80));
    if (/elevation\s*=/.test(L)) res.elev.push(n + ' :: ' + L.trim().slice(0, 80));
    if (/(TextoSuave|CinzaTexto|Cor6|Gray|Grey)[^)]*alpha = 0\.(3|35|4|45|5)\d*f?\)/.test(L) || /alpha = 0\.(3|35|4|45|5)\d*f?\).*Texto/.test(L)) res.cinza.push(n + ' :: ' + L.trim().slice(0, 90));
  });
}
for (const k of Object.keys(res)) {
  console.log('== ' + k + ' (' + res[k].length + ')');
  res[k].slice(0, 26).forEach((l) => console.log('   ' + l));
}