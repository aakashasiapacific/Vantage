"""Makes contact sheets of the openly licensed candidates, three moments each, so a person can choose by eye."""
import concurrent.futures as cf, io, json, os, subprocess, sys, urllib.parse
from PIL import Image, ImageDraw
from check import FF, probe, tls
from open_list import open_videos
lists, out, only = sys.argv[1], sys.argv[2], sys.argv[3].split(','); os.makedirs(out, exist_ok=True); C = [x for x in open_videos(lists) if x['src'] in only]; print(len(C), 'candidates')
def shots(x):
    try:
        i = probe(x['url'])
        if 'bad' in i: return x, i, []
        fs = []
        for t in ((.55, .8, .95) if x['zoom'] else (.12, .5, .85)):
            p = subprocess.run([FF, '-v', 'error', *tls(x['url']), '-ss', f"{i['s']*t:.2f}", '-i', x['url'], '-frames:v', '1', '-vf', 'scale=-2:130:flags=area', '-f', 'image2pipe', '-c:v', 'png', '-'], capture_output=True, timeout=100)
            if p.stdout: fs.append(Image.open(io.BytesIO(p.stdout)).convert('RGB'))
        return x, i, fs
    except Exception as e: return x, {'bad': str(e)[:80]}, []
hosts = {}
for x in C: hosts.setdefault(urllib.parse.urlsplit(x['url']).hostname, []).append(x)
print({k: len(v) for k, v in hosts.items()}); got = {}
def lane(l):
    for x in l: r = shots(x); got[x['src'] + x['id']] = r; print(len(got), x['id'], r[1].get('s'), r[1].get('bad', ''), flush=True)
lanes = [v[i::3] for v in hosts.values() for i in range(3)]
with cf.ThreadPoolExecutor(len(lanes)) as ex: list(ex.map(lane, lanes))
R = [got[x['src'] + x['id']] for x in C if got[x['src'] + x['id']][2]]; per = 30; info = {}
for s in range(0, len(R), per):
    im = Image.new('RGB', (2060, 10*150), (20, 20, 20)); d = ImageDraw.Draw(im)
    for n, (x, i, fs) in enumerate(R[s:s+per]):
        X, Y = n % 3*688, n//3*150; k = X
        for f in fs: f = f.resize((min(228, round(f.width*130/f.height)), 130)); im.paste(f, (k, Y)); k += f.width + 1
        d.text((X+3, Y+132), f"{s+n}  {x['title'][:62]}  {i['s']:.0f}s {(x['z'] or 0)/1e6:.0f}MB {i['fps']:.0f}fps", fill=(255, 220, 120)); info[s+n] = {**x, **i}
    im.save(f"{out}/{'-'.join(only)}-{s//per:02d}.jpg", quality=80)
json.dump(info, open(f"{out}/{'-'.join(only)}.json", 'w'), indent=0, ensure_ascii=False)
