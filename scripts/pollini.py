import json, re, urllib.request
def get(u, n=3000000):
    r = urllib.request.Request(u, headers={"user-agent": "Mozilla/5.0 (MootLab; dati aperti pollini)", "accept": "*/*"})
    with urllib.request.urlopen(r, timeout=40) as x: return x.status, x.headers.get("content-type"), x.headers.get("last-modified"), x.read(n).decode("utf-8", "replace")
B = "https://www.arpa.veneto.it/risorse/data-meteo/pollini/"
for u in [B + "pollini.json", B]:
    try:
        s, t, l, b = get(u); print("==", u, s, t, l, len(b)); print(b[:1500].replace("\n", " "))
        if b.lstrip()[:1] in "[{":
            J = json.loads(b); T = json.dumps(J, ensure_ascii=False); i = T.find("erona"); print("VERONA", T[max(0, i - 600):i + 2500])
    except Exception as e: print("!!", u, repr(e)[:160])
s, t, l, b = get("https://www.arpa.veneto.it/dati-ambientali/bollettini/pollini/allergenici"); b = b.replace("\\u002F", "/")
for k in ["data-meteo/pollini/", "STZ_POLLINI", "BASSA", "ALTA", "oleaceae"]:
    for m in list(re.finditer(re.escape(k), b))[:4]: print("--", k, b[max(0, m.start() - 500):m.start() + 700].replace("\n", " "))
