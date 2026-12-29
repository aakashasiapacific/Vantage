"""Walks SourceForge folders and lists the videos and zips in them: python3 forge.py OUT.json PROJECT/PATH..."""
import html, json, re, sys, urllib.parse
from net import fetch
rows, seen = [], set()
def walk(p, path, depth=0):
    if path in seen or depth > 5: return
    seen.add(path); s, h, b, u = fetch(f'https://sourceforge.net/projects/{p}/files/{urllib.parse.quote(path)}{"/" if path else ""}', timeout=60); t = b.decode('utf-8', 'replace'); n = 0
    for m in re.finditer(r'<tr[^>]*title="([^"]*)"[^>]*class="(file|folder)[^"]*"(.*?)</tr>', t, re.S):
        name = html.unescape(m[1]); full = f'{path}/{name}'.strip('/')
        if m[2] == 'folder': walk(p, full, depth + 1); continue
        n += 1
        if re.search(r'\.(mp4|webm|mov|mkv|m4v|zip)$', name, re.I): z = re.search(r'headers="files_size_h"[^>]*>\s*([\d.]+ [KMG]?B)', m[3]); d = re.search(r'title="(\d{4}-\d\d-\d\d)', m[3]); rows.append({'name': name, 'path': path, 'url': f'https://downloads.sourceforge.net/project/{p}/' + urllib.parse.quote(full), 'size': z[1] if z else '', 'date': d[1] if d else ''})
    print('  ', s, path, n, 'files', flush=True)
for a in sys.argv[2:]: p, _, path = a.partition('/'); walk(p, urllib.parse.unquote(path))
json.dump(rows, open(sys.argv[1], 'w'), indent=0, ensure_ascii=False)
for r in rows: print('   http', r['size'], r['path'], '/', r['name'])
