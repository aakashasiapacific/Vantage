"""Lists the videos in public Google Photos albums: python3 albums.py LIST.txt OUT.json   Each line of the list: phone | address of the album
Only the album's own page is read. A video's address there can change, so the weekly run reads the albums again."""
import json, re, sys
from net import fetch
rows, n = [], 0
def walk(x):
    if isinstance(x, list):
        if len(x) > 1 and isinstance(x[0], str) and x[0].startswith('AF1Qip') and isinstance(x[1], list) and x[1] and isinstance(x[1][0], str) and x[1][0].startswith('https://lh3.googleusercontent.com/'): yield x; return
        for y in x: yield from walk(y)
    elif isinstance(x, dict):
        for y in x.values(): yield from walk(y)
def blobs(t):
    for m in re.finditer(r"AF_initDataCallback\(\{key: '[^']*'.*?data:(.*?), sideChannel: \{\}\}\);</script>", t, re.S):
        try: yield json.loads(m[1])
        except ValueError: pass
page = ''
for l in open(sys.argv[1]):
    if l.startswith('@'): page = l[1:].strip(); continue
    if '|' not in l or l[0] == '#': continue
    phone, u = [x.strip() for x in l.split('|')[:2]]; s, h, b, end = fetch(u, headers={'Accept-Language': 'en'}, timeout=60); t = b.decode('utf-8', 'replace'); seen = set(); k = 0; stills = 0
    for d in blobs(t):
        for x in walk(d):
            if x[0] in seen: continue
            seen.add(x[0]); extra = next((y for y in x[2:] if isinstance(y, dict) and '76647426' in y), None)
            if not extra: stills += 1; continue
            v = extra['76647426']; k += 1; rows.append({'phone': phone, 'album': u, 'page': end.split('?')[0] if 'photos.google.com/share' in end else u, 'post': page, 'key': x[0], 'url': x[1][0] + '=dv', 'pv': x[1][0] + '=w400', 'w': x[1][1], 'h': x[1][2], 'info': v if len(json.dumps(v)) < 400 else str(v)[:400]})
    print(s, phone, k, 'videos', stills, 'stills', len(t), end[:70], flush=True)
json.dump(rows, open(sys.argv[2], 'w'), indent=0); print(len(rows), 'videos')
for r in rows[:6]: print(json.dumps(r)[:600])
