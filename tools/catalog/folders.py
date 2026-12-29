"""Opens the public folders and files that phone news posts point to, and lists every video in them: python3 folders.py posts.json OUT.json
Google Drive folders and files, zip files (only their table of contents is read), SourceForge folders and plain links. Nothing is downloaded whole."""
import html, json, os, re, struct, sys, time, urllib.parse
from net import fetch
src0 = sys.argv[1]; out = sys.argv[2]; rows, seen, bad = [], set(), {}
if src0.endswith('.txt'):      # phone | id | the page that lists it
    P = {}; page = ''
    for n, l in enumerate(open(src0)):
        if l.startswith('@'): page = l[1:].strip()
        elif '|' in l and l[0] != '#': t, i = [x.strip() for x in l.split('|')[:2]]; P[f'{page}#{n}'] = {'title': t + ' wallpapers', 'site': urllib.parse.urlsplit(page).hostname, 'date': f'{9999-n:04d}', 'links': [i if i.startswith('https:') else f'https://drive.google.com/open?id={i}'], 'phone': t}
else: P = json.load(open(src0))
VID = re.compile(r'\.(mp4|webm|mov|mkv|m4v)$', re.I)
def save(): json.dump({'files': rows, 'bad': bad}, open(out, 'w'), indent=0, ensure_ascii=False)
def direct(i): return f'https://drive.usercontent.google.com/download?id={i}&export=download&confirm=t'
def zipped(u, size):
    """Videos inside a zip, read from its table of contents. Returns [(name, offset of the data, packed size, size, method)]."""
    n = min(size, 1 << 18); s, h, b, v = fetch(u, headers={'Range': f'bytes={size-n}-{size-1}'}, timeout=90)
    if s != 206: return None
    e = b.rfind(b'PK\5\6')
    if e < 0: return None
    count, clen, coff = struct.unpack('<HII', b[e+10:e+20])
    if coff == 0xffffffff or count == 0xffff:
        k = b.rfind(b'PK\6\6'); 
        if k < 0: return None
        clen, coff = struct.unpack('<QQ', b[k+40:k+56])
    c = b[coff-(size-n):][:clen] if coff >= size - n else fetch(u, headers={'Range': f'bytes={coff}-{coff+clen-1}'}, timeout=90)[2]; r, p = [], 0
    while p + 46 <= len(c) and c[p:p+4] == b'PK\1\2':
        flag, m, packed, full, nl, xl, kl, off = struct.unpack('<HH', c[p+8:p+12])[0], struct.unpack('<H', c[p+10:p+12])[0], *struct.unpack('<II', c[p+20:p+28]), *struct.unpack('<HHH', c[p+28:p+34]), struct.unpack('<I', c[p+42:p+46])[0]
        name = c[p+46:p+46+nl].decode('utf-8' if flag & 0x800 else 'cp437', 'replace'); x = c[p+46+nl:p+46+nl+xl]; q = 0
        while q + 4 <= len(x):
            t, l = struct.unpack('<HH', x[q:q+4]); d = x[q+4:q+4+l]; q += 4 + l
            if t == 1:
                w = 0
                if full == 0xffffffff: full = struct.unpack('<Q', d[w:w+8])[0]; w += 8
                if packed == 0xffffffff: packed = struct.unpack('<Q', d[w:w+8])[0]; w += 8
                if off == 0xffffffff: off = struct.unpack('<Q', d[w:w+8])[0]
        p += 46 + nl + xl + kl
        if VID.search(name) and '__MACOSX' not in name and not flag & 1:
            s, h, b2, v = fetch(u, headers={'Range': f'bytes={off}-{off+29}'}, timeout=60)
            if s == 206 and b2[:4] == b'PK\3\4': a, z = struct.unpack('<HH', b2[26:30]); r.append((name, off + 30 + a + z, packed, full, m))
    return r
def file(u, src, path=''):
    if u in seen: return
    seen.add(u); s, h, b, v = fetch(u, headers={'Range': 'bytes=0-3'}, timeout=60); cd = h.get('content-disposition', ''); m = re.search(r"filename\*=UTF-8''([^;]+)", cd) or re.search(r'filename="?([^";]+)', cd); name = urllib.parse.unquote(m[1]) if m else urllib.parse.unquote(u.split('?')[0].rstrip('/').rsplit('/', 1)[-1]); size = int(h.get('content-range', '0/0').rpartition('/')[2] or 0) if s == 206 else int(h.get('content-length') or 0)
    if s not in (200, 206) or 'text/html' in h.get('content-type', ''):
        i = re.search(r'drive\.usercontent.*[?&]id=([\w-]+)', u); n = len(rows)
        if i and not path and drive(i[1], src): return
        bad[u] = f"{s} {h.get('content-type', '')} {path}"; return
    if VID.search(name): rows.append({**src, 'name': name, 'path': path, 'url': u, 'z': size, 'parts': s == 206})
    elif name.lower().endswith(('.zip', '.apk')) or b[:4] == b'PK\3\4':
        try: l = zipped(u, size) if s == 206 and size else None
        except Exception as e: l = None; bad[u] = f'{type(e).__name__} {e}'
        if l is None: bad.setdefault(u, f'zip not readable {name} {size}'); return
        for n, off, packed, full, m in l: rows.append({**src, 'name': n, 'path': path + '/' + name, 'url': u, 'z': full, 'zip': [off, packed, m], 'parts': True})
        print('     zip', name, size, len(l), 'videos', flush=True)
    else: bad[u] = f'not a video: {name} {size}'
def drive(i, src, path='', depth=0):
    if i in seen or depth > 4: return
    seen.add(i); s, h, b, u = fetch(f'https://drive.google.com/embeddedfolderview?id={i}#list', timeout=60); t = b.decode('utf-8', 'replace')
    if s != 200: bad['drive folder ' + i] = str(s); return False
    title = re.search(r'<title>([^<]*)', t); title = html.unescape(title[1]) if title else ''; n = 0
    for m in re.finditer(r'<div class="flip-entry" id="entry-([\w-]+)".*?<a href="([^"]+)".*?<div class="flip-entry-title">([^<]*)', t, re.S):
        n += 1; name = html.unescape(m[3])
        if '/folders/' in m[2]: drive(m[1], src, f'{path}/{title}' if not path else path + '/' + name, depth + 1)
        elif VID.search(name) or name.lower().endswith(('.zip', '.apk')): file(direct(m[1]), src, f'{path}/{title}')
    print('  ', title[:60], n, 'entries', len(rows), 'videos so far', flush=True); return n > 0
def forge(u, src):
    m = re.match(r'https?://sourceforge\.net/projects/([\w-]+)(?:/files/?(.*))?', u); path = urllib.parse.unquote((m[2] or '').split('?')[0]).strip('/'); path = re.sub(r'/download$', '', path); k = m[1] + '/' + path
    if k in seen: return
    seen.add(k); s, h, b, v = fetch(f'https://sourceforge.net/projects/{m[1]}/rss?path=/{urllib.parse.quote(path)}&limit=100', timeout=90); t = b.decode('utf-8', 'replace'); n = 0
    for it in re.findall(r'<item>(.*?)</item>', t, re.S):
        f = re.search(r'<title><!\[CDATA\[(.*?)\]\]>', it); z = re.search(r'filesize="(\d+)"', it)
        if not f or not re.search(r'\.(mp4|webm|mov|mkv|zip)$', f[1], re.I): continue
        x = f'https://downloads.sourceforge.net/project/{m[1]}' + urllib.parse.quote(f[1]); n += 1
        if x in seen: continue
        if VID.search(f[1]): seen.add(x); rows.append({**src, 'name': f[1].rsplit('/', 1)[1], 'path': f[1].rsplit('/', 1)[0], 'url': x, 'z': int(z[1]) if z else 0, 'parts': True})
        elif re.search(r'wall', f[1], re.I): file(x, src, f[1].rsplit('/', 1)[0])
    print('   sourceforge', k[:80], s, n, flush=True)
t0 = time.time(); todo = sorted(P.items(), key=lambda k: k[1]['date'], reverse=True)
for post, x in todo:
    if not re.search(r'wallpaper|sfondi|sfondo', x['title'], re.I): continue
    src = {'post': post.split('#')[0], 'title': x['title'], 'site': x['site'], 'date': x['date'], **({'phone': x['phone']} if 'phone' in x else {})}; l = [u for u in x['links'] if re.search(r'drive\.google\.com|sourceforge\.net|appmifile|archive\.org/download|\.(mp4|webm|mov|zip)(\?|#|$)', u, re.I) and not re.search(r'miui_|ota|factory', u if 'phone' not in x else '', re.I)]
    if not l: continue
    print(x['date'], x['site'], x['title'][:90], len(l), flush=True)
    for u in l:
        try:
            m = re.search(r'/folders/([\w-]+)', u); f = re.search(r'/file/d/([\w-]+)|[?&]id=([\w-]+)', u)
            if 'drive.google.com' in u and m: drive(m[1], src)
            elif 'drive.google.com' in u and f: file(direct(f[1] or f[2]), src)
            elif 'sourceforge.net/projects' in u: forge(u, src)
            elif 'drive.google' not in u: file(u.split('#')[0].split('?_=')[0], src)
        except Exception as e: bad[u] = f'{type(e).__name__} {e}'[:160]
    save()
    if time.time() - t0 > 3000: print('time is up'); break
save(); print(len(rows), 'videos,', len(bad), 'not usable')
