"""Pollini ARPAV (dati aperti, CC BY): prima versione, trova l'indirizzo del bollettino JSON di Verona. Stampa solo indirizzi pubblici."""
import re, sys, urllib.request, urllib.parse
def get(u, n=400000):
    r = urllib.request.Request(u, headers={"user-agent": "Mozilla/5.0 (MootLab; dati aperti pollini)", "accept": "*/*"})
    with urllib.request.urlopen(r, timeout=40) as x: return x.geturl(), x.headers.get("content-type"), x.read(n).decode("utf-8", "replace")
for u in ["https://www.arpa.veneto.it/dati-ambientali/bollettini/pollini/allergenici", "https://www.arpa.veneto.it/bollettini/htm/allergenici.asp", "https://www.arpa.veneto.it/bollettini/pollini/bollettino_allergenici.php?P_COD_STA=VR01", "https://pollnet.isprambiente.it/"]:
    try:
        f, t, b = get(u); print("==", f, t, len(b))
        for m in sorted(set(re.findall(r'''["'(]([^"'()\s<>]*(?:pollin|json|VR0|allergen|stazion|iframe|embed|api)[^"'()\s<>]*)["')]''', b, re.I)))[:60]: print("  ", m[:220])
        for m in re.findall(r"<(?:iframe|script)[^>]+src=[\"']([^\"']+)", b)[:25]: print("  SRC", m[:200])
    except Exception as e: print("!!", u, repr(e)[:160])
