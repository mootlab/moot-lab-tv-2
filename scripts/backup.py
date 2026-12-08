"""Copia di sicurezza dei miei dati del backend, cifrata (AES-GCM con chiave derivata da APP_KEY).
Backup:   python3 scripts/backup.py            → backup-AAAA-MM-GG.bin + backup_info.json
Leggere:  python3 scripts/backup.py restore FILE.bin  → stampa il JSON (poi lo rimetto su D1 a mano)"""
import hashlib, json, os, sys, time, urllib.request
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

KEY = hashlib.sha256((os.environ["APP_KEY"].strip() + ":backup").encode()).digest()

if len(sys.argv) > 2 and sys.argv[1] == "restore":
    raw = open(sys.argv[2], "rb").read()
    print(AESGCM(KEY).decrypt(raw[:12], raw[12:], None).decode())
    sys.exit(0)

req = urllib.request.Request("https://mootlab-tv.mootlab.workers.dev/api/backup",
                             headers={"X-App-Key": os.environ["APP_KEY"].strip(), "user-agent": "MootLab-GitHub"})
body = urllib.request.urlopen(req, timeout=60).read()
data = json.loads(body)
keys = sorted(data.get("data", {}).keys())
if not keys:
    print("::error title=Backup::nessun dato ricevuto")
    sys.exit(1)
iv = os.urandom(12)
name = time.strftime("backup-%Y-%m-%d.bin")
open(name, "wb").write(iv + AESGCM(KEY).encrypt(iv, body, None))
json.dump({"at": int(time.time() * 1000), "file": name, "keys": keys, "bytes": len(body)}, open("backup_info.json", "w"))
print(f"::notice title=Backup::{name} · {len(keys)} archivi · {len(body)} byte")
