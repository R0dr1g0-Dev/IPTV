// mk_t38i.mjs — this.stats fora de escopo no loaderProxy → stats locais (T38)
import fs from 'fs';
const P = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/webapp/js/app.js';
let s = fs.readFileSync(P, 'utf8');
const ok = [];
function rep(a, b) { const t = s.includes(a); s = s.replace(a, b); ok.push(t); }

rep(`          this.stats = mkStats();
          callbacks.onSuccess({ url: context.url, data: dados, response: { url: alvo }, stats: this.stats }, this.stats, context, null);`,
`          var st = mkStats();
          callbacks.onSuccess({ url: context.url, data: dados, response: { url: alvo }, stats: st }, st, context, null);`);

rep(`        .catch(function (err) {
          this.stats = mkStats();
          callbacks.onError({ type: 'networkError', details: 'loaderError', error: err, context: context }, this.stats, context, null);
        });`,
`        .catch(function (err) {
          var st = mkStats();
          callbacks.onError({ type: 'networkError', details: 'loaderError', error: err, context: context }, st, context, null);
        });`);

fs.writeFileSync(P, s);
console.log(ok.map((x, i) => 'rep' + i + '=' + x).join(','));