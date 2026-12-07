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
    if not out["races"]:
        for y in (now.year, now.year + 1):
            try:
                rs = get(f"https://api.jolpi.ca/ergast/f1/{y}.json")["MRData"]["RaceTable"]["Races"]
                for r in rs:
                    if r.get("date", "") >= now.strftime("%Y-%m-%d"):
                        c = r.get("Circuit", {})
                        out["races"].append({"name": r.get("raceName", ""), "date": r["date"] + "T" + r.get("time", "12:00:00Z"), "place": c.get("circuitName", ""),
                                             "country": (c.get("Location") or {}).get("country", "")})
            except Exception:
                pass
    if not out["races"]:
        # calendario ufficiale 2027 (FIA, 16 settembre 2026): data = domenica della gara
        CAL27 = [("GP del Bahrain", "03-14", "Sakhir", "Bahrain"), ("GP dell'Arabia Saudita", "03-21", "Jeddah", "Arabia Saudita"), ("GP d'Australia", "04-04", "Melbourne", "Australia"),
                 ("GP del Giappone", "04-11", "Suzuka", "Giappone"), ("GP di Cina", "04-18", "Shanghai", "Cina"), ("GP di Miami", "05-02", "Miami", "USA"), ("GP del Canada", "05-23", "Montréal", "Canada"),
                 ("GP di Monaco", "06-06", "Monte Carlo", "Monaco"), ("GP del Portogallo", "06-20", "Portimão", "Portogallo"), ("GP di Gran Bretagna", "07-04", "Silverstone", "Regno Unito"),
                 ("GP d'Austria", "07-11", "Spielberg", "Austria"), ("GP del Belgio", "07-25", "Spa-Francorchamps", "Belgio"), ("GP d'Ungheria", "08-01", "Budapest", "Ungheria"),
                 ("GP d'Italia", "09-05", "Monza", "Italia"), ("GP di Spagna", "09-12", "Madrid", "Spagna"), ("GP dell'Azerbaigian", "09-26", "Baku", "Azerbaigian"), ("GP di Turchia", "10-03", "Istanbul", "Turchia"),
                 ("GP di Singapore", "10-10", "Singapore", "Singapore"), ("GP degli Stati Uniti", "10-24", "Austin", "USA"), ("GP del Messico", "10-31", "Città del Messico", "Messico"),
                 ("GP del Brasile", "11-07", "San Paolo", "Brasile"), ("GP di Las Vegas", "11-20", "Las Vegas", "USA"), ("GP del Qatar", "12-05", "Lusail", "Qatar"), ("GP di Abu Dhabi", "12-12", "Yas Marina", "Emirati Arabi")]
        today = now.strftime("%Y-%m-%d")
        out["races"] = [{"name": n, "date": f"2027-{d}T14:00:00Z", "place": p, "country": c} for n, d, p, c in CAL27 if f"2027-{d}" >= today]
        out["calendarNote"] = "Calendario 2027 ufficiale · test in Bahrain 24-27 febbraio"
    out["races"] = sorted({r["date"] + r["name"]: r for r in out["races"]}.values(), key=lambda r: r["date"])[:24]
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
    year = dt.datetime.utcnow().year
    try:
        seasons = sorted(get(B + "/results/seasons"), key=lambda s: -s["year"])
        for se in [s for s in seasons if s["year"] <= year][:2]:
            try:
                cats = get(f"{B}/results/categories?seasonUuid={se['id']}")
                cat = next((c for c in cats if c.get("name", "").lower().startswith("motogp")), cats[0] if cats else None)
                stn = get(f"{B}/results/standings?seasonUuid={se['id']}&categoryUuid={cat['id']}")
                cl = stn.get("classification") or []
                if cl:
                    out["season"] = se["year"]
                    for i, x in enumerate(cl[:22]):
                        r = x.get("rider") or {}
                        out["riders"].append({"pos": x.get("position") or i + 1, "name": r.get("full_name", ""), "flag": (r.get("country") or {}).get("iso", ""),
                                              "team": (x.get("team") or {}).get("name", ""), "pts": x.get("points", 0)})
                    break
            except Exception as ex:
                out["error"] = str(ex)
    except Exception as ex:
        out["error"] = str(ex)
    try:
        today = dt.datetime.utcnow().strftime("%Y-%m-%d")
        for y in (year, year + 1):
            for e in get(f"{B}/events?seasonYear={y}"):
                if e.get("test") or "TEST" in str(e.get("type", "")).upper() or "TEST" in str(e.get("name", "")).upper():
                    continue
                d = e.get("date_start") or e.get("dateStart") or ""
                if d and d[:10] >= today:
                    c = e.get("circuit") or {}
                    out["races"].append({"name": e.get("name") or e.get("sponsored_name") or "", "date": d, "place": c.get("name", ""), "country": c.get("country", e.get("country", ""))})
        out["races"] = sorted(out["races"], key=lambda r: r["date"])[:8]
    except Exception as ex:
        out["error"] = (out.get("error", "") + " " + str(ex)).strip()
    return out


WIKI_DIAG = []


def motogp_standings_wiki():
    """Classifica piloti MotoGP dalla pagina Wikipedia della stagione."""
    import re
    y = dt.datetime.utcnow().year
    for year in (y, y - 1):
        try:
            req = urllib.request.Request(f"https://en.wikipedia.org/api/rest_v1/page/html/{year}_MotoGP_World_Championship", headers={"user-agent": "MootLabTV/2 (github actions)"})
            html = urllib.request.urlopen(req, timeout=25).read().decode("utf-8", "ignore")
        except Exception as ex:
            WIKI_DIAG.append(f"{year}:{ex}")
            continue
        WIKI_DIAG.append(f"{year}:len{len(html)}:tab{html.count('<table')}")
        t = None
        for tb in re.findall(r"<table.*?</table>", html, re.S):
            first = re.findall(r"<tr.*?</tr>", tb[:60000], re.S)[:2]
            head = re.sub(r"<[^>]+>", " ", " ".join(first))
            if re.search(r"\bRider\b", head) and re.search(r"\bPts\b|\bPoints\b", head) and len(tb) > 20000:
                t = tb
                break
        if not t:
            WIKI_DIAG.append("notab")
            continue
        out = []
        for row in re.findall(r"<tr.*?</tr>", t, re.S):
            cells = re.findall(r"<t[dh][^>]*>(.*?)</t[dh]>", row, re.S)
            if len(cells) < 4:
                continue
            pos = re.sub(r"<[^>]+>|\s", "", cells[0])
            if not pos.isdigit():
                continue
            names = re.findall(r'<a [^>]*title="([^"]+)"', cells[1])
            name = next((n for n in names if not re.search(r"(?i)flag|^[A-Z][a-z]+$", n) or " " in n), None)
            pts = re.sub(r"<[^>]+>|\s", "", cells[-1])
            if name and pts.lstrip("-").isdigit():
                out.append({"pos": int(pos), "name": re.sub(r"\s*\(.*\)$", "", name), "flag": "", "team": "", "pts": int(pts)})
        WIKI_DIAG.append(f"rows{len(out)}")
        if out:
            return out[:22], year
    return [], None


def motogp_standings_fallback():
    """Classifica piloti MotoGP dalla pagina pubblica di motorsport.com (se l'API ufficiale non risponde)."""
    import re
    req = urllib.request.Request("https://www.motorsport.com/motogp/standings/", headers={"user-agent": "Mozilla/5.0"})
    html = urllib.request.urlopen(req, timeout=25).read().decode("utf-8", "ignore")
    table = re.search(r"<table.*?</table>", html, re.S)
    out = []
    if not table:
        return out
    for row in re.findall(r"<tr.*?</tr>", table.group(0), re.S):
        cells = [re.sub(r"<[^>]+>", " ", c) for c in re.findall(r"<t[dh][^>]*>(.*?)</t[dh]>", row, re.S)]
        cells = [re.sub(r"\s+", " ", c).strip() for c in cells]
        if len(cells) < 3 or not cells[0].isdigit():
            continue
        name_i = next((i for i, c in enumerate(cells[1:], 1) if re.search(r"[A-Za-z]{3}", c)), None)
        if name_i is None:
            continue
        pts = next((int(c) for c in cells[name_i + 1:] if c.isdigit()), 0)
        out.append({"pos": int(cells[0]), "name": cells[name_i], "flag": "", "team": "", "pts": pts})
    return out[:22]


ISO = {"italy": "IT", "spain": "ES", "france": "FR", "united kingdom": "GB", "great britain": "GB", "netherlands": "NL", "germany": "DE", "australia": "AU",
       "monaco": "MC", "mexico": "MX", "canada": "CA", "finland": "FI", "thailand": "TH", "japan": "JP", "denmark": "DK", "united states": "US", "usa": "US",
       "brazil": "BR", "argentina": "AR", "new zealand": "NZ", "china": "CN", "south africa": "ZA", "portugal": "PT", "austria": "AT", "switzerland": "CH"}


def iso(f):
    return ISO.get(str(f).strip().lower(), f)


if __name__ == "__main__":
    data = {"at": int(dt.datetime.utcnow().timestamp() * 1000), "f1": f1(), "motogp": motogp()}
    if not data["motogp"]["riders"]:
        try:
            rw, yr = motogp_standings_wiki()
            data["motogp"]["wiki"] = WIKI_DIAG
            if rw:
                data["motogp"].update({"riders": rw, "season": yr, "source": "wikipedia"})
        except Exception as ex:
            data["motogp"]["error"] = (data["motogp"].get("error", "") + " wiki: " + str(ex)).strip()
    if not data["motogp"]["riders"]:
        try:
            data["motogp"]["riders"] = motogp_standings_fallback()
            data["motogp"]["season"] = data["motogp"].get("season") or dt.datetime.utcnow().year
            data["motogp"]["source"] = "motorsport.com"
        except Exception as ex:
            data["motogp"]["error"] = (data["motogp"].get("error", "") + " fallback: " + str(ex)).strip()
    json.dump(data, open(sys.argv[1], "w"))
    f, m = data["f1"], data["motogp"]
    print(f"::notice title=Classifiche esterne::F1 piloti {len(f['drivers'])} team {len(f['teams'])} gare {len(f['races'])} {f.get('error','')} | MotoGP {m.get('season')} piloti {len(m['riders'])} gare {len(m['races'])} {m.get('error','')} | primo F1 {f['drivers'][:1]} primo MotoGP {m['riders'][:1]} gara {m['races'][:1]} wiki {m.get('wiki')}")
