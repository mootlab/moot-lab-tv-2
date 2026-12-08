"""Serie C: classifiche dei tre gironi, dalla pagina pubblica di TuttoMercatoWeb.
Uso: python3 scripts/serie_c.py <file.json>"""
import datetime, html, json, re, sys, urllib.request
from html.parser import HTMLParser

now = datetime.date.today()
season = f"{now.year}-{now.year + 1}" if now.month >= 7 else f"{now.year - 1}-{now.year}"
URL = f"https://www.tuttomercatoweb.com/calendario_classifica/serie_c/{season}"
UA = {"user-agent": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/124 Safari/537.36", "accept-language": "it-IT,it;q=0.9"}


class Tables(HTMLParser):
    """Raccoglie tutte le tabelle come liste di righe (testo delle celle), più il testo "piatto" della pagina."""

    def __init__(self):
        super().__init__()
        self.tables, self.stack, self.cell, self.row, self.flat = [], [], None, None, []

    def handle_starttag(self, tag, a):
        if tag == "table":
            self.stack.append([])
        elif tag == "tr" and self.stack:
            self.row = []
        elif tag in ("td", "th") and self.row is not None:
            self.cell = []

    def handle_endtag(self, tag):
        if tag in ("td", "th") and self.cell is not None and self.row is not None:
            self.row.append(re.sub(r"\s+", " ", "".join(self.cell)).strip())
            self.cell = None
        elif tag == "tr" and self.row is not None and self.stack:
            if self.row:
                self.stack[-1].append(self.row)
            self.row = None
        elif tag == "table" and self.stack:
            self.tables.append(self.stack.pop())

    def handle_data(self, d):
        if self.cell is not None:
            self.cell.append(d)
        if d.strip():
            self.flat.append(d.strip())


num = lambda s: re.fullmatch(r"-?\d+", s or "") is not None

raw = urllib.request.urlopen(urllib.request.Request(URL, headers=UA), timeout=40).read().decode("utf-8", "replace")
p = Tables()
p.feed(raw)

# classifiche: blocchi "Classifica Girone X" fatti di div (posizione, squadra, punti, poi G V N S GF GS +/-)
ROW = re.compile(r'fw-bold"[^>]*>\s*(\d+)\s*</div>\s*<div class="col-sm-2 col-6">\s*([^<]+?)\s*</div>\s*<div class="col-sm-1 col-4 text-end">\s*(-?\d+)\s*</div>\s*<div class="col-8[^"]*">((?:\s*<div class="col text-end">\s*-?\d+\s*</div>){7})')
heads = [(m.start(), m.group(1)) for m in re.finditer(r"Classifica Girone ([A-C])</a>", raw)]
groups, letters = [], []
for k, (pos, letter) in enumerate(heads):
    if letter in letters:
        continue
    seg = raw[pos: heads[k + 1][0] if k + 1 < len(heads) else len(raw)]
    rows = []
    for m in ROW.finditer(seg):
        n = [int(x) for x in re.findall(r">\s*(-?\d+)\s*<", m.group(4))]
        rows.append({"pos": int(m.group(1)), "team": html.unescape(m.group(2)), "pts": int(m.group(3)), "g": n[0], "w": n[1], "d": n[2], "l": n[3], "gf": n[4], "ga": n[5], "gd": n[6]})
    if len(rows) >= 15:
        have = {r["pos"] for r in rows}
        miss = [x for x in range(1, max(have) + 2) if x not in have and x <= 20]
        if miss:
            j = seg.find(f'>{miss[0]}</div>', seg.find(rows[min(len(rows), miss[0]) - 2]["team"]) if miss[0] > 1 else 0)
            print(f"::warning title=Serie C girone {letter}::manca la posizione {miss} · " + re.sub(r"\s+", " ", seg[max(0, j - 200):j + 700]))
        groups.append(rows)
        letters.append(letter)
out = {"at": int(datetime.datetime.now().timestamp() * 1000), "season": season, "source": URL,
       "groups": [{"name": "Girone " + letters[i], "table": g} for i, g in enumerate(groups[:3])]}

if len(out["groups"]) < 3:
    idx = [m.start() for m in re.finditer(r"(?i)classifica", raw)]
    print("::warning title=Serie C::tabelle", len(p.tables), "gironi", len(groups), "| 'classifica' alle posizioni", idx[:12], "lunghezza", len(raw))
    for k, i in enumerate([j for j in idx if j > len(raw) * 0.5][:2] or idx[-2:]):
        print(f"::warning title=Serie C esempio {k}::" + re.sub(r"\s+", " ", raw[i:i + 1600]))
json.dump(out, open(sys.argv[1], "w"), ensure_ascii=False)
print("::notice title=Serie C::stagione", season, "gironi", [len(g["table"]) for g in out["groups"]],
      "| primi:", " / ".join(g["name"] + ": " + g["table"][0]["team"] + " " + str(g["table"][0]["pts"]) for g in out["groups"] if g["table"]))
