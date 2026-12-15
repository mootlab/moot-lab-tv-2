import { hailAlerts } from "./hail.js";
// Avvisi URGENTI su Telegram (solo questi, niente notizie né calcio):
//  - terremoti forti vicino a Verona (INGV)
//  - allerte meteo gravi in Veneto (arancione/rossa, Meteoalarm)
//  - grandine prevista sulle zone di casa (CAP 37131 e 37132), da aprile a ottobre
//  - controlli di sicurezza dei siti che peggiorano (dalla sezione Cyber)
// Ogni avviso parte una volta sola (chiave "sent:" nel KV).

import { romeParts } from "./city.js";

const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
const VR = { lat: 45.4384, lon: 10.9916 }; // centro di Verona
// centro approssimativo dei due CAP (zone, non indirizzi)
const ZONES = [
  { cap: "37132", name: "zona 37132", lat: 45.428, lon: 11.053 },
  { cap: "37131", name: "zona 37131 (dai tuoi)", lat: 45.446, lon: 11.018 },
];

async function once(env, key, ttlH, fn) {
  if (await env.KV.get("sent:" + key)) return false;
  await env.KV.put("sent:" + key, "1", { expirationTtl: ttlH * 3600 });
  await fn();
  return true;
}

function km(a, b, c, d) {
  const R = 6371, r = Math.PI / 180;
  const x = Math.sin((c - a) * r / 2) ** 2 + Math.cos(a * r) * Math.cos(c * r) * Math.sin((d - b) * r / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(x));
}

const STRENGTH = (m) => m < 3 ? "lieve, di solito non si sente" : m < 4 ? "leggero: avvertito da chi è vicino, nessun danno" : m < 5 ? "moderato: avvertito da molti, possono cadere oggetti" : m < 6 ? "forte: possibili danni agli edifici vicino all'epicentro" : "molto forte: possibili danni gravi";
const PLACES = [{ name: "Verona", ...VR }, { name: "Villa Basilica (LU)", lat: 43.927, lon: 10.661 }];
const HOME = { lat: 45.428, lon: 11.053 }; // Verona 37132 (San Michele Extra)
// Giulia: solo terremoti FORTI (quelli che si sentono bene o fanno danni), a qualsiasi ora
const strongForGiulia = (m, d) => (m >= 4 && d <= 50) || (m >= 5 && d <= 150) || (m >= 6 && d <= 300);
/** Terremoto "forte per noi" vicino a Verona o a Villa Basilica: M≥3 entro 30 km, M≥4 entro 100 km, M≥5.5 entro 300 km. Avviso Cri e Giulia. */
async function quakes(env, send, sendG) {
  const st = new Date(Date.now() - 3 * 3600000).toISOString().slice(0, 19);
  for (const P of PLACES) {
    const r = await fetch(`https://webservices.ingv.it/fdsnws/event/1/query?lat=${P.lat}&lon=${P.lon}&maxradiuskm=300&starttime=${st}&minmag=3.0&format=geojson&orderby=time&limit=20`);
    if (!r.ok) continue;
    const j = await r.json().catch(() => ({}));
    for (const f of j.features || []) {
      const p = f.properties || {}, [lon, lat, depth] = f.geometry?.coordinates || [];
      const m = +p.mag, d = P.name === "Verona" ? Math.min(km(P.lat, P.lon, lat, lon), km(HOME.lat, HOME.lon, lat, lon)) : km(P.lat, P.lon, lat, lon);
      if (!((m >= 3 && d <= 30) || (m >= 4 && d <= 100) || (m >= 5.5 && d <= 300))) continue;
      const t = new Date(p.time).toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit", timeZone: "Europe/Rome" });
      const felt = m >= 4 && d <= 60 ? `\nProbabilmente avvertito bene a ${P.name.replace(/ \(.*/, "")}.` : m >= 3 ? "\nPotrebbe essere stato avvertito." : "";
      const msg = `🌍 <b>Terremoto M ${m.toFixed(1)}</b> alle ${t}\n${h(p.place || "")}\n<b>${Math.round(d)} km da ${P.name}</b> · profondità ${Math.round(depth || 0)} km\nIntensità: <b>${STRENGTH(m)}</b>${felt}\nhttps://terremoti.ingv.it/event/${h(p.eventId || "")}`;
      // i terremoti passano anche di notte (urgente)
      await once(env, "q:" + (p.eventId || f.id), 72, async () => { await (URG.send || send)(env, msg); if ((URG.sendG || sendG) && strongForGiulia(m, d)) await (URG.sendG || sendG)(env, msg); });
    }
  }
}

// invii urgenti (anche di notte): impostati da urgentAlerts
const URG = {};
const FLOOD = /alluvion|allagament|idraul|idrogeol|flood/i;
/** Allerte meteo arancioni e rosse in Veneto e (solo alluvioni) in Toscana per Villa Basilica.
 *  Alluvioni: urgenti anche di notte, a Cri e Giulia. Le altre allerte di notte aspettano le 7. */
async function weather(env, send, meteo, meteoT, sendG) {
  const regions = [["Veneto", meteo, false], ["Toscana (Villa Basilica)", meteoT, true]];
  for (const [name, fn, onlyFlood] of regions) {
    if (!fn) continue;
    const a = await fn().catch(() => null);
    for (const it of (a && a.items) || []) {
      if (it.level !== "orange" && it.level !== "red") continue;
      const flood = FLOOD.test(it.event);
      if (onlyFlood && !flood) continue;
      const msg = `${it.level === "red" ? "🟥" : "🟧"} <b>${h(it.event)}</b> — ${name}\n${h(it.when)}\n<i>Controlla l'allerta ufficiale della Protezione Civile${name.startsWith("Toscana") ? " della Toscana" : " del Veneto"}.</i>`;
      await once(env, "wx:" + name + ":" + it.event + ":" + (it.onset || ""), 72, async () => {
        // Giulia, a qualsiasi ora: alluvioni (arancio e rosso) e qualunque allerta ROSSA (evento grave)
        if (flood || it.level === "red") { await (URG.send || send)(env, msg); if (URG.sendG || sendG) await (URG.sendG || sendG)(env, msg); }
        else await send(env, msg);
      });
    }
  }
}

/** Grandine prevista (codici meteo 96/99) o temporali molto forti (95 con CAPE alto) sulle due zone. */
async function hail(env, send) {
  const p = romeParts();
  if (p.m < 4 || p.m > 10) return;
  const found = [];
  for (const z of ZONES) {
    const r = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${z.lat}&longitude=${z.lon}&hourly=weather_code,cape,precipitation&timezone=Europe%2FRome&forecast_hours=24`, { cf: { cacheTtl: 900 } });
    if (!r.ok) continue;
    const j = await r.json().catch(() => ({}));
    const H = j.hourly || {};
    for (let i = 0; i < (H.time || []).length; i++) {
      const code = H.weather_code[i], cape = H.cape ? H.cape[i] : 0;
      const sure = code === 96 || code === 99;
      const maybe = code === 95 && cape >= 2000;
      if (sure || maybe) found.push({ z, t: H.time[i], sure, cape });
    }
  }
  if (!found.length) return;
  const sure = found.some((x) => x.sure);
  const first = found.reduce((a, b) => (a.t < b.t ? a : b));
  const day = first.t.slice(0, 10);
  const zones = [...new Set(found.map((x) => x.z.name))].join(" e ");
  const hours = [...new Set(found.map((x) => x.t.slice(11, 13)))].sort();
  const when = (day === p.iso ? "oggi" : "domani") + ` tra le ${hours[0]} e le ${String(+hours[hours.length - 1] + 1).padStart(2, "0")}`;
  // un avviso al giorno; se da "possibile" diventa "prevista" ne parte un secondo
  await once(env, "hail:" + day + ":" + (sure ? "s" : "m"), 36, () => send(env,
    `${sure ? "🧊⚠️ <b>Grandine prevista</b>" : "⛈ <b>Temporali molto forti, possibile grandine</b>"}\n${zones}: ${when}\n🚗 <b>Copri la macchina</b> o mettila al coperto (garage, parcheggio coperto).`));
}

/** Un controllo di sicurezza che prima era verde e ora è rosso. */
async function cyber(env, send) {
  const c = await env.KV.get("cyber_ext", "json");
  if (!c || !c.sites) return;
  const prev = (await env.KV.get("cyber_seen", "json")) || null;
  const now = {};
  for (const s of c.sites) for (const x of s.checks || []) now[s.host + "|" + x.what] = s.blocked && x.what !== "Certificato SSL" && prev && prev[s.host + "|" + x.what] ? prev[s.host + "|" + x.what] : { ok: x.ok, info: x.info };
  if (prev) {
    const worse = Object.entries(now).filter(([k, v]) => !v.ok && prev[k] && prev[k].ok);
    // se quasi tutto un sito "peggiora" insieme è il controllo bloccato, non il sito: in quel caso aspetto la conferma del giro dopo
    const byHost = {};
    for (const [k] of worse) byHost[k.split("|")[0]] = (byHost[k.split("|")[0]] || 0) + 1;
    const pending = (await env.KV.get("cyber_pending", "json")) || {};
    const real = worse.filter(([k]) => byHost[k.split("|")[0]] < 3 || (pending[k] && pending[k] !== c.at));
    await env.KV.put("cyber_pending", JSON.stringify(Object.fromEntries(worse.filter(([k]) => !real.some(([r]) => r === k)).map(([k]) => [k, pending[k] || c.at]))));
    if (real.length) await once(env, "cy:" + c.at, 72, () => send(env, "🛡 <b>Sicurezza dei siti: qualcosa è peggiorato</b>\n" +
      real.map(([k, v]) => `• <b>${h(k.split("|")[0])}</b>: ${h(k.split("|")[1])} — ${h(v.info)}`).join("\n") + "\n\n👉 Confermato da due controlli di fila. Dettagli: 🛡 Cyber sul pannello."));
    if (real.length < worse.length) {
      // non segno come visti i peggioramenti in attesa di conferma, così il giro dopo li riconfronta
      for (const [k] of worse) if (!real.some(([r]) => r === k)) now[k] = prev[k];
    }
  }
  await env.KV.put("cyber_seen", JSON.stringify(now));
}

/** Dal cron ogni 5 minuti. */
export async function urgentAlerts(env, send, deps = {}) {
  URG.send = deps.urgent; URG.sendG = deps.urgentG;
  for (const [name, fn] of [["terremoti", () => quakes(env, send, deps.giulia)], ["meteo", () => weather(env, send, deps.meteo, deps.meteoT, deps.giulia)], ["grandine", () => hailAlerts(env, { send, urgent: URG.send, sendG: deps.giulia, urgentG: URG.sendG })], ["cyber", () => cyber(env, send)]]) {
    await fn().catch((e) => console.log("urgenti " + name, e));
  }
}
