"""Small, polite web client: one request at a time per host, with a pause between them. Certificates are always checked."""
import json, os, ssl, time, urllib.error, urllib.parse, urllib.request
HERE = os.path.dirname(os.path.abspath(__file__))
AGENT = 'VantageCatalog/1.0 (open source wallpaper list; checks links only)'
PAUSE = {'raw.githubusercontent.com': .1, 'media.githubusercontent.com': .1, 'drive.google.com': .4, 'drive.usercontent.google.com': .3, 'sourceforge.net': 1, 'binarycores.com': 1.5, 'sylvan.apple.com': .3, 'commons.wikimedia.org': .3, 'upload.wikimedia.org': 1.0}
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
            if method == 'HEAD' and e.code in (403, 404, 405) and 'Range' not in h:      # some servers answer this wrongly for a file that is there: ask for its first byte instead
                c, k, b, u = fetch(url, 'GET', {**(headers or {}), 'Range': 'bytes=0-0'}, 1, tries, timeout)
                if c in (200, 206): return 200, {**k, 'content-length': k.get('content-range', '').rpartition('/')[2] or k.get('content-length', '0'), 'accept-ranges': 'bytes' if c == 206 else ''}, b'', u
            return e.code, dict((k.lower(), v) for k, v in e.headers.items()), b'', url
        except Exception as e:
            if n + 1 == tries: return 0, {}, str(e).encode(), url
            time.sleep(3*(n+1))

def text(url): s, h, b, u = fetch(url); return b.decode('utf-8', 'replace') if s == 200 else ''
def best(url):
    """The sharpest version behind a streaming playlist, or the address itself for a plain file. Returns (address, bits per second or 0)."""
    if '.m3u8' not in url: return url, 0
    t = text(url).splitlines(); r = []
    for a, b in zip(t, t[1:]):
        if a.startswith('#EXT-X-STREAM-INF') and 'RESOLUTION=' in a: w, h = a.split('RESOLUTION=')[1].split(',')[0].split('x'); r.append((int(w)*int(h), int(a.split('AVERAGE-BANDWIDTH=')[-1].split(',')[0]), urllib.parse.urljoin(url, b)))
    return (max(r)[2], max(r)[1]) if r else (url, 0)
def js(url): t = text(url); return json.loads(t) if t else None
