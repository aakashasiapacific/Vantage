"""Reads what each source publishes about its own videos. Writes one list per source into out/. Downloads no video."""
import concurrent.futures as cf, html, json, os, re, sys, time, urllib.parse
from net import fetch, text, js
OUT = 'out'; os.makedirs(OUT, exist_ok=True)

def save(name, rows): json.dump(rows, open(f'{OUT}/{name}.json', 'w'), ensure_ascii=False, indent=0); print(f'{name}: {len(rows)}', flush=True)

def binarycores():
    """Stock phone videos with a direct download each. Pages carry schema.org data for every clip."""
    sets, rows, n = {}, [], 1
    while n < 20:
        p = text('https://binarycores.com/wallpapers/' + (f'page/{n}/' if n > 1 else '') + '?bc_format=live'); new = [u for u in dict.fromkeys(re.findall(r'https://binarycores\.com/wallpapers/[a-z0-9-]*[a-z0-9]-stock-wallpapers/', p)) if u not in sets]
        if not new: break
        for u in new: sets[u] = 1
        n += 1
    for u in sets:
        p = text(u); name = ''; got = 0
        for s in re.findall(r'<script[^>]*application/ld\+json[^>]*>(.*?)</script>', p, re.S):
            try: d = json.loads(s)
            except ValueError: continue
            todo = [d]
            while todo:
                x = todo.pop()
                if isinstance(x, list): todo += x
                elif isinstance(x, dict):
                    if x.get('@type') == 'ImageGallery': name = name or x.get('name', '')
                    if x.get('@type') == 'VideoObject' and x.get('contentUrl'):
                        t = re.match(r'PT(?:(\d+)M)?([\d.]+)S', x.get('duration', '')); got += 1
                        rows.append({'url': x['contentUrl'], 'pv': x.get('thumbnailUrl'), 'title': html.unescape(x.get('name', '')), 'desc': html.unescape(x.get('description', '')), 'w': x.get('width'), 'h': x.get('height'), 's': (int(t[1] or 0)*60 + float(t[2])) if t else 0, 'date': x.get('uploadDate', '')[:10], 'page': u})
                    todo += [v for v in x.values() if isinstance(v, (dict, list))]
        if not got:   # older pages carry no data block, only the download links
            for m in re.finditer(r'https://binarycores\.com/[^"\'\s<>]+?\.(?:mp4|webm|mov)', p):
                if any(r['url'] == m[0] for r in rows): continue
                near = re.sub(r'<[^>]+>', ' ', html.unescape(p[max(0, m.start()-1500):m.end()+1500])); d = re.search(r'(\d{3,4})\s*[×x]\s*(\d{3,4})', near); t = re.search(r'([\d.]+)\s*s(?:ec|\b)', near); im = re.findall(r'https://binarycores\.com/[^"\'\s<>]+?(?:poster|preview)[^"\'\s<>]*?\.(?:webp|jpg|png)', p[max(0, m.start()-2500):m.end()+500]); got += 1
                rows.append({'url': m[0], 'pv': im[-1] if im else None, 'title': '', 'desc': '', 'w': int(d[1]) if d else None, 'h': int(d[2]) if d else None, 's': float(t[1]) if t else 0, 'date': '', 'page': u})
            if not got: i = p.lower().find('live wallpaper', 20000); print('    no links;', len(p), re.sub(r'\s+', ' ', p[i-200:i+500]) if i > 0 else '')
        for r in rows[-got:] if got else []: r['set'] = html.unescape(name)
        print(' ', got, u, name)
    seen, uniq = set(), []
    for r in rows:
        if r['url'] not in seen: seen.add(r['url']); uniq.append(r)
    save('binarycores', uniq)

def apple():
    a = js('https://raw.githubusercontent.com/theothernt/AerialViews/main/app/src/main/res/raw/tvos27.json') or js('https://raw.githubusercontent.com/theothernt/AerialViews/master/app/src/main/res/raw/tvos27.json') or {'assets': []}
    b = js('https://raw.githubusercontent.com/dmn001/apple_tv_screensaver_downloader/master/entries.json') or js('https://raw.githubusercontent.com/dmn001/apple_tv_screensaver_downloader/main/entries.json') or {'assets': []}
    rows = {}
    for src, l in (('tvos13', b), ('tvos27', a)):
        for x in l['assets']:
            r = rows.setdefault(x['id'], {'id': x['id'], 'lists': []}); r['lists'].append(src); r['title'] = x.get('accessibilityLabel') or r.get('title', '')
            for k in ('timeOfDay', 'scene', 'previewImage', 'shotID', 'localizedNameKey'):
                if x.get(k): r[k] = x[k]
            for k in ('url-1080-H264', 'url-1080-SDR', 'url-4K-SDR'):
                if x.get(k): r.setdefault(k, []); r[k] += [] if x[k] in r[k] else [x[k]]
    save('apple', list(rows.values()))

def phwalls():
    i = js('https://raw.githubusercontent.com/fenggit/phwalls-wallpapers/main/catalog/index.json') or js('https://raw.githubusercontent.com/fenggit/phwalls-wallpapers/master/catalog/index.json')
    save('phwalls', [c for c in i['collections'] if c['mediaType'] == 'dynamic'])

def djangoplicity(name, base):
    first = js(base + '/videos/d2d/') or {}; per = len(first.get('Collections', [])); total = first.get('Count', 0); rows = []
    def take(d):
        for c in d.get('Collections', []):
            for a in c.get('Assets', []):
                v = [r for r in a.get('Resources', []) if r.get('MediaType') == 'Video']; im = [r for r in a.get('Resources', []) if r.get('MediaType') == 'Image']
                if v: rows.append({'id': c['ID'], 'title': c.get('Title'), 'credit': c.get('Credit'), 'date': (c.get('PublicationDate') or '')[:10], 'cat': (c.get('Subject') or {}).get('Category'), 'sub': (c.get('Subject') or {}).get('Name'), 'page': c.get('ReferenceURL'), 'rights': c.get('Rights'), 'desc': re.sub('<[^>]+>', '', c.get('Description') or '')[:400], 'v': [[r.get('ResourceType'), r.get('URL'), r.get('FileSize'), r.get('Dimensions')] for r in v], 'im': [[r.get('URL'), r.get('Dimensions')] for r in im]})
    take(first)
    for n in range(2, (total + per - 1)//max(1, per) + 1): take(js(f'{base}/videos/d2d/?page={n}') or {})
    save(name, rows)

def commons():
    """Openly licensed videos on Wikimedia Commons, 2.7K or wider, or tall ones 1080 px or wider."""
    A = 'https://commons.wikimedia.org/w/api.php?format=json&action=query&generator=search&gsrnamespace=6&gsrlimit=50&prop=videoinfo&viprop=url|size|mime|extmetadata|derivatives&viextmetadatafilter=LicenseShortName|Artist|Credit|ImageDescription|Categories|DateTimeOriginal&viurlwidth=640&gsrsearch='
    words = 'timelapse|time-lapse|aurora borealis|milky way|night sky stars|sunset|sunrise|clouds|fog mountains|waterfall|river stream|lake|ocean waves|sea waves beach|underwater|coral reef fish|jellyfish|whale|dolphin|snow falling|rain window|rain|forest|leaves wind|autumn|flowers|grass|desert dunes|canyon|volcano lava|lava flow|fire flames|candle|smoke|ink water|bubbles|bokeh|city night|traffic night|skyline night|street night|neon|drone aerial|aerial coast|mountain|alps|iceberg|glacier|nebula|galaxy|moon|sun solar|earth from space|international space station|jupiter|mars|mist|lightning storm|campfire|butterfly|birds flock|horses|tram window|train window|fireworks|lanterns|koi fish|aquarium|macro|slow motion water|water drops'.split('|')
    rows, lost = {}, []
    for w in words:
        for q in (f'filetype:video filew:>2700 {w}', f'filetype:video filew:>1070 fileh:>1900 {w}'):
            s, h, b, u = fetch(A + urllib.parse.quote(q), tries=2); d = json.loads(b) if s == 200 else {}
            if s != 200 or 'error' in d: lost.append(q); print('  commons', s, (d.get('error') or {}).get('code'), h.get('retry-after'), q, flush=True); time.sleep(20); continue
            for x in ((d.get('query') or {}).get('pages') or {}).values():
                v = (x.get('videoinfo') or [{}])[0]; m = v.get('extmetadata') or {}; g = lambda k: re.sub('<[^>]+>', '', html.unescape((m.get(k) or {}).get('value') or '')).strip()
                if x['title'] in rows or not v.get('url'): continue
                rows[x['title']] = {'title': x['title'][5:], 'url': v['url'], 'w': v.get('width'), 'h': v.get('height'), 's': v.get('duration'), 'z': v.get('size'), 'mime': v.get('mime'), 'lic': g('LicenseShortName'), 'by': g('Artist')[:120], 'credit': g('Credit')[:200], 'desc': g('ImageDescription')[:300], 'cats': g('Categories')[:600], 'date': g('DateTimeOriginal')[:20], 'pv': v.get('thumburl'), 'page': v.get('descriptionurl'), 'q': w, 'd': [[k.get('src'), k.get('width'), k.get('height'), k.get('bandwidth'), k.get('type')] for k in v.get('derivatives') or [] if (k.get('height') or 0) >= 1080]}
        save('commons', list(rows.values()))

def archive():
    """Internet Archive: collections of phones' own live wallpapers, each file with a direct address."""
    rows = {}
    for q in ('"live wallpaper"', '"live wallpapers"', '"video wallpaper"', '"stock wallpapers"', '"samsung wallpapers"', '"iphone live wallpaper"', '"pixel live wallpaper"', '"dynamic wallpaper"', '"oneplus wallpapers"', '"xiaomi wallpapers"'):
        d = js('https://archive.org/advancedsearch.php?q=' + urllib.parse.quote(f'title:({q})') + '&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=licenseurl&fl[]=item_size&rows=200&output=json') or {}
        for x in (d.get('response') or {}).get('docs', []): rows.setdefault(x['identifier'], dict(x, q=q))
    print(len(rows), 'items', flush=True); out = []
    for i, x in rows.items():
        d = js('https://archive.org/metadata/' + i) or {}; v = [{'n': f['name'], 'z': int(f.get('size') or 0), 'w': int(f.get('width') or 0), 'h': int(f.get('height') or 0), 's': f.get('length')} for f in d.get('files', []) if re.search(r'\.(mp4|mov|webm|mkv)$', f['name'], re.I) and f.get('source') == 'original']
        if v: out.append(dict(x, files=v)); print(i, '|', x.get('title'), '|', x.get('creator'), '|', x.get('licenseurl'), '|', len(v), 'videos', max((min(f['w'], f['h']), max(f['w'], f['h'])) for f in v), flush=True)
    save('archive', out)

def nasa():
    rows = {}
    for q in 'earth from space night timelapse|aurora space station|earth views 4k|ISS timelapse|solar dynamics observatory 4k|jupiter juno|nebula flythrough|galaxy zoom|ocean currents perpetual ocean|hurricane from space|moon 4k|mars flyover|milky way|sun ultra hd|city lights at night from space|eclipse'.split('|'):
        d = js('https://images-api.nasa.gov/search?media_type=video&page_size=100&q=' + urllib.parse.quote(q)) or {}
        for x in (d.get('collection') or {}).get('items', []):
            i = x['data'][0]; rows.setdefault(i['nasa_id'], {'id': i['nasa_id'], 'title': i.get('title'), 'date': i.get('date_created', '')[:10], 'center': i.get('center'), 'desc': (i.get('description') or '')[:300], 'files': x['href'], 'pv': next((l['href'] for l in x.get('links') or [] if l['href'].endswith('.jpg')), None), 'q': q})
    save('nasa', list(rows.values()))

JOBS = {'archive': archive, 'binarycores': binarycores, 'apple': apple, 'phwalls': phwalls, 'eso': lambda: djangoplicity('eso', 'https://www.eso.org/public'), 'esawebb': lambda: djangoplicity('esawebb', 'https://esawebb.org'), 'noirlab': lambda: djangoplicity('noirlab', 'https://noirlab.edu/public'), 'commons': commons, 'nasa': nasa}
with cf.ThreadPoolExecutor(8) as ex:
    fs = {ex.submit(JOBS[k]): k for k in (sys.argv[1:] or JOBS)}
    for f in cf.as_completed(fs):
        try: f.result()
        except Exception as e: print('!!', fs[f], type(e).__name__, e)
