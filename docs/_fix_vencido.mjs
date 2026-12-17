import fs from 'node:fs';
const p = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/TelaLoginSplash.kt';
let s = fs.readFileSync(p, 'utf8');
// bug: \$expiracao escapado mostra "$expiracao" literal na tela de login
const a = 'Plano vencido em \\$expiracao';
const b = 'Plano vencido em ${expiracao}';
if (s.includes(a)) { s = s.replace(a, b); fs.writeFileSync(p, s); console.log('fix ok'); }
else console.log('nao achou o padrao');
console.log((s.match(/Plano vencido em.*/) || ['?'])[0]);