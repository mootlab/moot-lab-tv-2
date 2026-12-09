"""Stampa SOLO la struttura (chiavi e tipi) delle API, mai i valori: serve per costruire il pannello PC."""
import json, os, sys, urllib.request
K = os.environ["APP_KEY"]
B = "https://mootlab-tv.mootlab.workers.dev"
def sch(v, d=0):
    if d > 4: return "…"
    if isinstance(v, dict): return {k: sch(x, d + 1) for k, x in list(v.items())[:40]}
    if isinstance(v, list): return [f"len={len(v)}", sch(v[0], d + 1)] if v else []
    return type(v).__name__
for path in sys.argv[1:]:
    try:
        r = urllib.request.urlopen(urllib.request.Request(B + path, headers={"X-App-Key": K, "user-agent": "probe"}), timeout=60)
        print("=== " + path.split("?")[0] + " " + json.dumps(sch(json.load(r)), ensure_ascii=False))
    except Exception as e:
        print("=== " + path.split("?")[0] + " ERR " + type(e).__name__)
