"""Looks at the small picture of every stock wallpaper from more_stock(): python3 check_pics.py CATALOG.json OUT.json [MINUTES]
A maker's clip often starts black, and then the picture a site makes of it is black too. For those, and for the ones with no picture at all,
it measures the frame the app would read from the middle of the video. Only numbers are kept: brightness 0-255 and bytes."""
import concurrent.futures as cf, io, json, os, subprocess, sys, tempfile, time, zlib
import numpy as np
from PIL import Image
from net import fetch
def bright(im): return round(float(np.asarray(im.convert('L').resize((90, 195))).mean()), 1)
def look(i, was):
    r = {'v': i['v']}
    if i['v'] != 'frame':
        s, h, b, u = fetch(i['v'], timeout=60); r['status'] = s
        try: im = Image.open(io.BytesIO(b)); r['pic'] = bright(im); r['z'] = len(b); r['size'] = list(im.size)
        except Exception: r['pic'] = -1
        if r['pic'] >= 14: return r
    z = i.get('zp'); s, h, b, u = fetch(i['u'], headers={'Range': f'bytes={z[0]}-{z[0]+z[1]-1}'} if z else None, timeout=240)
    if s not in (200, 206): r['bad'] = s; return r
    if z and z[2]: b = zlib.decompressobj(-15).decompress(b)
    with tempfile.TemporaryDirectory() as d:
        p = os.path.join(d, 'v'); open(p, 'wb').write(b); q = subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries', 'packet=pts_time,size,flags', '-of', 'csv=p=0', p], capture_output=True, text=True, timeout=100).stdout.split('\n')
        k = [(float(a[0]), int(a[1])) for a in (l.split(',') for l in q) if len(a) > 2 and 'K' in a[2] and a[0] != 'N/A']; r['keys'] = len(k)
        if not k: r['bad'] = 'no key frames'; return r
        t, n = min(k, key=lambda x: abs(x[0] - k[0][0] - i['s']/2)); r['at'] = round(t, 2); r['kz'] = n
        o = subprocess.run(['ffmpeg', '-v', 'error', '-ss', f'{max(0, t-.001):.3f}', '-i', p, '-frames:v', '1', '-f', 'image2pipe', '-c:v', 'png', '-vf', 'scale=180:-2', '-'], capture_output=True, timeout=100).stdout
        r['frame'] = bright(Image.open(io.BytesIO(o))) if o else -1
    return r
cat, out = json.load(open(sys.argv[1])), sys.argv[2]; minutes = float(sys.argv[3]) if len(sys.argv) > 3 else 40; seen = json.load(open(out)) if os.path.exists(out) else {}; t0 = time.time()
todo = [i for i in cat['items'] + cat.get('new', []) if i['g'] == 'Stock' and 'binarycores' not in i['u'] and (seen.get(i['id'], {}).get('v') != i['v'] or 'bad' in seen[i['id']])]; print(len(todo), 'to look at', flush=True)
def work(i):
    if time.time() - t0 > minutes*60: return
    try: r = look(i, seen.get(i['id']))
    except Exception as e: r = {'v': i['v'], 'bad': f'{type(e).__name__}: {e}'[:120]}
    seen[i['id']] = r; print(i['id'], i['t'], {k: v for k, v in r.items() if k != 'v'}, flush=True)
with cf.ThreadPoolExecutor(6) as ex: list(ex.map(work, todo))
json.dump(dict(sorted(seen.items())), open(out, 'w'), indent=0, ensure_ascii=False)
