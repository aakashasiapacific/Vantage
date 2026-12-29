"""Looks closely at a few wallpapers on the emulator: python3 tests/one.py OUT CATALOG ID,ID,..."""
import json, re, sys, time
from device import *
cat = json.load(open(sys.argv[2])); L = {i['id']: i for i in cat['items'] + cat.get('new', [])}
def log(pat): return [l[:260] for l in sh('logcat', '-d').split('\n') if re.search(pat, l)]
print(shell('dumpsys media.player | grep -iE "decoder.*(hevc|h265)|hevc.*decoder" | sort | uniq -c')); print(shell('ls -la /apex/com.android.media.swcodec/etc/ /vendor/etc/ | grep -i codec'))
def compare(i, path):
    """How far the app's preview is from the same moment read by ffmpeg, the right way up and turned or mirrored."""
    import subprocess, tempfile, numpy as np; from PIL import Image, ImageOps
    d = tempfile.mkdtemp(); subprocess.run(['adb', 'exec-out', 'cat', path], stdout=open(d+'/a.webp', 'wb')); a = Image.open(d+'/a.webp').convert('RGB'); src = subprocess.run(['curl', '-sIL', '-o', '/dev/null', '-w', '%{url_effective}', i['u']], capture_output=True, text=True).stdout
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', f"{i['s']/2:.2f}", '-i', src, '-frames:v', '1', d+'/b.png'], timeout=100); b = Image.open(d+'/b.png').convert('RGB'); w, h = b.size; want = 9/19.5
    b = b.crop((round((w-h*want)/2), 0, round((w+h*want)/2), h)) if w/h > want else b.crop((0, round((h-w/want)/2), w, round((h+w/want)/2))) if w/h < want*.9 else b
    x = np.asarray(a.resize((54, 117)), float); y = b.resize((54, 117)); g = lambda q: abs(x-np.asarray(q, float)).mean(); return a.size, 'as it is %.1f, upside down %.1f, mirrored %.1f, turned %.1f' % (g(y), g(ImageOps.flip(y)), g(ImageOps.mirror(y)), g(y.rotate(180)))
for k in sys.argv[3].split(','):
    i = L[k]; print('=====', k, i['t'], i['w'], i['h'], i['f'], i['x'], i['z'], flush=True); shell('logcat -c'); shell(f"rm -f /data/data/{APP}/files/previews/{k}.webp"); t0 = time.time(); show(i)
    while time.time()-t0 < 25:
        z = re.findall(r'(\d+) \S*' + re.escape(k) + r'\.webp', shell(f"find /data/data/{APP} -name '{k}.webp' -exec stat -c '%s %n' {{}} +")); 
        if z: break
        time.sleep(3)
    if z and 'zp' not in i:
        try: print('against ffmpeg:', *compare(i, f'/data/data/{APP}/files/previews/{k}.webp'), flush=True)
        except Exception as e: print('no comparison', e)
    print('picture', z, f'{time.time()-t0:.0f} s', flush=True); print('\n'.join(log(r' vantage |StagefrightM|FrameDecoder.*(rror|fail)|CCodec.*(rror|fail)|MediaCodec.*(rror|fail)')[-8:]), flush=True)
    if i['z'] > 70e6: continue
    print('tapped', tap('Download', exact=False)); 
    for n in range(3): time.sleep(5); print(n*5+5, 's', shell(f'pidof {APP}').strip() or 'NOT RUNNING', '/'.join(t for t, d, b, c in nodes() if t)[:120], flush=True)
    tap('Play again', exact=False, wait=1); print('on screen: change %.2f, light %.0f' % moving('one', .4, False)); shell(f"rm -f /data/data/{APP}/files/previews/{k}.webp")
    print('\n'.join(log(r'am_kill|lowmemorykiller|lmkd|has died|Killing|DEBUG|FATAL|libc.*Fatal|tombstone|AndroidRuntime: (FATAL|\\s+at)|goldfish.*(rror|fail)| vantage .*(topped|Exception|play)|am_proc_died|am_finish|WIN DEATH|force-stop|Force stopping')[-22:]), flush=True)
