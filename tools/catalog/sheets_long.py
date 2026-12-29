"""Splits long openly licensed videos into their scenes and draws contact sheets of them: python3 sheets_long.py LIST.json NAME OUT"""
import io, json, os, re, subprocess, sys
from PIL import Image, ImageDraw
from check import FF, probe, tls
from net import best, fetch
L, name, out = json.load(open(sys.argv[1])), sys.argv[2], sys.argv[3]; os.makedirs(out, exist_ok=True); R = []; info = {}
def frame(u, t):
    p = subprocess.run([FF, '-v', 'error', *tls(u), '-ss', f'{t:.2f}', '-i', u, '-frames:v', '1', '-vf', 'scale=-2:130:flags=area', '-f', 'image2pipe', '-c:v', 'png', '-'], capture_output=True, timeout=100); return Image.open(io.BytesIO(p.stdout)).convert('RGB') if p.stdout else None
for x in L:
    try:
        s, h, b, u = fetch(x['url'], 'HEAD'); src, rate = best(x['url']); i = probe(src); print(x['id'], s, h.get('content-length'), i.get('w'), i.get('h'), i.get('s'), i.get('codec'), i.get('bad', ''), flush=True)
        if 'bad' in i or i['w'] < 3200 and not (i['h'] > i['w']*1.4 and i['w'] >= 1080): continue
        z = int(rate/8*i['s']) if rate else int(h.get('content-length') or 0); cuts = [0.0]
        if i['s'] > 40:
            low = x['url'].replace('~orig', '~small'); low = low if low != x['url'] and fetch(low, 'HEAD')[0] == 200 else src
            p = subprocess.run([FF, '-v', 'info', *tls(low), '-i', low, '-an', '-vf', "scale=320:-2,select='gt(scene,0.18)',showinfo", '-f', 'null', '-'], capture_output=True, text=True, timeout=1500).stderr; cuts += [float(m) for m in re.findall(r'pts_time:([\d.]+)', p)]
        cuts.append(i['s']); n = 0
        for a, b in zip(cuts, cuts[1:]):
            if b - a < 7.5: continue
            fs = [frame(src, t) for t in (a + 1, (a+b)/2, b - 1)]; R.append((x, i, z, a, b, [f for f in fs if f])); n += 1
        print('  ', len(cuts) - 1, 'scenes,', n, 'long enough', flush=True)
    except Exception as e: print('!!', x['id'], type(e).__name__, str(e)[:200], flush=True)
per = 30
for s in range(0, len(R), per):
    im = Image.new('RGB', (2060, 1500), (20, 20, 20)); d = ImageDraw.Draw(im)
    for n, (x, i, z, a, b, fs) in enumerate(R[s:s+per]):
        X, Y = n % 3*688, n//3*150; k = X
        for f in fs: f = f.resize((min(228, round(f.width*130/f.height)), 130)); im.paste(f, (k, Y)); k += f.width + 1
        d.text((X+3, Y+132), f"{s+n}  {x['title'][:46]}  {a:.0f}-{b:.0f}s {z/i['s']/1e6 if i['s'] else 0:.1f}MB/s {i['fps']:.0f}fps", fill=(255, 220, 120)); info[s+n] = {**x, **i, 'z': z, 'from': a, 'to': b}
    im.save(f'{out}/{name}-{s//per:02d}.jpg', quality=80)
json.dump(info, open(f'{out}/{name}.json', 'w'), indent=0, ensure_ascii=False); print(len(R), 'scenes')
