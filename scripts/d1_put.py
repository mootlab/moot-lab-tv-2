"""Salva un valore nel database D1 del backend (tabella kv), al posto di KV che ha un limite di 1.000 scritture al giorno.
Uso: python3 scripts/d1_put.py <chiave> <file.json>   (serve CF_TOKEN)"""
import json, os, sys, urllib.request

ACCOUNT = "d2b65b4e47a54d23ecbadd632a282b87"
DB = "75f220d5-3caf-497b-a1af-dc40173662cb"

key, path = sys.argv[1], sys.argv[2]
value = open(path).read()
json.loads(value)  # deve essere JSON valido
body = json.dumps({
    "sql": "INSERT INTO kv (k, v, exp) VALUES (?, ?, NULL) ON CONFLICT(k) DO UPDATE SET v = excluded.v, exp = NULL",
    "params": [key, value],
}).encode()
req = urllib.request.Request(f"https://api.cloudflare.com/client/v4/accounts/{ACCOUNT}/d1/database/{DB}/query", data=body, method="POST",
                             headers={"Authorization": "Bearer " + os.environ["CF_TOKEN"], "content-type": "application/json"})
try:
    ok = json.load(urllib.request.urlopen(req, timeout=30)).get("success")
except urllib.error.HTTPError as e:
    ok = False
    print("::warning title=D1 " + key + "::HTTP " + str(e.code) + " " + e.read().decode()[:200])
print(f"::notice title=D1 {key}::salvato {ok}")
sys.exit(0 if ok else 1)
