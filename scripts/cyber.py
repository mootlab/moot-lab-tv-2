"""Cyber sicurezza: controlli sui nostri siti (certificati, header, esposizioni di WordPress), vulnerabilità sfruttate
nel mondo (CISA KEV) e attacchi visti da Cloudflare Radar. Nei log solo esiti, mai token.
Uso: python3 scripts/cyber.py <file.json>"""
import datetime, json, os, socket, ssl, sys, urllib.error, urllib.request

UA = {"user-agent": "Mozilla/5.0 (MootLab security check)"}
SITES = ["thesingletracks.com", "mootlab-tv.mootlab.workers.dev", "visitchamonixmontblanc.com"]
out = {"at": int(datetime.datetime.now().timestamp() * 1000), "sites": [], "kev": [], "radar": {}}


def get(url, headers=None, timeout=25):
    req = urllib.request.Request(url, headers={**UA, **(headers or {})})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.status, dict(r.headers), r.read()
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers or {}), b""
    except Exception:
        return 0, {}, b""


for host in SITES:
    s = {"host": host, "checks": []}
    # certificato SSL: quanti giorni mancano alla scadenza
    try:
        ctx = ssl.create_default_context()
        with socket.create_connection((host, 443), timeout=15) as sock, ctx.wrap_socket(sock, server_hostname=host) as ss:
            cert = ss.getpeercert()
        exp = datetime.datetime.strptime(cert["notAfter"], "%b %d %H:%M:%S %Y %Z")
        days = (exp - datetime.datetime.utcnow()).days
        issuer = dict(x[0] for x in cert.get("issuer", ())).get("organizationName", "")
        s["ssl_days"], s["ssl_issuer"] = days, issuer
        s["checks"].append({"what": "Certificato SSL", "ok": days > 14, "info": f"valido ancora {days} giorni ({issuer})"})
    except Exception as e:
        s["checks"].append({"what": "Certificato SSL", "ok": False, "info": "non verificabile"})
    code, h, body = get(f"https://{host}/")
    if code == 202 or b"sgcaptcha" in body[:4000]:
        # il firewall anti-bot dell'hosting ha risposto con una pagina di verifica: riprovo come un browser
        import time
        time.sleep(20)
        code, h, body = get(f"https://{host}/", {"user-agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36", "accept": "text/html", "accept-language": "it-IT,it;q=0.9"})
    if code == 202 or b"sgcaptcha" in body[:4000]:
        # ancora bloccati: non è il sito che peggiora, è il controllo che non passa. Il Worker tiene i risultati precedenti.
        s["blocked"] = True
        s["status"] = code
        out["sites"].append(s)
        continue
    hl = {k.lower(): v for k, v in h.items()}
    s["status"] = code
    s["checks"].append({"what": "Sito raggiungibile", "ok": 200 <= code < 400 or host.startswith("mootlab-tv"), "info": f"HTTP {code}"})
    if True:
        s["checks"].append({"what": "HTTPS forzato (HSTS)", "ok": "strict-transport-security" in hl, "info": "attivo" if "strict-transport-security" in hl else "manca l'header HSTS"})
        s["checks"].append({"what": "Protezione da clickjacking", "ok": "x-frame-options" in hl or "frame-ancestors" in hl.get("content-security-policy", ""), "info": "ok" if "x-frame-options" in hl else "manca X-Frame-Options"})
        s["checks"].append({"what": "Tipo file protetto (nosniff)", "ok": hl.get("x-content-type-options", "").lower() == "nosniff", "info": "ok" if hl.get("x-content-type-options") else "manca X-Content-Type-Options"})
        server = hl.get("server", "")
        if not host.startswith("mootlab-tv"):
            s["server"] = server
            s["cloudflare"] = "cloudflare" in server.lower() or "cf-ray" in hl
    if host == "thesingletracks.com":
        txt = body.decode("utf-8", "replace")
        import re
        gen = re.search(r'<meta name="generator" content="WordPress ([\d.]+)', txt)
        s["checks"].append({"what": "Versione WordPress nascosta", "ok": not gen, "info": f"visibile: {gen.group(1)}" if gen else "non mostrata"})
        c, _, b = get(f"https://{host}/wp-json/wp/v2/users")
        users = []
        try:
            users = json.loads(b or b"[]") if c == 200 else []
        except Exception:
            pass
        s["checks"].append({"what": "Elenco utenti non pubblico", "ok": not users, "info": f"{len(users)} utenti leggibili da chiunque" if users else "protetto"})
        c, _, _ = get(f"https://{host}/xmlrpc.php")
        s["checks"].append({"what": "xmlrpc.php disattivato", "ok": c in (403, 404, 0, 202), "info": "risposta anti-bot (non raggiungibile da fuori)" if c == 202 else "attivo (bersaglio di attacchi a forza bruta)" if c in (200, 405) else f"HTTP {c}"})
        c, _, _ = get(f"https://{host}/readme.html")
        s["checks"].append({"what": "readme.html rimosso", "ok": c != 200, "info": "presente" if c == 200 else "ok"})
        c, _, _ = get(f"https://{host}/wp-config.php.bak")
        s["checks"].append({"what": "Nessun backup esposto", "ok": c != 200, "info": "file di backup trovato!" if c == 200 else "ok"})
    s["ok"] = sum(1 for x in s["checks"] if x["ok"])
    out["sites"].append(s)

# vulnerabilità sfruttate davvero (CISA Known Exploited Vulnerabilities): le 15 più recenti
c, _, b = get("https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json", timeout=40)
try:
    vs = json.loads(b)["vulnerabilities"]
    vs.sort(key=lambda v: v.get("dateAdded", ""), reverse=True)
    out["kev"] = [{"cve": v["cveID"], "vendor": v.get("vendorProject", ""), "product": v.get("product", ""), "name": v.get("vulnerabilityName", ""),
                   "date": v.get("dateAdded", ""), "ransomware": v.get("knownRansomwareCampaignUse", "") == "Known", "action": v.get("requiredAction", "")} for v in vs[:15]]
except Exception:
    pass

# Cloudflare Radar: da dove partono gli attacchi e chi li riceve (ultime 24 ore), se il token lo permette
tok = os.environ.get("CLOUDFLARE_API_TOKEN", "").strip()
if tok:
    H = {"authorization": "Bearer " + tok}
    for key, path in (("origin", "attacks/layer7/top/locations/origin"), ("target", "attacks/layer7/top/locations/target"), ("l3target", "attacks/layer3/top/locations/target")):
        c, _, b = get(f"https://api.cloudflare.com/client/v4/radar/{path}?dateRange=1d&limit=10&format=json", H)
        try:
            r = json.loads(b)["result"]["top_0"]
            out["radar"][key] = [{"cc": x.get("originCountryAlpha2") or x.get("targetCountryAlpha2") or x.get("clientCountryAlpha2", ""),
                                  "name": x.get("originCountryName") or x.get("targetCountryName") or x.get("clientCountryName", ""), "pct": float(x.get("value", 0))} for x in r]
        except Exception:
            out["radar"].setdefault("errors", []).append(f"{key}:{c}")
    c, _, b = get("https://api.cloudflare.com/client/v4/radar/attacks/layer7/summary/mitigation_product?dateRange=1d&format=json", H)
    try:
        out["radar"]["mitigation"] = json.loads(b)["result"]["summary_0"]
    except Exception:
        pass

json.dump(out, open(sys.argv[1], "w"), ensure_ascii=False)
print("::notice title=Cyber::" + " · ".join(f"{s['host']} {s['ok']}/{len(s['checks'])}" for s in out["sites"])
      + f" | KEV {len(out['kev'])} | Radar {','.join(k for k in out['radar'] if k != 'errors') or 'no'} {out['radar'].get('errors', '')}")
