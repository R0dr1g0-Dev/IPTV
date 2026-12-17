// edits_serve2.mjs — proxy do serve.py em streaming (chunked), não buffer completo (T38)
import fs from 'fs';
const P = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/webapp/serve.py';
let s = fs.readFileSync(P, 'utf8');
const ok = [];
function rep(a, b) { const t = s.includes(a); s = s.replace(a, b); ok.push(t); }

rep(`            try:
                with urllib.request.urlopen(req, timeout=30) as r:
                    corpo = r.read()
                    ctype = r.headers.get('Content-Type') or 'text/plain; charset=utf-8'
                self.send_response(200)
                self.send_header('Content-Type', ctype)
                self.send_header('Access-Control-Allow-Origin', '*')
                self.send_header('Cache-Control', 'no-store')
                self.end_headers()
                self.wfile.write(corpo)`,
`            try:
                with urllib.request.urlopen(req, timeout=30) as r:
                    ctype = r.headers.get('Content-Type') or 'text/plain; charset=utf-8'
                    self.send_response(200)
                    self.send_header('Content-Type', ctype)
                    self.send_header('Access-Control-Allow-Origin', '*')
                    self.send_header('Cache-Control', 'no-store')
                    self.end_headers()
                    # streaming em pedaços: o mp2t ao vivo é infinito
                    while True:
                        chunk = r.read(64 * 1024)
                        if not chunk:
                            break
                        self.wfile.write(chunk)
                        self.wfile.flush()`,);

fs.writeFileSync(P, s);
console.log('serve ok =', ok.join(','));