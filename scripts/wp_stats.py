"""Dati riservati di WordPress (thesingletracks.com): articoli programmati, bozze, in revisione, commenti da approvare.
Usa la password applicativa (secret WP_USER / WP_APP_PASSWORD). Nei log stampa solo i conteggi, mai credenziali o titoli.
Uso: python3 scripts/wp_stats.py <file.json>"""
import base64, json, os, sys, time, urllib.error, urllib.request

SITE = "https://thesingletracks.com"
API = SITE + "/wp-json/wp/v2"
user, pwd = os.environ.get("WP_USER", "").strip(), os.environ.get("WP_APP_PASSWORD", "").strip().replace(" ", "")
if not user or not pwd:
    print("::warning title=WordPress::secret WP_USER / WP_APP_PASSWORD mancanti")
    sys.exit(1)
AUTH = "Basic " + base64.b64encode(f"{user}:{pwd}".encode()).decode()


LAST_ERR = ""


def get(path, auth=True):
    """Fino a 4 tentativi: se il sito è lento o chiude la connessione riprovo (errori di rete = codice 0)."""
    global LAST_ERR
    h = {"user-agent": "Mozilla/5.0 (MootLab-GitHub)", "accept": "application/json"}
    if auth:
        h["authorization"] = AUTH
    for attempt in range(4):
        req = urllib.request.Request(API + path, headers=h)
        try:
            with urllib.request.urlopen(req, timeout=45) as r:
                return json.load(r), int(r.headers.get("X-WP-Total") or 0), 200
        except urllib.error.HTTPError as e:
            if e.code in (401, 403, 404):
                return None, 0, e.code
            LAST_ERR = f"HTTP {e.code}"
        except Exception as e:
            LAST_ERR = type(e).__name__
        time.sleep(5 * (attempt + 1))
    return None, 0, 0


def clean(t):
    import html, re
    return html.unescape(re.sub(r"<[^>]+>", "", t or "")).strip()


F = "_fields=id,title,date,modified,link,status,categories"
out = {"at": int(time.time() * 1000), "site": SITE, "counts": {}, "scheduled": [], "drafts": [], "pending": [], "recent": []}

me, _, code = get("/users/me?_fields=name")
out["auth"] = code == 200
out["code"] = code
if code != 200:
    if code == 0:
        # sito non raggiungibile: non sovrascrivo i dati buoni già salvati sul backend
        print(f"::warning title=WordPress::sito non raggiungibile da GitHub ({LAST_ERR}), riprovo al prossimo giro")
        sys.exit(1)
    print(f"::error title=WordPress::accesso rifiutato (HTTP {code}). Controlla utente e password applicativa.")
    json.dump(out, open(sys.argv[1], "w"))
    sys.exit(0)
out["user"] = (me or {}).get("name", "")

for status, key, order in (("future", "scheduled", "asc"), ("draft", "drafts", "desc"), ("pending", "pending", "desc"), ("publish", "recent", "desc")):
    orderby = "date" if status in ("future", "publish") else "modified"
    data, total, c = get(f"/posts?status={status}&per_page=15&orderby={orderby}&order={order}&{F}")
    out["counts"][status] = total
    for p in data or []:
        out[key].append({"title": clean(p.get("title", {}).get("rendered")) or "(senza titolo)", "date": p.get("date"),
                         "modified": p.get("modified"), "link": p.get("link") if status == "publish" else ""})

_, total, c = get("/comments?status=hold&per_page=1&_fields=id")
if c == 200:
    out["counts"]["comments_hold"] = total
_, total, c = get("/comments?per_page=1&_fields=id")
if c == 200:
    out["counts"]["comments"] = total
for t in ("pages", "media", "categories", "tags"):
    _, total, c = get(f"/{t}?per_page=1&_fields=id", auth=t in ("pages", "media"))
    if c == 200:
        out["counts"][t] = total

# ✍️ per la Redazione: tutti i titoli pubblicati e tutte le bozze
if len(sys.argv) > 2:
    allp = {"at": out["at"], "posts": [], "drafts": []}
    for status, key in (("publish", "posts"), ("draft", "drafts")):
        for page in range(1, 11):
            data, total, c = get(f"/posts?status={status}&per_page=100&page={page}&orderby=date&order=desc&{F}")
            for p in data or []:
                allp[key].append({"id": p["id"], "title": clean(p.get("title", {}).get("rendered"))[:140] or "(senza titolo)", "date": p.get("date"), "modified": p.get("modified"), "link": p.get("link") if status == "publish" else ""})
            if not data or len(data) < 100:
                break
    if allp["posts"]:
        json.dump(allp, open(sys.argv[2], "w"), ensure_ascii=False)

json.dump(out, open(sys.argv[1], "w"), ensure_ascii=False)
c = out["counts"]
print(f"::notice title=WordPress::pubblicati {c.get('publish', 0)} · programmati {c.get('future', 0)} · bozze {c.get('draft', 0)} · in revisione {c.get('pending', 0)} · commenti da approvare {c.get('comments_hold', '?')}")
