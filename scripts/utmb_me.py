"""Il mio profilo UTMB (indici per categoria e gare fatte), letto dalla pagina pubblica del runner.
Uso: python3 scripts/utmb_me.py out.json"""
import json, re, sys, urllib.request

RUNNER = "5501305.cristian.soave"


def get(u):
    req = urllib.request.Request(u, headers={"user-agent": "Mozilla/5.0", "accept-language": "it,en"})
    return urllib.request.urlopen(req, timeout=40).read().decode("utf-8", "replace")


def page(extra=""):
    b = get(f"https://utmb.world/runner/{RUNNER}{extra}")
    m = re.search(r'<script id="__NEXT_DATA__"[^>]*>(.*?)</script>', b, re.S)
    return json.loads(m.group(1))["props"]["pageProps"]


pp = page()
out = {"name": pp.get("fullname") or "", "age": pp.get("ageGroup") or "", "nat": pp.get("nationality") or "",
       "index": {}, "results": [], "stats": {}}
for p in pp.get("performanceIndexes") or []:
    cat = str(p.get("piCategory") or "").lower()
    if cat:
        out["index"][cat] = p.get("index") or 0

def add(rs):
    seen = {r["uri"] + r["date"] for r in out["results"]}
    for r in rs or []:
        x = {"date": r.get("dateIso") or r.get("date") or "", "race": r.get("raceName") or r.get("race") or "",
             "event": r.get("eventName") or "", "year": r.get("eventYear") or "",
             "cat": str(r.get("piCategory") or "").lower(), "km": r.get("distance") or 0,
             "elev": r.get("elevationGain") or 0, "time": r.get("time") or "", "rank": r.get("rank") or 0,
             "total": r.get("totalRanked") or 0, "rankG": r.get("rankGender") or 0,
             "totalG": r.get("totalRankedGender") or 0, "index": r.get("index") or 0,
             "dnf": bool(r.get("isDnf")), "country": r.get("country") or "", "uri": r.get("uri") or ""}
        if x["uri"] + x["date"] not in seen:
            out["results"].append(x)

res = pp.get("results") or {}
add(res.get("results"))
# altre pagine, se il sito le espone
for off in range(len(out["results"]), 60, 10):
    try:
        more = (page(f"?offset={off}").get("results") or {}).get("results")
    except Exception:
        break
    before = len(out["results"])
    add(more)
    if len(out["results"]) == before:
        break
st = pp.get("runnerStatistic")
if isinstance(st, dict):
    out["stats"] = {k: v for k, v in st.items() if isinstance(v, (int, float, str))}
out["results"].sort(key=lambda r: r["date"], reverse=True)
json.dump(out, open(sys.argv[1], "w"), ensure_ascii=False)
print(f"::notice title=UTMB::{len(out['results'])} gare, indici {list(out['index'])}")
