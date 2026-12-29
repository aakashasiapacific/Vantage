"""Opens the chosen open videos (picks.json) and makes their previews: python3 check_open.py OUT
Writes OUT/checked-open.json and OUT/p/<id>.webp, the picture shown while browsing. Everything here is openly licensed."""
import concurrent.futures as cf, io, json, os, re, subprocess, sys, time, urllib.parse
import numpy as np
from PIL import Image
from net import HERE, best, fetch
from check import FF, probe, tls, tones, looks, fingerprint
out = sys.argv[1]; os.makedirs(out + '/p', exist_ok=True); P = json.load(open(os.path.join(HERE, 'picks.json'))); W, H = 324, 702; STORE = out + '/checked-open.json'; seen = json.load(open(STORE)) if os.path.exists(STORE) else {}
def grab(u, t, n=1, fps=1):
    p = subprocess.run([FF, '-v', 'error', *tls(u), '-ss', f'{max(0, t):.2f}', '-i', u, '-frames:v', str(n), '-vf', f'fps={fps},scale=-2:{H+18}:flags=lanczos', '-f', 'image2pipe', '-c:v', 'png', '-'], capture_output=True, timeout=150).stdout; r = []
    while p[:8] == b'\x89PNG\r\n\x1a\n': im = Image.open(io.BytesIO(p)); im.load(); r.append(im.convert('RGB')); e = p.find(b'IEND') + 8; p = p[e:]
    return r
def tall(im, place): w = round(im.height*W/H); x = max(0, round((im.width - w)*place)); return im.crop((x, 0, x + w, im.height)).resize((W, H), Image.LANCZOS)
def scene(u, at):
    """Seconds until the picture cuts to something else, 20 at most."""
    f = [np.asarray(i.resize((64, 36), Image.BOX), np.float32) for i in grab(u, at, 42, 2)]; d = [float(np.abs(a-b).mean()) for a, b in zip(f, f[1:])]; usual = sorted(d)[len(d)//2] if d else 0
    cut = next((n for n, v in enumerate(d) if v > max(9, usual*3.2)), None); return round(min(20, (cut if cut is not None else len(f))/2 - .3), 1)
def one(x):
    k = x['key']; f = f"{out}/p/{k}.webp"; mark = [x['url'], x.get('at'), x.get('place', .5)]
    if seen.get(k, {}).get('mark') == mark and os.path.exists(f) and seen[k].get('status') in (200, 206) and seen[k].get('move') is not None and ('n' in seen[k] or not x.get('scene')): return
    r = {'mark': mark, 'seen': time.strftime('%Y-%m-%d')}; s, h, b, u = fetch(x['url'], 'HEAD'); r['status'] = s; r['z'] = int(h.get('content-length') or 0); r['parts'] = h.get('accept-ranges', ''); seen[k] = r
    if s != 200: return
    try:
        src, rate = best(x['url']); r.update(probe(src)); r['z'] = int(rate/8*r.get('s', 0)) if rate else r['z']
        if 'bad' in r: return
        secs = r['s']; at = x.get('at'); at = max(0, min(secs - 8.5, at if at is not None else 12 if secs > 120 else min(6, secs*.1))); fs = grab(src, at, 5, 1)
        if len(fs) < 2: r['bad'] = 'frames would not decode'; return
        a = [tall(i, x.get('place', .5)) for i in fs]; a[1].save(f, quality=74, method=6); m = [np.asarray(i.resize((81, 176), Image.BOX), np.float32) for i in a]; r['move'] = round(float(np.mean([np.abs(p-q).mean() for p, q in zip(m, m[1:])])), 2); r['tones'] = tones(m[1]); r['luma'], r['colour'], r['mix'] = looks(m[1]); r['fp'] = [fingerprint(m[0]), fingerprint(m[-1])]; r['vz'] = os.path.getsize(f)
        if x.get('scene'): r['n'] = scene(src, at)
    except subprocess.TimeoutExpired: r['bad'] = 'too slow to open'
    except Exception as e: r['bad'] = f'{type(e).__name__}: {e}'[:160]
hosts = {}
for x in P: hosts.setdefault(urllib.parse.urlsplit(x['url']).hostname, []).append(x)
done = [0]
def lane(l):
    for x in l: one(x); done[0] += 1; r = seen[x['key']]; print(done[0], x['key'], r.get('status'), r.get('w'), r.get('s'), 'move', r.get('move'), r.get('colour'), r.get('bad', ''), flush=True); done[0] % 20 or json.dump(dict(seen), open(STORE, 'w'), indent=0)
lanes = [v[i::3] for v in hosts.values() for i in range(3)]
with cf.ThreadPoolExecutor(len(lanes)) as ex: list(ex.map(lane, lanes))
keep = {x['key'] for x in P}; json.dump({k: v for k, v in sorted(seen.items()) if k in keep}, open(STORE, 'w'), indent=0)
# one sheet of all previews, to look at them once more
ks = [x for x in P if os.path.exists(f"{out}/p/{x['key']}.webp")]; from PIL import ImageDraw
for s in range(0, len(ks), 60):
    im = Image.new('RGB', (15*134, 4*300), (20, 20, 20)); d = ImageDraw.Draw(im)
    for n, x in enumerate(ks[s:s+60]): im.paste(Image.open(f"{out}/p/{x['key']}.webp").resize((130, 282)), (n % 15*134, n//15*300)); d.text((n % 15*134 + 2, n//15*300 + 284), f"{s+n} {x['title'][:20]}", fill=(255, 220, 120))
    im.save(f'{out}/look-{s//60:02d}.jpg', quality=82)
