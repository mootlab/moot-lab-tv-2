"""Guida TV dei canali in chiaro italiani: scarica un file XMLTV pubblico, tiene i canali principali e le prossime 36 ore,
e scrive un JSON compatto per il backend (salvato su D1). Si esegue su GitHub."""
import gzip, io, json, re, sys, time, urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime, timezone, timedelta

SOURCES = [
    "https://epgshare01.online/epgshare01/epg_ripper_IT1.xml.gz",
    "https://iptv-epg.org/files/epg-it.xml.gz",
    "https://iptv-epg.org/files/epg-it.xml",
]
# numero sul telecomando, nome mostrato, nomi possibili nel file della guida, gruppo
CHANNELS = [
    (1, "Rai 1", ["rai 1", "rai1", "rai uno"], "Generalisti"), (2, "Rai 2", ["rai 2", "rai2", "rai due"], "Generalisti"),
    (3, "Rai 3", ["rai 3", "rai3", "rai tre"], "Generalisti"), (4, "Rete 4", ["rete 4", "rete4", "retequattro"], "Generalisti"),
    (5, "Canale 5", ["canale 5", "canale5"], "Generalisti"), (6, "Italia 1", ["italia 1", "italia1", "italia uno"], "Generalisti"),
    (7, "La7", ["la7", "la 7"], "Generalisti"), (8, "TV8", ["tv8", "tv 8"], "Generalisti"), (9, "Nove", ["nove", "canale nove"], "Generalisti"),
    (20, "20", ["20 mediaset", "mediaset 20", "venti"], "Film e serie"), (21, "Rai 4", ["rai 4", "rai4"], "Film e serie"),
    (22, "Iris", ["iris"], "Film e serie"), (23, "Rai 5", ["rai 5", "rai5"], "Cultura"), (24, "Rai Movie", ["rai movie"], "Film e serie"),
    (25, "Rai Premium", ["rai premium"], "Film e serie"), (26, "Cielo", ["cielo"], "Film e serie"), (27, "Twentyseven", ["twentyseven", "27 twentyseven"], "Film e serie"),
    (28, "TV2000", ["tv2000", "tv 2000"], "Generalisti"), (29, "La7 Cinema", ["la7 cinema", "la7d", "la 7d"], "Film e serie"),
    (30, "La5", ["la5", "la 5"], "Film e serie"), (31, "Real Time", ["real time"], "Lifestyle"), (33, "Food Network", ["food network"], "Lifestyle"),
    (34, "Cine34", ["cine34", "cine 34"], "Film e serie"), (35, "Focus", ["focus"], "Cultura"), (36, "RTL 102.5", ["rtl 102.5", "rtl 102,5", "rtl102.5"], "Musica"),
    (37, "Warner TV", ["warner tv"], "Film e serie"), (38, "Giallo", ["giallo"], "Film e serie"), (39, "Top Crime", ["top crime"], "Film e serie"),
    (40, "Boing", ["boing"], "Bambini"), (41, "K2", ["k2"], "Bambini"), (42, "Rai Gulp", ["rai gulp"], "Bambini"), (43, "Rai Yoyo", ["rai yoyo"], "Bambini"),
    (44, "Frisbee", ["frisbee"], "Bambini"), (46, "Cartoonito", ["cartoonito"], "Bambini"), (47, "Super!", ["super!", "super"], "Bambini"),
    (48, "Rai News 24", ["rai news 24", "rainews24", "rai news"], "Notizie"), (49, "Italia 2", ["italia 2", "italia2"], "Lifestyle"),
    (50, "Sky TG24", ["sky tg24", "skytg24", "sky tg 24"], "Notizie"), (51, "TGCom24", ["tgcom24", "tgcom 24"], "Notizie"),
    (52, "DMAX", ["dmax"], "Lifestyle"), (54, "Rai Storia", ["rai storia"], "Cultura"), (55, "Mediaset Extra", ["mediaset extra"], "Film e serie"),
    (56, "HGTV", ["hgtv"], "Lifestyle"), (57, "Rai Scuola", ["rai scuola"], "Cultura"), (58, "Rai Sport", ["rai sport"], "Sport"),
    (59, "Motor Trend", ["motor trend"], "Lifestyle"),
    # Sky, Eurosport e DAZN (a pagamento): riconosciuti dall'id del file XMLTV
    (108, "Sky Uno", ["id:Sky.Uno.it"], "Sky"), (110, "Sky Atlantic", ["id:Sky.Atlantic.it"], "Sky"), (112, "Sky Serie", ["id:Sky.Serie.it"], "Sky"),
    (114, "Sky Investigation", ["id:Sky.Investigation.it"], "Sky"), (116, "Sky Crime", ["id:Sky.Crime.it"], "Sky"), (118, "Sky Collection", ["id:Sky.Collection.it"], "Sky"),
    (120, "Sky Arte", ["id:Sky.Arte.it"], "Sky"), (122, "Sky Documentaries", ["id:Sky.Documentaries.it"], "Sky"), (124, "Sky Nature", ["id:Sky.Nature.it"], "Sky"), (125, "Sky Adventure", ["id:Sky.Adventure.it"], "Sky"),
    (301, "Sky Cinema Uno", ["id:Sky.Cinema.Uno.it"], "Sky Cinema"), (302, "Sky Cinema Due", ["id:Sky.Cinema.Due.it"], "Sky Cinema"), (303, "Sky Cinema Collection", ["id:Sky.Cinema.Collection.it"], "Sky Cinema"),
    (304, "Sky Cinema Family", ["id:Sky.Cinema.Family.it"], "Sky Cinema"), (305, "Sky Cinema Action", ["id:Sky.Cinema.Action.it"], "Sky Cinema"), (306, "Sky Cinema Suspense", ["id:Sky.Cinema.Suspense.it"], "Sky Cinema"),
    (307, "Sky Cinema Romance", ["id:Sky.Cinema.Romance.it"], "Sky Cinema"), (308, "Sky Cinema Drama", ["id:Sky.Cinema.Drama.it"], "Sky Cinema"), (309, "Sky Cinema Comedy", ["id:Sky.Cinema.Comedy.it"], "Sky Cinema"),
    (200, "Sky Sport 24", ["id:Sky.Sport.24.it"], "Sky Sport"), (201, "Sky Sport Uno", ["id:Sky.Sport.Uno.it"], "Sky Sport"), (202, "Sky Sport Calcio", ["id:Sky.Sport.Calcio.it"], "Sky Sport"),
    (203, "Sky Sport Tennis", ["id:Sky.Sport.Tennis.it"], "Sky Sport"), (204, "Sky Sport Arena", ["id:Sky.Sport.Arena.it"], "Sky Sport"), (205, "Sky Sport Max", ["id:Sky.Sport.Max.it"], "Sky Sport"),
    (206, "Sky Sport Mix", ["id:Sky.Sport.Mix.it"], "Sky Sport"), (207, "Sky Sport F1", ["id:Sky.Sport.F1.it"], "Sky Sport"), (208, "Sky Sport MotoGP", ["id:Sky.Sport.MotoGP.it"], "Sky Sport"),
    (209, "Sky Sport NBA", ["id:Sky.Sport.NBA.it"], "Sky Sport"), (210, "Eurosport", ["id:Eurosport.Italia.it", "eurosport 1", "eurosport"], "Eurosport e DAZN"),
    (211, "Eurosport 2", ["id:Eurosport.2.Italia.it", "eurosport 2"], "Eurosport e DAZN"), (214, "DAZN 1", ["id:DAZN.1.it.it", "dazn 1"], "Eurosport e DAZN"), (215, "DAZN 2", ["id:DAZN.2.it.it", "dazn 2"], "Eurosport e DAZN"),
]
norm = lambda s: re.sub(r"\s+", " ", re.sub(r"[^a-z0-9!.,+ ]", " ", s.lower().replace("hd", " "))).strip()

def fetch(url):
    data = urllib.request.urlopen(urllib.request.Request(url, headers={"user-agent": "MootLabTV/2"}), timeout=120).read()
    if url.endswith(".gz") or data[:2] == b"\x1f\x8b":
        data = gzip.decompress(data)
    return data

def ts(s):
    s = s.strip()
    dt = datetime.strptime(s[:14], "%Y%m%d%H%M%S")
    off = s[14:].strip()
    if off:
        sign = 1 if off[0] == "+" else -1
        dt -= sign * timedelta(hours=int(off[1:3]), minutes=int(off[3:5]))
    return int(dt.replace(tzinfo=timezone.utc).timestamp() * 1000)

def main(out_path):
    data, src, err = None, "", []
    for u in SOURCES:
        try:
            data = fetch(u); src = u; break
        except Exception as e:
            err.append(f"{u.split('/')[2]}: {e}")
    if data is None:
        print("::warning title=Guida TV::nessuna fonte raggiungibile", err); sys.exit(1)
    # 1) canali: id nel file → nostro canale
    ids = {}
    want = {n: (num, name, grp) for num, name, alts, grp in CHANNELS for n in alts if not n.startswith("id:")}
    want_id = {n[3:]: num for num, name, alts, grp in CHANNELS for n in alts if n.startswith("id:")}
    for ev, el in ET.iterparse(io.BytesIO(data), events=("end",)):
        if el.tag == "channel":
            if el.get("id") in want_id and want_id[el.get("id")] not in ids.values():
                ids[el.get("id")] = want_id[el.get("id")]; el.clear(); continue
            for dn in el.findall("display-name"):
                k = norm(dn.text or "")
                k = re.sub(r"\b(it|italia|\.it)$", "", k).strip() if k not in want else k
                if k in want and want[k][0] not in ids.values():
                    ids[el.get("id")] = want[k][0]; break
            el.clear()
        elif el.tag == "programme":
            break
    # 2) programmi delle prossime 36 ore
    now = int(time.time() * 1000)
    start_win, end_win = now - 3 * 3600_000, now + 36 * 3600_000
    progs = {}
    for ev, el in ET.iterparse(io.BytesIO(data), events=("end",)):
        if el.tag != "programme":
            continue
        num = ids.get(el.get("channel"))
        if num:
            try:
                a, b = ts(el.get("start")), ts(el.get("stop"))
            except Exception:
                el.clear(); continue
            if b >= start_win and a <= end_win:
                t = (el.findtext("title") or "").strip()
                d = (el.findtext("desc") or "").strip()
                c = (el.findtext("category") or "").strip()
                progs.setdefault(num, []).append([a, b, t[:90], c[:30], d[:220] if num < 100 else d[:120]])
        el.clear()
    chans = []
    for num, name, alts, grp in CHANNELS:
        p = sorted(progs.get(num, []))
        if p:
            chans.append({"n": num, "name": name, "g": grp, "p": p})
    out = {"at": now, "source": src.split("/")[2], "channels": chans}
    json.dump(out, open(out_path, "w"), ensure_ascii=False, separators=(",", ":"))
    print(f"::notice title=Guida TV::fonte {out['source']} · canali {len(chans)}/{len(CHANNELS)} · programmi {sum(len(c['p']) for c in chans)} · {len(json.dumps(out))//1024} KB")

main(sys.argv[1])
