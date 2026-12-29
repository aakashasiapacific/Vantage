"""One small picture every few seconds of a very long video, to choose moments from: python3 sheets_time.py URL NAME STEP OUT [FROM TO]"""
import concurrent.futures as cf, io, subprocess, sys
from PIL import Image, ImageDraw
from check import FF, probe, tls
u, name, step, out = sys.argv[1], sys.argv[2], float(sys.argv[3]), sys.argv[4]; i = probe(u); print(i); a, b = (float(sys.argv[5]), float(sys.argv[6])) if len(sys.argv) > 6 else (4, i['s'] - 4); T = []
while a < b: T.append(a); a += step
def one(t):
    p = subprocess.run([FF, '-v', 'error', *tls(u), '-ss', f'{t:.2f}', '-i', u, '-frames:v', '1', '-vf', 'scale=-2:130:flags=area', '-f', 'image2pipe', '-c:v', 'png', '-'], capture_output=True, timeout=200); print(t, len(p.stdout), flush=True); return Image.open(io.BytesIO(p.stdout)).convert('RGB') if p.stdout else None
with cf.ThreadPoolExecutor(3) as ex: F = list(ex.map(one, T))
for s in range(0, len(T), 80):
    im = Image.new('RGB', (8*250, 10*150), (20, 20, 20)); d = ImageDraw.Draw(im)
    for n, (t, f) in enumerate(zip(T[s:s+80], F[s:s+80])):
        X, Y = n % 8*250, n//8*150
        if f: im.paste(f.crop(((f.width-min(248, f.width))//2, 0, (f.width+min(248, f.width))//2, 130)), (X, Y))
        d.text((X+3, Y+132), f'{t:.0f}', fill=(255, 220, 120))
    im.save(f'{out}/{name}-{s//80}.jpg', quality=82)
