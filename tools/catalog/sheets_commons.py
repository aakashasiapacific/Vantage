"""Contact sheets of videos on Wikimedia Commons, scene by scene: python3 sheets_commons.py LIST.json NAME OUT PART PARTS
It looks at the small versions that Commons makes of every video; only the first bytes of the original are read, for its codec."""
import concurrent.futures as cf, io, json, os, re, subprocess, sys, urllib.parse
from PIL import Image, ImageDraw
from check import FF, probe, tls
L, name, out, part, parts = json.load(open(sys.argv[1])), sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5]); os.makedirs(out, exist_ok=True); L = L[part::parts]
def small(u, size): a, b = u.split('/commons/'); f = b.rsplit('/', 1)[1]; return f'{a}/commons/transcoded/{b}/{f}.{size}p.vp9.webm'
def frame(u, t):
    p = subprocess.run([FF, '-v', 'error', *tls(u), '-ss', f'{t:.2f}', '-i', u, '-frames:v', '1', '-vf', 'scale=-2:150:flags=area', '-f', 'image2pipe', '-c:v', 'png', '-'], capture_output=True, timeout=100); return Image.open(io.BytesIO(p.stdout)).convert('RGB') if p.stdout else None
def one(x):
    try:
        i = probe(x['url'])
        if 'bad' in i: return x, i, []
        cuts, src = [0.0], small(x['url'], 480 if x['w'] > x['h'] else 240)
        if i['s'] > 45:
            low = small(x['url'], 240); p = subprocess.run([FF, '-v', 'info', *tls(low), '-i', low, '-an', '-vf', "select='gt(scene,0.2)',showinfo", '-f', 'null', '-'], capture_output=True, text=True, timeout=1500).stderr; cuts += [float(m) for m in re.findall(r'pts_time:([\d.]+)', p)]
        cuts.append(i['s']); r = []
        for a, b in zip(cuts, cuts[1:]):
            while b - a >= 7 or (len(cuts) == 2 and b - a >= 5):
                e = min(b, a + 45); fs = [frame(src, t) for t in (a + .6, (a+e)/2, e - .8)]; fs = [f for f in fs if f] or [f for f in [frame(x['url'], (a+e)/2)] if f]; r.append((a, e, fs)); a = e
                if len(cuts) == 2 and b - a < 7: break
        return x, i, r
    except Exception as e: return x, {'bad': f'{type(e).__name__} {e}'[:120]}, []
cells, info = [], {}
with cf.ThreadPoolExecutor(1) as ex:
    for x, i, r in ex.map(one, L):
        print(x['id'], x['title'][:60], i.get('codec'), i.get('pix'), i.get('w'), i.get('h'), i.get('fps'), len(r), 'scenes', i.get('bad', ''), flush=True)
        for n, (a, b, fs) in enumerate(r): cells.append((f"{x['id']}.{n}", x, i, a, b, fs)); info[f"{x['id']}.{n}"] = {**x, **i, 'z': x['z'], 'from': round(a, 2), 'to': round(b, 2)}
        info.setdefault('files', {})[x['id']] = {**i, 'n': len(r)}
per = 30
for s in range(0, len(cells), per):
    im = Image.new('RGB', (2070, 1700), (20, 20, 20)); d = ImageDraw.Draw(im)
    for n, (k, x, i, a, b, fs) in enumerate(cells[s:s+per]):
        X, Y = n % 3*690, n//3*170; q = X
        for f in fs: f = f.resize((min(228, round(f.width*150/f.height)), 150)); im.paste(f, (q, Y)); q += f.width + 1
        d.text((X+3, Y+153), f"{k}  {x['title'][:52]}  {a:.0f}-{b:.0f}s {x['z']/max(1, i['s'])/1e6:.1f}MB/s {i['fps']:.0f}fps {i['codec']}", fill=(255, 220, 120))
    im.save(f'{out}/{name}{part}-{s//per:02d}.jpg', quality=78)
json.dump(info, open(f'{out}/{name}{part}.json', 'w'), indent=0, ensure_ascii=False); print(len(cells), 'scenes')
