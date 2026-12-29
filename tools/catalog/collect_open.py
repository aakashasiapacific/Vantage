"""More openly licensed videos: Dareful (CC BY 4.0) and NASA (public domain). Writes one list per source into out/. Downloads no video."""
import html, json, os, re, sys, urllib.parse
from net import fetch, text, js
OUT = 'out'; os.makedirs(OUT, exist_ok=True)
def save(name, rows): json.dump(rows, open(f'{OUT}/{name}.json', 'w'), ensure_ascii=False, indent=0); print(f'{name}: {len(rows)}', flush=True)

def dareful():
    print(text('https://dareful.com/robots.txt')[:600]); pages, todo = [], ['https://dareful.com/wp-sitemap.xml', 'https://dareful.com/sitemap_index.xml']
    while todo:
        for u in re.findall(r'<loc>\s*([^<\s]+)', text(todo.pop(0))): (todo if u.endswith('.xml') else pages).append(u)
    pages = [u for u in dict.fromkeys(pages) if re.fullmatch(r'https://(www\.)?dareful\.com/[a-z0-9-]+/', u)]; print(len(pages), 'pages', pages[:4]); rows = []
    for u in pages:
        p = text(u); m = re.search(r'https://stream\.mux\.com/([A-Za-z0-9]+)\.m3u8', p)
        if not m: continue
        t = html.unescape((re.search(r'<h1[^>]*>(.*?)</h1>', p, re.S) or re.search(r'<title>(.*?)</title>', p, re.S) or ['', ''])[1]); tx = re.sub(r'\s+', ' ', re.sub(r'<[^>]+>', ' ', p)); pl = text(m[0]); r = [(int(a), int(b), int(c)) for c, a, b in re.findall(r'BANDWIDTH=(\d+)[^\n]*?RESOLUTION=(\d+)x(\d+)', pl)]
        rows.append({'title': re.sub('<[^>]+>', '', t).strip(), 'page': u, 'url': m[0], 'max': max(r) if r else None, 'n': len(r), 'cc': 'Creative Commons Attribution 4.0' in tx, 'size': (re.search(r'\d{3,4}\s*[x×]\s*\d{3,4}', tx) or [''])[0], 'im': (re.search(r'property="og:image" content="([^"]+)', p) or ['', ''])[1], 'cats': re.findall(r'rel="tag">([^<]+)', p)[:12]})
        if len(rows) == 1: print(pl[:1500]); q = re.findall(r'^https?://\S+|^\S+\.m3u8\S*', pl, re.M); print(text(urllib.parse.urljoin(m[0], q[0]))[:900] if q else '')
        if len(rows) % 20 == 0: print(len(rows), rows[-1]['title'], rows[-1]['max'], flush=True)
    save('dareful', rows)

def svs():
    """NASA's Scientific Visualization Studio, on its new pages. Public domain unless a page says otherwise."""
    B = 'https://science.nasa.gov/svs/'; link = lambda p: [u.split('#')[0].split('?')[0].rstrip('/') + '/' for u in re.findall(r'https://science\.nasa\.gov/svs/[a-z0-9-]+(?:/[a-z0-9-]+)*/?', p)]; seen, pages, tops = set(), {}, ['galleries/', 'svs-search/', 'visualizations-for-museums-and-planetariums/', 'nasa-hyperwall/', 'svs-search/?search=4k']
    todo = [B + t for t in tops]; print(fetch(B)[0]); import time; t0 = time.time(); out = []
    while todo and time.time()-t0 < 33*60 and len(seen) < 1500:
        u = todo.pop(0)
        if u in seen: continue
        seen.add(u); p = text(u); mv = [html.unescape(m) for m in re.findall(r'https?://[^"\'\s<>\\]+?\.(?:mp4|webm)', p)]; big = [m for m in dict.fromkeys(mv) if re.search(r'2160|3840|4k|uhd|1080x1920|1080x2|vertical|portrait', m, re.I)]
        t = html.unescape((re.search(r'<h1[^>]*>(.*?)</h1>', p, re.S) or ['', ''])[1]); t = re.sub(r'<[^>]+>|\s+', ' ', t).strip()
        if big: out.append({'id': u.rstrip('/').split('/')[-1], 'title': t, 'page': u, 'v': big, 'date': (re.search(r'"datePublished":"(\d{4}-\d\d-\d\d)', p) or ['', ''])[1], 'desc': html.unescape((re.search(r'property="og:description" content="([^"]*)', p) or ['', ''])[1])[:300]})
        n = [x for x in link(p) if x not in seen]; g = 'galler' in u or 'search' in u or u.count('/') < 5; todo = (list(dict.fromkeys(n)) + todo) if g else todo + list(dict.fromkeys(n))
        if len(seen) <= 6 or len(seen) % 50 == 0: print(len(seen), len(todo), len(out), u, len(p), len(mv), mv[:2], flush=True)
    save('svs', out)

def nasa4k():
    rows = {}
    for q in '4K earth views|4K ISS|ultra high definition earth|earth from orbit 4k|aurora 4k|night earth 4k|ISS flyover|expedition time-lapse|astronaut photography time lapse|4k video space station|sunrise from space|crew earth observations|earth limb|cupola|moon flyover 4k|artemis moon earth|orion moon flyby|lunar surface|saturn v|deep field|sun 4k|SDO 4k|solar activity|perseverance|ingenuity|bennu'.split('|'):
        for n in (1, 2):
            d = js(f'https://images-api.nasa.gov/search?media_type=video&page_size=100&page={n}&q=' + urllib.parse.quote(q)) or {}
            for x in (d.get('collection') or {}).get('items', []): i = x['data'][0]; rows.setdefault(i['nasa_id'], {'id': i['nasa_id'], 'title': i.get('title'), 'date': i.get('date_created', '')[:10], 'center': i.get('center'), 'desc': (i.get('description') or '')[:300], 'by': i.get('secondary_creator') or i.get('photographer'), 'files': x['href'], 'q': q})
    want = re.compile(r'4k|uhd|ultra|earth view|time.?lapse|timelapse|aurora|flyover|fly.?over|earth from|night|earth rise|earthrise|moon|lunar|sunrise|orbit', re.I); no = re.compile(r'this week|what.s up|science live|space to ground|broadcast|briefing|conference|interview|podcast|minute|trailer|KSC-|launch|preps|highlights|animation|media reel|b-?roll|training|test|arrival|hispan|coverage|news', re.I); out = []
    for x in rows.values():
        if not want.search(x['title'] or '') or no.search(x['title'] or ''): continue
        f = js(x['files'].replace('http://', 'https://').replace(' ', '%20')) or []; v = [u.replace('http://', 'https://').replace(' ', '%20') for u in f if u.endswith('.mp4')]; x['v'] = [u for u in v if '~orig' in u] or v[:1]; out.append(x)
    save('nasa4k', out)
for k in sys.argv[1:]:
    try: {'dareful': dareful, 'svs': svs, 'nasa4k': nasa4k}[k]()
    except Exception as e: print('!!', k, type(e).__name__, e)
