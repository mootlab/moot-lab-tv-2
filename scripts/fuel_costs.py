"""Carburanti a Verona (prezzi ufficiali MIMIT delle 8 di oggi) e altri costi da tenere d'occhio:
Euribor (mutui), tassi BCE, inflazione Italia (BCE), gas TTF (bollette). Uso: python3 scripts/fuel_costs.py out.json"""
import csv, datetime, io, json, statistics, sys, urllib.request

UA = {"user-agent": "Mozilla/5.0 MootLab"}
def get(url, t=120): return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=t).read()

def fuel():
    anag = get("https://www.mimit.gov.it/images/exportCSV/anagrafica_impianti_attivi.csv").decode("utf-8", "replace").splitlines()
    sep = "|" if "|" in anag[2] else ";"
    head = anag[1].split(sep)
    st = {}
    for line in anag[2:]:
        r = line.split(sep)
        if len(r) < 9: continue
        d = dict(zip(head, r))
        if (d.get("Provincia") or "").strip().upper() != "VR": continue
        st[d.get("idImpianto")] = {"name": (d.get("Bandiera") or "").strip() + " " + (d.get("Nome Impianto") or "").strip()[:40], "addr": (d.get("Indirizzo") or "").strip().title(), "city": (d.get("Comune") or "").strip().title(),
                                   "lat": float((d.get("Latitudine") or "0").replace(",", ".") or 0), "lon": float((d.get("Longitudine") or "0").replace(",", ".") or 0)}
    pr = get("https://www.mimit.gov.it/images/exportCSV/prezzo_alle_8.csv").decode("utf-8", "replace").splitlines()
    sep2 = "|" if "|" in pr[2] else ";"
    head2 = pr[1].split(sep2)
    by = {}
    for line in pr[2:]:
        d = dict(zip(head2, line.split(sep2)))
        sid = d.get("idImpianto")
        if sid not in st: continue
        fuel = (d.get("descCarburante") or "").strip().lower()
        kind = {"benzina": "benzina", "gasolio": "diesel", "gpl": "gpl", "metano": "metano"}.get(fuel, "")
        if not kind: continue
        try: p = float((d.get("prezzo") or "0").replace(",", "."))
        except ValueError: continue
        if p <= 0.3 or p > 4: continue
        self_ = (d.get("isSelf") or "0").strip() == "1"
        by.setdefault((kind, self_), []).append((p, sid))
    import math
    HOME = (45.429, 11.043)  # centro del CAP 37132 (Verona est)
    def km(sid):
        a, b = st[sid]["lat"], st[sid]["lon"]
        if not a or not b: return 999
        dx = (b - HOME[1]) * 111.32 * math.cos(math.radians(HOME[0])); dy = (a - HOME[0]) * 110.57
        return math.hypot(dx, dy)
    out = {}
    for kind in ("benzina", "diesel", "gpl", "metano"):
        s = by.get((kind, True)) or []
        sv = by.get((kind, False)) or []
        if not s and not sv: continue
        allp = s or sv
        cheap = sorted(allp)[:5]
        out[kind] = {"self": round(statistics.median([p for p, _ in s]), 3) if s else None, "servito": round(statistics.median([p for p, _ in sv]), 3) if sv else None,
                     "min": round(cheap[0][0], 3), "n": len(allp),
                     "cheapest": [{"price": p, **{k: st[sid][k] for k in ("name", "addr", "city")}} for p, sid in cheap],
                     # vicino a casa: entro 7 km, i più economici, con la distanza
                     "near": [{"price": p, "km": round(km(sid), 1), **{k: st[sid][k] for k in ("name", "addr", "city")}} for p, sid in sorted([x for x in allp if km(x[1]) <= 7])[:6]]}
    return out

def ecb(series):
    j = json.loads(get(f"https://data-api.ecb.europa.eu/service/data/{series}?lastNObservations=13&format=jsondata", 60))
    obs = list(j["dataSets"][0]["series"].values())[0]["observations"]
    dates = j["structure"]["dimensions"]["observation"][0]["values"]
    vals = [(dates[int(k)]["id"], v[0]) for k, v in obs.items() if v and v[0] is not None]
    vals.sort()
    return vals

def costs():
    out = []
    def add(name, unit, note, series, fmt=2):
        try:
            v = ecb(series)
            last, prev = v[-1], v[-2] if len(v) > 1 else v[-1]
            year = v[0] if len(v) >= 13 else None
            out.append({"name": name, "value": round(last[1], fmt), "unit": unit, "date": last[0], "prev": round(prev[1], fmt), "yearAgo": round(year[1], fmt) if year else None, "note": note})
        except Exception as e:
            print(f"::warning title=Costi {name}::{e}")
    add("Euribor 3 mesi", "%", "riferimento dei mutui a tasso variabile", "FM/M.U2.EUR.RT.MM.EURIBOR3MD_.HSTA")
    add("Tasso BCE (depositi)", "%", "deciso dalla Banca Centrale Europea", "FM/B.U2.EUR.4F.KR.DFR.LEV")
    add("Inflazione Italia", "%", "quanto sono saliti i prezzi in un anno (IPCA)", "ICP/M.IT.N.000000.4.ANR", 1)
    add("Inflazione cibo Italia", "%", "alimentari, in un anno", "ICP/M.IT.N.010000.4.ANR", 1)
    add("Inflazione energia Italia", "%", "luce, gas, carburanti, in un anno", "ICP/M.IT.N.NRGY00.4.ANR", 1)
    try:
        j = json.loads(get("https://query1.finance.yahoo.com/v8/finance/chart/TTF=F?range=1mo&interval=1d", 60))
        m = j["chart"]["result"][0]
        closes = [c for c in m["indicators"]["quote"][0]["close"] if c]
        out.append({"name": "Gas TTF (bollette)", "value": round(m["meta"]["regularMarketPrice"], 1), "unit": "€/MWh", "date": datetime.date.today().isoformat(), "prev": round(closes[0], 1) if closes else None, "yearAgo": None, "note": "prezzo all'ingrosso del gas in Europa: guida le bollette"})
    except Exception as e:
        print("::warning title=Costi TTF::", e)
    return out

res = {"at": int(datetime.datetime.now().timestamp() * 1000)}
try: res["fuel"] = fuel()
except Exception as e: print("::warning title=Carburanti::", e); res["fuel"] = {}
res["costs"] = costs()
# luce: prezzo all'ingrosso orario della zona Nord (Energy-Charts), media di oggi e degli ultimi 30 giorni
try:
    import time as _t
    end = int(_t.time()); start = end - 30 * 86400
    j = json.loads(get(f"https://api.energy-charts.info/price?bzn=IT-North&start={start}&end={end}", 60))
    pts = [(t, p) for t, p in zip(j.get("unix_seconds", []), j.get("price", [])) if p is not None]
    pr = [p for _, p in pts]; day = [p for t, p in pts if t >= end - 86400]
    res["power"] = {"avg30": round(sum(pr) / len(pr), 1) if pr else None, "last24": round(sum(day) / len(day), 1) if day else None, "unit": "€/MWh", "zone": "Nord Italia"}
except Exception as e:
    print("::warning title=Prezzo luce::", str(e)[:200])
json.dump(res, open(sys.argv[1], "w"), ensure_ascii=False)
f = res["fuel"]
print(f"::notice title=Carburanti Verona::benzina {f.get('benzina', {}).get('self')} diesel {f.get('diesel', {}).get('self')} impianti {f.get('benzina', {}).get('n')} · costi {len(res['costs'])}")
