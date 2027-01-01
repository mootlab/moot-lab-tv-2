import json, urllib.request
def get(u):
    r = urllib.request.Request(u, headers={"user-agent": "Mozilla/5.0 (MootLab; dati aperti pollini)"})
    with urllib.request.urlopen(r, timeout=40) as x: return x.read().decode("utf-8-sig", "replace")
B = "https://www.arpa.veneto.it/risorse/data-meteo/pollini/"
L = json.loads(get(B + "pollini.json"))["data"]; v = [x for x in L if x["provincia"] == "VR"]; print("==", v)
t = get(B + v[0]["file_dati"]); print(len(t), t[:2200].replace("\n", " "))
J = json.loads(t)
def find(o):
    if isinstance(o, dict):
        if str(o.get("codice_specie", "")) in ("505", "506"): print("SPECIE", json.dumps(o, ensure_ascii=False)[:1800])
        else: [find(x) for x in o.values()]
    elif isinstance(o, list): [find(x) for x in o]
find(J)
for w in (10, 17, 20, 23, 26, 32, 40, 50):
    try: q = get(B + f"pollini-VR01-2026-{w}.json"); print("W", w, len(q))
    except Exception as e: print("W", w, repr(e)[:60])
