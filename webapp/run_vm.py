"""Romi Play webapp fora do App Engine: mesmo main.py + estático do disco.

Uso (VM):  python3 run_vm.py 80
O wrapper WSGI serve os arquivos da pasta e manda /api/* para o main.app
(o proxy), igual aos handlers do app.yaml no App Engine.
"""
import mimetypes
import os
import sys
from socketserver import ThreadingMixIn
from wsgiref.simple_server import WSGIServer, make_server

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import main  # noqa: E402  (o proxy WSGI do App Engine)


class ThreadingWSGIServer(ThreadingMixIn, WSGIServer):
    daemon_threads = True


def app(environ, start_response):
    path = environ.get('PATH_INFO') or '/'
    if path == '/api' or path.startswith('/api/'):
        return main.app(environ, start_response)
    if path.endswith('/'):
        path += 'index.html'
    f = os.path.normpath(os.path.join(HERE, path.lstrip('/').replace('/', os.sep)))
    if f == HERE or not f.startswith(HERE + os.sep):
        start_response('403 FORBIDDEN', [('Content-Type', 'text/plain; charset=utf-8')])
        return [b'403']
    if os.path.isfile(f):
        ctype = mimetypes.guess_type(f)[0] or 'application/octet-stream'
        with open(f, 'rb') as fh:
            dados = fh.read()
        start_response('200 OK', [('Content-Type', ctype), ('Cache-Control', 'no-cache')])
        return [dados]
    start_response('404 NOT FOUND', [('Content-Type', 'text/plain; charset=utf-8')])
    return [b'404']


if __name__ == '__main__':
    porta = int(sys.argv[1]) if len(sys.argv) > 1 else 80
    print('romiplay webapp em http://0.0.0.0:%d' % porta)
    sys.stdout.flush()
    make_server('0.0.0.0', porta, app, ThreadingWSGIServer).serve_forever()