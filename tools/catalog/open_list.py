"""Which openly licensed videos are worth a look. Used once by sheets.py, then a person chooses; the choices are in picks.txt."""
import json, os, re
BAD = re.compile(r'full.?dome|cosmoview|episod|compilation|annotat|podcast|chasing|cast\b|trailer|interview|teaser|b-?roll|construct|install|conference|ceremony|vertical\)|orbit|promo|visit|360|\bVR\b|infographic|message|greeting|press|briefing|training|planetarium|lecture|eso news|\bESO News|wonders of|schematic|comparison of|illustrat|chart|location|satellites|headquarters|building|mirror|segment|camera|control room|cladding|dome rotation|statement|president|explained|how |what |why |spanish|español|transition|compar', re.I)
GOOD = re.compile(r'\bpan\b|panning|time.?lapse|milky way|moon|night|star|cloud|aurora|fly.?through|fly(ing)? (over|through)|flight|sunset|sunrise|dusk|dawn|nebula|galax|comet|meteor|sky|skies|antenna|desert|paranal|chajnantor|aerial|drone|flythrough|sea of|lightning|snow', re.I)
ZOOM = re.compile(r'zoom|travel|pullout', re.I); THING = re.compile(r'nebula|cluster|cloud|region|NGC|RCW|Messier|M\d+|galaxy|milky|bat|seagull|carina|orion|lagoon|trifid|remnant|IC \d|Sh2|N\d+|cassiopeia|pillars|ophiuchi', re.I)
def open_videos(lists):
    out = []
    for n in ('eso', 'noirlab', 'esawebb'):
        for x in json.load(open(os.path.join(lists, n + '.json'))):
            v = [v for v in x['v'] if v[3] and v[3][0] and v[1]]; t = x['title'] or ''
            if not v or not str(x['rights']).startswith('Creative Commons Attribution 4.0'): continue
            v = max(v, key=lambda v: v[3][0]); w, h = v[3]
            if not (w >= 3200 and w/h > 1.5 or w >= 1080 and h > w*1.4) or w/h > 2.5 or (v[2] or 0) > 1.6e9 or BAD.search(t): continue
            if ZOOM.search(t) and not (THING.search(t)): continue
            if not GOOD.search(t) and not ZOOM.search(t): continue
            out.append({'src': n, 'id': x['id'], 'title': t.strip(), 'url': v[1], 'z': v[2], 'w': int(w), 'h': int(h), 'date': x['date'], 'credit': x['credit'], 'page': x['page'], 'zoom': bool(ZOOM.search(t))})
    p = os.path.join(lists, 'commons.json')
    if os.path.exists(p):
        for x in json.load(open(p)):
            l = x['lic'] or ''; txt = ' '.join(str(x.get(k)) for k in ('title', 'by', 'credit', 'desc', 'cats'))
            if not re.match(r'(CC0|Public domain|CC BY( |-SA |$)|CC BY-SA|CC-BY)', l) or re.search(r'pexels|unsplash|coverr', txt, re.I): continue
            if not (x['w'] and (x['w'] >= 3200 and x['w'] > x['h'] or x['w'] >= 1080 and x['h'] > x['w']*1.4)) or (x['s'] or 0) < 5 or (x['z'] or 0) > 1.6e9: continue
            if re.search(r'lecture|interview|webinar|talk|speech|wikim|conference|tutorial|how to|train|bus |tram|locomotive|railway|car |church|bell|concert|parade|game|match|police|protest|election|\bUFO|animation of|visuali[sz]ation|diagram|map of|surgery|histor|museum|temple ritual|dance|marching|news', txt[:600], re.I): continue
            out.append({'src': 'commons', 'id': x['title'], 'title': re.sub(r'\.(webm|ogv|mp4)$', '', x['title']), 'url': x['url'], 'z': x['z'], 'w': x['w'], 'h': x['h'], 'date': x['date'], 'credit': x['by'], 'lic': l, 'page': x['page'], 'zoom': False, 'q': x['q']})
    return out
