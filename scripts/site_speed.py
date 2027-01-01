"""Velocità di thesingletracks.com misurata con Lighthouse (lo stesso motore di PageSpeed) direttamente su GitHub.
Prima prova PageSpeed (se c'è PAGESPEED_KEY), altrimenti Lighthouse locale. Scrive un JSON con punteggio e tempi."""
import json, os, subprocess, sys, time, urllib.request

URL = "https://thesingletracks.com/"

# cosa rallenta il sito: le voci di Lighthouse con il risparmio più grande (spiegate in italiano nel pannello)
OPPS = ["render-blocking-resources", "unused-javascript", "unused-css-rules", "uses-optimized-images", "modern-image-formats", "uses-responsive-images",
        "offscreen-images", "server-response-time", "uses-text-compression", "unminified-javascript", "unminified-css", "efficient-animated-content",
        "uses-long-cache-ttl", "total-byte-weight", "dom-size", "bootup-time", "mainthread-work-breakdown", "third-party-summary", "font-display",
        "largest-contentful-paint-element", "lcp-lazy-loaded", "prioritize-lcp-image", "legacy-javascript", "duplicated-javascript", "redirects"]

def from_lh(lh):
    a = lh["audits"]
    num = lambda k: round(a.get(k, {}).get("numericValue", 0) / 1000, 2)
    opps = []
    for k in OPPS:
        x = a.get(k) or {}
        sc = x.get("score")
        if sc is None or sc >= 0.9:
            continue
        d = x.get("details") or {}
        ms = round(d.get("overallSavingsMs") or 0)
        kb = round((d.get("overallSavingsBytes") or 0) / 1024)
        opps.append({"id": k, "ms": ms, "kb": kb, "val": x.get("displayValue") or "", "n": len(d.get("items") or [])})
    opps.sort(key=lambda o: (-o["ms"], -o["kb"]))
    kb = round(a.get("total-byte-weight", {}).get("numericValue", 0) / 1024)
    if kb < 80:  # una pagina vera pesa molto di più: questa è la pagina di controllo della protezione
        return {"blocked": True, "weightKb": kb, "finalUrl": (lh.get("finalDisplayedUrl") or lh.get("finalUrl") or "")[:120]}
    return {"score": round((lh["categories"]["performance"]["score"] or 0) * 100), "lcp": num("largest-contentful-paint"),
            "fcp": num("first-contentful-paint"), "tbt": round(a.get("total-blocking-time", {}).get("numericValue", 0)),
            "cls": round(a.get("cumulative-layout-shift", {}).get("numericValue", 0), 3), "si": num("speed-index"),
            "ttfb": round(a.get("server-response-time", {}).get("numericValue", 0)),
            "weightKb": round(a.get("total-byte-weight", {}).get("numericValue", 0) / 1024), "requests": len(((a.get("network-requests") or {}).get("details") or {}).get("items") or []),
            "opps": opps[:8]}

def run(strategy):
    key = os.environ.get("PAGESPEED_KEY", "").strip()
    for attempt in range(3):  # Google misura dai suoi server: la protezione del sito lo lascia passare. Funziona anche senza chiave, se non è troppo affollato
        try:
            u = f"https://www.googleapis.com/pagespeedonline/v5/runPagespeed?url={urllib.parse.quote(URL, safe='')}&strategy={strategy}&category=performance" + (f"&key={key}" if key else "")
            r = from_lh(json.load(urllib.request.urlopen(u, timeout=120))["lighthouseResult"])
            if not r.get("blocked"):
                return {**r, "by": "google"}
        except Exception as e:
            print("PageSpeed", strategy, getattr(e, "code", type(e).__name__))
        time.sleep(20 * (attempt + 1))
    args = ["npx", "-y", "lighthouse@12", URL, "--only-categories=performance", "--output=json", "--output-path=/tmp/lh.json", "--quiet",
            "--chrome-flags=--headless=new --no-sandbox"]
    if strategy == "desktop":
        args.append("--preset=desktop")
    try:
        subprocess.run(args, check=True, timeout=240, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        return from_lh(json.load(open("/tmp/lh.json")))
    except Exception as e:
        return {"error": str(e)[:200]}

import urllib.parse
out = {"at": int(time.time() * 1000), "mobile": run("mobile"), "desktop": run("desktop"), "source": "lighthouse"}
json.dump(out, open(sys.argv[1], "w"))
print("::notice title=Velocità sito::telefono", out["mobile"].get("score", out["mobile"].get("error")), "· computer", out["desktop"].get("score", out["desktop"].get("error")))
