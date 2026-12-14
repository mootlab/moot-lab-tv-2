// Casa nuova, viaggi (Toscana e Caorle) e risultati sportivi di ieri/oggi.
// I dati personali (indirizzo, liste, spese) stanno nel database: qui solo la logica.
import { newsApi } from "./news.js";

const rad = (d) => (d * Math.PI) / 180;
export function distM(a, b, c, d) {
  const R = 6371000, x = rad(c - a), y = rad(d - b);
  const q = Math.sin(x / 2) ** 2 + Math.cos(rad(a)) * Math.cos(rad(c)) * Math.sin(y / 2) ** 2;
  return Math.round(2 * R * Math.asin(Math.sqrt(q)));
}
const romeISO = () => new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10);
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 5);

// ==================================================================== CASA NUOVA
const LISTS = ["lavori", "trasloco", "acquisti", "consegne", "garanzie", "condominio", "smart"];
export const PLANTS = {
  sud: ["☀️ Sole pieno tutto il giorno: lavanda, rosmarino, salvia, oleandro, bouganville, gerani, agrumi in vaso, ulivo piccolo", "💧 Annaffia la sera d'estate, vasi chiari e grandi (si scaldano meno)"],
  ovest: ["🌇 Sole caldo del pomeriggio: gelsomino, plumbago, gerani, surfinie, ortensie solo con ombra nelle ore calde", "🌬 Ripara dai temporali estivi che arrivano spesso da ovest"],
  est: ["🌅 Sole del mattino, fresco al pomeriggio: ortensie, gardenie, begonie, felci, basilico, prezzemolo, fragole", "✅ L'esposizione più facile per chi inizia"],
  nord: ["🌥 Poca luce diretta: felci, edera, aspidistra, ortensie, ellebori, ciclamini d'inverno", "🚫 Niente piante da sole pieno (lavanda, agrumi): soffrono"],
};
const NEAR = [
  ["🚌", "Fermata autobus", 'node["highway"="bus_stop"]'],
  ["🛒", "Rossetto", 'nwr["shop"="supermarket"]["name"~"Rossetto",i]'],
  ["🛒", "Supermercato più vicino", 'nwr["shop"="supermarket"]'],
  ["💊", "Farmacia", 'nwr["amenity"="pharmacy"]'],
  ["⛪", "Chiesa", 'nwr["amenity"="place_of_worship"]["religion"="christian"]'],
  ["🏊", "Sporting / centro sportivo", 'nwr["leisure"~"sports_centre|swimming_pool"]'],
  ["🏫", "Scuola dell'infanzia", 'nwr["amenity"="kindergarten"]'],
];

async function geocode(env, addr) {
  const r = await fetch("https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=it&q=" + encodeURIComponent(addr), { headers: { "user-agent": "MootLabTV/2 (uso personale)" } }).catch(() => null);
  const j = r && r.ok ? await r.json().catch(() => []) : [];
  return j[0] ? { lat: +j[0].lat, lon: +j[0].lon } : null;
}
async function nearby(env, c) {
  const cached = await env.KV.get("casa_nuova_near", "json");
  if (cached && cached.lat === c.lat && cached.lon === c.lon && Date.now() - cached.at < 30 * 86400000) return cached.list;
  const q = "[out:json][timeout:25];(" + NEAR.map(([, , f], i) => `${f}(around:${i === 1 ? 4000 : 2000},${c.lat},${c.lon});`).join("") + ");out center 300;";
  const r = await fetch("https://overpass-api.de/api/interpreter", { method: "POST", body: "data=" + encodeURIComponent(q), headers: { "content-type": "application/x-www-form-urlencoded", "user-agent": "MootLabTV/2" } }).catch(() => null);
  const j = r && r.ok ? await r.json().catch(() => null) : null;
  if (!j) return cached ? cached.list : [];
  const els = (j.elements || []).map((e) => ({ t: e.tags || {}, lat: e.lat ?? e.center?.lat, lon: e.lon ?? e.center?.lon })).filter((e) => e.lat);
  const test = [
    (t) => t.highway === "bus_stop", (t) => t.shop === "supermarket" && /rossetto/i.test(t.name || ""), (t) => t.shop === "supermarket",
    (t) => t.amenity === "pharmacy", (t) => t.amenity === "place_of_worship", (t) => /sports_centre|swimming_pool/.test(t.leisure || ""), (t) => t.amenity === "kindergarten",
  ];
  const list = NEAR.map(([ic, label], i) => {
    const best = els.filter((e) => test[i](e.t)).map((e) => ({ name: e.t.name || "", m: distM(c.lat, c.lon, e.lat, e.lon), lat: e.lat, lon: e.lon })).sort((a, b) => a.m - b.m)[0];
    return best ? { ic, label, name: best.name, m: best.m, walk: Math.max(1, Math.round((best.m * 1.3) / 80)), bike: Math.max(1, Math.round((best.m * 1.3) / 250)), lat: best.lat, lon: best.lon } : { ic, label, none: true };
  });
  await env.KV.put("casa_nuova_near", JSON.stringify({ at: Date.now(), lat: c.lat, lon: c.lon, list }));
  return list;
}

export async function casaNuovaApi(env, req) {
  const d = (await env.KV.get("casa_nuova", "json")) || {};
  for (const l of LISTS) d[l] = d[l] || [];
  if (req && req.method === "POST") {
    const b = await req.json().catch(() => ({}));
    const s = (x, n = 120) => String(x || "").trim().slice(0, n);
    if (b.op === "set") for (const k of ["move", "addr", "exposure", "notes", "rogito", "price"]) if (k in b) d[k] = s(b[k], k === "notes" ? 2000 : 120);
    if (b.op === "add" && LISTS.includes(b.list) && s(b.t)) d[b.list].push({ id: uid(), t: s(b.t), price: +b.price || 0, date: s(b.date, 10), where: s(b.where, 20), months: +b.months || 0, done: false });
    if (b.op === "toggle" && LISTS.includes(b.list)) { const x = d[b.list].find((y) => y.id === b.id); if (x) x.done = !x.done; }
    if (b.op === "del" && LISTS.includes(b.list)) d[b.list] = d[b.list].filter((y) => y.id !== b.id);
    if (b.op === "set" && "addr" in b) { delete d.coords; await env.KV.delete("casa_nuova_near").catch(() => {}); }
    await env.KV.put("casa_nuova", JSON.stringify(d));
  }
  if (d.addr && !d.coords) { const c = await geocode(env, d.addr); if (c) { d.coords = c; await env.KV.put("casa_nuova", JSON.stringify(d)); } }
  const today = romeISO();
  const days = d.move ? Math.round((Date.parse(d.move) - Date.parse(today)) / 86400000) : null;
  const spent = d.acquisti.filter((x) => x.done).reduce((a, x) => a + (x.price || 0), 0);
  const planned = d.acquisti.reduce((a, x) => a + (x.price || 0), 0);
  const condo = d.condominio.reduce((a, x) => a + (x.price || 0), 0);
  const warranties = d.garanzie.map((x) => {
    const end = x.date && x.months ? new Date(Date.parse(x.date) + x.months * 30.44 * 86400000).toISOString().slice(0, 10) : "";
    return { ...x, end, left: end ? Math.round((Date.parse(end) - Date.parse(today)) / 86400000) : null };
  });
  return {
    move: d.move || "", days, addr: d.addr ? "impostato" : "", exposure: d.exposure || "", notes: d.notes || "", price: d.price || "", rogito: d.rogito || "",
    lists: Object.fromEntries(LISTS.map((l) => [l, l === "garanzie" ? warranties : d[l]])),
    spent, planned, condo,
    near: d.coords ? await nearby(env, d.coords).catch(() => []) : [],
    plants: d.exposure ? (d.exposure.toLowerCase().split(/[ ,/+-]+/).filter((x) => PLANTS[x]).map((x) => [x, PLANTS[x]])) : Object.entries(PLANTS),
  };
}

// ==================================================================== VIAGGI
// Percorsi fissi: tratte autostradali, chilometri e tempi normali. Il traffico vero arriva dalle notizie
// dell'ultimo giorno e dai link ufficiali (Autostrade, A22, Google Maps).
const TRIPS = {
  toscana: {
    name: "🌳 Verso Pariana (Lucca)", km: 285, min: 175, dest: "Pariana, Villa Basilica LU",
    legs: [["A22 Brennero", "Verona Nord → Modena (A1)", 95], ["A1", "Modena → Bologna → Firenze (Variante di Valico / direttissima)", 130], ["A11 Firenze-Mare", "Firenze → Prato → Montecatini → uscita Chiesina Uzzanese", 45], ["Strada", "Chiesina Uzzanese → Pariana", 15]],
    links: [["🛣 Autostrade per l'Italia: traffico", "https://www.autostrade.it/it/traffico-in-tempo-reale"], ["🛣 A22: viabilità", "https://www.autobrennero.it/it/in-viaggio/traffico-in-tempo-reale/"]],
    topic: "Viaggio Toscana",
  },
  caorle: {
    name: "🏖 Verso Caorle (mare)", km: 170, min: 110, dest: "Caorle VE",
    legs: [["A4 Serenissima", "Verona Est → Padova → Mestre (passante)", 110], ["A4 Venezia-Trieste", "Mestre → uscita San Stino di Livenza", 40], ["Strada", "San Stino → Caorle", 20]],
    links: [["🛣 A4 Holding / Brescia-Padova: traffico", "https://www.autostradabspd.it/"], ["🛣 Autostrade Alto Adriatico (A4 Venezia-Trieste)", "https://www.autostradealtoadriatico.it/"]],
    topic: "Viaggio Caorle",
  },
};
// consigli d'orario in base al giorno della settimana e al periodo (esodi estivi e ponti)
function timing(trip, date) {
  const d = new Date(date + "T12:00:00Z"), dow = d.getUTCDay(), m = d.getUTCMonth() + 1, day = d.getUTCDate();
  const summer = (m === 7 || m === 8), peak = (m === 8 && day <= 20) || (m === 7 && day >= 25);
  const go = [], back = [];
  if (dow === 5) go.push(["🔴", "Venerdì: evita 14–20, si parte presto (prima delle 7) o dopo le 20"]);
  else if (dow === 6) go.push([summer ? "🔴" : "🟠", summer ? "Sabato d'estate: esodo. Parti prima delle 6 o dopo le 14" : "Sabato: meglio prima delle 9"]);
  else go.push(["🟢", "Giorno feriale: parti dopo le 9 (finito il traffico dei pendolari di Verona e Bologna/Mestre)"]);
  if (dow === 0) back.push(["🔴", summer ? "Domenica d'estate: rientro pesante 15–22, torna prima delle 13 o dopo le 21" : "Domenica: evita 16–21"]);
  else back.push(["🟢", "Rientro: evita l'ora di punta 17–19 vicino a " + (trip === "toscana" ? "Bologna e Firenze" : "Mestre e Padova")]);
  if (peak) go.push(["🔴", "Fine luglio–metà agosto: possibili giornate da bollino nero, controlla il calendario esodo"]);
  return { go, back };
}
export async function tripsApi(env, date) {
  const day = /^\d{4}-\d{2}-\d{2}$/.test(date || "") ? date : romeISO();
  const out = {};
  for (const [k, t] of Object.entries(TRIPS)) {
    const n = await newsApi(env, t.topic).catch(() => null);
    const items = ((n && n.items) || []).filter((x) => Date.now() - (x.time || 0) < 30 * 3600000).slice(0, 6);
    out[k] = { ...t, news: items, tips: timing(k, day), maps: `https://www.google.com/maps/dir/?api=1&origin=${encodeURIComponent("Verona")}&destination=${encodeURIComponent(t.dest)}&travelmode=driving`,
      back: `https://www.google.com/maps/dir/?api=1&origin=${encodeURIComponent(t.dest)}&destination=${encodeURIComponent("Verona")}&travelmode=driving` };
  }
  return { day, trips: out };
}

// ==================================================================== RISULTATI (ieri / oggi)
// ordine scelto da Cri: calcio italiano, inglese, coppe, F1, MMA, NBA, hockey
const LEAGUES = [
  ["soccer", "ita.1", "🇮🇹 Serie A"], ["soccer", "ita.2", "🇮🇹 Serie B"], ["soccer", "ita.coppa_italia", "🇮🇹 Coppa Italia"],
  ["soccer", "eng.1", "🏴 Premier League"], ["soccer", "uefa.champions", "🇪🇺 Champions League"], ["soccer", "uefa.europa", "🇪🇺 Europa League"],
  ["soccer", "uefa.europa.conf", "🇪🇺 Conference League"], ["racing", "f1", "🏎 Formula 1"], ["mma", "ufc", "🥊 UFC"],
  ["basketball", "nba", "🏀 NBA"], ["hockey", "nhl", "🏒 NHL"], ["soccer", "esp.1", "🇪🇸 LaLiga"], ["soccer", "ger.1", "🇩🇪 Bundesliga"],
];
export async function scoresApi(env, ymd) {
  const day = /^\d{8}$/.test(ymd || "") ? ymd : romeISO().replace(/-/g, "");
  const key = "scores_" + day;
  const c = await env.KV.get(key, "json");
  if (c && Date.now() - c.at < (day < romeISO().replace(/-/g, "") ? 3600000 : 90000)) return c;
  const res = await Promise.all(LEAGUES.map(async ([sp, lg, name]) => {
    const r = await fetch(`https://site.api.espn.com/apis/site/v2/sports/${sp}/${lg}/scoreboard?dates=${day}&lang=it&region=it`, { cf: { cacheTtl: 60 } }).catch(() => null);
    const j = r && r.ok ? await r.json().catch(() => null) : null;
    const games = ((j && j.events) || []).map((e) => {
      const comp = (e.competitions || [])[0] || {}, st = ((e.status || comp.status || {}).type) || {};
      const cs = (comp.competitors || []).sort((a, b) => (a.homeAway === "home" ? -1 : 1));
      if (sp === "racing" || cs.length > 2) {
        const top = (comp.competitors || []).slice().sort((a, b) => (a.order || 99) - (b.order || 99)).slice(0, 3).map((x) => ((x.athlete || {}).displayName || "").split(" ").pop());
        return { name: e.shortName || e.name, state: st.state, detail: st.shortDetail || "", podium: top };
      }
      const t = (x) => ({ n: ((x.team || x.athlete || {}).shortDisplayName || (x.athlete || {}).displayName || (x.team || {}).displayName || ""), s: x.score ?? "", logo: (x.team || {}).logo || "", w: !!x.winner });
      return { state: st.state, detail: st.shortDetail || "", time: Date.parse(e.date), home: t(cs[0] || {}), away: t(cs[1] || {}) };
    });
    return games.length ? { name, games } : null;
  }));
  const out = { at: Date.now(), day, leagues: res.filter(Boolean) };
  await env.KV.put(key, JSON.stringify(out), { expirationTtl: 3 * 86400 });
  return out;
}
