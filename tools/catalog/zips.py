"""Finds the videos inside a zip or an app on the web by reading only its table of contents."""
import re, struct
from net import fetch
VID = re.compile(r'\.(mp4|webm|mov|mkv|m4v)$', re.I)
def videos(u, size):
    """Videos inside a zip, read from its table of contents. Returns [(name, offset of the data, packed size, size, method)]."""
    n = min(size, 1 << 18); s, h, b, v = fetch(u, headers={'Range': f'bytes={size-n}-{size-1}'}, timeout=90)
    if s != 206: return None
    e = b.rfind(b'PK\5\6')
    if e < 0: return None
    count, clen, coff = struct.unpack('<HII', b[e+10:e+20])
    if coff == 0xffffffff or count == 0xffff:
        k = b.rfind(b'PK\6\6'); 
        if k < 0: return None
        clen, coff = struct.unpack('<QQ', b[k+40:k+56])
    c = b[coff-(size-n):][:clen] if coff >= size - n else fetch(u, headers={'Range': f'bytes={coff}-{coff+clen-1}'}, timeout=90)[2]; r, p = [], 0
    while p + 46 <= len(c) and c[p:p+4] == b'PK\1\2':
        flag, m, packed, full, nl, xl, kl, off = struct.unpack('<HH', c[p+8:p+12])[0], struct.unpack('<H', c[p+10:p+12])[0], *struct.unpack('<II', c[p+20:p+28]), *struct.unpack('<HHH', c[p+28:p+34]), struct.unpack('<I', c[p+42:p+46])[0]
        name = c[p+46:p+46+nl].decode('utf-8' if flag & 0x800 else 'cp437', 'replace'); x = c[p+46+nl:p+46+nl+xl]; q = 0
        while q + 4 <= len(x):
            t, l = struct.unpack('<HH', x[q:q+4]); d = x[q+4:q+4+l]; q += 4 + l
            if t == 1:
                w = 0
                if full == 0xffffffff: full = struct.unpack('<Q', d[w:w+8])[0]; w += 8
                if packed == 0xffffffff: packed = struct.unpack('<Q', d[w:w+8])[0]; w += 8
                if off == 0xffffffff: off = struct.unpack('<Q', d[w:w+8])[0]
        p += 46 + nl + xl + kl
        if VID.search(name) and '__MACOSX' not in name and not flag & 1:
            s, h, b2, v = fetch(u, headers={'Range': f'bytes={off}-{off+29}'}, timeout=60)
            if s == 206 and b2[:4] == b'PK\3\4': a, z = struct.unpack('<HH', b2[26:30]); r.append((name, off + 30 + a + z, packed, full, m))
    return r
