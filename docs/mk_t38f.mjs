// mk_t38f.mjs — fallback hls→mpegts com âncora certa (→) + guard de abort no proxy (T38)
import fs from 'fs';
const W = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/webapp/';
const ok = [];

let a = fs.readFileSync(W + 'js/app.js', 'utf8');
const t = a.includes(`          // tentando o .m3u8 → cai na URL crua
          try { hlsAtual.destroy(); } catch (e) {}
          hlsAtual = null;
          tocarFonteNativo(fallback);`);
a = a.replace(`          // tentando o .m3u8 → cai na URL crua
          try { hlsAtual.destroy(); } catch (e) {}
          hlsAtual = null;
          tocarFonteNativo(fallback);`,
`          // .m3u8 falhou (segmentos 404 no painel?) — cai no TS cru via mpegts.js
          try { hlsAtual.destroy(); } catch (e) {}
          hlsAtual = null;
          if (window.mpegts) tocarMpegts(fallback);
          else tocarFonteNativo(fallback);`);
ok.push(['js fallback', t]);
fs.writeFileSync(W + 'js/app.js', a);

let p = fs.readFileSync(W + 'serve.py', 'utf8');
const t2 = p.includes(`                    while True:
                        chunk = r.read(64 * 1024)
                        if not chunk:
                            break
                        self.wfile.write(chunk)
                        self.wfile.flush()`);
p = p.replace(`                    while True:
                        chunk = r.read(64 * 1024)
                        if not chunk:
                            break
                        self.wfile.write(chunk)
                        self.wfile.flush()`,
`                    try:
                        while True:
                            chunk = r.read(64 * 1024)
                            if not chunk:
                                break
                            self.wfile.write(chunk)
                            self.wfile.flush()
                    except OSError:
                        pass  # cliente desistiu do stream (abortado) — normal`);
ok.push(['serve abort', t2]);
fs.writeFileSync(W + 'serve.py', p);
console.log(ok.map(x => x[0] + '=' + x[1]).join(' | '));