#!/usr/bin/env python3
"""Renders the variants for the HeliBoard wishes 1803, 1005 and 818: python3 wishes.py (needs chromium)."""
import pathlib, subprocess, tempfile

VIEWS = pathlib.Path(__file__).resolve().parent.parent
STYLE = """<meta charset=utf-8><style>
body{margin:0;width:448px;font:16px Roboto,'Noto Sans',sans-serif;background:#fff;color:#1a1c1e}
h1{font:600 14px sans-serif;margin:0;padding:8px 12px;background:#1a1c1e;color:#fff}
.field{margin:12px;padding:14px;border-radius:12px;border:1px solid #c4c6cf;min-height:22px}
.cur{display:inline-block;width:2px;height:18px;background:#005faf;vertical-align:-3px}
.kb{background:#eef0f6;padding:6px 4px 10px}
.strip{display:flex;height:44px;align-items:center;gap:6px;padding:0 4px;white-space:nowrap}
.sug{flex:1;text-align:center}.chip{background:#d5e3ff;border-radius:10px;padding:8px 12px;overflow:hidden;text-overflow:ellipsis}
.row{display:flex;justify-content:center;gap:5px;margin-top:8px}
.k{flex:1;max-width:39px;height:46px;border-radius:8px;background:#fff;display:flex;align-items:center;justify-content:center}
.f{max-width:56px;flex:1.4;background:#d8dae2}.sp{max-width:200px;flex:5}.on{background:#005faf;color:#fff}
.card{display:flex;align-items:center;gap:8px;background:#fff;border-radius:12px;margin-top:8px;padding:0 12px;height:52px}
.card span{flex:1;overflow:hidden;white-space:nowrap;text-overflow:ellipsis}.menu{background:#fff;border-radius:12px;box-shadow:0 4px 16px #0005;margin:-4px 16px 0 150px;position:relative}
.menu div{padding:14px 16px}.drag{box-shadow:0 6px 16px #0006;transform:translateY(-4px)}
</style>"""

def keys(space='', on=''):
    rows = ''.join('<div class=row>' + ''.join(f'<div class=k>{c}</div>' for c in r) + '</div>' for r in ('qwertzuiop', 'asdfghjkl'))
    rows += '<div class=row><div class="k f">⇧</div>' + ''.join(f'<div class=k>{c}</div>' for c in 'yxcvbnm') + '<div class="k f">⌫</div></div>'
    return rows + f'<div class=row><div class="k f">123</div><div class=k>☺</div><div class="k sp {on}">{space}</div><div class="k f">⏎</div></div>'

def typing(strip, text, **space):
    return f'<div class=field>{text}<span class=cur></span></div><div class=kb><div class=strip>{strip}</div>{keys(**space)}</div>'

def clips(*cards, menu=''):
    return '<div class=kb style="min-height:300px;padding:8px 12px"><b>Zwischenablage</b>' + ''.join(cards) + menu + '</div>'

def card(text, mark='📌', cls=''):
    return f'<div class="card {cls}"><span>{text}</span>{mark}</div>'

words = '<div class=sug>Treffen</div><div class=sug><b>Treffpunkt</b></div><div class=sug>Treff</div>'
pinned = ['Beispielstraße 12, 34117 Kassel', 'Viele Grüße und bis bald', 'name@example.org']
VIEW = {
    'pending-space': ('1803: vorgemerktes Leerzeichen', {
        'a': ('A: Marke in der Leiste, Tipp löscht', typing('<div class=chip>␣ ✕</div>' + words, 'Wir sehen uns am Bahnhof')),
        'b': ('B: Leertaste leuchtet, ⌫ löscht es', typing(words, 'Wir sehen uns am Bahnhof', space='␣ vorgemerkt', on='on'))}),
    'several-clips': ('1005: mehrere kopierte Texte', {
        'a': ('A: bis zu drei Texte in der Leiste', typing(''.join(f'<div class=chip style="flex:1">{t}</div>' for t in ('Beispielstraße 12', '+49 561 000000', 'https://example.org')), '')),
        'b': ('B: ein Text und „+2“ öffnet die Liste', typing('<div class=chip style="flex:1">Beispielstraße 12, 34117 Kassel</div><div class=chip>+2</div>', ''))}),
    'pinned-order': ('818: angeheftete Einträge sortieren', {
        'a': ('A: Griff ziehen', clips(card(pinned[0], '≡'), card(pinned[2], '≡', 'drag'), card(pinned[1], '≡'), card('zuletzt kopiert', ''))),
        'b': ('B: langes Drücken öffnet ein Menü', clips(*map(card, pinned), menu='<div class=menu><div>Nach oben</div><div>Nach unten</div><div>Lösen</div></div>'))}),
}

def shot(html, png, width, height):
    with tempfile.TemporaryDirectory() as tmp:
        page = pathlib.Path(tmp, 'page.html')
        page.write_text(html, encoding='utf-8')
        subprocess.run(['chromium', '--headless=new', '--disable-gpu', f'--user-data-dir={tmp}/profile', '--hide-scrollbars',
                        f'--window-size={width},{height}', f'--screenshot={png}', page.as_uri()],
                       check=True, capture_output=True, timeout=60)

for name, (title, variants) in VIEW.items():
    for letter, (label, body) in variants.items():
        shot(f'{STYLE}<h1>{label}</h1>{body}', VIEWS / name / f'variant-{letter}.png', 500, 420)
    both = ''.join(f'<div><h1>{label}</h1>{body}</div>' for label, body in variants.values())
    shot(f'{STYLE}<style>body{{width:912px;display:flex;gap:16px}}body>div{{width:448px}}</style>{both}',
         VIEWS / name / 'compare.png', 912, 420)
