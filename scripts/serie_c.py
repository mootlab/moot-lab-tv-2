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

# classifiche: righe "pos, squadra, pt, g, v, n, p, gf, gs, dr" (con eventuali celle vuote attorno)
groups = []
for t in p.tables:
    rows = []
    for r in t:
        c = [x for x in r if x != ""]
        if len(c) >= 10 and num(c[0]) and not num(c[1]) and all(num(x) for x in c[2:10]):
            rows.append({"pos": int(c[0]), "team": html.unescape(c[1]), "pts": int(c[2]), "g": int(c[3]), "w": int(c[4]), "d": int(c[5]),
                         "l": int(c[6]), "gf": int(c[7]), "ga": int(c[8]), "gd": int(c[9])})
    if len(rows) >= 15:
        groups.append(rows)
names = ["Girone A", "Girone B", "Girone C"]
out = {"at": int(datetime.datetime.now().timestamp() * 1000), "season": season, "source": URL,
       "groups": [{"name": names[i] if i < 3 else f"Girone {i + 1}", "table": g} for i, g in enumerate(groups[:3])]}

if len(out["groups"]) < 3:
    idx = [m.start() for m in re.finditer(r"(?i)classifica", raw)]
    print("::warning title=Serie C::tabelle", len(p.tables), "gironi", len(groups), "| 'classifica' alle posizioni", idx[:12], "lunghezza", len(raw))
    for k, i in enumerate([j for j in idx if j > len(raw) * 0.5][:2] or idx[-2:]):
        print(f"::warning title=Serie C esempio {k}::" + re.sub(r"\s+", " ", raw[i:i + 1600]))
json.dump(out, open(sys.argv[1], "w"), ensure_ascii=False)
print("::notice title=Serie C::stagione", season, "gironi", [len(g["table"]) for g in out["groups"]],
      "| primi:", " / ".join(g["name"] + ": " + g["table"][0]["team"] + " " + str(g["table"][0]["pts"]) for g in out["groups"] if g["table"]))
