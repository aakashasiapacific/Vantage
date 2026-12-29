"""Prints the addresses on some pages that match a pattern: python3 links.py PATTERN URL..."""
import html, re, sys, urllib.parse
from net import fetch
pat = re.compile(sys.argv[1], re.I)
for u in sys.argv[2:]:
    s, h, b, v = fetch(u, headers={'Accept': 'text/html,application/json;q=0.9,*/*;q=0.5'}); t = html.unescape(b.decode('utf-8', 'replace')).replace('\\/', '/'); print('##', s, len(b), v, flush=True); seen = []
    for m in re.findall(r'''(?:href|src|poster|data-src|data-video|data-url)\s*=\s*["']([^"']+)["']|["'(](https?://[^"'()\s<>\\]+)''', t):
        x = urllib.parse.urljoin(v, (m[0] or m[1]).strip())
        if pat.search(x) and x not in seen: seen.append(x)
    for x in seen[:400]: print('  ', x)
