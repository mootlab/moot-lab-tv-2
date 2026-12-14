// Fotografia (attrezzatura e firmware), Nerd (speed test, Wi-Fi ospiti, fiere), Gare (prossime gare con semafori),
// Casa (annunci immobiliari). Dati pubblici qui; i dati personali (tessere, versioni installate) solo nel database.

const romeISO = () => new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10);
const days = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 864e5);

// ==================================================================== 📸 ATTREZZATURA
// ultimo firmware pubblicato (controllato il 14/12/2026; il controllo mensile lo ricontrolla)
export const GEAR = [
  { id: "a7iv", icon: "📷", name: "Sony A7 IV", kind: "Mirrorless full frame", fw: "6.02", fwDate: "2026-05-28", how: "Dal sito Sony: si copia il file su una scheda SD e si aggiorna dalla fotocamera. Batteria carica!",
    tips: ["Se arrivi da una versione precedente alla 1.05, prima installa la 1.05 e poi l'ultima", "Prima di aggiornare salva le impostazioni sulla scheda (Salva/Carica impost.)"], url: "https://www.sony.it/electronics/support/e-mount-body-ilce-7-series/ilce-7m4/downloads" },
  { id: "mini4", icon: "🛸", name: "DJI Mini 4 Pro", kind: "Drone", grams: 249, cls: "C0", fw: "01.00.1100", fwDate: "2025-11-05", how: "Dall'app DJI Fly: accendi drone e radiocomando, compare l'avviso di aggiornamento.",
    tips: ["Con la batteria standard pesa meno di 249 g (classe C0); con la batteria Plus supera i 250 g e cambiano le regole", "Aggiorna anche il radiocomando insieme al drone"], url: "https://www.dji.com/it/mini-4-pro/downloads" },
  { id: "neo2", icon: "🛸", name: "DJI Neo 2", kind: "Drone", grams: 151, cls: "C0", fw: "01.00.0800", fwDate: "2026-10-22", how: "Dall'app DJI Fly, collegandoti al drone.",
    tips: ["151 g, 160 g con il trasmettitore digitale opzionale", "Decolla dal palmo: comodo per corse e bici, ma resta sotto i 120 m"], url: "https://www.dji.com/it/neo-2/downloads" },
  { id: "x6", icon: "🎥", name: "Insta360 X6", kind: "Camera 360° (uscita il 12/08/2026)", fw: "", fwDate: "", how: "Dall'app Insta360: collega la camera, l'app propone l'aggiornamento.",
    tips: ["Il firmware più recente lo vedi nell'app Insta360", "Formatta la scheda nella camera dopo un aggiornamento importante"], url: "https://www.insta360.com/it/support/supportcourse?post_id=" },
];
export const DRONE_RULES = [
  "🟢 Classe C0 (sotto i 250 g): categoria Open A1, niente patentino, ma serve la registrazione come operatore su d-flight (e il QR operatore sul drone)",
  "📏 Massimo 120 m di altezza e sempre a vista",
  "👥 Puoi sorvolare persone isolate, mai assembramenti o eventi",
  "✈️ Vicino agli aeroporti (Verona Villafranca) e nelle zone rosse servono permessi: controlla sempre la mappa d-flight prima di decollare",
  "🏛 Centro di Verona: molte zone hanno limiti (monumenti, Arena, ospedali, caserme) — guarda la mappa e le ordinanze",
];
export async function gearApi(env) {
  const inst = (await env.KV.get("gear_installed", "json")) || {};
  return {
    list: GEAR.map((g) => {
      const mine = inst[g.id] || "";
      const status = !g.fw ? "guarda nell'app" : !mine ? "scrivi la tua versione" : mine === g.fw ? "aggiornato" : "da aggiornare";
      return { ...g, mine, status, age: g.fwDate ? days(g.fwDate, romeISO()) : null };
    }),
    rules: DRONE_RULES,
    maps: [["🗺 Mappa ufficiale d-flight (ENAC/ENAV)", "https://www.d-flight.it/new_portal/"], ["📋 Regole ENAC per droni", "https://www.enac.gov.it/sicurezza-aerea/droni/"]],
  };
}

// ==================================================================== 🤓 SPEED TEST E WI-FI OSPITI
export async function speedApi(env, req) {
  const L = (await env.KV.get("speedtests", "json")) || [];
  if (req && req.method === "POST") {
    const b = await req.json().catch(() => ({}));
    const n = (x) => Math.max(0, Math.min(10000, Math.round((+x || 0) * 10) / 10));
    if (b.down) {
      L.push({ at: Date.now(), dev: String(b.dev || "dispositivo").slice(0, 40), down: n(b.down), up: n(b.up), ping: n(b.ping) });
      await env.KV.put("speedtests", JSON.stringify(L.slice(-20)));
    }
  }
  const by = {};
  for (const x of L) (by[x.dev] = by[x.dev] || []).push(x.down);
  return { list: L.slice(-20).reverse(), avg: Object.fromEntries(Object.entries(by).map(([k, v]) => [k, Math.round(v.reduce((a, b) => a + b, 0) / v.length)])) };
}
// Wi-Fi ospiti: per ora un esempio. La rete vera la decidiamo insieme (la password non va mai nel codice).
export async function wifiApi(env) {
  const w = (await env.KV.get("wifi_guest", "json")) || { ssid: "MOOTLAB-Ospiti", pass: "esempio-da-cambiare", demo: true };
  const esc = (s) => String(s).replace(/([\\;,:"])/g, "\\$1");
  return { ssid: w.ssid, pass: w.pass, demo: !!w.demo, qr: `WIFI:T:WPA;S:${esc(w.ssid)};P:${esc(w.pass)};;` };
}

// ==================================================================== 🎮 FIERE
// [nome, città, km da Verona, dal, al, nota]  (date 2027: confermate quando indicate, le altre da verificare)
const FAIRS = [
    ["Fiere del Fumetto · Vicenza Comics & Games", "Vicenza", 55, "", "", "di solito in primavera"],
  ["Romics (primavera e autunno)", "Roma", 510, "", "", "di solito aprile e ottobre: date da verificare"],
  ["Comicon Napoli", "Napoli", 740, "", "", "di solito tra aprile e maggio: date da verificare"],
  ["Torino Comics", "Torino", 300, "", "", "di solito ad aprile"],
  ["Lucca Comics & Games", "Lucca", 230, "2027-10-28", "2027-11-01", "date confermate"],
  ["Milan Games Week & Cartoomics", "Milano (Rho)", 160, "2027-11-26", "2027-11-28", "date annunciate"],
];
export function fairsApi() {
  const today = romeISO();
  return FAIRS.map(([name, city, km, from, to, note]) => ({ name, city, km, from, to, note, near: km <= 100, left: from ? days(today, from) : null })).sort((a, b) => (a.from || "9") < (b.from || "9") ? -1 : 1);
}

// ==================================================================== 🏁 GARE
// races: [{id,name,circuit,date,time,km,dplus,city,lat,lon,url,insurance,notes}] nel database
export async function racesApi(env, vdot) {
  const [races, docs] = await Promise.all([env.KV.get("races", "json"), env.KV.get("sport_docs", "json")]);
  const today = romeISO();
  const cert = (docs || {}).cert || {}, club = (docs || {}).club || {};
  const list = (races || []).filter((r) => r.date >= today).sort((a, b) => a.date.localeCompare(b.date));
  const out = [];
  for (const r of list) {
    const left = days(today, r.date);
    const certOk = cert.to ? cert.to >= r.date : null;
    const clubOk = club.to ? (club.to >= r.date && (!club.from || club.from <= r.date)) : null;
    // stima: km-sforzo (ogni 100 m di dislivello = 1 km in più) al ritmo "lungo/maratona" del tuo livello
    let est = null;
    if (vdot && r.km) {
      const effort = r.km + (r.dplus || 0) / 100;
      const v = (vo2) => (-0.182258 + Math.sqrt(0.182258 ** 2 + 4 * 0.000104 * (4.6 + vo2))) / (2 * 0.000104);
      const pace = 1000 / v(vdot * (r.trail ? 0.80 : 0.86)) * 60; // sec/km
      const s = effort * pace;
      est = { lo: Math.round(s * 0.95), hi: Math.round(s * 1.05) };
    }
    let wx = null;
    if (left <= 14 && r.lat) {
      try {
        const j = await (await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${r.lat}&longitude=${r.lon}&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=Europe%2FRome&start_date=${r.date}&end_date=${r.date}`, { cf: { cacheTtl: 3600 } })).json();
        const d = j.daily || {};
        if (d.weather_code) wx = { code: d.weather_code[0], min: Math.round(d.temperature_2m_min[0]), max: Math.round(d.temperature_2m_max[0]), rain: d.precipitation_probability_max[0] };
      } catch (e) { /* meteo non disponibile */ }
    }
    out.push({ ...r, left, cert: { ok: certOk, to: cert.to || "" }, club: { ok: clubOk, name: club.name || "", to: club.to || "", card: club.card || "" }, insurance: !!r.insurance, est, wx });
  }
  return { at: Date.now(), races: out };
}

// ==================================================================== 🏡 ANNUNCI IMMOBILIARI
// Immobiliare.it non permette di leggere gli annunci in automatico: link pronti, ordinati dai più recenti.
export function homesApi() {
  const zones = [
    ["Borgo Venezia", "37131"], ["San Michele Extra", "37132"], ["Borgo Trieste", "37131"], ["Borgo Santa Croce", "37132"],
  ];
  const q = (z) => encodeURIComponent(z + " Verona");
  return {
    zones: zones.map(([z, cap]) => ({ zone: z, cap,
      immobiliare: `https://www.immobiliare.it/vendita-case/verona/?criterio=dataModifica&ordine=desc&q=${q(z)}`,
      idealista: `https://www.idealista.it/vendita-case/verona-verona/?ordine=pubblicazione-desc&q=${q(z)}`,
      casa: `https://www.casa.it/vendita/residenziale/verona/?sortType=date_desc&q=${q(z)}` })),
  };
}
