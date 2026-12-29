"""Opens every stock live wallpaper on a list, whole, and writes down what it really is: python3 check_stock.py LIST.json OUT.json [MINUTES]
The list holds {key, url, zip?: [offset, packed size, method], z, pv?}. Videos go to a temporary folder and are thrown away; only numbers are kept."""
import concurrent.futures as cf, json, os, subprocess, sys, tempfile, time, urllib.parse, zlib
import numpy as np
from PIL import Image
from net import fetch
import check
from check import FF, banding, every, fingerprint, looks, probe, tones

def pull(x):
    """The video's bytes, or a reason."""
    if x.get('zip'):
        a, n, m = x['zip']; s, h, b, u = fetch(x['url'], headers={'Range': f'bytes={a}-{a+n-1}'}, timeout=240)
        if s != 206 or len(b) != n: return None, f'sent {len(b)} of {n} bytes', s
        return (zlib.decompressobj(-15).decompress(b) if m == 8 else b), None, s
    s, h, b, u = fetch(x['url'], timeout=240); n = int(h.get('content-length') or 0)
    if s != 200: return None, f'HTTP {s}', s
    if 'text/html' in h.get('content-type', ''): return None, 'a web page, not a file', s
    return (b, None, s) if not n or n == len(b) else (None, f'sent {len(b)} of {n} bytes', s)
def boxes(b):
    """Where an MP4 keeps its index: [(name, offset, length)] of its outer boxes."""
    p, r = 0, []
    while p + 16 <= len(b) and len(r) < 12:
        n = int.from_bytes(b[p:p+4], 'big'); k = b[p+4:p+8]; n = int.from_bytes(b[p+8:p+16], 'big') if n == 1 else n or len(b) - p
        if n < 8 or not k.isalnum(): break
        r.append((k.decode('latin1'), p, n)); p += n
    return r
def stuck(path, w, h, secs):
    """Is something printed on top that stays put while the picture moves? 0 for nothing; a logo or a line of text gives 40 or more."""
    tw = 540; th = round(h*tw/w/2)*2; f = []
    for i in range(10):
        p = subprocess.run([FF, '-v', 'error', '-ss', f'{secs*(i+.5)/10:.3f}', '-i', path, '-frames:v', '1', '-vf', f'scale={tw}:{th},format=gray', '-f', 'rawvideo', '-'], capture_output=True, timeout=90).stdout
        if len(p) >= tw*th: f.append(np.frombuffer(p[:tw*th], np.uint8).reshape(th, tw).astype(np.float32))
    if len(f) < 6: return None
    a = np.stack(f); gy, gx = np.gradient(a, axis=(1, 2)); g = np.sqrt(gx*gx + gy*gy); still = np.median(g, 0) * (np.abs(gx.mean(0)) + np.abs(gy.mean(0)) > .8*g.mean(0)); move = a.std(0); s = (still > 14) & (move < 9)
    c = np.pad(s.astype(np.float32).cumsum(0).cumsum(1), ((1, 0), (1, 0))); H, W = 40, 120; q = c[H:, W:] - c[:-H, W:] - c[H:, :-W] + c[:-H, :-W]; y, xx = np.unravel_index(q.argmax(), q.shape); return [int(q.max()), int(xx*100/tw), int(y*100/th), int(s.sum())]
def look(x):
    r = {'seen': time.strftime('%Y-%m-%d'), 'status': 0}
    try:
        b, why, s = pull(x); r['status'] = s
        if b is None: r['bad'] = why; return r
        r['z'] = len(b); r['box'] = boxes(b)
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, 'v'); open(p, 'wb').write(b); del b; r.update(probe(p))
            if 'bad' in r: return r
            w, h, secs = r['w'], r['h'], r['s']
            if min(w, h) < 900: return r
            a = every(p, w, h) if secs < 90 else None
            if a is None or len(a) < 8: r['bad'] = 'too long or too few frames'; return r
            n = len(a); r['n'] = n; step = np.abs(a[1:]-a[:-1]).mean((1, 2, 3)); r['gap'] = round(float(np.abs(a[-1]-a[0]).mean()), 2); r['step'] = round(float(np.percentile(step, 90)), 3); r['move'] = round(float(step.mean()*(n-1)/max(.1, secs)), 2); r['dead'] = bool(step.max() < .05)
            r['far'] = round(float(max(np.abs(a[int(q*(n-1))]-a[0]).mean() for q in (.25, .5, .75))), 1); r['ends'] = [round(float(a[0].mean()), 1), round(float(a[-1].mean()), 1)]
            r['cambi'] = banding(p); r['stuck'] = stuck(p, w, h, secs); m = a[n//2]; r['end'] = tones(a[-1]); r['fp'] = [fingerprint(a[int(q*(n-1))]) for q in (0, .5, 1)]
            if w > h: cut = max(1, round(m.shape[0]*9/19.5)); x0 = (m.shape[1]-cut)//2; m = m[:, x0:x0+cut]
            r['tones'] = tones(m); r['luma'], r['colour'], r['mix'] = looks(m)
            k = subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries', 'packet=pos,size,flags', '-read_intervals', '%+#1', '-of', 'csv=p=0', p], capture_output=True, text=True).stdout.strip().split('\n')[0]; r['first'] = k
    except subprocess.TimeoutExpired: r['bad'] = 'too slow to open'
    except Exception as e: r['bad'] = f'{type(e).__name__}: {e}'[:160]
    if x.get('pv'):
        s, h, b, f = fetch(x['pv']); r['pv'] = s; r['vz'] = len(b)
        try:
            import io; im = Image.open(io.BytesIO(b)); r['pvs'] = list(im.size)
        except Exception: r['pv'] = 0
    return r

if __name__ == '__main__':
    items = json.load(open(sys.argv[1])); out = sys.argv[2]; minutes = float(sys.argv[3]) if len(sys.argv) > 3 else 90; seen = json.load(open(out)) if os.path.exists(out) else {}; t0 = time.time(); hosts = {}
    if os.environ.get('AGAIN'):      # the weekly look: everything known so far, and does each link still answer?
        import glob
        for p in sorted(glob.glob(os.path.join(os.path.dirname(out) or '.', 'checked-stock*.json'))): seen.update(json.load(open(p)))
        def still(x):
            r = seen.get(x['key'])
            if not r or r.get('bad') or r.get('status') not in (200, 206) or time.time() - t0 > minutes*30: return
            a = x['zip'][0] if x.get('zip') else 0; s, h, b, u = fetch(x['url'], headers={'Range': f'bytes={a}-{a+15}'}, timeout=60)
            if s in (401, 404, 410): print('gone', s, x.get('phone'), x['name'][-50:], flush=True); r['status'] = s
        with cf.ThreadPoolExecutor(6) as ex: list(ex.map(still, items))
    for x in items:
        r = seen.get(x['key'])
        if not r or r.get('status') in (0, 429, 500, 502, 503) or r.get('bad', '').startswith('sent'): hosts.setdefault(urllib.parse.urlsplit(x['url']).hostname, []).append(x)
    print({k: len(v) for k, v in hosts.items()}, 'to open', flush=True); done = [0]
    def save(): t = out + '.tmp'; json.dump(dict(sorted(seen.items())), open(t, 'w'), indent=0, ensure_ascii=False); os.replace(t, out)
    def work(l):
        while l and time.time() - t0 < minutes*60:
            try: x = l.pop(0)
            except IndexError: return
            r = look(x); seen[x['key']] = r; done[0] += 1; print(done[0], r.get('status'), r.get('w'), r.get('h'), r.get('s'), r.get('z'), r.get('codec'), 'gap', r.get('gap'), 'step', r.get('step'), 'far', r.get('far'), 'cambi', r.get('cambi'), 'stuck', r.get('stuck'), r.get('colour'), r.get('bad', ''), 'pv', r.get('pv'), x.get('phone'), x['name'][-50:], flush=True)
            if done[0] % 10 == 0: save()
    with cf.ThreadPoolExecutor(4) as ex:
        for l in hosts.values():
            for _ in range(3 if 'google' in str(l[0]['url']) and len(l) > 20 else 2 if len(l) > 20 else 1): ex.submit(work, l)
    save(); ok = [r for r in seen.values() if r.get('status') in (200, 206) and 'bad' not in r]; print(len(seen), 'opened,', len(ok), 'good')
