"""Svago: Top 10 Netflix Italia (dati ufficiali Netflix), classifica streaming per piattaforma (FlixPatrol),
Top Spotify Italia di oggi (kworb). Uso: python3 scripts/entertainment.py out.json"""
import csv, datetime, html, io, json, re, sys, urllib.request

UA = {"user-agent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15", "accept-language": "it-IT,it;q=0.9,en;q=0.5"}
def get(url, t=120): return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=t).read().decode("utf-8", "replace")
res = {"at": int(datetime.datetime.now().timestamp() * 1000)}

try:
    rows = list(csv.DictReader(io.StringIO(get("https://www.netflix.com/tudum/top10/data/all-weeks-countries.tsv", 180)), delimiter="\t"))
    it = [r for r in rows if r.get("country_iso2") == "IT"]
    wk = max(r["week"] for r in it)
    def top(cat): return [{"rank": int(r["weekly_rank"]), "title": r["show_title"], "season": r.get("season_title") if r.get("season_title") not in (None, "", "N/A") else "", "weeks": int(r.get("cumulative_weeks_in_top_10") or 0)}
                          for r in sorted((r for r in it if r["week"] == wk and r["category"].startswith(cat)), key=lambda r: int(r["weekly_rank"]))]
    res["netflix"] = {"week": wk, "films": top("Films"), "series": top("TV")}
except Exception as e:
    print("::warning title=Netflix top 10::", e)

try:
    page = get("https://flixpatrol.com/top10/streaming/italy/")
    plats = {}
    # ogni piattaforma ha un titolo h2/h3 con il nome e una tabella di titoli
    for m in re.finditer(r"<h[23][^>]*>\s*(?:<[^>]+>\s*)*([A-Za-z+ .]{3,30}?)\s*(?:TOP 10|Top 10)?\s*(?:</[^>]+>\s*)*</h[23]>([\s\S]{0,12000}?)(?=<h[23]|$)", page):
        name = html.unescape(m.group(1)).strip()
        key = next((k for k in ("Netflix", "Amazon Prime", "Disney+", "Apple TV+", "Paramount+", "NOW", "HBO Max", "Max", "Rakuten TV", "Google") if k.lower() in name.lower()), None)
        if not key: continue
        titles = [html.unescape(t).strip() for t in re.findall(r'<a[^>]+href="/title/[^"]+"[^>]*>([^<]{2,80})</a>', m.group(2))]
        seen = []
        for t in titles:
            if t not in seen: seen.append(t)
        if seen: plats.setdefault(key, seen[:10])
    if plats: res["platforms"] = plats
    print("::notice title=FlixPatrol::", {k: len(v) for k, v in plats.items()})
except Exception as e:
    print("::warning title=FlixPatrol::", e)

try:
    page = get("https://kworb.net/spotify/country/it_daily.html")
    songs = []
    for m in re.finditer(r'<td class="text mp"><div>(.*?)</div></td>', page):
        cell = re.sub(r"<[^>]+>", "", m.group(1))
        cell = html.unescape(cell)
        if " - " in cell:
            artist, title = cell.split(" - ", 1)
            songs.append({"rank": len(songs) + 1, "artist": artist.strip(), "title": title.strip()})
        if len(songs) >= 30: break
    res["spotify"] = songs
except Exception as e:
    print("::warning title=Spotify Italia::", e)

json.dump(res, open(sys.argv[1], "w"), ensure_ascii=False)
print(f"::notice title=Svago::netflix {len((res.get('netflix') or {}).get('films', []))}+{len((res.get('netflix') or {}).get('series', []))} piattaforme {len(res.get('platforms', {}))} spotify {len(res.get('spotify', []))}")
