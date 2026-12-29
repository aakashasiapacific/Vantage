"""Small, polite web client: one request at a time per host, with a pause between them. Certificates are always checked."""
import json, os, ssl, time, urllib.error, urllib.parse, urllib.request
HERE = os.path.dirname(os.path.abspath(__file__))
AGENT = 'VantageCatalog/1.0 (open source wallpaper list; checks links only)'
PAUSE = {'binarycores.com': 1.5, 'sylvan.apple.com': .3, 'commons.wikimedia.org': .5, 'upload.wikimedia.org': 1.0}
_last = {}
_plain = ssl.create_default_context()
_apple = ssl.create_default_context(); _apple.load_verify_locations(os.path.join(HERE, 'apple_root_ca.pem'))   # Apple's own root, for Apple's video server only

def context(url): return _apple if urllib.parse.urlsplit(url).hostname == 'sylvan.apple.com' else _plain

def fetch(url, method='GET', headers=None, limit=None, tries=3, timeout=40):
    """Returns (status, headers, body, final url). Network trouble is retried; a clear answer from the server is not."""
    host = urllib.parse.urlsplit(url).hostname; h = {'User-Agent': AGENT}; h.update(headers or {})
    for n in range(tries):
        wait = _last.get(host, 0) + PAUSE.get(host, .5) - time.time()
        if wait > 0: time.sleep(wait)
        _last[host] = time.time()
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=h, method=method), timeout=timeout, context=context(url)) as r:
                return r.status, dict((k.lower(), v) for k, v in r.headers.items()), r.read(limit) if method != 'HEAD' else b'', r.geturl()
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 502, 503, 504) and n + 1 < tries: time.sleep(min(60, float(e.headers.get('Retry-After') or 5*(n+1)))); continue
            return e.code, dict((k.lower(), v) for k, v in e.headers.items()), b'', url
        except Exception as e:
            if n + 1 == tries: return 0, {}, str(e).encode(), url
            time.sleep(3*(n+1))

def text(url): s, h, b, u = fetch(url); return b.decode('utf-8', 'replace') if s == 200 else ''
def js(url): t = text(url); return json.loads(t) if t else None
