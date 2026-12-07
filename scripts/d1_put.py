"""Manda un JSON calcolato su GitHub al backend, che lo salva su D1 (tabella kv).
Uso: python3 scripts/d1_put.py <nome> <file.json>   (serve APP_KEY)"""
import json, os, sys, urllib.request

name, path = sys.argv[1], sys.argv[2]
body = open(path, "rb").read()
json.loads(body)
req = urllib.request.Request(f"https://mootlab-tv.mootlab.workers.dev/api/ext?name={name}", data=body, method="POST",
                             headers={"X-App-Key": os.environ["APP_KEY"].strip(), "content-type": "application/json", "user-agent": "MootLab-GitHub"})
try:
    ok = json.load(urllib.request.urlopen(req, timeout=30)).get("ok")
except urllib.error.HTTPError as e:
    ok = False
    print(f"::warning title=Salvataggio {name}::HTTP {e.code}")
print(f"::notice title=Salvataggio {name}::{'ok' if ok else 'non riuscito'}")
sys.exit(0 if ok else 1)
