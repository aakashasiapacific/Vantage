"""The whole journey on an emulator, with real downloads. Run as: python3 tests/run.py OUT CATALOG"""
import json, re, sys, time
from device import *
cat = json.load(open(sys.argv[2])); items = cat['items'] + cat.get('new', []); every = len(items); items = [i for i in items if i.get('q') != 10]; shell('settings put global window_animation_scale 1')
def pick(f): return next((i for i in items if f(i)), None)
stock = pick(lambda i: i['g'] == 'Stock' and i['x'] == 'h264' and i['l'] != 2 and i['z'] < 12e6 and i['w'] < i['h']) or pick(lambda i: i['g'] == 'Stock')
once = pick(lambda i: i['g'] == 'Stock' and i['l'] == 2 and i['z'] < 9e6 and i['id'] != stock['id']); webm = pick(lambda i: i['x'] == 'vp9' and i['z'] < 40e6); apple = pick(lambda i: i['b'] == 'Apple TV' and 'u4' in i); soft = pick(lambda i: i['b'] == 'Apple TV' and 'u4' in i and i is not apple); webb = pick(lambda i: 'esawebb' in i['id']); eso = pick(lambda i: i['id'].startswith('eso')); noir = pick(lambda i: i['id'].startswith('noirlab')); stream = pick(lambda i: '.m3u8' in i['u']); scene = pick(lambda i: i.get('n') and '.m3u8' not in i['u']); film = pick(lambda i: i.get('n') and i['z'] > 5e9)
def main(*x): free[0] = False; return shell(f'am start -W -n {APP}/app.vantage.Main ' + ' '.join(x))
def frames(): x = shell(f'dumpsys gfxinfo {APP}'); g = lambda k: (re.search(k + r':\s*([\d.]+)', x) or [0, '?'])[1]; return f"{g('Total frames rendered')} frames, median {g('50th percentile')} ms, 90% {g('90th percentile')} ms, 99% {g('99th percentile')} ms"
def codecs(): x = shell('dumpsys media.resource_manager'); return len(re.findall(r'Id: |Name: ', x)) and len(re.findall(APP.replace('.', r'\.'), x))
def prefs(): return shell(f'cat /data/data/{APP}/shared_prefs/vantage.xml')

# ---- opening and browsing
shell('logcat -c'); t = main(); ok('opens', see('Wallpapers'), re.sub(r'\s+', ' ', ' '.join(re.findall(r'TotalTime: \d+', t)))); time.sleep(6); coarse('home'); n = [x for x, d, b, c in nodes() if x]; ok('home lists brands', 'Samsung' in n and 'Interactive' in n, ', '.join(n)[:300])
tap('Browse'); b = see(f'{every} wallpapers'); ok('browse shows every wallpaper', b, '' if b else ' / '.join(x or d for x, d, _, _ in nodes() if x or d)[:300]); shell(f'dumpsys gfxinfo {APP} reset'); t0 = time.time(); last = ''; same = 0; k = 0
while time.time()-t0 < 240 and same < 3:
    shell('input swipe 540 1900 540 300 90'); k += 1
    if k % 12 == 0: time.sleep(1); x = '|'.join(d for t, d, b, c in nodes() if d)[:400]; same = same + 1 if x == last else 0; last = x
ok('scrolls the full list to its end', same >= 3, f'{k} flings, {frames()}'); coarse('browse_end'); ok('nothing crashed while scrolling', not crashed())
mem = re.search(r'TOTAL PSS:\s*(\d+)', shell(f'dumpsys meminfo {APP}')); print('memory after scrolling', int(mem[1])//1024 if mem else '?', 'MB')
tap('Browse'); time.sleep(1); shell('input swipe 540 500 540 1700 80'); tap('Browse'); time.sleep(2)
b = find("Search 'S25', 'blue', 'jellyfish'"); shell(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}') if b else None; time.sleep(1); shell('input text nebula'); time.sleep(3); shell('input keyevent 111'); time.sleep(3); coarse('search_nebula'); r = [x for x, d, b, c in nodes() if re.match(r'\d+ wallpaper', x)]; e = [x for x, d, b, c in nodes() if c == 'android.widget.EditText']; ok('search finds nebulae', e == ['nebula'] and bool(r) and 0 < int(r[0].split()[0]) < len(items), f'typed nebula, box holds {e}, {r}')
main('-f 0x10008000'); time.sleep(3); tap('wallpapers with an engine', exact=False); ok('interactive list', see('ColorOS Hawa Mahal')); shot('interactive'); tap('ColorOS Hawa Mahal'); ok('interactive page', see('Open APKMirror')); shot('interactive_page'); shell('input keyevent 4'); shell('input keyevent 4')

# ---- downloading and playing, each from its own source
def play(name, i, words, keep):
    if not i: print('SKIP', name, 'none in the list'); return False
    g, why = get(i, words); ok(f'{name}: downloads "{i["t"]}"', g, why)
    if not g: shot('fail_' + i['id'][:20], keep); return False
    time.sleep(2.5); m, lit = moving('play_' + name, 1.5, keep); ok(f'{name}: plays and moves', m > .02 and lit > .5 or i['l'] == 2 and lit > .5, f'change {m:.2f}, light {lit:.0f}'); return True
play('stock', stock, 'Download', False); play('stock_once', once, 'Download', False); play('stock_webm', webm, 'Download', False); play('apple', apple, 'second loop', False); play('apple_2', soft, 'second loop', False); got = play('webb', webb, 'second loop', True); play('eso', eso, 'second loop' if eso and eso['z'] > 30e6 else 'Download', True); play('noirlab', noir, 'second loop' if noir and noir['z'] > 30e6 else 'Download', True)
# makers' videos kept on other sites: each kind of place, then pictures read out of a video
near = lambda f: min((i for i in items if i['g'] == 'Stock' and f(i)), key=lambda i: i['z'], default=None)
for n, f in (('github', lambda i: 'raw.githubusercontent' in i['u'] and i['l'] != 2), ('drive', lambda i: 'drive.usercontent' in i['u'] and 'zp' not in i and i['l'] == 0), ('drive_once', lambda i: 'drive.usercontent' in i['u'] and 'zp' not in i and i['l'] == 2 and i['x'] == 'h264'), ('iphone_mov', lambda i: i['u'].endswith('.mov') and 'archive.org' in i['u']), ('sony', lambda i: i['b'] == 'Sony'), ('in_a_zip', lambda i: 'zp' in i), ('photo_album', lambda i: 'lh3.' in i['u']), ('sourceforge', lambda i: 'sourceforge' in i['u'])): play(n, near(f), 'Download', False)
hosts = {}
for i in items:
    if i.get('v') == 'frame': hosts.setdefault(i['u'].split('/')[2] + (' zip' if 'zp' in i else ''), i)
for h, i in hosts.items():
    show(i); t0 = time.time(); z = 0
    while time.time()-t0 < 45 and not z: time.sleep(2); z = int((re.findall(r'(\d+) \S*' + re.escape(i['id']) + r'\.webp', shell(f"find /data/data/{APP} -name '{i['id']}.webp' -exec stat -c '%s %n' {{}} +")) or ['0'])[0])
    ok(f'picture read out of the video, {h}', z > 900, f'{i["t"]}: {z} bytes after {time.time()-t0:.0f} s')
play('stream', stream, 'second loop', True); play('scene', scene, 'second loop', True); play('hour_long_film', film, 'second loop', True)
print(files())
# the cut files, checked by another decoder
import subprocess, os
for n in re.findall(r'(\S+\.(?:mp4|webm))', files()):
    i = next((i for i in items if n.startswith(i['id'] + '.')), None)
    if not i: continue
    open('/tmp/v.bin', 'wb').write(subprocess.run(['adb', 'exec-out', f'cat $(find /data/data/{APP} -name {n})'], capture_output=True).stdout)
    p = subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v', '-show_entries', 'stream=codec_name,width,height,nb_frames,duration', '-of', 'csv=p=0', '/tmp/v.bin'], capture_output=True, text=True).stdout.strip(); e = subprocess.run(['ffmpeg', '-v', 'error', '-i', '/tmp/v.bin', '-f', 'null', '-'], capture_output=True, text=True).stderr.strip().split('\n'); e = [x for x in e if x]; ok(f'{n[:50]} decodes cleanly', not e, p + (f'; {len(e)} complaints: ' + e[0][:140] if e else ''))
if got:
    show(webb); tap('Options'); time.sleep(1); shot('options'); tap('Set wallpaper'); time.sleep(1); shot('where'); shell('input keyevent 4')
    # over several loops: never black, never frozen
    show(webb); low, still, old = 999, 0, None
    for n in range(14):
        a = pic(shot('t', False)); low = min(low, a[20:130].mean()); still += old is not None and abs(a[20:130]-old[20:130]).mean() < .01; old = a; time.sleep(.9)
    ok('loops without a black or frozen moment', low > .5 and still < 3, f'darkest {low:.1f}, still {still} of 13')

# ---- a broken connection, and an app that was closed halfway
big = pick(lambda i: 'esawebb' in i['id'] and i is not webb and i['z'] < 125e6)
if big:
    show(big); tap('Full video', exact=False); time.sleep(4); part = lambda: int((re.findall(r'\s(\d+)\s\S+\s\S+\s' + re.escape(big['id']) + r'\.part', files()) or ['0'])[0]); a = part(); shell('svc wifi disable; svc data disable'); time.sleep(6); mid = part(); shell('svc wifi enable; svc data enable'); time.sleep(6); z = part(); z = big['z'] if f"{big['id']}.mp4" in files() else z; ok('carries on after the connection breaks', z > mid >= a > 0, f'{a>>20} MB, cut at {mid>>20} MB, then {z>>20} MB')
    shell(f'am force-stop {APP}'); time.sleep(1); z = part(); show(big); see('Carry on', wait=8); shot('carry_on'); tap('Carry on', exact=False); time.sleep(5); y = part(); done = f"{big['id']}.mp4" in files(); ok('carries on after the app was closed', y > z or done, f'{z>>20} MB, then ' + ('finished' if done else f'{y>>20} MB'))
    t0 = time.time()
    while time.time()-t0 < 200 and f"{big['id']}.mp4" not in files(): time.sleep(3)
    size = int((re.findall(r'\s(\d+)\s\S+\s\S+\s' + re.escape(big['id']) + r'\.mp4', files()) or ['0'])[0]); ok('the resumed file is whole', size == big['z'], f'{size} of {big["z"]}')

# ---- setting it
if got:
    show(webb); tap('Set wallpaper'); tap('Both'); time.sleep(5); n = [x or d for x, d, b, c in nodes() if x or d]; print('system picker:', ' | '.join(n)[:300]); shot('picker')
    for go in range(4):      # Android's own picker is slow here and now and then misses a tap
        tap('Set wallpaper', wait=4); time.sleep(3); n = [x for x, d, b, c in nodes() if x]; w = next((x for x in n if re.search('home.*lock|both', x, re.I)), None); tap(w) if w else None; time.sleep(4)
        if f'{APP}/app.vantage.Wall' in shell('dumpsys wallpaper'): break
    time.sleep(2); shell('input keyevent 3'); time.sleep(3)
    d = shell('dumpsys wallpaper'); ok('Android runs it as the wallpaper', f'{APP}/app.vantage.Wall' in d); m, lit = moving('on_home', 1.5, True, (60, 170)); ok('moves on the home screen', m > .01, f'change {m:.2f}, light {lit:.0f}')
    shell('am start -a android.settings.SETTINGS'); time.sleep(12); ok('its decoder is let go when hidden', codecs() == 0, f'{codecs()} left'); shell('input keyevent 3'); time.sleep(3); m, lit = moving('on_home_again', 1.5, False, (60, 170)); ok('comes back and moves', m > .01 and lit > .5, f'change {m:.2f}')
    shell('locksettings set-disabled false; input keyevent 223'); time.sleep(3); shell('input keyevent 224'); time.sleep(3); m, lit = moving('on_lock', 1.5, True, (60, 170)); ok('moves on the lock screen', m > .01, f'change {m:.2f}, light {lit:.0f}'); unlock(); time.sleep(2)
    show(webb); tap('Options'); tap('Once on unlock'); time.sleep(1); shell('input keyevent 3'); time.sleep(1); shell('input keyevent 223'); time.sleep(2); k = unlock(); time.sleep(1); a, la = moving('once_a', .6, False, (60, 170)); time.sleep(int(min(25, webb['s'])) + 3); b, _ = moving('once_b', 1, False, (60, 170)); ok('plays once on unlock, then stays still', a > .005 and b < .005, f'change {a:.3f}, light {la:.0f}, later {b:.3f}, decoders {codecs()}, unlocked after {k} looks'); print('in front:', shell('dumpsys window | grep -E "mCurrentFocus|mFocusedApp"').strip()[:300])
    # a new favourite each day, chosen by hand and then with the clock moved on a day
    for i in (webb, eso): show(i); tap('Add to favourites')
    main('-f 0x10008000'); time.sleep(2); tap('Saved'); time.sleep(1.5); print('saved:', ' / '.join(x or d for x, d, _, _ in nodes() if x or d)[:500]); tap('New one every day'); time.sleep(1); shell('input keyevent 3; settings put global auto_time 0'); was = re.findall(r'<string name="home">[^<]*', prefs()); d = int(shell('date +%s').strip()); shell(f'date @{d + 86400*2}; input keyevent 223'); time.sleep(3); unlock(); shell('input keyevent 3'); time.sleep(8); now = re.findall(r'<string name="home">[^<]*', prefs()); ok('changes to the next favourite on a new day', bool(now) and now != was, f'{was} then {now}'); shell(f'date @{d + 10}; settings put global auto_time 1')

# ---- light theme and a monitor
main('-f 0x10008000'); time.sleep(2); shell('cmd uimode night no'); main('-f 0x10008000'); time.sleep(4); coarse('home_light'); shell('cmd uimode night yes')
shell('wm size 1920x1080; wm density 160'); time.sleep(4); main('-f 0x10008000'); time.sleep(6); coarse('dex_home'); ok('opens at monitor size', see('Wallpapers')); show(webb or eso); time.sleep(2); shot('dex_show'); shell('wm size reset; wm density reset'); time.sleep(3)
e = shell(f'dumpsys activity exit-info {APP}'); w = [l.strip() for l in e.split('\n') if 'reason=' in l]; print('why the app ended each time:', w); ok('the app never died by itself', not any(re.search(r'reason=(4|5|6) ', l) for l in w)); ok('nothing crashed', not crashed()); x = log(); print(x[-5000:])
print('\nFAILED: ' + '; '.join(bad) if bad else '\nEVERYTHING PASSED')
