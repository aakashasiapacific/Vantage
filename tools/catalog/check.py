"""Opens every link once and writes down what it really is: status, size, length, resolution, codec, colours, movement,
banding, and whether the end meets the start. Results are kept in catalog/checked.json, so later runs only open new links.
Pictures and videos are looked at in a temporary folder and thrown away."""
import concurrent.futures as cf, io, json, math, os, re, subprocess, sys, tempfile, time, urllib.parse
from net import AGENT, HERE, fetch
ROOT = os.path.dirname(os.path.dirname(HERE)); STORE = os.environ.get('CHECKED') or os.path.join(ROOT, 'catalog', 'checked.json')
try: import imageio_ffmpeg; FF = imageio_ffmpeg.get_ffmpeg_exe()
except ImportError: FF = 'ffmpeg'
import numpy as np
from PIL import Image
CA = os.path.join(tempfile.gettempdir(), 'vantage-apple.pem')
if not os.path.exists(CA): open(CA, 'w').write(open(os.path.join(HERE, 'apple_root_ca.pem')).read())

def tls(url): return ['-tls_verify', '1', '-ca_file', CA if 'sylvan.apple.com' in url else '/etc/ssl/certs/ca-certificates.crt'] + (['-user_agent', AGENT] if 'wikimedia.org' in url else []) if url.startswith('https') else []
def probe(url):
    p = subprocess.run(['ffprobe', '-v', 'error', *tls(url), '-select_streams', 'v:0', '-show_entries', 'stream=codec_name,width,height,avg_frame_rate,pix_fmt,color_transfer,nb_frames,duration,bit_rate:format=duration,size,bit_rate', '-of', 'json', url], capture_output=True, text=True, timeout=120)
    d = json.loads(p.stdout or '{}')
    if not d.get('streams'): return {'bad': (p.stderr or 'no video').strip()[-160:]}
    s, f = d['streams'][0], d.get('format', {}); n, m = (s.get('avg_frame_rate') or '0/1').split('/'); secs = float(s.get('duration') or f.get('duration') or 0)
    return {'w': s['width'], 'h': s['height'], 's': round(secs, 2), 'fps': round(int(n)/max(1, int(m)), 2), 'codec': s['codec_name'], 'pix': s.get('pix_fmt'), 'hdr': s.get('color_transfer') in ('smpte2084', 'arib-std-b67')}

def frames(url, w, h, secs, pick):
    """Small RGB frames at the given times."""
    tw = 160; th = max(2, round(h*tw/w/2)*2); out = []
    for t in pick:
        p = subprocess.run([FF, '-v', 'error', *tls(url), '-ss', f'{max(0, t):.3f}', '-i', url, '-frames:v', '1', '-vf', f'scale={tw}:{th}:flags=area,format=rgb24', '-f', 'rawvideo', '-'], capture_output=True, timeout=120)
        out.append(np.frombuffer(p.stdout[:tw*th*3], np.uint8).reshape(th, tw, 3).astype(np.float32) if len(p.stdout) >= tw*th*3 else None)
    return out
def every(path, w, h):
    """All frames, small, from a file on disk."""
    tw = 96; th = max(2, round(h*tw/w/2)*2); p = subprocess.run([FF, '-v', 'error', '-i', path, '-vf', f'scale={tw}:{th}:flags=area,format=rgb24', '-fps_mode', 'passthrough', '-f', 'rawvideo', '-'], capture_output=True, timeout=240)
    return np.frombuffer(p.stdout[:len(p.stdout)//(tw*th*3)*(tw*th*3)], np.uint8).reshape(-1, th, tw, 3).astype(np.float32)
def banding(path):
    """CAMBI, the banding score that Netflix uses. Under about 5 is hard to see."""
    p = subprocess.run([FF, '-v', 'info', '-i', path, '-i', path, '-lavfi', '[0:v]fps=2,format=yuv420p[a];[1:v]fps=2,format=yuv420p[b];[a][b]libvmaf=feature=name=cambi:n_threads=4:log_fmt=json:log_path=/dev/stdout', '-t', '6', '-f', 'null', '-'], capture_output=True, text=True, timeout=240)
    m = re.search(r'"cambi"\s*:\s*\{[^}]*"mean"\s*:\s*([\d.]+)', p.stdout); return round(float(m[1]), 2) if m else None

def tones(a):
    """Three colours, top to bottom, that stand in for the picture until it loads."""
    h = a.shape[0]; r = []
    for i in range(3): b = a[h*i//3:h*(i+1)//3].reshape(-1, 3); r.append('%02X%02X%02X' % tuple(int(x) for x in b.mean(0)))
    return ','.join(r)
def looks(a):
    """Average brightness and how much of each colour name there is."""
    x = a.reshape(-1, 3)/255; mx, mn = x.max(1), x.min(1); d = mx - mn; v = mx; s = np.where(mx > 0, d/np.maximum(mx, 1e-6), 0); r, g, b = x.T; hue = np.zeros(len(x)); q = d > 1e-6
    i = q & (mx == r); hue[i] = (60*((g-b)/np.maximum(d, 1e-6)))[i] % 360; i = q & (mx == g) & (mx != r); hue[i] = (60*((b-r)/np.maximum(d, 1e-6)) + 120)[i]; i = q & (mx == b) & (mx != r) & (mx != g); hue[i] = (60*((r-g)/np.maximum(d, 1e-6)) + 240)[i]
    luma = float((x*[.299, .587, .114]).sum(1).mean()); w = s*v; n = {}; edge = [(14, 'red'), (40, 'orange'), (66, 'gold'), (158, 'green'), (192, 'teal'), (252, 'blue'), (292, 'purple'), (346, 'pink'), (361, 'red')]
    lo = 0
    for hi, k in edge: m = (hue >= lo) & (hue < hi) & (s > .22) & (v > .12); n[k] = n.get(k, 0) + float(w[m].sum()); lo = hi
    col = sum(n.values()); share = float(((s > .22) & (v > .12)).mean()); best = max(n, key=n.get)
    name = best if col/len(x) > .045 and share > .12 else 'black' if luma < .22 else 'white' if luma > .74 else 'grey'; return round(luma, 3), name, {k: round(v/len(x), 3) for k, v in n.items() if v/len(x) > .01}
def fingerprint(a): g = np.asarray(Image.fromarray(a.astype(np.uint8)).convert('L').resize((9, 16), Image.BOX), np.float32); return '%032x' % int(''.join('1' if z else '0' for z in (g[:, 1:] > g[:, :-1]).reshape(-1)), 2)

def look(it):
    """it: {'url', 'pv', 'whole': bool}. Returns the facts."""
    u = it['url']; r = {'seen': time.strftime('%Y-%m-%d')}
    s, h, b, f = fetch(u, 'HEAD')
    if s in (403, 405, 501): s, h, b, f = fetch(u, headers={'Range': 'bytes=0-1'}, limit=2); n = h.get('content-range', '').split('/')[-1]; h['content-length'] = n if n.isdigit() else h.get('content-length', '0')
    r['status'] = s; r['z'] = int(h.get('content-length') or 0); r['type'] = h.get('content-type', '')
    if s not in (200, 206): return r
    try:
        r.update(probe(u))
        if 'bad' in r: return r
        w, hh, secs = r['w'], r['h'], r['s']
        if it.get('whole') and r['z'] < 90e6:
            with tempfile.TemporaryDirectory() as d:
                p = os.path.join(d, 'v'); s, _, body, _ = fetch(u, timeout=120)
                if s != 200 or r['z'] and len(body) != r['z']: r['bad'] = f'sent {len(body)} of {r["z"]} bytes'; return r
                r['z'] = len(body)
                open(p, 'wb').write(body); a = every(p, w, hh); n = len(a); r['n'] = n
                if n < 8: r['bad'] = f'only {n} frames'; return r
                step = np.abs(a[1:]-a[:-1]).mean((1, 2, 3)); r['gap'] = round(float(np.abs(a[-1]-a[0]).mean()), 2); r['step'] = round(float(np.percentile(step, 90)), 3); r['move'] = round(float(step.mean()*(n-1)/max(.1, secs)), 2)
                r['dead'] = bool(step.max() < .05); r['cambi'] = banding(p); m = a[min(n-1, n//2)]; r['end'] = tones(a[-1]); r['fp'] = [fingerprint(a[int(x*(n-1))]) for x in (0, .5, 1)]
        else:
            a = [x for x in frames(u, w, hh, secs, [secs*.1, secs*.1 + 1, secs*.5, secs*.9]) if x is not None]
            if len(a) < 3: r['bad'] = 'frames would not decode'; return r
            r['gap'] = 99; r['move'] = round(float(np.abs(a[1]-a[0]).mean()), 2); m = a[len(a)//2]; r['fp'] = [fingerprint(x) for x in a[-2:]]
        if it.get('wide') is None and w > hh: cut = max(1, round(m.shape[0]*9/19.5)); x0 = (m.shape[1]-cut)//2; m = m[:, x0:x0+cut]
        r['tones'] = tones(m); r['luma'], r['colour'], r['mix'] = looks(m)
    except subprocess.TimeoutExpired: r['bad'] = 'too slow to open'
    except Exception as e: r['bad'] = f'{type(e).__name__}: {e}'[:160]
    if (it.get('pv') or '').startswith('https'):
        s, h, b, f = fetch(it['pv'], 'HEAD'); r['pv'] = s; r['vz'] = int(h.get('content-length') or 0)
    return r

def load(): return json.load(open(STORE)) if os.path.exists(STORE) else {}
def run(items, workers=6, minutes=300, redo=lambda r: r.get('status') in (0, 429, 500, 502, 503, 504) or 'too slow' in r.get('bad', '') or r.get('bad', '').startswith('sent ')):
    """Hosts are worked through side by side, but each host only one link at a time."""
    seen = load(); todo = {}; again = []; t0 = time.time()
    for i in items:
        if i['url'] not in seen or redo(seen[i['url']]): todo.setdefault(urllib.parse.urlsplit(i['url']).hostname, []).append(i)
        elif os.environ.get('AGAIN') and seen[i['url']].get('status') in (200, 206):       # known and good: does it still answer?
            c, h, b, u = fetch(i['url'], 'HEAD'); again.append(i['url']) if c not in (200, 206) else None; seen[i['url']]['status'] = c if c in (403, 404, 410) else seen[i['url']]['status']; time.sleep(.3)
    if again: print(len(again), 'no longer answer', again[:10])
    print({k: len(v) for k, v in todo.items()}, 'to open;', len(seen), 'known', flush=True); done = [0]
    def host(l):
        for i in l:
            if time.time()-t0 > minutes*60: return
            r = look(i); seen[i['url']] = r; done[0] += 1; print(done[0], r.get('status'), r.get('w'), r.get('h'), r.get('s'), r.get('z'), r.get('codec'), 'gap', r.get('gap'), 'step', r.get('step'), 'cambi', r.get('cambi'), r.get('colour'), r.get('bad', ''), i['url'].split('/')[-1][:70], flush=True)
            if done[0] % 25 == 0: save(seen)
    with cf.ThreadPoolExecutor(workers) as ex: list(ex.map(host, todo.values()))
    save(seen); return seen
def save(seen): t = STORE + '.tmp'; json.dump(dict(sorted(seen.items())), open(t, 'w'), indent=0, ensure_ascii=False); os.replace(t, STORE)

def want(source, lists):
    """The links of one source that need opening."""
    r = json.load(open(os.path.join(lists, source + '.json'))); out = []
    if source == 'binarycores': out = [{'url': x['url'], 'pv': x['pv'] or re.sub(r'\.\w+$', '.webp', x['url']), 'whole': True} for x in r if '-preview.' not in x['url'] and (x['w'] or 1080) >= 1080]
    if source == 'apple':
        for x in r:
            for k in ('url-1080-H264', 'url-4K-SDR'): out += [{'url': u, 'pv': x.get('previewImage') if k == 'url-1080-H264' else None} for u in x.get(k, [])]
    return out
if __name__ == '__main__':
    source, lists = sys.argv[1:3]; got = run(want(source, lists), minutes=float(sys.argv[3]) if len(sys.argv) > 3 else 300); ok = [r for r in got.values() if r.get('status') in (200, 206) and 'bad' not in r]; print(source, len(got), 'opened,', len(ok), 'good')
