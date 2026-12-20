// 🧊 Grandine sopra casa (zona 37132): niente garage, le auto stanno fuori.
// Modelli ad alta risoluzione (ICON-D2 2 km, DWD) + modello standard, sulla casa e 4 punti intorno (~8 km): temporali e grandine
// arrivano spesso dai lati. Livelli: 🔴 prevista · 🟠 possibile · 🟡 temporali forti.
// La grandine vera nasce solo dai temporali con tanta energia (CAPE) e aria calda: qui quasi sempre da maggio a
// settembre. Il codice "grandine" del modello da solo non basta (d'inverno lo dà anche con CAPE 0 = falso allarme).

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
      const r = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${lats}&longitude=${lons}&hourly=weather_code,cape,lifted_index,precipitation,wind_gusts_10m,temperature_2m&models=${model}&forecast_hours=48&timezone=Europe%2FRome`, { cf: { cacheTtl: 900 } });
      if (!r.ok) continue;
      let j = await r.json();
      if (!Array.isArray(j)) j = [j];
      j.forEach((pt, pi) => {
        const H = pt.hourly || {};
        (H.time || []).forEach((t, i) => {
          const code = H.weather_code[i], cape = (H.cape || [])[i] || 0, li = (H.lifted_index || [])[i], mm = (H.precipitation || [])[i] || 0, gust = (H.wind_gusts_10m || [])[i] || 0, temp = (H.temperature_2m || [])[i];
          const m = +t.slice(5, 7), warm = m >= 5 && m <= 9, mid = m === 4 || m === 10;
          // soglie per stagione: d'estate basta meno energia, d'inverno ne serve tantissima (in pratica mai)
          const capeHail = warm ? 400 : mid ? 800 : 1500, capeBig = warm ? 2000 : 2500, tMin = warm ? 14 : 16;
          const hot = temp == null || temp >= tMin;
          let lv = "none";
          if (hot && (code === 96 || code === 99) && cape >= capeHail) lv = pi === 0 ? "red" : "orange"; // grandine prevista con energia vera
          else if (hot && code >= 95 && (cape >= capeBig || (warm && cape >= 1200 && li != null && li <= -4))) lv = "orange";
          else if (hot && code >= 95 && cape >= 500 && (cape >= 800 || mm >= 5 || gust >= 60)) lv = "yellow";
          const cur = hours[t];
          if (!cur || LV[lv] > LV[cur.lv]) hours[t] = { t, lv, cape: Math.round(cape), temp: temp == null ? null : Math.round(temp), mm: +mm.toFixed(1), gust: Math.round(gust), model, near: pi === 0 ? "casa" : "zona" };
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

/** Messaggi a Cri e Giulia:
 *  - appena il rischio (🟠/🔴) compare: subito (di notte aspetta le 7, salvo che sia imminente);
 *  - quando è imminente (entro 3 ore) o in corso: un aggiornamento ogni 20 minuti, a qualsiasi ora;
 *  - quando il rischio sparisce: "✅ cessato allarme". */
export async function hailAlerts(env, T) {
  const H = await hailNow(env);
  const st = (await env.KV.get("hail_alert", "json").catch(() => null)) || {};
  const both = async (msg, urgent) => {
    await (urgent && T.urgent ? T.urgent : T.send)(env, msg);
    const g = urgent && T.urgentG ? T.urgentG : T.sendG;
    if (g) await g(env, msg).catch(() => {});
  };
  if (LV[H.level] < 2) {
    if (st.active) {
      await env.KV.put("hail_alert", JSON.stringify({ active: false, at: Date.now() }), { expirationTtl: 7 * 86400 });
      await both("✅🧊 <b>Grandine: cessato allarme</b>\nI modelli non la vedono più sopra casa nelle prossime 48 ore. Se il cielo è ancora nero, aspetta che passi prima di togliere il telo.", false);
    }
    return;
  }
  const hoursTo = H.first ? (Date.parse(H.first + ":00Z") - Date.parse(romeNow().key + ":00Z")) / 3600e3 : 99;
  const imminent = hoursTo <= 3;
  const head = H.level === "red" ? "🟥🧊 <b>GRANDINE PREVISTA SU CASA</b>" : "🟧🧊 <b>Possibile grandine in zona</b>";
  const eta = hoursTo <= 0 ? "⚠️ <b>ADESSO</b>" : hoursTo <= 1 ? "⚠️ <b>entro un'ora</b>" : imminent ? `⏳ tra circa <b>${Math.round(hoursTo)} ore</b>` : "";
  const msg = `${head}\n📍 casa (37132) · ${H.when}${eta ? "\n" + eta : ""}\n\n${H.tips.join("\n")}\n\n<i>Modelli ad alta risoluzione (DWD ICON-D2 e altri), aggiornati ogni 20 minuti. Guarda anche il radar.</i>`;
  const now = Date.now();
  const sig = H.level + "|" + (H.first || "");
  if (!st.active || st.sig !== sig) {
    // nuovo allarme (o cambiato): subito
    await env.KV.put("hail_alert", JSON.stringify({ active: true, sig, last: now }), { expirationTtl: 7 * 86400 });
    await both(msg, imminent || H.level === "red" && hoursTo <= 8);
    return;
  }
  if (imminent && now - (st.last || 0) >= 19 * 60000) {
    await env.KV.put("hail_alert", JSON.stringify({ ...st, last: now }), { expirationTtl: 7 * 86400 });
    await both("🔁 " + msg, true);
  }
}
