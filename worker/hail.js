// 🧊 Grandine sopra casa (zona 37132): niente garage, le auto stanno fuori.
// Modelli ad alta risoluzione (ICON-D2 2 km, DWD) + modello standard, sulla casa e 4 punti intorno (~8 km): temporali e grandine
// arrivano spesso dai lati. Livelli: 🔴 prevista · 🟠 possibile · 🟡 temporali forti.

const HOME = { lat: 45.428, lon: 11.053 };
const RING = [[0, 0], [0.072, 0], [-0.072, 0], [0, 0.1], [0, -0.1]]; // ~8 km a nord, sud, est, ovest
const LV = { red: 3, orange: 2, yellow: 1, none: 0 };

function romeNow() {
  const s = new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" });
  return { iso: s.slice(0, 10), hh: +s.slice(11, 13), key: s.slice(0, 13).replace(" ", "T") };
}

/** Rischio per ogni ora delle prossime 48: dal modello peggiore tra i punti vicini. */
export async function hailForecast() {
  const lats = RING.map(([a]) => (HOME.lat + a).toFixed(3)).join(","), lons = RING.map(([, b]) => (HOME.lon + b).toFixed(3)).join(",");
  const hours = {};
  for (const model of ["icon_d2", "best_match"]) {
    try {
      const r = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${lats}&longitude=${lons}&hourly=weather_code,cape,lifted_index,precipitation,wind_gusts_10m&models=${model}&forecast_hours=48&timezone=Europe%2FRome`, { cf: { cacheTtl: 900 } });
      if (!r.ok) continue;
      let j = await r.json();
      if (!Array.isArray(j)) j = [j];
      j.forEach((pt, pi) => {
        const H = pt.hourly || {};
        (H.time || []).forEach((t, i) => {
          const code = H.weather_code[i], cape = (H.cape || [])[i] || 0, li = (H.lifted_index || [])[i], mm = (H.precipitation || [])[i] || 0, gust = (H.wind_gusts_10m || [])[i] || 0;
          let lv = "none";
          if (code === 96 || code === 99) lv = pi === 0 ? "red" : "orange"; // grandine prevista: sulla casa rossa, intorno arancione
          else if (code === 95 && (cape >= 2000 || (cape >= 1200 && li != null && li <= -4))) lv = "orange";
          else if (code === 95 && (cape >= 800 || mm >= 5 || gust >= 60)) lv = "yellow";
          const cur = hours[t];
          if (!cur || LV[lv] > LV[cur.lv]) hours[t] = { t, lv, cape: Math.round(cape), mm: +mm.toFixed(1), gust: Math.round(gust), model, near: pi === 0 ? "casa" : "zona" };
        });
      });
    } catch (e) { /* modello non disponibile */ }
  }
  return Object.values(hours).sort((a, b) => a.t.localeCompare(b.t));
}

const TIPS = [
  "🚗 Copri la Fiesta e la Mitsubishi col telo antigrandine (fissalo bene: col temporale arriva vento forte)",
  "🫧 Vetri e tettuccio: pluriball o parasole sotto il telo, o coperte vecchie",
  "🅿️ Se puoi, porta un'auto al coperto (parcheggio multipiano o centro commerciale)",
  "🛵 Il Beverly: sotto una tettoia o coperto",
];

/** Lo stato attuale per Home TV/PC e per i messaggi. */
export async function hailNow(env, force = false) {
  const c = await env.KV.get("hail_now", "json").catch(() => null);
  if (c && !force && Date.now() - c.at < 20 * 60000) return c;
  const H = await hailForecast();
  const risky = H.filter((x) => LV[x.lv] >= 1);
  const worst = risky.reduce((m, x) => (LV[x.lv] > LV[m] ? x.lv : m), "none");
  const first = risky.find((x) => x.lv === worst) || risky[0] || null;
  const span = risky.filter((x) => x.lv === worst);
  const hh = (t) => t.slice(11, 13);
  const dayTxt = (t) => { const n = romeNow(), d = t.slice(0, 10); const tom = new Date(Date.parse(n.iso + "T12:00:00Z") + 864e5).toISOString().slice(0, 10); return d === n.iso ? "oggi" : d === tom ? "domani" : d.slice(8, 10) + "/" + d.slice(5, 7); };
  const when = first ? `${dayTxt(first.t)} tra le ${hh(span[0].t)} e le ${String(+hh(span[span.length - 1].t) + 1).padStart(2, "0")}` : "";
  const title = worst === "red" ? "🧊 GRANDINE PREVISTA su casa" : worst === "orange" ? "🧊 Possibile grandine in zona" : worst === "yellow" ? "⛈ Temporali forti in zona" : "";
  const out = { at: Date.now(), level: worst, title, when, first: first ? first.t : null, hours: risky.slice(0, 24), tips: LV[worst] >= 2 ? TIPS : [], text: worst === "none" ? "" : `${title}: ${when}` };
  await env.KV.put("hail_now", JSON.stringify(out), { expirationTtl: 6 * 3600 });
  return out;
}

/** Messaggi: uno per livello e giorno; il rosso imminente passa anche di notte. */
export async function hailAlerts(env, send, urgent) {
  const H = await hailNow(env);
  if (LV[H.level] < 2) return;
  const day = (H.first || "").slice(0, 10);
  const k = "hail_sent:" + day + ":" + H.level;
  if (await env.KV.get(k)) return;
  await env.KV.put(k, "1", { expirationTtl: 2 * 86400 });
  // ore che mancano, contate sull'ora italiana (vale con l'ora legale e senza)
  const soon = H.first && (Date.parse(H.first + ":00Z") - Date.parse(romeNow().key + ":00Z")) < 8 * 3600e3;
  const msg = `${H.level === "red" ? "🟥🧊 <b>GRANDINE PREVISTA SU CASA</b>" : "🟧🧊 <b>Possibile grandine in zona</b>"}\n📍 casa (37132) · ${H.when}\n\n${H.tips.join("\n")}\n\n<i>Fonte: modelli meteo ad alta risoluzione (DWD ICON-D2 e altri). Controlla anche il radar prima di uscire.</i>`;
  await ((H.level === "red" && soon && urgent) ? urgent : send)(env, msg);
}
