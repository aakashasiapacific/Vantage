"""Lists the videos and zips of a SourceForge project folder: python3 forge.py PROJECT/PATH..."""
import re, sys, urllib.parse
from net import fetch
for a in sys.argv[1:]:
    p, _, path = a.partition('/'); s, h, b, u = fetch(f'https://sourceforge.net/projects/{p}/rss?path=/{urllib.parse.quote(path)}&limit=2000', timeout=90); t = b.decode('utf-8', 'replace'); l = []
    for it in re.findall(r'<item>(.*?)</item>', t, re.S):
        f = re.search(r'<title><!\[CDATA\[(.*?)\]\]>', it); z = re.search(r'filesize="(\d+)"', it); l.append((f[1] if f else '?', int(z[1]) if z else 0))
    print('##', s, len(t), a, len(l), 'files')
    for f, z in sorted(l):
        if re.search(r'\.(mp4|webm|mov|mkv|zip|apk|rar|7z)$', f, re.I): print('   http', z, f)
