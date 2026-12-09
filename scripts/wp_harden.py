"""Messa in sicurezza di thesingletracks.com via REST API (password applicativa nei secret).
- installa e attiva due plugin noti dal catalogo ufficiale WordPress.org:
  * headers-security-advanced-hsts-wp  → HSTS, X-Frame-Options, nosniff, Referrer-Policy
  * stop-user-enumeration              → niente elenco utenti pubblico (/wp-json/wp/v2/users, ?author=)
- se dopo l'attivazione la home non risponde più 200, disattiva il plugin degli header (ritorno indietro)
- elenca i plugin non aggiornati (solo nome e versioni)
Nei log: solo nomi di plugin, versioni e codici HTTP. Mai credenziali.
Uso: python3 scripts/wp_harden.py [--dry]"""
import base64, json, os, sys, time, urllib.error, urllib.parse, urllib.request

SITE = "https://thesingletracks.com"
API = SITE + "/wp-json/wp/v2"
DRY = "--dry" in sys.argv
user, pwd = os.environ.get("WP_USER", "").strip(), os.environ.get("WP_APP_PASSWORD", "").strip().replace(" ", "")
if not user or not pwd:
    print("::error::secret WP_USER / WP_APP_PASSWORD mancanti")
    sys.exit(1)
AUTH = "Basic " + base64.b64encode(f"{user}:{pwd}".encode()).decode()
UA = "Mozilla/5.0 (MootLab-GitHub)"


def call(method, url, body=None, auth=True):
    h = {"user-agent": UA, "accept": "application/json"}
    if auth:
        h["authorization"] = AUTH
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        h["content-type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=h, method=method)
    try:
        with urllib.request.urlopen(req, timeout=90) as r:
            raw = r.read()
            return r.status, {k.lower(): v for k, v in r.headers.items()}, raw
    except urllib.error.HTTPError as e:
        return e.code, {k.lower(): v for k, v in e.headers.items()}, e.read()
    except Exception as e:
        return 0, {}, str(type(e).__name__).encode()


def js(b):
    try:
        return json.loads(b)
    except Exception:
        return None


def headers_check():
    c, h, _ = call("GET", SITE + "/", auth=False)
    cu, _, bu = call("GET", API + "/users", auth=False)
    users = js(bu) if cu == 200 else []
    print(f"home HTTP {c} | HSTS: {'si' if 'strict-transport-security' in h else 'no'} | X-Frame-Options: {h.get('x-frame-options', 'no')} | nosniff: {h.get('x-content-type-options', 'no')} | utenti pubblici: {len(users) if isinstance(users, list) else 0}")
    return c


print("== prima ==")
headers_check()

cm, _, bm = call("GET", API + "/users/me?context=edit")
me = js(bm) or {}
caps = me.get("capabilities", {}) or {}
print(f"utente collegato: HTTP {cm} | ruolo: {', '.join(me.get('roles', []) or ['?'])} | install_plugins: {bool(caps.get('install_plugins'))} | activate_plugins: {bool(caps.get('activate_plugins'))}")
c, _, b = call("GET", API + "/plugins?context=edit")
if c != 200:
    print(f"plugins: HTTP {c} codice {(js(b) or {}).get('code', '?')}")
    print(f"::error::non riesco a leggere i plugin (HTTP {c}): la password applicativa deve essere di un amministratore")
    sys.exit(1)
plugins = js(b) or []
print(f"\n== plugin installati ({len(plugins)}) ==")
outdated = []
for p in plugins:
    slug = p["plugin"].split("/")[0]
    cc, _, bb = call("GET", f"https://api.wordpress.org/plugins/info/1.2/?action=plugin_information&request[slug]={urllib.parse.quote(slug)}", auth=False)
    latest = (js(bb) or {}).get("version", "") if cc == 200 else ""
    old = bool(latest) and latest != p.get("version")
    if old:
        outdated.append(f"{p['name']} {p.get('version')} → {latest}")
    print(f"- {p['name']} {p.get('version')} [{p['status']}]" + (f"  ⚠️ disponibile {latest}" if old else ""))

WANT = ["headers-security-advanced-hsts-wp", "stop-user-enumeration"]
for slug in WANT:
    have = next((p for p in plugins if p["plugin"].split("/")[0] == slug), None)
    if DRY:
        print(f"[prova] {slug}: {'già installato, ' + have['status'] if have else 'da installare'}")
        continue
    if not have:
        c, _, b = call("POST", API + "/plugins", {"slug": slug, "status": "active"})
        print(f"installo {slug}: HTTP {c} {(js(b) or {}).get('status', '') if c < 300 else (js(b) or {}).get('code', '')}")
    elif have["status"] != "active":
        c, _, b = call("POST", API + "/plugins/" + have["plugin"], {"status": "active"})
        print(f"attivo {slug}: HTTP {c}")
    else:
        print(f"{slug}: già attivo")
    time.sleep(3)
    hc = headers_check()
    if hc != 200 and slug == WANT[0]:
        c, _, b = call("GET", API + "/plugins?context=edit")
        p = next((x for x in (js(b) or []) if x["plugin"].split("/")[0] == slug), None)
        if p:
            call("POST", API + "/plugins/" + p["plugin"], {"status": "inactive"})
            print(f"::warning::la home non risponde 200 dopo {slug}: plugin disattivato, sito come prima")

print("\n== dopo ==")
headers_check()
if outdated:
    print("::warning::plugin da aggiornare: " + "; ".join(outdated))
