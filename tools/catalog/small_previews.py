"""Apple's preview pictures are about 1 MB each. Asks Apple's picture server for a small copy of the same files: python3 small_previews.py LISTS OUT"""
import json, os, sys, time
from net import fetch
A = [x for x in json.load(open(os.path.join(sys.argv[1], 'apple.json'))) if x.get('previewImage')]; out = {}
def forms(u):
    p = u.split('/itunes-assets/')[-1]
    for host in ('is1-ssl.mzstatic.com', 'is2-ssl.mzstatic.com'):
        for tail in ('/600x0w.webp', '/600x0w.jpg', '/600x387bb.jpg', '/600x387bb.webp'): yield f'https://{host}/image/thumb/{p}{tail}'
good = None
for u in forms(A[0]['previewImage']):
    s, h, b, f = fetch(u); print(s, h.get('content-type'), len(b or b''), u, flush=True)
    if s == 200 and good is None: good = u.split(A[0]['previewImage'].split('/itunes-assets/')[-1])
if good:
    for x in A:
        u = good[0] + x['previewImage'].split('/itunes-assets/')[-1] + good[1]; s, h, b, f = fetch(u); out[x['previewImage']] = [u, len(b or b'')] if s == 200 else None; time.sleep(.1)
    print(sum(1 for v in out.values() if v), 'of', len(out), 'answer,', sum(v[1] for v in out.values() if v)/1e6, 'MB')
json.dump(out, open(sys.argv[2], 'w'), indent=0)
