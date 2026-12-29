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
    rows = {}; s, h, b, u = fetch('https://svs.gsfc.nasa.gov/api/search/?search=4k&limit=5'); print('svs', s, u, b[:300])
    for q in 'ultra hd|4k earth|4k sun|solar flare|prominence|coronal loops|sunspot|aurora|ocean currents|perpetual ocean|sea surface temperature|black marble|city lights|earth at night|earth rotating|blue marble|clouds simulation|hurricane|aerosols|dust|lightning|sea ice|moon phase|moon rotation|lunar flyover|apollo|earthrise|eclipse|black hole|neutron star|pulsar|supernova|galaxy|nebula|star field|milky way|comet|asteroid bennu|mars|jupiter|saturn|venus|exoplanet|magnetosphere|solar wind|phytoplankton|gulf stream|water vapor|carbon dioxide|chlorophyll|snow|fire'.split('|'):
        try: d = js('https://svs.gsfc.nasa.gov/api/search/?limit=60&search=' + urllib.parse.quote(q)) or {}
        except ValueError: print('not JSON for', q); continue
        for x in d.get('results', []): rows.setdefault(x['id'], {'id': x['id'], 'title': x['title'], 'date': (x.get('release_date') or '')[:10], 'type': x.get('result_type'), 'q': q})
    print(len(rows), 'pages'); out = []
    for i, x in rows.items():
        try: d = js(f'https://svs.gsfc.nasa.gov/api/{i}') or {}
        except ValueError: continue
        v = []; todo = [d.get('main_video')] + (d.get('media_groups') or [])
        while todo:
            m = todo.pop()
            if isinstance(m, list): todo += m
            elif isinstance(m, dict):
                if str(m.get('media_type', '')).lower() == 'movie' and (m.get('width') or 0) >= 1080: v.append([m['url'], m['width'], m.get('height'), (m.get('alt_text') or '')[:160]])
                todo += [z for z in m.values() if isinstance(z, (dict, list))]
        v = [z for z in v if z[1] >= 3200 or z[2] and z[2] > z[1]*1.4]
        if v: x.update(v=v, page=d.get('url') or f'https://svs.gsfc.nasa.gov/{i}', desc=re.sub('<[^>]+>', '', d.get('description') or '')[:300], credit=[[c.get('role'), [p.get('name') for p in c.get('people') or []]] for c in d.get('credits') or []][:4], pv=(d.get('main_image') or {}).get('url')); out.append(x)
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
