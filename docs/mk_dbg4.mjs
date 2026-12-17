// mk_dbg4.mjs — variante do loader dbg SEM proxy (controle do experimento T38)
import fs from 'fs';
const B = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/docs/_tmp/';
let s = fs.readFileSync(B + 'cdp_loader_dbg3.mjs', 'utf8');
s = s.split("'/proxy/' + encodeURIComponent(context.url)").join('context.url');
s = s.split("return '/proxy/' + encodeURIComponent(abs);").join('return abs;');
s = s.split("window.__dbg.push('load ' + context.type);").join("if (window.__dbg.length < 8) window.__dbg.push('load ' + context.type);");
fs.writeFileSync(B + 'cdp_loader_dbg4.mjs', s);
console.log('dbg4 escrito');