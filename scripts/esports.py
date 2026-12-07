"""Partite di Counter-Strike in arrivo e in corso (ESL Pro League, IEM, Major, BLAST…) da Liquipedia.
Uso: python3 scripts/esports.py out.json"""
import datetime, gzip, html, json, re, sys, urllib.request

UA = {"user-agent": "MootLabTV/2 (https://github.com/mootlab/moot-lab-tv-2; tv dashboard)", "accept-encoding": "gzip"}
def get(url):
    r = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60)
    b = r.read()
    if r.headers.get("content-encoding") == "gzip": b = gzip.decompress(b)
    return b.decode("utf-8", "replace")

res = {"at": int(datetime.datetime.now().timestamp() * 1000), "matches": []}
try:
    j = json.loads(get("https://liquipedia.net/counterstrike/api.php?action=parse&page=Liquipedia:Matches&format=json&prop=text"))
    page = j["parse"]["text"]["*"]
    i0 = page.find('data-timestamp')
    print("SNIPPET", re.sub(r"\s+", " ", page[max(0, i0 - 2500):i0 + 2500]))
    print("::notice title=Esports debug::len", len(page), "ts", page.count("data-timestamp"), "tt", page.count("team-template-text"), "wikitable", page.count("infobox_matches_content"), "match-info", page.count("match-info"), "classes", sorted(set(re.findall(r'class="(match[\w-]*)', page)))[:15])
    seen = set()
    for blk in re.split(r'<table class="wikitable wikitable-striped infobox_matches_content"', page)[1:]:
        ts = re.search(r'data-timestamp="(\d+)"', blk)
        teams = re.findall(r'class="team-template-text"><a[^>]*title="([^"]+)"', blk)
        if len(teams) < 2:
            teams = re.findall(r'<span class="team-template-text">(?:<a[^>]*>)?([^<]+)', blk)
        tour = re.search(r'<div class="tournament-text(?:-flex)?">\s*<a[^>]*title="([^"]+)"[^>]*>([^<]*)</a>', blk)
        score = re.search(r'<td class="versus"[^>]*>\s*<div[^>]*>\s*([0-9]+\s*:\s*[0-9]+)', blk)
        bo = re.search(r'<abbr title="Best of (\d+)"', blk)
        twitch = re.findall(r'data-stream-twitch="([^"]+)"', blk)
        if not ts or len(teams) < 2: continue
        t = int(ts.group(1)) * 1000
        key = (teams[0], teams[1], t)
        if key in seen: continue
        seen.add(key)
        res["matches"].append({"time": t, "a": html.unescape(teams[0]), "b": html.unescape(teams[1]),
                               "event": html.unescape(tour.group(2) or tour.group(1)) if tour else "",
                               "score": score.group(1).replace(" ", "") if score else "", "bo": int(bo.group(1)) if bo else 0,
                               "streams": sorted(set(twitch))[:3]})
    res["matches"].sort(key=lambda m: m["time"])
    res["matches"] = res["matches"][:40]
except Exception as e:
    print("::warning title=Esports::", str(e)[:200])
json.dump(res, open(sys.argv[1], "w"), ensure_ascii=False)
ev = sorted({m["event"] for m in res["matches"]})[:6]
print(f"::notice title=Esports CS::partite {len(res['matches'])} tornei {ev}")
