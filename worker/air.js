// Cielo di Verona: ogni minuto registro decolli e atterraggi al Catullo e i movimenti degli elicotteri vicino all'ospedale
// di Borgo Trento (base dell'elisoccorso), dai dati aperti ADS-B di adsb.lol. Il registro del giorno sta in D1.

const VRN = [45.3957, 10.8885];      // aeroporto Valerio Catullo
const HEMS = [45.4487, 10.9862];     // Ospedale Borgo Trento (eliporto dell'ospedale, destinazione dei pazienti)
const BASE = [45.466, 10.962];       // base HEMS "Verona Emergenza" sul Lungadige Attiraglio (doc. Azienda Zero); posizione approssimata
const HELI_TYPES = ["EC35", "H135", "EC45", "H145", "B429", "A109", "A169", "A139", "AW139", "AW169", "EC30", "AS65", "AS50", "EC20", "R44", "R22"];

const km = (a, b, c, d) => {
  const dx = (d - b) * 111.32 * Math.cos((a * Math.PI) / 180), dy = (c - a) * 110.57;
  return Math.sqrt(dx * dx + dy * dy);
};
const isHeli = (x) => x.category === "A7" || HELI_TYPES.includes(String(x.t || "").toUpperCase());
const today = () => new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" })).toISOString().slice(0, 10);

export async function airWatch(env) {
  let ac = [];
  try {
    const r = await fetch(`https://api.adsb.lol/v2/point/${VRN[0]}/${VRN[1]}/25`, { headers: { "user-agent": "MootLabTV/2" } });
    ac = ((await r.json()).ac || []).filter((x) => x.lat != null);
  } catch (e) { return; }
  const key = "airlog:" + today();
  const log = (await env.KV.get(key, "json")) || { flights: [], heli: [], seen: {} };
  const now = Date.now();
  let changed = false;
  const fresh = [];
  for (const x of ac) {
    const cs = String(x.flight || x.r || x.hex || "").trim();
    const alt = x.alt_baro === "ground" ? 0 : +x.alt_baro || 0;
    const rate = +x.baro_rate || +x.geom_rate || 0;
    if (isHeli(x)) {
      const dB = km(BASE[0], BASE[1], x.lat, x.lon), dH = km(HEMS[0], HEMS[1], x.lat, x.lon);
      const at = dB <= 2.5 ? "base" : dH <= 1.6 ? "ospedale" : null;
      if (!at || alt > 2500) continue;
      const kind = rate > 200 ? "decollo" : rate < -200 ? "atterraggio" : alt < 600 ? "a terra/hovering" : "";
      if (!kind) continue;
      const last = log.seen["h:" + cs + ":" + kind + at];
      if (last && now - last < 20 * 60000) continue;
      log.seen["h:" + cs + ":" + kind + at] = now;
      // è l'elisoccorso? modelli da HEMS (H135/H145/AW169/AW139…) o visto alla base
      const hems = at === "base" || /EC35|H135|EC45|H145|A169|AW169|A139|AW139|B429/i.test(x.t || "");
      log.heli.push({ t: now, cs, reg: x.r || "", type: x.t || "", kind, at, hems });
      changed = true;
      continue;
    }
    const d = km(VRN[0], VRN[1], x.lat, x.lon);
    if (d > 12 || alt > 5000 || !cs) continue;
    const kind = rate > 300 ? "partenza" : rate < -300 ? "arrivo" : null;
    if (!kind) continue;
    if (log.seen["f:" + cs] && now - log.seen["f:" + cs] < 45 * 60000) continue;
    log.seen["f:" + cs] = now;
    const f = { t: now, cs, reg: x.r || "", type: x.t || "", kind, route: "" };
    log.flights.push(f);
    fresh.push({ f, x });
    changed = true;
  }
  // rotte non trovate al primo colpo: riprovo (max 3 volte) per i voli delle ultime 3 ore
  for (const f of log.flights) {
    if (fresh.length >= 15) break;
    if (f.route || (f.tries || 0) >= 3 || now - f.t > 3 * 3600000 || fresh.some((y) => y.f === f)) continue;
    f.tries = (f.tries || 0) + 1;
    fresh.push({ f, x: { lat: VRN[0], lon: VRN[1] } });
    changed = true;
  }
  if (fresh.length) {
    try {
      const r = await fetch("https://api.adsb.lol/api/0/routeset", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ planes: fresh.map(({ f, x }) => ({ callsign: f.cs, lat: x.lat, lng: x.lon })) }) });
      for (const rt of await r.json()) {
        const f = fresh.find((y) => y.f.cs === rt.callsign);
        const ap = rt._airports || [];
        if (f && ap.length >= 2) f.f.route = (ap[0].location || ap[0].iata) + " → " + (ap[ap.length - 1].location || ap[ap.length - 1].iata);
      }
    } catch (e) {}
  }
  if (changed) {
    for (const k of Object.keys(log.seen)) if (now - log.seen[k] > 3 * 3600000) delete log.seen[k];
    log.flights = log.flights.slice(-200);
    log.heli = log.heli.slice(-100);
    await env.KV.put(key, JSON.stringify(log), { expirationTtl: 3 * 86400 });
  }
}

export async function airLog(env) {
  const log = (await env.KV.get("airlog:" + today(), "json")) || { flights: [], heli: [] };
  // elisoccorso: missioni degli ultimi 7 giorni. La base è Borgo Trento: una missione = decollo + rientro,
  // quindi conto il massimo tra decolli e rientri (se un passaggio non viene visto, la missione conta lo stesso)
  const heliDays = [];
  const base = new Date(today() + "T12:00:00Z");
  for (let i = 0; i < 7; i++) {
    const d = new Date(base.getTime() - i * 86400000).toISOString().slice(0, 10);
    const l = i === 0 ? log : (await env.KV.get("airlog:" + d, "json")) || { heli: [] };
    const up = (l.heli || []).filter((h) => h.kind === "decollo").length, down = (l.heli || []).filter((h) => h.kind === "atterraggio").length;
    heliDays.push({ d, up, down, trips: Math.max(up, down) });
  }
  return { at: Date.now(), flights: log.flights, heli: log.heli, heliDays };
}

// ✈️ aerei in zona per la TV: passo dal Worker (dalla chiavetta adsb.lol a volte non risponde) con riserve
const LIVE_SRC = [
  (la, lo, nm) => `https://api.adsb.lol/v2/point/${la}/${lo}/${nm}`,
  (la, lo, nm) => `https://api.airplanes.live/v2/point/${la}/${lo}/${nm}`,
  (la, lo, nm) => `https://opendata.adsb.fi/api/v2/lat/${la}/lon/${lo}/dist/${nm}`,
];
export async function airLive(what) {
  const get = async (urls) => {
    for (const u of urls) {
      try {
        const r = await fetch(u, { headers: { "user-agent": "MootLabTV/2" }, cf: { cacheTtl: 10, cacheEverything: true }, signal: AbortSignal.timeout(6000) });
        if (!r.ok) continue;
        const j = await r.json();
        if (j && (Array.isArray(j.ac) || Array.isArray(j.aircraft))) return { ac: j.ac || j.aircraft, src: new URL(u).hostname };
      } catch (e) { /* provo il prossimo */ }
    }
    return { ac: [], src: null, err: "nessuna fonte risponde" };
  };
  if (/^\d{4}$/.test(what)) return get([`https://api.adsb.lol/v2/sqk/${what}`, `https://api.airplanes.live/v2/squawk/${what}`]);
  return get(LIVE_SRC.map((f) => f(VRN[0], VRN[1], 32)));
}
