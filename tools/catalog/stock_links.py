"""Puts every stock live wallpaper found on other sites into one list to open: python3 stock_links.py LISTS OUT.json
LISTS holds folders.json, more_folders.json, drive_folders.json and archive_makers.json."""
import json, os, re, sys, urllib.parse
lists, out = sys.argv[1:3]; rows, seen = [], set()
def read(n, d): p = os.path.join(lists, n); return json.load(open(p)) if os.path.exists(p) else d
# the phone a post is about, by the words in its title; the first that fits counts
PHONE = [(r'RedMagic 12', 'nubia', 'RedMagic 12 Pro+'), (r'W27', 'Samsung', 'W27'), (r'Pixel 11 Pro Fold', 'Google', 'Pixel 11 Pro Fold'), (r'Pixel 10 Pro Fold', 'Google', 'Pixel 10 Pro Fold'), (r'Galaxy S26', 'Samsung', 'Galaxy S26'), (r'S25', 'Samsung', 'Galaxy S25 Ultra'), (r'X200 Ultra', 'vivo', 'X200 Ultra'), (r'Z Flip 4', 'Samsung', 'Galaxy Z Flip4'), (r'S24', 'Samsung', 'Galaxy S24'),
         (r'11R Genshin', 'OnePlus', 'OnePlus 11R Genshin'), (r'S23', 'Samsung', 'Galaxy S23'), (r'Zenfone 9', 'ASUS', 'Zenfone 9'), (r'iPhone 13', 'Apple', 'iPhone 13'), (r'iPhone 12', 'Apple', 'iPhone 12'), (r'Nord CE 5G', 'OnePlus', 'OnePlus Nord CE'), (r'OnePlus 9', 'OnePlus', 'OnePlus 9'), (r'Galaxy S21', 'Samsung', 'Galaxy S21'), (r'MIUI 12', 'Xiaomi', 'MIUI 12'), (r'W21', 'Samsung', 'W21 5G'), (r'ZenFone 7', 'ASUS', 'Zenfone 7 Pro'),
         (r'Note 20', 'Samsung', 'Galaxy Note20 Ultra'), (r'7T Pro McLaren', 'OnePlus', 'OnePlus 7T Pro McLaren'), (r'OnePlus 7T', 'OnePlus', 'OnePlus 7T'), (r'A80', 'Samsung', 'Galaxy A80'), (r'OnePlus 6T', 'OnePlus', 'OnePlus 6T')]
def add(brand, phone, name, url, z, page, zp=None, pv=None, key=None):
    key = key or url + ('#' + name if zp else '')
    if key in seen: return
    seen.add(key); d = re.search(r'drive\.usercontent.*[?&]id=([\w-]+)', url); rows.append({'key': key, 'brand': brand, 'phone': phone, 'name': name, 'url': url, 'z': z, 'page': page, **({'zip': zp} if zp else {}), **({'pv': f'https://drive.google.com/thumbnail?id={d[1]}&sz=w400'} if d and not zp else {'pv': pv} if pv else {})})
for x in read('folders.json', {'files': []})['files']:
    if re.search(r'apple\.com|giphy|\.gif|windows|macbook|wwdc|best live|apple 2024|event', x['url'] + ' ' + x['title'], re.I): continue
    m = next((p for p in PHONE if re.search(p[0], x['title'], re.I)), None)
    if not m: print('  no phone for', x['title'][:90], x['name']); continue
    if re.search(r'-\d{8}\.mp4$', x['url']): continue      # a small copy made for the post itself
    add(m[1], 'Galaxy S22' if x['name'].startswith('s22-') else m[2], x['name'], x['url'], x['z'], x['post'], x.get('zip'))      # one S23 post holds the S22's
for f in ('more_folders.json', 'drive_folders.json', 'brand_folders.json'):
    for x in read(f, {'files': []})['files']: b, _, p = x['phone'].partition(' '); full = b in ('OnePlus', 'Redmi', 'POCO'); b == 'Sony' and 'zip' in x or b == 'Phone' or b == 'Live' or p == 'Pixel apps' or add('Xiaomi' if b in ('Redmi', 'POCO') else b, x['phone'] if full else p, x['name'], x['url'], x['z'], x['post'] if not x['post'].startswith('https://drive.google.com') else x['post'], x.get('zip'))
for l in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'forge.txt')):
    size, path = l.rstrip('\n').split(' | '); add('Samsung', 'Galaxy Z Fold7' if 'Fold 7' in path else 'Galaxy Z Fold6', path.rsplit('/', 1)[1], 'https://downloads.sourceforge.net/project/androidsage/' + urllib.parse.quote(path), int(float(size)*1e6), 'https://sourceforge.net/projects/androidsage/files/' + urllib.parse.quote(path.rsplit('/', 1)[0]) + '/')
for x in read('albums.json', []): b, _, p = x['phone'].partition(' '); add(b, x['phone'] if b == 'OnePlus' else p, x['key'][-12:], x['url'], 0, x['page'], pv=x['pv'], key='album:' + x['key'])
# public repositories: which folder holds which phone; {} is filled from the file's name
REPO = [(r'Jewel/.*/raw$', r'video_([ams]\d+(?:fe|s)?)(_5g|_black|_silver)?\.mp4', 'Samsung', 'Galaxy {}'), (r'LivePaper/.*/raw$', r'.', 'Google', 'Pixel 11 Pro Fold'), (r'Alive-Wallpaper/app/assets/flyme-video$', r'.', 'Meizu', 'Meizu 21'), (r'miui-24h-wallpaper/app/', r'.', 'Xiaomi', 'MIUI 11'), (r'LiquidWallpaper\.apk$', r'.', 'Sony', 'Xperia XZ3'), (r'Live-X/', r'.', 'Apple', 'iPhone X'),
        (r'AsusZen8/', r'^(dark|light)\.mp4', 'ASUS', 'Zenfone 8'), (r'Nova/wall/HyperOS/Xiaomi-18-Pro-Max$', r'.', 'Xiaomi', 'Xiaomi 18 Pro Max'), (r'Nova/wall/HyperOS/Xiaomi-18-Pro$', r'.', 'Xiaomi', 'Xiaomi 18 Pro'), (r'Nova/wall/ColorOS$', r'.', 'OPPO', 'ColorOS 17'), (r'live-wallpaper-pack/.*/ssung\d\.apk$', r'.', 'Samsung', 'Galaxy')]
for x in read('repos.json', {'files': []})['files']:
    k = x['repo'].split('/')[1] + '/' + x['path']; h = next((h for h in REPO if re.search(h[0], k)), None); m = h and re.search(h[1], x['name'])
    if m: add(h[2], h[3].format(re.sub(r'(?<=\d)S$', 's', (m[1] if m.groups() else '').upper()) + (' 5G' if m.groups() and m.lastindex == 2 and m[2] == '_5g' else '')).replace('S20FE', 'S20 FE'), x['name'], x['url'], x['z'], 'https://github.com/' + x['repo'], x.get('zip'))
best = {}
for x in read('archive_makers.json', []):
    i = x['identifier']; at = lambda n: f'https://archive.org/download/{i}/' + urllib.parse.quote(n)
    if i == 'SonyXperiaMedia':
        for f in x['files']:
            if re.search(r'cid\d+/unlocked\.mp4$', f['n']) and min(f['w'], f['h']) >= 1080: add('Sony', f['n'].split('/')[0], f['n'].split('/')[1], at(f['n']), f['z'], f'https://archive.org/details/{i}')
    if i in ('ios-wallpapers-up-to-ios-17', 'ios-wallpapers'):
        for f in x['files']:
            m = re.search(r'/(\d{4})\.([^/@]+?)(-argon)?-\d+w-\d+h', f['n']); v = f['w'] >= 1080 and re.search(r'\.(mov|mp4|m4v)$', f['n'])
            if m and v and (m[1] not in best or f['w'] < best[m[1]][1]['w']): best[m[1]] = (i, f, m[2])
    if i == 'samsung-galaxy-s23-wallpapers': [add('Samsung', 'Galaxy S23', f['n'], at(f['n']), f['z'], 'https://archive.org/details/' + i) for f in x['files']]
    if i == 'one-plus-6-t-mc-laren-edition-wallpaper-1': [add('OnePlus', 'OnePlus 6T McLaren', f['n'], at(f['n']), f['z'], 'https://archive.org/details/' + i) for f in x['files']]
    if i == 'genshin-impact-oneplus-wallpapers': [add('OnePlus', 'OnePlus 12R Genshin', f['n'], at(f['n']), f['z'], 'https://archive.org/details/' + i) for f in x['files']]
IOS = lambda n: 'iPhone 6s' if n < 1010 else 'iPhone XS' if n < 1300 else 'iPhone 11 Pro' if n < 1600 else 'iPhone 12 Pro' if 1710 < n < 1800 else 'iPhone 12' if n < 1900 else 'iPhone 13 Pro' if n < 1980 or n > 2040 else 'iPhone 13'
for n, (i, f, t) in sorted(best.items()): add('Apple', IOS(int(n)), t.replace('_', ' '), f'https://archive.org/download/{i}/' + urllib.parse.quote(f['n']), f['z'], 'https://archive.org/details/' + i)
# packs.json: one zip of every iPhone's own wallpapers, for the ones the two items above lack, from the largest phone of each year; and the S22's
big = {}
for x in read('packs.json', {'files': []})['files']:
    m = re.match(r'iOS-Wallpapers-master/iPhone/(\d\.\d)"[^/]*/iOS [\d.]+/Live/(\d{4})\.([A-Za-z_]+?)(-argon)?[-.@]', x['name'])
    if m and m[2] not in best and not 1010 <= int(m[2]) < 1100 and not 1300 < int(m[2]) < 1350 and float(m[1]) >= big.get(m[2], [0])[0]: big[m[2]] = (float(m[1]), x, m[3])
    if x['repo'] == 'GalaxyS22Series-Wallpapers': add('Samsung', 'Galaxy S22', x['name'], x['url'], x['z'], 'https://archive.org/details/' + x['repo'], x['zip'])
for n, (_, x, t) in sorted(big.items()): add('Apple', IOS(int(n)), t.replace('_', ' '), x['url'], x['z'], 'https://archive.org/details/' + x['repo'], x['zip'])
if len(sys.argv) > 3: rows = [r for r in rows if re.search(sys.argv[3], r['key'])]
json.dump(rows, open(out, 'w'), indent=0, ensure_ascii=False); import collections; print(len(rows), collections.Counter(r['brand'] for r in rows), round(sum(r['z'] or 0 for r in rows)/1e9, 1), 'GB')
