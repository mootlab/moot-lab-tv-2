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
    seen = set()
    for m in re.finditer(r'<div class="match-ticker-card" data-match-timestamp="(\d+)"', page):
        blk = page[m.end():m.end() + 9000]
        nxt = blk.find('<div class="match-ticker-card" data-match-timestamp=')
        if nxt > 0: blk = blk[:nxt]
        teams = [html.unescape(t) for t in re.findall(r'<div class="team-name">([^<]+)</div>', blk)]
        if len(teams) < 2: continue
        t = int(m.group(1)) * 1000
        head = re.search(r'match-ticker-card&#95;&#95;header">.*?</span>\s*<div>([^<]*)</div>', blk, re.S)
        tour = re.search(r'match-ticker-card-tournament.*?title="([^"]+)"', blk, re.S)
        scores = re.findall(r'opponent-score">\s*(?:<[^>]+>\s*)*(\d+)', blk)
        bo = re.search(r'Bo(\d)', head.group(1)) if head else None
        key = (teams[0], teams[1], t)
        if key in seen: continue
        seen.add(key)
        res["matches"].append({"time": t, "a": teams[0], "b": teams[1], "event": html.unescape(tour.group(1)).split("#")[0].replace("/", " · ").replace("_", " ") if tour else "",
                               "stage": html.unescape(head.group(1)).strip() if head else "", "score": ":".join(scores[:2]) if len(scores) >= 2 else "",
                               "bo": int(bo.group(1)) if bo else 0, "streams": []})
    res["matches"].sort(key=lambda m: m["time"])
    res["matches"] = res["matches"][:40]
except Exception as e:
    print("::warning title=Esports::", str(e)[:200])
json.dump(res, open(sys.argv[1], "w"), ensure_ascii=False)
ev = sorted({m["event"] for m in res["matches"]})[:6]
print(f"::notice title=Esports CS::partite {len(res['matches'])} tornei {ev}")
