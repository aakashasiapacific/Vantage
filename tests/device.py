"""Drives the real app on a running Android device or emulator: browse, search, download, play, set, resume. Prints one line per check.
Only pictures that hold nothing but openly licensed videos are saved."""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET
APP = os.environ.get('APP_ID', 'app.vantage'); OUT = sys.argv[1]; os.makedirs(OUT, exist_ok=True); bad = []
def sh(*a, t=60): return subprocess.run(['adb', *a], capture_output=True, text=True, timeout=t).stdout
def shell(c, t=60): return sh('shell', c, t=t)
def ok(name, good, more=''): print(('PASS ' if good else 'FAIL ') + name, more, flush=True); bad.append(name) if not good else None
def tree():
    for n in range(5):
        shell('uiautomator dump /sdcard/u.xml'); x = sh('exec-out', 'cat', '/sdcard/u.xml')
        try: return ET.fromstring(x[x.index('<?xml'):])
        except (ValueError, ET.ParseError): time.sleep(1)
    return ET.fromstring('<a/>')
def nodes(): return [(e.get('text') or '', e.get('content-desc') or '', [int(z) for z in re.findall(r'\d+', e.get('bounds') or '0,0,0,0')], e.get('class')) for e in tree().iter('node')]
def find(what, exact=True):
    for t, d, b, c in nodes():
        if (what in (t, d) if exact else what.lower() in (t + '|' + d).lower()) and b[2] > b[0] and b[3] > b[1]: return b
def tap(what, exact=True, wait=12):
    t0 = time.time()
    while time.time()-t0 < wait:
        b = find(what, exact)
        if b: shell(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(1.2); return True
        time.sleep(.7)
    return False
def see(what, exact=False, wait=20):
    t0 = time.time()
    while time.time()-t0 < wait:
        if find(what, exact): return True
        time.sleep(1)
    return False
def shot(name, keep=True):
    """Pictures that aren't to be kept never touch the folder that is saved."""
    keep = keep and (free[0] or name.startswith('interactive'))
    p = f'{OUT}/{name}.png' if keep else f'/tmp/{name}.png'; open(p, 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True, timeout=60).stdout); return p
def log(tag='vantage'): return sh('logcat', '-d', '-s', tag + ':V', 'AndroidRuntime:E')
def unlock():
    """Wakes the phone and gets past the lock screen, however long that takes here."""
    shell('input keyevent 224; wm dismiss-keyguard')
    for n in range(12):
        if not re.search(r'(isKeyguardShowing|mShowing|showing)=true', shell('dumpsys window policy; dumpsys activity activities | grep -i keyguardshowing')): return n
        time.sleep(.5); shell('wm dismiss-keyguard') if n % 4 else shell('input swipe 540 1900 540 500 150')
    print('still locked:', shell('dumpsys window policy | grep -i -A6 keyguard')[:600]); return -1
def crashed(): x = sh('logcat', '-d', '-s', 'AndroidRuntime:E'); return 'FATAL' in x and APP in x
def pic(p):
    from PIL import Image; import numpy as np; return np.asarray(Image.open(p).convert('RGB').resize((108, 234)), dtype=float)
def moving(name, gap=1.0, keep=True, box=(20, 130)):
    a = pic(shot(name, keep)); time.sleep(gap); b = pic(shot(name + '_b', False)); d = abs(a[box[0]:box[1]]-b[box[0]:box[1]]).mean(); lit = a[box[0]:box[1]].mean()
    return d, lit
def show(i):
    """Opens the page of one item and makes sure it is the one that opened."""
    free[0] = False; shell(f'am start -W -f 0x10008000 -n {APP}/app.vantage.Show --es id "{i["id"]}"'); time.sleep(2); on = see(i['t'], exact=True, wait=10); free[0] = on and i['g'] == 'Open'; return on
free = [False]     # true only while an openly licensed video is known to be the one on screen; no other picture of the screen is kept
def coarse(name):
    """A picture of the screen too coarse to show anyone's artwork, enough to judge the layout."""
    from PIL import Image; im = Image.open(shot(name, False)).convert('RGB'); im.resize((im.width//26, im.height//26), Image.BOX).resize((im.width//3, im.height//3), Image.NEAREST).save(f'{OUT}/{name}.png')
def get(i, words, limit=240):
    """Downloads one from its real source and waits for it."""
    show(i)
    if not tap(words, exact=False): return False, 'no button: ' + ' / '.join(t for t, d, b, c in nodes() if t)[:200]
    t0 = time.time()
    while time.time()-t0 < limit:
        if find('Set wallpaper'): return True, f'{time.time()-t0:.0f} s'
        n = [t for t, d, b, c in nodes() if t]; 
        if any('Try again' in t for t in n): return False, ' / '.join(n)[:240]
        time.sleep(2)
    return False, 'too slow: ' + ' / '.join(n)[:200]
def files(): return shell(f'ls -l /data/data/{APP}/files/videos 2>/dev/null')
