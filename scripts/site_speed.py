"""Velocità di thesingletracks.com con Google PageSpeed (da GitHub: da Cloudflare il servizio non risponde).
Scrive un JSON con punteggio e tempi, telefono e computer."""
import json, sys, time, urllib.request

def run(strategy):
    u = f"https://www.googleapis.com/pagespeedonline/v5/runPagespeed?url=https%3A%2F%2Fthesingletracks.com%2F&strategy={strategy}&category=performance"
    for attempt in range(3):
        try:
            d = json.load(urllib.request.urlopen(u, timeout=120))
            lh = d["lighthouseResult"]
            a = lh["audits"]
            num = lambda k: round(a.get(k, {}).get("numericValue", 0) / 1000, 2)
            return {"score": round(lh["categories"]["performance"]["score"] * 100), "lcp": num("largest-contentful-paint"),
                    "fcp": num("first-contentful-paint"), "tbt": round(a.get("total-blocking-time", {}).get("numericValue", 0)),
                    "cls": round(a.get("cumulative-layout-shift", {}).get("numericValue", 0), 3)}
        except Exception as e:
            err = str(e)
            time.sleep(10)
    return {"error": err}

out = {"at": int(time.time() * 1000), "mobile": run("mobile"), "desktop": run("desktop")}
json.dump(out, open(sys.argv[1], "w"))
print("::notice title=Velocità sito::telefono", out["mobile"].get("score", out["mobile"].get("error")), "· computer", out["desktop"].get("score", out["desktop"].get("error")))
