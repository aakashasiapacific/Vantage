"""How often does the media server of Wikimedia Commons answer? Prints status and waiting time for a few small requests."""
import json, sys, time, urllib.request, urllib.error
from net import AGENT
L = json.load(open(sys.argv[1])); t0 = time.time()
def ask(u, head=None, ua=AGENT):
    r = urllib.request.Request(u, headers={'User-Agent': ua, **(head or {})})
    try:
        with urllib.request.urlopen(r, timeout=40) as a: n = len(a.read(300000)); return a.status, n, dict(a.headers)
    except urllib.error.HTTPError as e: return e.code, e.read(400).decode('utf-8', 'replace'), dict(e.headers)
for gap in (0, 1, 3, 6, 12):
    for x in L[:6]:
        s, n, h = ask(x['url'], {'Range': 'bytes=0-200000'}); print(gap, round(time.time()-t0), s, n if s < 300 else n[:300].replace('\n', ' '), {k: v for k, v in h.items() if k.lower() in ('retry-after', 'x-cache', 'x-cache-status', 'server', 'x-ratelimit-limit', 'x-client-ip')} if s >= 300 else '', flush=True); time.sleep(gap)
