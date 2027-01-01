"""Pollini ARPAV, stazione di Verona (dati aperti, CC BY). Ogni giorno l'ultimo bollettino, una volta a settimana la stagione intera di quest'anno e dell'anno scorso.
Uso: python3 scripts/pollini.py oggi.json [storico.json]"""
import json, sys, time, urllib.request
B = "https://www.arpa.veneto.it/risorse/data-meteo/pollini/"
SP = {"505": "grass", "506": "olive"}


def get(u):
    r = urllib.request.Request(u, headers={"user-agent": "Mozilla/5.0 (MootLab; dati aperti pollini)"})
    with urllib.request.urlopen(r, timeout=40) as x:
        return json.loads(x.read().decode("utf-8-sig", "replace"))


def num(v):
    try:
        return round(float(str(v).replace(",", ".")), 1)
    except ValueError:
        return None


def read(name):
    d = get(B + name)["data"][0]
    iso = lambda s: f"{s[4:]}-{s[2:4]}-{s[:2]}"
    o = {"from": iso(d["inizio"]), "to": iso(d["fine"]), "say": str(d.get("commento") or "")[:400], "sp": {}}
    for g in d.get("grafici") or []:
        k = SP.get(str(g.get("codice_specie")))
        if k:
            o["sp"][k] = {"now": g.get("giudizio"), "next": g.get("previsione"), "lim": [g.get("limiteassente"), g.get("limitebasso"), g.get("limitemedio")],
                          "v": [[m["dataora"][:10], num(m["valore"])] for m in g.get("misure") or [] if num(m.get("valore")) is not None]}
    return o


st = next(x for x in get(B + "pollini.json")["data"] if x["provincia"] == "VR")
cur = read(st["file_dati"])
cur["at"] = int(time.time() * 1000)
if not cur["sp"]:
    print("::error title=Pollini::bollettino senza graminacee e olivo")
    sys.exit(1)
json.dump(cur, open(sys.argv[1], "w"), ensure_ascii=False)
print(f"::notice title=Pollini::bollettino {cur['from']} - {cur['to']}")
if len(sys.argv) > 2:
    code, yy, last = st["codice_stazione"], int(st["file_dati"].split("-")[2]), int(st["file_dati"].split("-")[3].split(".")[0])
    H = {}
    for y, top in ((yy - 1, 52), (yy, last)):
        for w in sorted(set(range(3, top + 1, 3)) | {top}):
            try:
                for k, s in read(f"pollini-{code}-{y}-{w}.json")["sp"].items():
                    for d, v in s["v"]:
                        H.setdefault(d[:4], {}).setdefault(k, {})[d] = v
            except Exception as e:
                print("settimana", y, w, type(e).__name__)
            time.sleep(0.6)
    json.dump({"at": cur["at"], "years": {y: {k: sorted(v.items()) for k, v in s.items()} for y, s in H.items()}}, open(sys.argv[2], "w"))
    print("storico", {y: {k: len(v) for k, v in s.items()} for y, s in H.items()})
