"""Classifiche F1 e MotoGP prese da GitHub (le fonti bloccano i server Cloudflare) e salvate nel KV del backend."""
import datetime as dt
import json
import os
import sys
import urllib.request

UA = {"user-agent": "Mozilla/5.0", "accept": "application/json"}


def get(url):
    req = urllib.request.Request(url, headers=UA)
    try:
        with urllib.request.urlopen(req, timeout=25) as r:
            return json.load(r)
    except Exception as ex:
        raise RuntimeError(f"{ex} @ {url.split('/v1')[-1][:60]}")


def stat(e, *names):
    for s in e.get("stats", []):
        if s.get("name") in names or s.get("type") in names or s.get("abbreviation") in names:
            return s.get("value") if s.get("value") is not None else s.get("displayValue")
    return None


def f1():
    out = {"drivers": [], "teams": [], "races": []}
    try:
        st = get("https://site.web.api.espn.com/apis/v2/sports/racing/f1/standings")
        ch = st.get("children", [])
        drv = next((c for c in ch if "driver" in c.get("name", "").lower()), ch[0] if ch else {})
        tm = next((c for c in ch if "construct" in c.get("name", "").lower() or "team" in c.get("name", "").lower()), ch[1] if len(ch) > 1 else {})
        out["season"] = drv.get("standings", {}).get("season", "")
        for i, e in enumerate(drv.get("standings", {}).get("entries", [])):
            a = e.get("athlete", {})
            out["drivers"].append({"pos": int(float(stat(e, "rank") or i + 1)), "name": a.get("displayName", ""), "flag": iso((a.get("flag") or {}).get("alt", "")),
                                   "team": (a.get("team") or {}).get("name", ""), "pts": float(stat(e, "championshipPts", "points") or 0)})
        for i, e in enumerate(tm.get("standings", {}).get("entries", [])):
            t = e.get("team", {})
            out["teams"].append({"pos": int(float(stat(e, "rank") or i + 1)), "name": t.get("displayName", t.get("name", "")), "pts": float(stat(e, "points", "championshipPts") or 0)})
        out["drivers"].sort(key=lambda x: x["pos"]); out["teams"].sort(key=lambda x: x["pos"])
    except Exception as ex:
        out["error"] = str(ex)
    now = dt.datetime.utcnow()
    for y in (now.year, now.year + 1):
        try:
            sb = get(f"https://site.api.espn.com/apis/site/v2/sports/racing/f1/scoreboard?dates={y}0101-{y}1231&limit=40")
            for e in sb.get("events", []):
                d = e.get("date", "")
                if d and d[:10] >= (now - dt.timedelta(days=2)).strftime("%Y-%m-%d"):
                    c = (e.get("circuit") or {})
                    out["races"].append({"name": e.get("name", ""), "date": d, "place": c.get("fullName", ""), "country": (c.get("address") or {}).get("country", "")})
        except Exception:
            pass
    out["races"] = sorted({r["date"] + r["name"]: r for r in out["races"]}.values(), key=lambda r: r["date"])[:8]
    return out


def motogp():
    out = {"riders": [], "races": []}
    for B in ("https://api.pulselive.motogp.com/motogp/v1", "https://api.motogp.pulselive.com/motogp/v1"):
        res = _motogp(B)
        if res["riders"] or res["races"]:
            return res
        out = res
    return out


def _motogp(B):
    out = {"riders": [], "races": []}
    try:
        seasons = sorted(get(B + "/results/seasons"), key=lambda s: -s["year"])
        year = dt.datetime.utcnow().year
        for se in [s for s in seasons if s["year"] <= year][:2]:
            cats = get(f"{B}/results/categories?seasonUuid={se['id']}")
            cat = next((c for c in cats if c.get("name", "").lower().startswith("motogp")), cats[0] if cats else None)
            if not cat:
                continue
            stn = get(f"{B}/results/standings?seasonUuid={se['id']}&categoryUuid={cat['id']}")
            cl = stn.get("classification") or []
            if cl:
                out["season"] = se["year"]
                for i, x in enumerate(cl[:22]):
                    r = x.get("rider") or {}
                    out["riders"].append({"pos": x.get("position") or i + 1, "name": r.get("full_name", ""), "flag": (r.get("country") or {}).get("iso", ""),
                                          "team": (x.get("team") or {}).get("name", ""), "pts": x.get("points", 0)})
                break
        today = dt.datetime.utcnow().strftime("%Y-%m-%d")
        for y in (year, year + 1):
            for e in get(f"{B}/events?seasonYear={y}"):
                if e.get("test") or "TEST" in str(e.get("type", "")).upper():
                    continue
                d = e.get("date_start") or e.get("dateStart") or ""
                if d and d[:10] >= today:
                    c = e.get("circuit") or {}
                    out["races"].append({"name": e.get("name") or e.get("sponsored_name") or "", "date": d, "place": c.get("name", ""), "country": c.get("country", e.get("country", ""))})
        out["races"] = sorted(out["races"], key=lambda r: r["date"])[:8]
    except Exception as ex:
        out["error"] = str(ex)
    return out


ISO = {"italy": "IT", "spain": "ES", "france": "FR", "united kingdom": "GB", "great britain": "GB", "netherlands": "NL", "germany": "DE", "australia": "AU",
       "monaco": "MC", "mexico": "MX", "canada": "CA", "finland": "FI", "thailand": "TH", "japan": "JP", "denmark": "DK", "united states": "US", "usa": "US",
       "brazil": "BR", "argentina": "AR", "new zealand": "NZ", "china": "CN", "south africa": "ZA", "portugal": "PT", "austria": "AT", "switzerland": "CH"}


def iso(f):
    return ISO.get(str(f).strip().lower(), f)


if __name__ == "__main__":
    data = {"at": int(dt.datetime.utcnow().timestamp() * 1000), "f1": f1(), "motogp": motogp()}
    json.dump(data, open(sys.argv[1], "w"))
    f, m = data["f1"], data["motogp"]
    print(f"::notice title=Classifiche esterne::F1 piloti {len(f['drivers'])} team {len(f['teams'])} gare {len(f['races'])} {f.get('error','')} | MotoGP {m.get('season')} piloti {len(m['riders'])} gare {len(m['races'])} {m.get('error','')} | primo F1 {f['drivers'][:1]} primo MotoGP {m['riders'][:1]} gara {m['races'][:1]}")
