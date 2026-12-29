"""Lists every video in public code repositories that collect phone wallpapers, also inside their zips and apps: python3 repos.py repos.txt OUT.json
Reads each repository's public list of files; of a zip or an app only the table of contents."""
import json, os, re, sys, time, urllib.parse
args = sys.argv[1:]
from net import fetch, js
import zips
rows, note = [], {}; VID = re.compile(r'\.(mp4|webm|mov|mkv|m4v)$', re.I); PACK = re.compile(r'\.(apk|apks|xapk|zip|mtz|theme|hwt|itz)$', re.I); t0 = time.time()
def pack(repo, path, u, z):
    s, h, b, v = fetch(u, headers={'Range': 'bytes=0-3'}, timeout=60); z = int(h.get('content-range', '0/0').rpartition('/')[2] or 0) if s == 206 else z
    try: l = zips.videos(u, z) if s == 206 else None
    except Exception as e: l = None; note[u] = f'{type(e).__name__} {e}'[:120]
    if l is None: note.setdefault(u, f'not readable, {s}'); return
    for n, off, packed, full, m in l: rows.append({'repo': repo, 'path': path, 'name': n, 'url': u, 'z': full, 'zip': [off, packed, m]})
    if l: print('     ', path[-90:], z >> 20, 'MB,', len(l), 'videos', [n[-40:] for n, *_ in l][:4], flush=True)
for repo in [l.strip() for l in open(args[0]) if '/' in l]:
    d = js(f'https://api.github.com/repos/{repo}') or {}; br = d.get('default_branch', 'main'); t = js(f'https://api.github.com/repos/{repo}/git/trees/{urllib.parse.quote(br, safe="")}?recursive=1') or {}; f = [x for x in t.get('tree', []) if x['type'] == 'blob']; lic = (d.get('license') or {}).get('spdx_id')
    raw = lambda p, lfs=False: (f'https://media.githubusercontent.com/media/{repo}/{br}/' if lfs else f'https://raw.githubusercontent.com/{repo}/{br}/') + urllib.parse.quote(p); v = [x for x in f if VID.search(x['path'])]; a = [x for x in f if PACK.search(x['path'])]
    print(repo, br, lic, len(f), 'files', 'cut short' if t.get('truncated') else '', len(v), 'videos', len(a), 'packages', flush=True)
    for x in v: rows.append({'repo': repo, 'path': os.path.dirname(x['path']), 'name': os.path.basename(x['path']), 'url': raw(x['path'], x.get('size', 0) < 400), 'z': x.get('size', 0)})
    for x in a:
        if x.get('size', 0) < 400 or x['size'] > 1 << 20: pack(repo, x['path'], raw(x['path'], x.get('size', 0) < 400), x.get('size', 0))
    for r in js(f'https://api.github.com/repos/{repo}/releases?per_page=4') or []:
        for x in r.get('assets', []):
            if VID.search(x['name']): rows.append({'repo': repo, 'path': 'release ' + r['tag_name'], 'name': x['name'], 'url': x['browser_download_url'], 'z': x['size']})
            elif PACK.search(x['name']) and x['size'] > 1 << 20: pack(repo, f"release {r['tag_name']}/{x['name']}", x['browser_download_url'], x['size'])
    json.dump({'files': rows, 'bad': note}, open(args[1], 'w'), indent=0, ensure_ascii=False)
    if time.time() - t0 > 2400: print('time is up'); break
from collections import Counter; print(len(rows), 'videos'); [print(' ', n, k) for k, n in sorted(Counter((r['repo'].split('/')[1], r['path'][:110]) for r in rows).items(), key=str)]
