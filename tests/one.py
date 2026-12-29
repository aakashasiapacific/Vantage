"""Looks closely at a few wallpapers on the emulator: python3 tests/one.py OUT CATALOG ID,ID,..."""
import json, re, sys, time
from device import *
cat = json.load(open(sys.argv[2])); L = {i['id']: i for i in cat['items'] + cat.get('new', [])}
def log(pat): return [l[:260] for l in sh('logcat', '-d').split('\n') if re.search(pat, l)]
print(shell('dumpsys media.player | grep -iE "decoder.*(hevc|h265)|hevc.*decoder" | sort | uniq -c')); print(shell('ls -la /apex/com.android.media.swcodec/etc/ /vendor/etc/ | grep -i codec'))
for k in sys.argv[3].split(','):
    i = L[k]; print('=====', k, i['t'], i['w'], i['h'], i['f'], i['x'], i['z'], flush=True); shell('logcat -c'); shell(f"rm -f /data/data/{APP}/files/pics/{k}.webp"); t0 = time.time(); show(i)
    while time.time()-t0 < 25:
        z = re.findall(r'(\d+) \S*' + re.escape(k) + r'\.webp', shell(f"find /data/data/{APP} -name '{k}.webp' -exec stat -c '%s %n' {{}} +")); 
        if z: break
        time.sleep(3)
    print('picture', z, f'{time.time()-t0:.0f} s', flush=True); print('\n'.join(log(r' vantage |StagefrightM|FrameDecoder.*(rror|fail)|CCodec.*(rror|fail)|MediaCodec.*(rror|fail)')[-8:]), flush=True)
    if i['z'] > 70e6: continue
    print('tapped', tap('Download', exact=False)); 
    for n in range(3): time.sleep(5); print(n*5+5, 's', shell(f'pidof {APP}').strip() or 'NOT RUNNING', '/'.join(t for t, d, b, c in nodes() if t)[:120], flush=True)
    tap('Play again', exact=False, wait=1); print('on screen: change %.2f, light %.0f' % moving('one', .4, False)); shell(f"rm -f /data/data/{APP}/files/pics/{k}.webp")
    print('\n'.join(log(r'am_kill|lowmemorykiller|lmkd|has died|Killing|DEBUG|FATAL|libc.*Fatal|tombstone|AndroidRuntime: (FATAL|\\s+at)|goldfish.*(rror|fail)| vantage .*(topped|Exception|play)|am_proc_died|am_finish|WIN DEATH|force-stop|Force stopping')[-22:]), flush=True)
