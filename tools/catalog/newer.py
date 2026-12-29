"""Takes a freshly made list over only if it is sound: python3 newer.py OLD NEW, or --list OLD NEW for the finished catalogue.
A site that is down for an hour must not empty the library."""
import json, sys
whole = sys.argv[1] == '--list'; old, new = sys.argv[-2:]; a, b = json.load(open(old)), json.load(open(new)); n, m = (len(a['items'] + a.get('new', [])), len(b['items'] + b.get('new', []))) if whole else (len(a), len(b))
if m < n*.85: print(f'kept the old list: the new one has {m}, the old one {n}'); sys.exit(0)
if whole and a['items'] == b['items'] and a.get('new') == b.get('new') and a['sets'] == b['sets'] and a['engines'] == b['engines']: print('nothing changed'); sys.exit(0)
open(old, 'w').write(open(new).read()); print(f'{n} before, {m} now')
