"""Siti più visitati al mondo (classifica Tranco, aggiornata ogni giorno) con la variazione rispetto a 7 giorni fa.
Uso: python3 scripts/top_sites.py out.json"""
import csv, datetime, io, json, sys, urllib.request, zipfile

UA = {"user-agent": "Mozilla/5.0 MootLab"}
NAMES = {"google.com": ("Google", "Ricerca"), "youtube.com": ("YouTube", "Video"), "facebook.com": ("Facebook", "Social"), "instagram.com": ("Instagram", "Social"),
         "microsoft.com": ("Microsoft", "Tech"), "apple.com": ("Apple", "Tech"), "amazon.com": ("Amazon", "Shopping"), "wikipedia.org": ("Wikipedia", "Enciclopedia"),
         "twitter.com": ("X (Twitter)", "Social"), "x.com": ("X", "Social"), "linkedin.com": ("LinkedIn", "Lavoro"), "netflix.com": ("Netflix", "Streaming"),
         "tiktok.com": ("TikTok", "Social"), "whatsapp.com": ("WhatsApp", "Messaggi"), "whatsapp.net": ("WhatsApp", "Messaggi"), "bing.com": ("Bing", "Ricerca"),
         "yahoo.com": ("Yahoo", "Portale"), "reddit.com": ("Reddit", "Forum"), "openai.com": ("OpenAI", "AI"), "chatgpt.com": ("ChatGPT", "AI"), "claude.ai": ("Claude", "AI"),
         "anthropic.com": ("Anthropic", "AI"), "github.com": ("GitHub", "Sviluppo"), "cloudflare.com": ("Cloudflare", "Internet"), "live.com": ("Outlook", "Email"),
         "office.com": ("Microsoft 365", "Lavoro"), "zoom.us": ("Zoom", "Video call"), "pinterest.com": ("Pinterest", "Social"), "spotify.com": ("Spotify", "Musica"),
         "baidu.com": ("Baidu", "Ricerca (Cina)"), "yandex.ru": ("Yandex", "Ricerca (Russia)"), "qq.com": ("QQ", "Portale (Cina)"), "twitch.tv": ("Twitch", "Live"),
         "wordpress.org": ("WordPress", "Siti web"), "adobe.com": ("Adobe", "Software"), "googleapis.com": ("Google (servizi)", "Infrastruttura"),
         "akamaiedge.net": ("Akamai", "Infrastruttura"), "akamai.net": ("Akamai", "Infrastruttura"), "amazonaws.com": ("Amazon AWS", "Cloud"), "gstatic.com": ("Google (servizi)", "Infrastruttura"),
         "doubleclick.net": ("Google pubblicità", "Pubblicità"), "fbcdn.net": ("Facebook (immagini)", "Infrastruttura"), "icloud.com": ("iCloud", "Cloud"), "samsung.com": ("Samsung", "Tech"),
         "ebay.com": ("eBay", "Shopping"), "aliexpress.com": ("AliExpress", "Shopping"), "temu.com": ("Temu", "Shopping"), "telegram.org": ("Telegram", "Messaggi"),
         "discord.com": ("Discord", "Chat"), "roblox.com": ("Roblox", "Giochi"), "steampowered.com": ("Steam", "Giochi"), "duckduckgo.com": ("DuckDuckGo", "Ricerca")}
INFRA = ("akamai", "cdn", "googleapis", "gstatic", "doubleclick", "fbcdn", "root-servers", "azure", "trafficmanager", "edgekey", "edgesuite", "googlevideo", "gvt", "msn", "windowsupdate", "digicert", "ytimg", "googlesyndication", "app-measurement", "apple-dns", "aaplimg", "office.net", "skype", "googletagmanager", "googleusercontent", "cloudfront", "fastly", "a-msedge", "msedge", "doubleverify", "applovin", "unity3d", "criteo", "pubmatic", "rubiconproject", "adnxs", "casalemedia", "amazon-adsystem", "sentry", "tiktokcdn", "workers.dev", "bytedance", "ntp.org", "pool.ntp", "akadns", "dns", "ocsp", "safebrowsing", "crashlytics", "firebase")

def load(url, limit=3000):
    data = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=180).read()
    if data[:2] == b"PK":
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            text = z.open(z.namelist()[0]).read().decode("utf-8")
    else:
        text = data.decode("utf-8", "replace")
    out = []
    for line in text.splitlines():
        p = line.strip().split(",")
        if len(p) >= 2: out.append(p[1])
        if len(out) >= limit: break
    return out

def main(out):
    full = load("https://tranco-list.eu/top-1m.csv.zip", 1_000_000)
    today = full[:3000]
    rank = {d: i + 1 for i, d in enumerate(full)}
    prev = {}
    prev_full = {}
    try:
        d = (datetime.date.today() - datetime.timedelta(days=7)).isoformat()
        info = json.load(urllib.request.urlopen(urllib.request.Request(f"https://tranco-list.eu/api/lists/date/{d}", headers=UA), timeout=60))
        old = load(info["download"], 1_000_000)
        prev_full = {dom: i + 1 for i, dom in enumerate(old)}
        prev = {d: r for d, r in prev_full.items() if r <= 3000}
    except Exception as e:
        print("::warning title=Siti più visitati::confronto settimana non disponibile", e)
    sites = []
    for i, dom in enumerate(today):
        if any(k in dom for k in INFRA): continue
        name, cat = NAMES.get(dom, (dom.split(".")[0].capitalize(), ""))
        sites.append({"rank": len(sites) + 1, "tranco": i + 1, "domain": dom, "name": name, "cat": cat, "prev": prev.get(dom, 0), "change": (prev[dom] - (i + 1)) if dom in prev else None})
        if len(sites) >= 40: break
    # trail e corsa: dove siamo noi (thesingletracks.com) rispetto agli altri siti, in Italia e nel mondo
    def pos(doms):
        res = []
        for d in doms:
            r = rank.get(d); p = prev_full.get(d)
            res.append({"domain": d, "rank": r, "prev": p, "change": (p - r) if r and p else None, "us": d == "thesingletracks.com"})
        res.sort(key=lambda x: x["rank"] or 10**7)
        return res
    IT = ["thesingletracks.com", "podisti.net", "correre.it", "runningpassion.it", "spirito-trail.com", "endu.net", "wedosport.net", "montagna.tv",
          "runningzen.net", "trailrunningmagazine.it", "sportoutdoor24.it", "skyrunning.com", "dolomitiskyrun.it", "itra.run", "utmb.world", "runnersworld.com"]
    WORLD = ["thesingletracks.com", "irunfar.com", "trailrunnermag.com", "runnersworld.com", "letsrun.com", "utmb.world", "itra.run", "ultrarunning.com",
             "runningmagazine.ca", "believeintherun.com", "runrepeat.com", "outsideonline.com", "trailrunningmag.co.uk", "kogo.run", "strava.com", "garmin.com"]
    trail = {"it": pos(IT), "world": pos(WORLD), "note": "Classifica Tranco: più è basso il numero, più il sito è visitato. Oltre 1 milione = fuori classifica."}
    json.dump({"at": int(datetime.datetime.now().timestamp() * 1000), "source": "Tranco (tranco-list.eu)", "sites": sites, "trail": trail}, open(out, "w"), ensure_ascii=False)
    us = rank.get("thesingletracks.com")
    print(f"::notice title=The Singletracks in classifica::{'posizione ' + str(us) if us else 'oltre 1 milione'} · concorrenti trovati {sum(1 for x in trail['it'] + trail['world'] if x['rank'])}")
    print(f"::notice title=Siti più visitati::{len(sites)} siti, primo {sites[0]['domain'] if sites else '-'}, confronto settimana {'ok' if prev else 'no'}")

main(sys.argv[1])
