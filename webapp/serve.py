#!/usr/bin/env python3
# serve.py — servidor estático + proxy CORS do Web App (T36).
#
# O painel M3U (bin2.painelr.top) NÃO envia Access-Control-Allow-Origin, então
# o fetch do navegador morre ("Failed to fetch"). Aqui:
#   http://host:porta/            → arquivos de webapp/
#   http://host:porta/proxy/<url> → busca <url> no servidor e devolve com CORS *
# (soxcl.top e zed7.top já tem CORS próprio; o proxy é rede de segurança.)
#
# Uso:  python serve.py [porta]   (padrão 8080)

import os
import re
import sys
import base64
import urllib.parse
import urllib.request
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer

ROOT = os.path.dirname(os.path.abspath(__file__))

# ================= T405 — Cifra dos tokens do proxy =================
# A senha vazava: no código, no base64 (decodificável) e no CORPO do M3U
# (cada stream é soxcl.top/<user>/<pass>/<id>). Agora:
#   • token = fluxo XOR com chave (mesma cifra em m3u.js / serve.py / api/proxy.js)
#   • o proxy reescreve os URLs dos CORPOS de texto (M3U/JSON/XML/m3u8) para
#     /proxy/<token> — o navegador nunca vê user/senha/origem em lugar nenhum.
CHAVE = 'x7Qm2Kp9Rt4Wz8Nc3Vb6Yh1Jd0Lf5Ags'

_tok_cache, _url_cache = {}, {}


def _xor(s):
    sb = s if isinstance(s, bytes) else s.encode('utf-8')
    kb = CHAVE.encode('utf-8')
    out = bytearray()
    for i, b in enumerate(sb):
        out.append(b ^ kb[i % len(kb)] ^ ((i * 31 + 7) & 0xFF))
    return bytes(out)


def cripto(u):
    t = _tok_cache.get(u)
    if t is None:
        t = base64.urlsafe_b64encode(_xor(u)).decode('ascii').rstrip('=')
        _tok_cache[u] = t
    return t


def descripto(tok):
    t = _url_cache.get(tok)
    if t is None:
        data = base64.urlsafe_b64decode(tok + '=' * (-len(tok) % 4))
        t = _xor(data).decode('utf-8')
        _url_cache[tok] = t
    return t


URL_RE = re.compile(r'https?://[^\s"\'<>\\]+')
MEDIA_EXT = re.compile(r'^(.+)\.(m3u8|ts|mp4|mkv|webm|m4v|mov)$')
PAINEL_HOSTS = ('bin2.painelr.top', 'soxcl.top', 'zed7.top', 'apishort.com')


def _tok_url(u):
    """URL → /proxy/<token>; extensão de mídia fica FORA do token (o cliente
    decide hls×nativo pelo sufixo: 'tok.mp4' → nativo, 'tok' → append .m3u8)."""
    m = MEDIA_EXT.match(u)
    if m:
        return '/proxy/' + cripto(m.group(1)) + '.' + m.group(2)
    return '/proxy/' + cripto(u)


class Handler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=ROOT, **kwargs)

    # Headers do alvo que o cliente precisa ver (Range/206 p/ seek em mp4;
    # Authorization p/ Firestore no login REST do T39; X-API-Key p/ APIShort
    # dos Dramas no T40)
    PASSAR = ('Content-Type', 'Content-Range', 'Content-Length', 'Accept-Ranges')

    def _req_proxy(self, body=None):
        cru = self.path[len('/proxy/'):]
        # T405: token cifrado; aceita também o %-encoding antigo e o sufixo
        # de extensão colado pelo cliente ('tok.m3u8' → descriptografa 'tok'
        # e devolve a extensão pro alvo — o painel serve .m3u8 por appending).
        if '%' in cru:
            alvo = urllib.parse.unquote(cru)
        else:
            m = MEDIA_EXT.match(cru)
            ext = ('.' + m.group(2)) if m else ''
            tok = m.group(1) if m else cru
            try:
                alvo = descripto(tok) + ext
                if not alvo.startswith('http'):
                    alvo = urllib.parse.unquote(cru)
            except Exception:
                alvo = urllib.parse.unquote(cru)
        headers = {'User-Agent': 'MeuAppIPTV-Web/0.1'}
        for h in ('Range', 'Authorization', 'Content-Type', 'X-API-Key', 'Accept'):
            v = self.headers.get(h)
            if v:
                headers[h] = v
        req = urllib.request.Request(alvo, headers=headers, data=body)
        try:
            resp = urllib.request.urlopen(req, timeout=60)
        except urllib.error.HTTPError as e:
            resp = e  # 4xx/5xx do alvo: repassa status e corpo pro cliente
        except Exception as e:  # RemoteDisconnected do painel → 502 amigável (sem traceback)
            try:
                self.send_response(502)
                self.send_header('Content-Type', 'text/plain; charset=utf-8')
                self.send_header('Access-Control-Allow-Origin', '*')
                self.end_headers()
                self.wfile.write(str(e).encode('utf-8'))
            except OSError:
                pass
            return
        try:
            with resp as r:
                status = r.status
                ctype = r.headers.get('Content-Type') or 'text/plain; charset=utf-8'
                host = (urllib.parse.urlsplit(alvo).netloc or '').lower()
                # T402: embed do YouTube pelo proxy — o HTML dele carrega /s/player/…
                # (raiz) que resolveria contra NÓS (404 → "writeEmbed is not
                # defined"); um <base> manda os relativos de volta pro youtube.com.
                # T405: html do YouTube NÃO é tokenizado (só o <base> injetado).
                corpo = None
                if 'youtube' in alvo and 'text/html' in ctype:
                    txt = r.read().decode('utf-8', 'replace')
                    # T405 — base = host do próprio embed (www ou nocookie) e
                    # <meta referrer> p/ o player nunca cair no Erro 153
                    # ("video player configuration error" = Referer ausente).
                    hostY = (urllib.parse.urlsplit(alvo).netloc or 'www.youtube.com')
                    injecao = ('<base href="https://' + hostY + '/">'
                               '<meta name="referrer" content="strict-origin-when-cross-origin">')
                    i = txt.lower().find('<head')
                    if i >= 0:
                        j = txt.find('>', i)
                        if j >= 0:
                            txt = txt[:j + 1] + injecao + txt[j + 1:]
                    corpo = txt.encode('utf-8')
                elif ('text' in ctype or 'json' in ctype or 'xml' in ctype
                        or 'mpegurl' in ctype
                        or (ctype == 'application/octet-stream' and host in PAINEL_HOSTS)):
                    # T405 — reescreve os URLs do corpo p/ /proxy/<token>: a senha
                    # some até do RESPONSE (playlist M3U, JSON TMDB/ESPN, XMLTV…).
                    txt = r.read().decode('utf-8', 'replace')
                    if 'mpegurl' in ctype:
                        linhas = []
                        for ln in txt.split('\n'):
                            s = ln.strip()
                            if s and not s.startswith('#'):
                                try:
                                    ln = _tok_url(urllib.parse.urljoin(alvo, s))
                                except ValueError:
                                    ln = _tok_url(s)
                            linhas.append(ln)
                        txt = '\n'.join(linhas)
                    else:
                        txt = URL_RE.sub(lambda m: _tok_url(m.group(0)), txt)
                    corpo = txt.encode('utf-8')
                self.send_response(status)
                self.send_header('Content-Type', ctype)
                for h in self.PASSAR[1:]:
                    if h == 'Content-Length' and corpo is not None:
                        continue  # T405 — corpo reescrito: length recalculado abaixo
                    v = r.headers.get(h)
                    if v:
                        self.send_header(h, v)
                if corpo is not None:
                    self.send_header('Content-Length', str(len(corpo)))
                self.send_header('Access-Control-Allow-Origin', '*')
                self.send_header('Cache-Control', 'no-store')
                self.end_headers()
                if corpo is not None:
                    try:
                        self.wfile.write(corpo)
                        self.wfile.flush()
                    except OSError:
                        pass
                    return  # html injetado — não há stream
                # streaming em pedaços: o mp2t ao vivo é infinito
                try:
                    while True:
                        chunk = r.read(64 * 1024)
                        if not chunk:
                            break
                        self.wfile.write(chunk)
                        self.wfile.flush()
                except OSError:
                    pass  # cliente desistiu do stream (abortado) — normal
        except Exception as e:  # noqa: BLE001 — proxy devolve o erro pro cliente
            self.send_response(502)
            self.send_header('Content-Type', 'text/plain; charset=utf-8')
            self.send_header('Access-Control-Allow-Origin', '*')
            self.end_headers()
            self.wfile.write(str(e).encode('utf-8'))

    def do_GET(self):
        if self.path.startswith('/proxy/'):
            self._req_proxy()
            return
        super().do_GET()

    def do_POST(self):  # login Firebase (identitytoolkit/firestore via proxy, T39)
        if self.path.startswith('/proxy/'):
            n = int(self.headers.get('Content-Length') or 0)
            self._req_proxy(self.rfile.read(n) if n else None)
            return
        super().do_POST()

    def do_PATCH(self):  # espelho de favoritos/histórico no Firestore (T40)
        if self.path.startswith('/proxy/'):
            n = int(self.headers.get('Content-Length') or 0)
            self._req_proxy(self.rfile.read(n) if n else None)
            return
        super().do_PATCH()

    def log_message(self, fmt, *args):
        pass  # mudo: só o importante aparece


if __name__ == '__main__':
    porta = int(sys.argv[1]) if len(sys.argv) > 1 else 8080
    print('MeuApp IPTV (web) -> http://localhost:%d  (Ctrl+C para parar)' % porta)
    ThreadingHTTPServer(('0.0.0.0', porta), Handler).serve_forever()