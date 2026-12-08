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


def get(path, auth=True):
    h = {"user-agent": "MootLab-GitHub", "accept": "application/json"}
    if auth:
        h["authorization"] = AUTH
    req = urllib.request.Request(API + path, headers=h)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return json.load(r), int(r.headers.get("X-WP-Total") or 0), 200
    except urllib.error.HTTPError as e:
        return None, 0, e.code
    except Exception:
        return None, 0, 0


def clean(t):
    import html, re
    return html.unescape(re.sub(r"<[^>]+>", "", t or "")).strip()


F = "_fields=id,title,date,modified,link,status,categories"
out = {"at": int(time.time() * 1000), "site": SITE, "counts": {}, "scheduled": [], "drafts": [], "pending": [], "recent": []}

me, _, code = get("/users/me?_fields=name")
out["auth"] = code == 200
if code != 200:
    print(f"::error title=WordPress::accesso non riuscito (HTTP {code}). Controlla utente e password applicativa.")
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

json.dump(out, open(sys.argv[1], "w"), ensure_ascii=False)
c = out["counts"]
print(f"::notice title=WordPress::pubblicati {c.get('publish', 0)} · programmati {c.get('future', 0)} · bozze {c.get('draft', 0)} · in revisione {c.get('pending', 0)} · commenti da approvare {c.get('comments_hold', '?')}")
