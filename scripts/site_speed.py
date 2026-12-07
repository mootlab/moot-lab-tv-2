"""Velocità di thesingletracks.com misurata con Lighthouse (lo stesso motore di PageSpeed) direttamente su GitHub.
Prima prova PageSpeed (se c'è PAGESPEED_KEY), altrimenti Lighthouse locale. Scrive un JSON con punteggio e tempi."""
import json, os, subprocess, sys, time, urllib.request

URL = "https://thesingletracks.com/"

def from_lh(lh):
    a = lh["audits"]
    num = lambda k: round(a.get(k, {}).get("numericValue", 0) / 1000, 2)
    return {"score": round((lh["categories"]["performance"]["score"] or 0) * 100), "lcp": num("largest-contentful-paint"),
            "fcp": num("first-contentful-paint"), "tbt": round(a.get("total-blocking-time", {}).get("numericValue", 0)),
            "cls": round(a.get("cumulative-layout-shift", {}).get("numericValue", 0), 3)}

def run(strategy):
    key = os.environ.get("PAGESPEED_KEY", "").strip()
    if key:
        try:
            u = f"https://www.googleapis.com/pagespeedonline/v5/runPagespeed?url={urllib.parse.quote(URL, safe='')}&strategy={strategy}&category=performance&key={key}"
            return from_lh(json.load(urllib.request.urlopen(u, timeout=120))["lighthouseResult"])
        except Exception:
            pass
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
