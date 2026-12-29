"""One-off look at how the public sources lay out their lists. Prints structure only."""
import re, sys, json, urllib.parse
from net import fetch, text, js
def head(t, s): print('\n=====', t); print(s)
p = text('https://binarycores.com/wallpapers/?bc_format=live'); head('bc list', len(p)); print(sorted(set(re.findall(r'https://binarycores\.com/wallpapers/[a-z0-9-]+/', p)))[:20]); print(re.findall(r'page/(\d+)/\?', p))
q = text('https://binarycores.com/wallpapers/galaxy-s26-ultra-stock-wallpapers/'); i = q.find('-live.webm'); head('bc set', q[max(0, i-3000):i+1800])
for u in ['https://www.eso.org/public/videos/archive/category/timelapses/', 'https://www.eso.org/public/videos/archive/category/', 'https://www.eso.org/public/videos/d2d/', 'https://esahubble.org/videos/d2d/', 'https://esawebb.org/videos/d2d/', 'https://noirlab.edu/public/videos/d2d/', 'https://svs.gsfc.nasa.gov/api/search/?search=timelapse&limit=3', 'https://images-api.nasa.gov/search?q=timelapse%20earth%20from%20space&media_type=video&page_size=3', 'https://www.nps.gov/subjects/digital/nps-b-roll.htm']:
    s, h, b, f = fetch(u); head(u + ' ' + str(s) + ' ' + f, b[:1500].decode('utf-8', 'replace'))
A = 'https://commons.wikimedia.org/w/api.php?format=json&action=query&generator=search&gsrnamespace=6&gsrlimit=50&prop=videoinfo&viprop=url|size|mime|extmetadata|derivatives&viextmetadatafilter=LicenseShortName|Artist|Credit|ImageDescription&gsrsearch='
for s in ['filetype:video fileres:>2800 timelapse', 'filetype:video fileres:>2800 waterfall', 'filetype:video fileres:>1900 aurora', 'filetype:video fileres:>2800 ocean waves', 'filetype:video fileres:>2800 night city', 'filetype:video fileres:>1500 jellyfish', 'filetype:video fileres:>2800 nebula']:
    d = js(A + urllib.parse.quote(s)) or {}; r = list((d.get('query') or {}).get('pages', {}).values()); print('\n##', s, len(r))
    for x in r[:50]:
        v = (x.get('videoinfo') or [{}])[0]; m = v.get('extmetadata') or {}; print('|'.join(str(z) for z in [x['title'][5:75], v.get('width'), v.get('height'), round(v.get('duration') or 0, 1), round((v.get('size') or 0)/1e6, 1), (m.get('LicenseShortName') or {}).get('value')]))
