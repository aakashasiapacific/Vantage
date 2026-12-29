"""Lists every video in public code repositories that collect phone wallpapers, also inside their zips and apps: python3 repos.py repos.txt OUT.json
Reads each repository's public list of files; of a zip or an app only the table of contents."""
import json, os, re, subprocess, sys, tempfile, time, urllib.parse
args = sys.argv[1:]
from net import fetch
import zips
rows, note = [], {}; VID = re.compile(r'\.(mp4|webm|mov|mkv|m4v)$', re.I); PACK = re.compile(r'\.(apk|apks|xapk|zip|mtz|theme|hwt|itz)$', re.I); t0 = time.time()
def pack(repo, path, u, z):
    s, h, b, v = fetch(u, headers={'Range': 'bytes=0-3'}, timeout=60); z = int(h.get('content-range', '0/0').rpartition('/')[2] or 0) if s == 206 else z
    try: l = zips.videos(u, z) if s == 206 else None
    except Exception as e: l = None; note[u] = f'{type(e).__name__} {e}'[:120]
    l = [x for x in l if '/._' not in '/' + x[0]] if l else l
    if l is None: note.setdefault(u, f'not readable, {s}'); return
    for n, off, packed, full, m in l: rows.append({'repo': repo, 'path': path, 'name': n, 'url': u, 'z': full, 'zip': [off, packed, m]})
    if l: print('     ', path[-90:], z >> 20, 'MB,', len(l), 'videos', [n[-40:] for n, *_ in l][:4], flush=True)
def files_of(repo):
    """The names of all files, as anyone gets them with an anonymous copy that leaves the contents out."""
    with tempfile.TemporaryDirectory() as d:
        r = subprocess.run(['git', 'clone', '-q', '--bare', '--depth', '1', '--filter=blob:none', f'https://github.com/{repo}.git', d + '/r'], capture_output=True, text=True, timeout=300, env={**os.environ, 'GIT_TERMINAL_PROMPT': '0', 'GIT_CONFIG_GLOBAL': '/dev/null'})
        if r.returncode: print(repo, r.stderr[:200]); return 'main', []
        g = lambda *a: subprocess.run(['git', '-C', d + '/r', *a], capture_output=True, text=True, timeout=100).stdout
        return g('rev-parse', '--abbrev-ref', 'HEAD').strip(), g('-c', 'core.quotePath=false', 'ls-tree', '-r', '--name-only', 'HEAD').split('\n')
def size(u):
    s, h, b, v = fetch(u, headers={'Range': 'bytes=0-3'}, timeout=60); return int(h.get('content-range', '0/0').rpartition('/')[2] or 0) if s == 206 else 0
def raw(repo, br, p):
    q = urllib.parse.quote(p); u = f'https://raw.githubusercontent.com/{repo}/{urllib.parse.quote(br)}/{q}'; z = size(u)
    if z < 400: u = f'https://media.githubusercontent.com/media/{repo}/{urllib.parse.quote(br)}/{q}'; z = size(u)      # big files are kept apart
    return u, z
for repo in [l.strip() for l in open(args[0]) if '/' in l]:
    if repo.startswith('https://'): pack(repo.split('/')[4], repo.rsplit('/', 1)[1], repo, 0); json.dump({'files': rows, 'bad': note}, open(args[1], 'w'), indent=0, ensure_ascii=False); continue      # one zip or app somewhere else
    br, f = files_of(repo); v = [x for x in f if VID.search(x)]; a = [x for x in f if PACK.search(x)]; print(repo, br, len(f), 'files', len(v), 'videos', len(a), 'packages', flush=True)
    for x in v[:900]: u, z = raw(repo, br, x); rows.append({'repo': repo, 'path': os.path.dirname(x), 'name': os.path.basename(x), 'url': u, 'z': z})
    for x in a[:400]:
        u, z = raw(repo, br, x)
        if z > 1 << 20: pack(repo, x, u, z)
    s, h, b, w = fetch(f'https://github.com/{repo}/releases'); tags = list(dict.fromkeys(re.findall(r'/releases/expanded_assets/([^"]+)"', b.decode('utf-8', 'replace'))))[:4]
    for t in tags:
        s, h, b, w = fetch(f'https://github.com/{repo}/releases/expanded_assets/{t}')
        for x in dict.fromkeys(re.findall(r'href="(/[^"]+/releases/download/[^"]+)"', b.decode('utf-8', 'replace'))):
            u = 'https://github.com' + x; n = urllib.parse.unquote(x.rsplit('/', 1)[1])
            if VID.search(n): rows.append({'repo': repo, 'path': 'release ' + t, 'name': n, 'url': u, 'z': size(u)})
            elif PACK.search(n): pack(repo, f'release {t}/{n}', u, 0)
    json.dump({'files': rows, 'bad': note}, open(args[1], 'w'), indent=0, ensure_ascii=False)
    if time.time() - t0 > 2400: print('time is up'); break
from collections import Counter; print(len(rows), 'videos'); [print(' ', n, k) for k, n in sorted(Counter((r['repo'].split('/')[-1], r['path'][-110:]) for r in rows).items(), key=str)]
