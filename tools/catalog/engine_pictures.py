"""Which picture each Interactive wallpaper's own pages offer as their preview. Prints addresses only."""
import json, os, re, html, urllib.parse
from net import fetch, HERE
E = json.load(open(os.path.join(HERE, '..', '..', 'catalog', 'engines.json'))); done = {}
def show(u): s, h, b, f = fetch(u); print('   ', s, h.get('content-type'), len(b or b''), u, flush=True)
for e in E:
    print(e['t'])
    for k in ('s', 'u', 'u2'):
        u = e.get(k)
        if not u or u in done: continue
        done[u] = 1; y = re.search(r'v=([\w-]{11})', u)
        if y: [show(f'https://i.ytimg.com/vi/{y[1]}/{n}.jpg') for n in ('maxresdefault', 'hqdefault')]; continue
        s, h, b, f = fetch(u); t = (b or b'').decode('utf-8', 'replace'); m = re.findall(r'<meta[^>]+(?:property|name)=["\'](?:og:image|twitter:image)["\'][^>]*>', t); print('  ', k, s, len(t), u)
        for x in dict.fromkeys(html.unescape(re.search(r'content=["\']([^"\']+)', q)[1]) for q in m if 'content=' in q): show(urllib.parse.urljoin(u, x))
        for x in list(dict.fromkeys(re.findall(r'https?://[^"\'\s)]+?\.(?:jpe?g|png|webp|gif|mp4)', t)))[:14]: print('      in page', x)
