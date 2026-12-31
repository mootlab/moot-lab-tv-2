"""Copia di sicurezza dei miei dati del backend, cifrata (AES-GCM con chiave derivata da APP_KEY).
Backup:   python3 scripts/backup.py            → backup-AAAA-MM-GG.bin
Prova:    python3 scripts/backup.py check FILE [PRECEDENTE]  → riapre la copia riscaricata, la confronta e scrive backup_info.json
Pulizia:  python3 scripts/backup.py old < nomi → stampa le copie da togliere (tengo le ultime 12 e la prima di ogni mese, per sempre)
Leggere:  python3 scripts/backup.py restore FILE.bin  → stampa il JSON"""
import hashlib, json, os, re, sys, time

cmd = sys.argv[1] if len(sys.argv) > 1 else ""


def to_drop(names):
    names = sorted({n.strip() for n in names if re.fullmatch(r"backup-\d{4}-\d\d-\d\d\.bin", n.strip())})
    first = {}
    for n in names:
        first.setdefault(n[7:14], n)
    return [n for n in names if n not in set(names[-12:]) | set(first.values())]


if cmd == "old":
    print("\n".join(to_drop(sys.stdin.read().split())))
    sys.exit(0)

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

KEY = hashlib.sha256((os.environ["APP_KEY"].strip() + ":backup").encode()).digest()


def openbin(path):
    raw = open(path, "rb").read()
    return AESGCM(KEY).decrypt(raw[:12], raw[12:], None)


def size(v):
    if isinstance(v, list):
        return len(v)
    if isinstance(v, dict):
        a = [len(x) for x in v.values() if isinstance(x, list)]
        return sum(a) if a else len(v)
    return 1


if cmd == "restore":
    print(openbin(sys.argv[2]).decode())
    sys.exit(0)

if cmd == "check":
    path, prev = sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else None
    body = openbin(path)                     # se è rovinata o la chiave è sbagliata, qui si ferma
    data = json.loads(body)["data"]
    ok = hashlib.sha256(body).hexdigest() == open("backup.sha").read().strip()
    lost, less = [], []
    if prev and os.path.exists(prev):
        try:
            old = json.loads(openbin(prev))["data"]
            lost = sorted(k for k in old if k not in data)
            less = sorted(k for k in old if k in data and size(old[k]) >= 10 and size(data[k]) < size(old[k]) * 0.5)
        except Exception as e:
            print("::warning title=Backup::copia precedente non confrontabile", type(e).__name__)
    info = {"at": int(time.time() * 1000), "file": os.path.basename(path), "keys": sorted(data), "bytes": len(body),
            "items": sum(size(v) for v in data.values()), "test": ok, "lost": lost, "less": less}
    json.dump(info, open("backup_info.json", "w"))
    print(f"::notice title=Backup::prova {'riuscita' if ok else 'FALLITA'} · {len(data)} archivi · {info['items']} elementi · spariti {len(lost)} · dimezzati {len(less)}")
    sys.exit(0)

import urllib.request
req = urllib.request.Request("https://mootlab-tv.mootlab.workers.dev/api/backup",
                             headers={"X-App-Key": os.environ["APP_KEY"].strip(), "user-agent": "MootLab-GitHub"})
body = urllib.request.urlopen(req, timeout=90).read()
if not json.loads(body).get("data"):
    print("::error title=Backup::nessun dato ricevuto")
    sys.exit(1)
iv = os.urandom(12)
name = time.strftime("backup-%Y-%m-%d.bin")
open(name, "wb").write(iv + AESGCM(KEY).encrypt(iv, body, None))
open("backup.sha", "w").write(hashlib.sha256(body).hexdigest())
print(name)
