"""Reads a public Telegram channel's web view for posts that match a word: python3 tg.py CHANNEL WORD... Prints the posts with videos; downloads nothing."""
import html, re, sys, urllib.parse
from net import fetch
ch = sys.argv[1]; seen = {}
for q in map(urllib.parse.unquote, sys.argv[2:]):
    before = ''
    for page in range(1 if q.isdigit() else 30):      # a number means the posts from that one on
        s, h, b, u = fetch(f'https://t.me/s/{ch}/{q}' if q.isdigit() else f'https://t.me/s/{ch}?q={urllib.parse.quote(q)}' + (f'&before={before}' if before else ''), timeout=40); t = b.decode('utf-8', 'replace'); ps = re.split(r'(?=<div class="tgme_widget_message_wrap)', t)[1:]; ids = []
        for p in ps:
            m = re.search(r'data-post="[^"/]+/(\d+)"', p)
            if not m: continue
            n = int(m[1]); ids.append(n)
            if q.isdigit() and not int(q) - 2 <= n <= int(q) + 9: continue
            x = re.search(r'tgme_widget_message_text[^>]*>(.*?)</div>', p, re.S); txt = re.sub(r'\s+', ' ', html.unescape(re.sub(r'<[^>]+>', ' ', x[1]))).strip() if x else ''; docs = [html.unescape(d) for d in re.findall(r'tgme_widget_message_document_title"[^>]*>([^<]*)', p)]; sizes = re.findall(r'tgme_widget_message_document_extra"[^>]*>([^<]*)', p); dur = re.findall(r'message_video_duration[^>]*>([^<]*)', p); big = 'Media is too big' in p; src = len(re.findall(r'<video[^>]+src="', p)); d = re.search(r'datetime="(\d{4}-\d\d-\d\d)', p); seen[n] = (d[1] if d else '', txt[:150], docs, sizes, dur, big, src)
        if not ids or s != 200 or (before and min(ids) >= int(before)): break
        before = str(min(ids))
    print('##', q, 'pages', page + 1, 'posts', len(seen), flush=True)
for n, v in sorted(seen.items()):
    if v[4] or any(re.search(r'\.(mp4|zip|apk|mov)$', d, re.I) for d in v[2]): print('   http', n, v[0], '|', v[1], '|', v[2], v[3], '| video', v[4], 'big' if v[5] else '', 'direct' if v[6] else '')
