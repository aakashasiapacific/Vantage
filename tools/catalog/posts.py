"""Phone news sites' posts about stock live wallpapers and the public folders they point to: python3 posts.py OUT.json
Uses each site's own WordPress interface. A site that says no is left alone."""
import html, json, re, sys, urllib.parse, concurrent.futures as cf
from net import fetch
SITES = 'technastic.com ytechb.com www.ytechb.com naldotech.com www.naldotech.com www.droidviews.com www.androidsage.com xiaomiui.net www.gizmochina.com www.thecustomdroid.com www.getdroidtips.com droidwin.com www.goandroid.co.in www.mobigyaan.com techtrickz.com nerdschalk.com piunikaweb.com beebom.com rprna.com en.rprna.com www.huaweicentral.com www.sammobile.com www.sammyfans.com rmupdate.com www.adimorahblog.com 9to5google.com www.nokiapoweruser.com nokiamob.net droidsoldier.com xiaomitime.com hyperosupdates.com www.gadgetstwist.com www.techbroll.com themefoxx.com www.phoneradar.com www.androidcentral.com techbeasts.com www.mobilescout.com www.theandroidsoul.com www.hardreset99.com www.wallpapersafari.com www.mysmartprice.com www.smartprix.com/bytes www.igeeksblog.com ioshacker.com www.idownloadblog.com 9to5mac.com www.androidauthority.com www.digitbin.com www.techniquehow.com www.leakite.com www.tecnobits.com www.gizbot.com allaboutsamsung.de www.areamobile.de tuttoandroid.net www.tuttoandroid.net www.hdblog.it www.androidworld.it www.frandroid.com www.nextpit.com andro4all.com www.xataka.com elandroidelibre.elespanol.com www.androidphoria.com'.split()
HOST = re.compile(r'https?://(?:drive\.google\.com|photos\.app\.goo\.gl|photos\.google\.com|mega\.nz|www\.mediafire\.com|mediafire\.com|(?:www\.)?dropbox\.com|1drv\.ms|androidfilehost\.com|www\.androidfilehost\.com|sourceforge\.net|github\.com|gofile\.io|pixeldrain\.com|t\.me|archive\.org|terabox\.com|we\.tl|disk\.yandex\.[a-z]+|yadi\.sk|cloud\.mail\.ru|box\.com|app\.box\.com|pcloud\.link|[^\s"\'<>]+\.(?:mp4|webm|mov|zip|apk))[^\s"\'<>)]*', re.I)
def site(s):
    r = {}; note = ''
    for q in ('live wallpapers', 'live wallpaper download', 'stock live wallpapers', 'video wallpapers'):
        for page in (1, 2, 3):
            c, h, b, u = fetch(f'https://{s}/wp-json/wp/v2/posts?search={urllib.parse.quote(q)}&per_page=50&page={page}&_fields=link,title,date,content', tries=2, timeout=50)
            if c != 200: note = note or f'{c}'; break
            try: d = json.loads(b)
            except ValueError: note = 'no list'; break
            for p in d:
                t = html.unescape(p['title']['rendered']); x = html.unescape(p['content']['rendered'])
                if p['link'] in r or not re.search(r'live|video|animated|vivant|animat', t + ' ' + x[:0], re.I) and not re.search(r'live wallpaper|video wallpaper', x, re.I): continue
                l = list(dict.fromkeys(m[0].rstrip('.,') for m in HOST.finditer(x) if 'wp-content' not in m[0] or re.search(r'\.(mp4|webm|mov|zip)', m[0], re.I))); r[p['link']] = {'site': s, 'title': t, 'date': p['date'][:10], 'links': l}
            if len(d) < 50: break
        if note and not r: break
    print(s, note, len(r), 'posts,', sum(bool(x['links']) for x in r.values()), 'with links', flush=True); return r
all_ = {}
with cf.ThreadPoolExecutor(12) as ex:
    for r in ex.map(lambda s: site(s), SITES): all_.update(r)
json.dump(all_, open(sys.argv[1], 'w'), indent=0, ensure_ascii=False); print(len(all_), 'posts')
