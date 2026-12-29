"""Puts the catalogue together: python3 build.py LISTS OUT
LISTS holds what collect.py and check.py found; picks.json holds the open videos a person chose by eye.
Prints how many each source gave and why the others were left out."""
import collections, glob, json, os, re, sys, time, urllib.parse, zlib
HERE = os.path.dirname(os.path.abspath(__file__)); lists, out = sys.argv[1:3]
def read(n, d=None): p = os.path.join(lists, n); return json.load(open(p)) if os.path.exists(p) else d
drop = collections.defaultdict(list); items = []; prints = []
def slug(s): return re.sub(r'-+', '-', re.sub(r'[^a-z0-9]+', '-', s.lower())).strip('-')
def near(a, b): return sum(bin(int(x, 16) ^ int(y, 16)).count('1') for x, y in zip(a, b))/max(1, min(len(a), len(b)))
def hue(a, b):
    """How far apart two clips' colours are, so that one shape in five colours stays five wallpapers."""
    v = lambda t: [int(t[n*7+k:n*7+k+2], 16) for n in range(3) for k in (0, 2, 4)]; return sum(abs(x-y) for x, y in zip(v(a), v(b)))/9
def r2(x): return round(x, 2) if x else x
def moods(r, *more):
    m = list(more); l = r.get('luma', .4); v = r.get('move')
    if l < .24 and 'Bright' not in m: m.append('Dark')
    if l > .62 and 'Dark' not in m: m.append('Bright')
    if v is not None and 'Lively' not in m and 'Calm' not in m: m.append('Lively' if v > 22 else 'Calm') if v > 22 or v < 7 else None
    order = ['Dark', 'Bright', 'Calm', 'Lively', 'Nature', 'Space', 'Ocean', 'City', 'Abstract']; return ' '.join(x for x in order if x in m)
def bad(r):
    """Why a link can't be used, or nothing."""
    if not r: return 'not opened yet'
    if r.get('status') not in (200, 206): return f"dead link ({r.get('status')})"
    if r.get('w') and min(r['w'], r['h']) < 1080: return 'under 1080 px'
    if r.get('bad'): return "wouldn't play"
    if r.get('dead'): return "doesn't move"
    if r.get('hdr'): return 'HDR only'
    if r['codec'] not in ('h264', 'hevc', 'vp9', 'av1'): return 'a format phones can\'t play'
    if r.get('pix') and not r['pix'].startswith(('yuv420p', 'yuvj420p')): return 'a format phones can\'t play'
    if (r.get('cambi') or 0) > 9: return 'visible banding'

# ---- phone makers, linked at Binary Cores
BRAND = [('Samsung ', 'Samsung'), ('Apple iPhone', 'Apple'), ('OnePlus', 'OnePlus'), ('OPPO', 'OPPO'), ('ColorOS', 'OPPO'), ('Xiaomi', 'Xiaomi'), ('Google Pixel', 'Google'), ('HONOR', 'HONOR'), ('vivo', 'vivo'), ('realme', 'realme'), ('ASUS', 'ASUS')]
# What each set shows, so that its clips can be called by colour and shape instead of a number.
NOUN = {'oppo-find-x10-pro-max': 'soft overlap', 'google-pixel-11-pro-fold': 'shoreline', 'oppo-find-x9-ultra': 'lens', 'oneplus-15t': 'unfolding panels', 'oneplus-15': 'curved panels', 'oppo-find-n6': 'rings', 'oppo-reno15': 'outline', 'oneplus-turbo-6': 'mirror panels', 'honor-magic8': 'glow',
        'realme-gt8-pro': 'seam', 'oppo-find-x9': 'lit panels', 'google-pixel-10-pro-fold': 'folds', 'xiaomi-17': 'bloom', 'samsung-galaxy-z-flip7': 'planes', 'oppo-reno14': 'waves', 'vivo-x-fold5': 'wings', 'vivo-x-fold2': 'mirror wings', 'samsung-galaxy-s25': 'S curve', 'coloros-15': 'layers', 'samsung-galaxy-s24': 'gem',
        'samsung-galaxy-s23': 'sand', 'oneplus-11': 'flow', 'apple-iphone-13': 'light trail', 'samsung-galaxy-s21': 'S21 light', 'apple-iphone-12': 'iPhone 12 light', 'samsung-galaxy-note20': 'Note20 drift', 'samsung-galaxy-s20': 'S20 drift', 'oneplus-7-pro': 'Never Settle'}
FIXED = {'samsung-galaxy-a37': 'Pink rising orb', 'samsung-galaxy-a57': 'Blue rising orb', 'honor-magic-v6': 'Black hole flare', 'samsung-galaxy-a36': 'Violet bubble', 'samsung-galaxy-a56': 'Pastel bubbles', 'asus-rog-phone-9': 'Particle burst'}
SHARP = {'red': 'Red', 'orange': 'Orange', 'gold': 'Gold', 'green': 'Green', 'teal': 'Teal', 'blue': 'Blue', 'purple': 'Violet', 'pink': 'Pink', 'black': 'Black', 'grey': 'Grey', 'white': 'White'}
WORDS = [('Ocean', r'shoreline|ocean|sea\b'), ('Space', r'galaxy|black hole|planet|moon|star'), ('Nature', r'shoreline|sand|flower|mountain')]
def key(page, d):
    plain = lambda s: re.sub(r'^(samsung|google|apple)-', '', s).replace('-', ''); s = plain(page.rstrip('/').split('/')[-1])
    return max((k for k in d if s.startswith(plain(k))), key=len, default=None)
def stock():
    seen = read('checked-binarycores.json', {}); rows = [x for x in read('binarycores.json', []) if '-preview.' not in x['url']]; files = {}; names = collections.Counter(); made = []
    for x in rows:
        r = seen.get(x['url']); name = x['set'].split('/')[-1]; phone = re.sub(r'\s+(Stock and Live|Stock) Wallpapers$', '', x['set']); brand = next((b for a, b in BRAND if phone.startswith(a)), phone.split()[0]); f = x['url'].split('/')[-1]
        if f in files: drop['the same clip listed under a second phone'].append(x['url']); files[f]['p'] += '' if phone.split(' ', 1)[-1] in files[f]['p'] else ''; continue
        why = bad(r)
        if why: drop['Phone makers: ' + why].append(x['url']); continue
        phone = re.sub(r'^(Samsung |Apple |OnePlus (?=Turbo)|ASUS |HONOR |vivo |realme |Xiaomi (?=\d)|OPPO |Google )', '', phone); phone = {'iPhone 13 and iPhone 13 Pro': 'iPhone 13', 'iPhone 12 and iPhone 12 Pro': 'iPhone 12', '18 Pro and Pro Max': 'Xiaomi 18 Pro', '17 Series': 'Xiaomi 17', 'X200 Ultra & X200s': 'X200 Ultra', 'Turbo 6 & 6V': 'OnePlus Turbo 6', 'S23 Series': 'Galaxy S23'}.get(phone, phone)
        t = re.sub(r'\s+live(\s+\d+)?$', '', x['title']).strip(); k = key(x['page'], NOUN); fx = key(x['page'], FIXED)
        if fx: t = FIXED[fx]
        elif not t or re.search(r'live wallpaper \d', x['title']): t = SHARP[r['colour']] + ' ' + (NOUN.get(k) or 'motion')
        p = x['page'].rstrip('/').split('/')[-1]; n = re.search(r'(\d+)(-live)?\.\w+$', f); ident = slug(re.sub(r'-(stock|and|live|wallpapers)\b', '', p) + '-' + (n[1].lstrip('0') if f.startswith('bc-live') or not re.search(r'[a-z]{4,}.*[a-z]{4,}', re.sub(r'\d', '', f.replace(slug(p[:9]), ''))) and n else re.sub(r'(-live)?\.\w+$', '', f)))
        kind = 0 if r['gap'] <= max(1.2, 2.6*r['step']) else 2 if r['s'] < 7.5 else 1; words = (t + ' ' + x['desc'])
        i = {'id': ident[:70], 't': t, 'b': brand, 'p': phone, 'g': 'Stock', 'u': x['url'], 'v': x['pv'] or re.sub(r'\.\w+$', '.webp', x['url']), 'z': r['z'], 'vz': r.get('vz') or 60000, 'w': r['w'], 'h': r['h'], 's': r['s'], 'f': round(r['fps']), 'l': kind, 'c': r['tones'], 'k': r['colour'], 'm': moods(r, *([m for m, q in WORDS if re.search(q, words, re.I)] or ['Abstract'])), 'd': DATE.get(phone) or x['date'] or '2020-01-01', 'pg': x['page'], 'x': r['codec']}
        twin = next((j for j, q, s in prints if abs(s - r['s']) < .3 and near(q, r['fp']) <= 5 and hue(j['c'], r['tones']) < 9), None)
        if twin: drop['the same clip listed under a second phone'].append(x['url']); continue
        prints.append((i, r['fp'], r['s'])); files[f] = i; made.append(i)
    # two clips of one phone with one name get a number
    c = collections.Counter((i['p'], i['t']) for i in made); n = collections.Counter()
    for i in sorted(made, key=lambda i: i['id']):
        q = (i['p'], i['t'])
        if c[q] > 1: n[q] += 1; i['t'] += f' {n[q]}'
    items.extend(made); return len(rows)
# When older phones came out. The site gives the day it listed them, which would put a 2024 phone under New.
DATE = {'Galaxy S25 Edge': '2025-05-13', 'Galaxy S25 Ultra': '2025-01-22', 'Galaxy S24 Ultra': '2024-01-17', 'Galaxy S23 Series': '2023-02-01', 'Galaxy A56 5G': '2025-03-02', 'Galaxy A36 5G': '2025-03-02', 'Galaxy Z Flip7': '2025-07-09', 'Pixel 10 Pro Fold': '2025-08-20', 'X200 Ultra': '2025-04-21', 'X Fold5': '2025-06-25', 'X Fold2': '2023-04-20', 'Xiaomi 17': '2025-09-25', 'Find X9': '2025-10-16', 'Reno14 Series': '2025-05-15', 'Reno15 Pro 5G': '2025-11-17', 'OnePlus 15': '2025-10-27', 'GT8 Pro': '2025-10-21', 'Magic8 Pro': '2025-10-15', 'ColorOS 15': '2024-10-17', 'ROG Phone 9 FE': '2024-11-19',
        'Galaxy S23': '2023-02-01', 'OnePlus 11': '2023-01-04', 'iPhone 13': '2021-09-14', 'Galaxy S21': '2021-01-14', 'iPhone 12': '2020-10-13', 'Galaxy Note20 Ultra': '2020-08-05', 'Galaxy S20': '2020-02-11', 'OnePlus 7 Pro': '2019-05-14'}

# ---- phone makers' videos kept on other sites: blogs' Google Drive folders and albums, the Internet Archive, SourceForge
def apple_name(s):
    """Apple calls its own files by shape, colour and light or dark: 'Twist_Blue_Dark' becomes 'Blue twist, dark'."""
    s = s.replace('_', ' '); m = re.match(r'(Orbs|Twist|Light Beams|light beams|Resonance|Screen Pop) (.+?) (Dark|Light|dark|light)\b', s); b = re.match(r'Bubble([ABC])$', s)
    if b: return 'Soap bubble ' + b[1]
    if not m: return None
    return f"Light pop {m[2]}, {m[3].lower()}" if m[1] == 'Screen Pop' else f"{m[2].capitalize()} {m[1].lower()}, {m[3].lower()}"
def more_stock():
    """stock_names.json holds what a person saw in them: names, what each set shows, release dates and the ones to leave out."""
    E = json.load(open(os.path.join(HERE, 'stock_names.json'))); seen = {}; small = read('archive_thumbs.json', {}); pics = read('checked-pics.json', {}); made = []
    for p in sorted(glob.glob(os.path.join(lists, 'checked-stock*.json'))): seen.update(json.load(open(p)))
    def order(x): u = x['url']; return ('archive.org' in u and 'zip' in x, 'archive.org' not in u, 'zip' in x, 'sourceforge' in u, 'drive.' not in u, 'lh3.' in u, -min(seen[x['key']].get('w') or 0, seen[x['key']].get('h') or 0) if x['key'] in seen else 0)
    rows = read('stock_links.json', []); short = lambda x: 'video/' + x['name'] if 'zip' in x else x['key'].split('id=')[-1].split('&')[0] if 'drive.' in x['key'] else urllib.parse.unquote(x['key'].split('/download/')[-1])
    for x in sorted(rows, key=order):
        r = seen.get(x['key']); why = bad(r) or (E['out'].get(short(x)))
        if not why and r['codec'] == 'h264' and '10' in r.get('pix', ''): why = 'a format phones can\'t play'
        if not why and r['codec'] == 'av1': why = 'AV1, which this phone has no chip for'
        if why: drop['Makers on other sites: ' + why].append(x['brand'] + ' ' + x['phone'] + ' ' + x['name'][-50:]); continue
        twin = next((j for j, q, s in prints if j['g'] == 'Stock' and abs(s - r['s']) < .35 and (near(q, r['fp']) <= 6 and hue(j['c'], r['tones']) < 10 or near(q, r['fp']) <= 9 and hue(j['c'], r['tones']) < 1.5)), None)
        if twin: drop['Makers on other sites: the same clip again'].append(f"{x['brand']} {x['phone']} {x['name'][-50:]} = {twin['id']}"); continue
        phone = E['phone'].get(short(x)) or E['phone'].get(x['phone'], x['phone']); u = x['url']
        if re.match('Galaxy Z Fold[67]$', phone) and r['h'] > 2.2*r['w']: phone = phone.replace('Fold', 'Flip')      # one folder holds both
        once = r['gap'] > max(1.2, 2.6*r['step']) and r['s'] < 11 or x['brand'] == 'Sony'; box = {n: z for n, _, z in r.get('box', [])}; v, vz = 'frame', int(r['first'].split(',')[1]) + box.get('moov', 0) + 131072
        if r.get('pv') == 200 and min(r.get('pvs') or [0]) >= 160 and not ('lh3.' in x['pv'] and r['ends'][0] < 3): v, vz = x['pv'] + ('-no' if 'lh3.' in x['pv'] else ''), r['vz']
        elif 'archive.org/download/' in u:
            i, _, f = u.split('/download/')[1].partition('/'); l = (small.get(i) or {}).get(urllib.parse.unquote(f)) or []
            if l: n, vz = l[-1] if once and l[-1][1] > .6*max(q for _, q in l) else max(l, key=lambda q: q[1]) if once else l[len(l)//2]; v = f'https://archive.org/download/{i}/' + urllib.parse.quote(n)
        t = E['names'].get(short(x)) or apple_name(x['name']) or SHARP[r['colour']] + ' ' + (E['noun'].get(phone) or 'motion')
        i = {'id': f"{slug(phone)}-{zlib.crc32(x['key'].encode()):08x}", 't': t, 'b': x['brand'], 'p': phone, 'g': 'Stock', 'u': u, 'zp': x.get('zip') and [x['zip'][0], x['zip'][1], 1 if x['zip'][2] == 8 else 0], 'v': v, 'z': r['z'], 'vz': vz, 'w': r['w'], 'h': r['h'], 's': r['s'], 'f': round(r['fps']), 'l': 0 if r['gap'] <= max(1.2, 2.6*r['step']) and x['brand'] != 'Sony' else 2 if once else 1, 'c': r['tones'], 'k': r['colour'], 'm': moods(r, *(E['mood'].get(short(x)) or E['mood'].get(phone) or 'Abstract').split()), 'd': E['date'].get(phone) or DATE.get(phone) or '2020-01-01', 'pg': x['page'], 'x': r['codec'], 'q': 10 if '10' in r.get('pix', '') else None}
        k = pics.get(i['id'])       # a black picture is worse than a frame read from the video
        if k and k['v'] == v != 'frame' and k.get('pic', 99) < 14 and k.get('frame', 0) > k['pic'] + 4: i['v'] = 'frame'; i['vz'] = k['kz'] + box.get('moov', 0) + 131072
        elif k and i['v'] == 'frame' and k.get('kz'): i['vz'] = k['kz'] + box.get('moov', 0) + 131072
        prints.append((i, r['fp'], r['s'])); made.append(i)
    c = collections.Counter((i['p'], i['t']) for i in items + made); n = collections.Counter()
    for i in sorted(made, key=lambda i: i['id']):
        q = (i['p'], i['t'])
        if c[q] > 1: n[q] += 1; i['t'] += f' {n[q] + sum(1 for j in items if j["p"] == q[0] and j["t"].startswith(q[1]))}'
    items.extend(made); return len(rows)

# ---- Apple TV
PLACE = {'New York Night': 'New York from space', 'Caribbean Day': 'Caribbean by day', 'Africa Night': 'Africa at night', 'Korea and Japan Night': 'Korea and Japan at night'}
WHEN = {'day': 'by day', 'night': 'at night', 'sunset': 'at sunset', 'sunrise': 'at sunrise'}
SMALL = read('small-apple.json', {})     # the same pictures from Apple's picture server, small
def apple():
    seen = read('checked-apple.json', {}); rows = read('apple.json', []); made = []
    for x in rows:
        g = [(u, seen.get(u)) for u in x.get('url-1080-H264', [])]; b = [(u, seen.get(u)) for u in x.get('url-4K-SDR', [])]; why = [bad(r) for u, r in g + b]; g = [(u, r) for u, r in g if not bad(r)]; b = [(u, r) for u, r in b if not bad(r)]
        if not g and not b: drop['Apple TV: ' + (why[0] if why else 'no video')].append(x['id']); continue
        u, r = (g or b)[0]; t = PLACE.get(x['title'], x['title']).split(',')[0]; sc = x.get('scene'); w = x.get('timeOfDay')
        m = {'nature': ['Nature'], 'city': ['City'], 'space': ['Space'], 'sea': ['Ocean', 'Nature'], 'beach': ['Ocean', 'Nature']}.get(sc, ['Nature'])
        i = {'id': 'apple-' + slug(x.get('shotID') or x['id'][:8]), 't': t, 'b': 'Apple TV', 'p': {'nature': 'Landscapes', 'city': 'Cities', 'space': 'From space', 'sea': 'Underwater', 'beach': 'Landscapes'}.get(sc, 'Landscapes'), 'g': 'Apple TV', 'u': u, 'v': (SMALL.get(x.get('previewImage')) or [x.get('previewImage')])[0], 'z': r['z'], 'vz': (SMALL.get(x.get('previewImage')) or [0, next((q.get('vz') for _, q in g if q.get('vz')), None)])[1], 'w': r['w'], 'h': r['h'], 's': r['s'], 'f': round(r['fps']), 'l': 1, 'c': r['tones'], 'k': r['colour'], 'm': moods({**r, 'move': None}, *m), 'd': '2019-09-24' if 'tvos13' in x['lists'] else '2024-09-16', 'x': r['codec'], '_w': w}
        if g and b: i['u4'] = b[0][0]; i['z4'] = b[0][1]['z']
        twin = next((j for j, q, s in prints if j['g'] == 'Apple TV' and abs(s - r['s']) < 2 and near(q, r['fp']) <= 6), None)
        if twin: drop['Apple TV: the same video twice'].append(x['id']); continue
        prints.append((i, r['fp'], r['s'])); made.append(i)
    c = collections.Counter(i['t'] for i in made)
    for i in made:
        if c[i['t']] > 1 and i['_w'] and not re.search(r'night|day|space', i['t'], re.I): i['t'] += ' ' + WHEN[i['_w']]
    c = collections.Counter(i['t'] for i in made); n = collections.Counter()
    for i in made:
        t = i['t']; i.pop('_w')
        if c[t] > 1: n[t] += 1; i['t'] = f'{t} {n[t]}'
    items.extend(made); return len(rows)

# ---- open videos, chosen by eye
NAMES = {'eso': 'ESO', 'noirlab': 'NOIRLab', 'esawebb': 'ESA/Webb', 'nasa': 'NASA', 'svs': 'NASA', 'nasa4k': 'NASA', 'commons': 'Wikimedia Commons', 'dareful': 'Dareful'}
def opened():
    P = json.load(open(os.path.join(HERE, 'picks.json'))); seen = read('checked-open.json', {})
    for x in P:
        r = seen.get(x['key']); why = bad(r)
        if not why and (r.get('move') or 0) < .05: why = 'barely moves'
        if not why and x.get('scene') and (r.get('n') or 0) < 6: why = 'a scene shorter than 6 seconds'
        if why: drop[NAMES[x['src']] + ': ' + why].append(x['key']); continue
        twin = next((k for k in items if k['g'] == 'Open' and k['id'] in FP and near(FP[k['id']], r['fp']) <= 5), None)
        if twin: drop['Open videos: too much like another one'].append(x['key'] + ' = ' + twin['id']); continue
        FP[x['key']] = r['fp']; i = {'id': x['key'], 't': x['title'], 'b': 'Space' if x['sub'] in SKY else 'Night sky' if x['sub'] in ('Observatories', 'Desert sky') else 'Nature', 'p': x['sub'], 'g': 'Open', 'u': x['url'], 'z': r['z'], 'w': r['w'], 'h': r['h'], 's': r['s'], 'f': round(r['fps']), 'l': 1, 'c': r['tones'], 'k': r['colour'], 'm': moods({**r, 'move': None}, *x['mood'].split()), 'd': x['date'], 'by': credit(x['credit']), 'lic': x['lic'], 'pg': x['page'], 'x': r['codec'], 'a': x.get('at'), 'o': x.get('place'), 'n': r.get('n')}
        SRC[NAMES[x['src']]] += 1; items.append(i)
    return len(P)
FP = {}; SRC = collections.Counter(); SKY = {'Nebulae', 'Galaxies', 'Star clusters', 'Deep fields', 'Planets', 'Stars', 'Comets', 'Black holes', 'Sun', 'Moon', 'Earth from space'}
def credit(s): s = re.sub(r'\s+', ' ', re.split(r'Music|Acknowledg|\r|\n', (s or '').replace('\xa0', ' '))[0]).strip(' .;,'); return s if len(s) < 150 else s[:s.rfind(',', 0, 147)] + ' and others'

# ---- sets that open on their own pages
BR = {'huawei': 'Huawei', 'oppo': 'OPPO', 'oneplus': 'OnePlus', 'samsung': 'Samsung', 'honor': 'HONOR', 'redmagic': 'RedMagic', 'iqoo': 'iQOO', 'vivo': 'vivo', 'xiaomi': 'Xiaomi', 'google-pixel': 'Google', 'sony': 'Sony', 'asus-rog-phone': 'ASUS', 'meizu': 'Meizu', 'nubia': 'nubia', 'lg': 'LG', 'zte': 'ZTE', 'lenovo': 'Lenovo', 'realme': 'realme'}
COVERED = {'OnePlus 16', 'ColorOS 17', 'OPPO Reno 16 Pro', 'Google Pixel 10 Pro Fold', 'vivo X200 Ultra', 'vivo X200s', 'Samsung Galaxy A36', 'Samsung Galaxy A56', 'ASUS ROG Phone 9 FE', 'Samsung Galaxy S25', 'Samsung Galaxy S25 Ultra', 'Samsung Galaxy S24', 'Samsung Galaxy S24 Ultra', 'Samsung Galaxy S23', 'OnePlus 11', 'Samsung Galaxy S21', 'Samsung Galaxy S21 Ultra'}
def plain(s): return re.sub(r'samsung|sony|asus|vivo|oppo|xiaomi|apple|google|5g|series|[^a-z0-9]', '', s.lower().replace('+', 'plus'))
def sets():
    l = []; have = collections.Counter(plain(i['p']) for i in items if i['g'] == 'Stock')
    for x in read('phwalls.json', []):
        big = [r for r in x['resolutions'] if min(int(v) for v in re.split('[×x]', r)) >= 1080]
        if not big: drop['PhWalls sets: all under 1080 px'].append(x['name']); continue
        if x['name'] in COVERED: drop['PhWalls sets: already in the main list'].append(x['name']); continue
        if have[plain(x['name'])] >= x['count']: drop['PhWalls sets: already in the main list'].append(x['name']); continue
        l.append({'t': re.sub(r'^HUAWEI', 'Huawei', x['name']), 'b': BR[x['brand']], 'c': x['count'], 'n': '' if len(big) == len(x['resolutions']) else 'some are under 1080 px', 'u': x['url'], 'd': x['releaseDate'].replace('/', '-')})
    return l + json.load(open(os.path.join(HERE, 'more_sets.json')))     # sets found one by one on other sites

found = {'stock': stock(), 'makers elsewhere': more_stock(), 'apple': apple(), 'open': opened()}; ids = collections.Counter(i['id'] for i in items); assert max(ids.values(), default=1) == 1, [k for k, v in ids.items() if v > 1]
rank = {'Stock': 0, 'Apple TV': 1}; items.sort(key=lambda i: i['d'], reverse=True); items.sort(key=lambda i: rank.get(i['g'], 2))
S = sets(); whole = [{k: (r2(v) if k in ('s', 'a', 'o', 'n') else v) for k, v in i.items() if v not in (None, '', 0) or k == 'l'} for i in items]
# version 0.2 of the app can't read a picture out of a video or a video out of a zip, so it isn't shown those
cat = {'v': 1, 'updated': time.strftime('%Y-%m-%dT%H:%MZ', time.gmtime()), 'items': [i for i in whole if not i.get('zp') and i.get('v') != 'frame'], 'new': [{'i': n, **i} for n, i in enumerate(whole) if i.get('zp') or i.get('v') == 'frame'], 'sets': S, 'engines': json.load(open(os.path.join(HERE, '..', '..', 'catalog', 'engines.json')))}
json.dump(cat, open(out, 'w'), ensure_ascii=False, separators=(',', ':')); c = collections.Counter(i['b'] for i in items)
print(len(items), 'wallpapers;', dict(c)); print(len(S), 'sets on other pages with', sum(s['c'] for s in S), 'wallpapers;', len(cat['engines']), 'interactive'); print('open videos by source', dict(SRC)); print('looked at', found)
for k, v in sorted(drop.items(), key=lambda k: -len(k[1])): print(' dropped', len(v), k)
json.dump(drop, open(os.path.splitext(out)[0] + '-dropped.json', 'w'), indent=0)
