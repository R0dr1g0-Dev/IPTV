# main.py — proxy serverless do Web App no App Engine Standard (T423).
# Espelha api/proxy.js da Vercel: token CIFRADO (XOR T405), repassa
# method/corpo/Content-Type/Range/Authorization, retry com UA de browser em
# 503/403 e reescreve corpos de texto. Diferença: no m3u8 as linhas de
# sharkcdn.online saem como https://…singularcdn.net.br (cert válido do CDN)
# — o browser baixa os segmentos DIRECTO (IP residencial passa no sharkcdn).
import base64
import json
import re
import urllib.error
import urllib.request
from urllib.parse import parse_qs, urljoin, urlparse

CHAVE = 'x7Qm2Kp9Rt4Wz8Nc3Vb6Yh1Jd0Lf5Ags'
UA = 'MeuAppIPTV-Web/0.1'
UA_BROWSER = ('Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 '
              '(KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36')
MEDIA_EXT = re.compile(r'^(.+)\.(m3u8|ts|mp4|mkv|webm|m4v|mov)$', re.I)
URL_RE = re.compile(r'https?://[^\s"\'<>\\]+')
PAINEL_HOSTS = re.compile(r'bin2\.painelr\.top|soxcl\.top|zed7\.top|apishort\.com', re.I)


def _xor(s):
    kb = CHAVE.encode('utf8')
    sb = s.encode('utf8') if isinstance(s, str) else bytes(s)
    return bytes(sb[i] ^ kb[i % len(kb)] ^ ((i * 31 + 7) & 0xFF) for i in range(len(sb)))


def cripto(u):
    return base64.urlsafe_b64encode(_xor(u)).decode('ascii').rstrip('=')


def descripto(tok):
    tok = str(tok).replace('-', '+').replace('_', '/')
    pad = '=' * (-len(tok) % 4)
    return _xor(base64.b64decode(tok + pad)).decode('utf8')


def tok_url(u):
    m = MEDIA_EXT.match(u)
    if m:
        return '/api/proxy?u=' + cripto(m.group(1)) + '.' + m.group(2)
    return '/api/proxy?u=' + cripto(u)


def shark_https(u):
    """http(s)://x.sharkcdn.online/… → https://x.singularcdn.net.br/… (cert OK)."""
    p = urlparse(u)
    if p.netloc.lower().endswith('.sharkcdn.online'):
        host = p.netloc[:-len('.sharkcdn.online')] + '.singularcdn.net.br'
        out = u.replace(p.netloc, host, 1)
        if out.lower().startswith('http://'):
            out = 'https://' + out[7:]
        return out
    return u


def _fetch(alvo, method, body, headers):
    req = urllib.request.Request(alvo, data=body, method=method, headers=headers)
    return urllib.request.urlopen(req, timeout=60)


def _corpo_reescrito(txt, ctype, alvo):
    if re.search('mpegurl', ctype, re.I):
        linhas = []
        for ln in txt.split('\n'):
            s = ln.strip()
            if not s or s.startswith('#'):
                linhas.append(ln)
                continue
            try:
                absoluto = urljoin(alvo, s)
            except ValueError:
                absoluto = s
            # T423 — linha ABSOLUTA (http ok): em página https quem busca é o
            # service worker (isento de mixed content); tokenizar mandaria o
            # segmento pro proxy, que toma 503 do sharkcdn.
            linhas.append(absoluto)
        return '\n'.join(linhas)
    return URL_RE.sub(lambda m: tok_url(m.group(0)), txt)


def app(environ, start_response):
    qs = parse_qs(environ.get('QUERY_STRING', ''))
    alvo = (qs.get('u') or qs.get('url') or [''])[0]
    method = environ.get('REQUEST_METHOD', 'GET')
    headers = {'User-Agent': UA}
    base0 = [('Access-Control-Allow-Origin', '*'), ('Cache-Control', 'no-store')]
    for hk, pk in (('HTTP_RANGE', 'Range'), ('HTTP_X_API_KEY', 'X-API-Key'),
                   ('HTTP_AUTHORIZATION', 'Authorization'),
                   ('HTTP_ACCEPT', 'Accept')):
        if environ.get(hk):
            headers[pk] = environ[hk]
    if environ.get('CONTENT_TYPE'):  # WSGI: CONTENT_TYPE (não HTTP_CONTENT_TYPE)
        headers['Content-Type'] = environ['CONTENT_TYPE']
    body = None
    if method not in ('GET', 'HEAD'):
        try:
            n = int(environ.get('CONTENT_LENGTH') or 0)
            body = environ['wsgi.input'].read(n) if n > 0 else None
        except Exception:
            body = None
    if 'dbg' in qs:
        info = {'method': method, 'cl': environ.get('CONTENT_LENGTH'),
                'ct': headers.get('Content-Type'), 'blen': len(body or b''),
                'head': (body or b'')[:60].decode('utf8', 'replace')}
        start_response('200 OK', base0 + [('Content-Type', 'application/json')])
        return [json.dumps(info).encode()]
    if alvo and not alvo.lower().startswith(('http://', 'https://')):
        m = MEDIA_EXT.match(alvo)
        ext = '.' + m.group(2) if m else ''
        tok = m.group(1) if m else alvo
        try:
            dec = descripto(tok)
            if dec.lower().startswith(('http://', 'https://')):
                alvo = dec + ext
        except Exception:
            pass
    base = [('Access-Control-Allow-Origin', '*'), ('Cache-Control', 'no-store')]
    if not alvo.lower().startswith(('http://', 'https://')):
        start_response('400 BAD REQUEST', base + [('Content-Type', 'text/plain; charset=utf-8')])
        return [b'url ausente']
    try:
        try:
            r = _fetch(alvo, method, body, headers)
        except urllib.error.HTTPError as e:
            if e.code in (503, 403):
                h2 = dict(headers)
                h2['User-Agent'] = UA_BROWSER
                try:
                    r = _fetch(alvo, method, body, h2)
                except urllib.error.HTTPError as e2:
                    r = e2  # repassa o erro do alvo (503 do zed7 etc.), não 502
            else:
                r = e  # repassa status/corpo do alvo (400 do identitytoolkit etc.)
        ctype = (r.headers.get('content-type') or '')
        dados = r.read()
        saida = list(base)
        if ctype:
            saida.append(('Content-Type', ctype))
        for h in ('content-length', 'content-range'):
            if r.headers.get(h):
                saida.append((h.replace('-', '-').title().replace('Content-Length', 'Content-Length'), r.headers.get(h)))
        if re.search(r'youtube', alvo, re.I) and re.search(r'text/html', ctype, re.I):
            txt = dados.decode('utf8', 'replace')
            i = txt.lower().find('<head')
            if i >= 0:
                j = txt.find('>', i)
                if j >= 0:
                    txt = txt[:j + 1] + '<base href="https://www.youtube.com/">' + txt[j + 1:]
            dados = txt.encode('utf8')
            saida = [(k, v) for k, v in saida if k.lower() != 'content-length']
            saida.append(('Content-Length', str(len(dados))))
        elif re.search(r'text|json|xml|mpegurl', ctype, re.I) or (
                ctype == 'application/octet-stream' and PAINEL_HOSTS.search(alvo)):
            # T429 — base = URL FINAL do redirect (soxcl 302 → sharkcdn): senão
            # os segmentos relativos casam com o host errado e dão 404.
            txt = _corpo_reescrito(dados.decode('utf8', 'replace'), ctype, r.url or alvo)
            dados = txt.encode('utf8')
            saida = [(k, v) for k, v in saida if k.lower() != 'content-length']
            saida.append(('Content-Length', str(len(dados))))
        start_response('%d %s' % (r.status, r.reason or ''), saida)
        return [dados]
    except Exception as e:
        start_response('502 BAD GATEWAY', base + [('Content-Type', 'text/plain; charset=utf-8')])
        return [(str(e) or 'erro').encode('utf8')]