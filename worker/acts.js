// 📋 Le ultime 2 attività Garmin, complete, in testo da copiare e incollare (coach Claude o ChatGPT).
// I dati arrivano da GitHub (scripts/garmin.py → garmin_acts_ext / garmin2_acts_ext), solo nel database privato.

import { wxLine } from "./actwx.js";
const p2 = (n) => String(n).padStart(2, "0");
export function dur(s) {
  if (s == null || isNaN(s)) return "";
  s = Math.round(s);
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60;
  return h ? `${h}:${p2(m)}:${p2(x)}` : `${m}:${p2(x)}`;
}
export const pace = (ms) => (ms > 0.3 ? dur(1000 / ms) + "/km" : "");
const kmh = (ms) => (ms > 0 ? (ms * 3.6).toFixed(1).replace(".", ",") + " km/h" : "");
const n1 = (v, d = 1) => (v == null || isNaN(v) ? "" : (+v).toFixed(d).replace(".", ","));
const int = (v) => (v == null || isNaN(v) ? "" : Math.round(v).toLocaleString("it-IT"));

// etichette in italiano per i campi del riepilogo Garmin (summaryDTO); quelli non elencati finiscono in "Altri dati"
const F = [
  ["Generale", [
    ["distance", "Distanza", (v) => n1(v / 1000, 2) + " km"],
    ["duration", "Tempo totale", dur], ["movingDuration", "Tempo in movimento", dur], ["elapsedDuration", "Tempo trascorso (con pause)", dur],
    ["calories", "Calorie attive", (v) => int(v) + " kcal"], ["bmrCalories", "Calorie a riposo (BMR)", (v) => int(v) + " kcal"],
    ["steps", "Passi", int], ["waterEstimated", "Sudorazione stimata", (v) => int(v) + " ml"],
  ]],
  ["Ritmo e velocità", [
    ["averageSpeed", "Passo medio", (v) => pace(v) + " (" + kmh(v) + ")"], ["averageMovingSpeed", "Passo medio in movimento", (v) => pace(v) + " (" + kmh(v) + ")"],
    ["maxSpeed", "Passo migliore", (v) => pace(v) + " (" + kmh(v) + ")"], ["avgGradeAdjustedSpeed", "Passo regolato sulla pendenza (GAP)", pace],
  ]],
  ["Frequenza cardiaca", [
    ["averageHR", "FC media", (v) => int(v) + " bpm"], ["maxHR", "FC massima", (v) => int(v) + " bpm"], ["minHR", "FC minima", (v) => int(v) + " bpm"],
    ["recoveryHeartRate", "FC di recupero", (v) => int(v) + " bpm"],
  ]],
  ["Dinamiche di corsa", [
    ["averageRunCadence", "Cadenza media", (v) => int(v) + " passi/min"], ["maxRunCadence", "Cadenza massima", (v) => int(v) + " passi/min"],
    ["strideLength", "Lunghezza del passo", (v) => n1(v / 100, 2) + " m"], ["verticalOscillation", "Oscillazione verticale", (v) => n1(v) + " cm"],
    ["verticalRatio", "Rapporto verticale", (v) => n1(v) + " %"], ["groundContactTime", "Tempo di contatto col suolo", (v) => int(v) + " ms"],
    ["groundContactBalanceLeft", "Bilanciamento contatto (sinistro)", (v) => n1(v) + " %"],
    ["averagePower", "Potenza media", (v) => int(v) + " W"], ["maxPower", "Potenza massima", (v) => int(v) + " W"], ["normalizedPower", "Potenza normalizzata", (v) => int(v) + " W"],
  ]],
  ["Altimetria", [
    ["elevationGain", "Dislivello positivo", (v) => int(v) + " m"], ["elevationLoss", "Dislivello negativo", (v) => int(v) + " m"],
    ["maxElevation", "Quota massima", (v) => int(v) + " m"], ["minElevation", "Quota minima", (v) => int(v) + " m"], ["avgElevation", "Quota media", (v) => int(v) + " m"],
  ]],
  ["Effetto allenante e recupero", [
    ["trainingEffect", "Effetto allenante aerobico", (v) => n1(v)], ["anaerobicTrainingEffect", "Effetto allenante anaerobico", (v) => n1(v)],
    ["activityTrainingLoad", "Carico di allenamento", int], ["trainingEffectLabel", "Beneficio principale", (v) => ({ RECOVERY: "recupero", BASE: "base aerobica", TEMPO: "tempo", LACTATE_THRESHOLD: "soglia del lattato", VO2MAX: "VO2max", ANAEROBIC_CAPACITY: "capacità anaerobica", SPRINT: "sprint" }[v] || String(v).toLowerCase())],
    ["moderateIntensityMinutes", "Minuti di intensità moderata", int], ["vigorousIntensityMinutes", "Minuti di intensità alta", int],
    ["differenceBodyBattery", "Body Battery consumata", int], ["avgRespirationRate", "Respirazione media", (v) => n1(v) + " resp/min"],
    ["beginPotentialStamina", "Stamina iniziale", int], ["endPotentialStamina", "Stamina finale", int], ["minAvailableStamina", "Stamina minima", int],
  ]],
  ["Temperatura (sensore orologio)", [
    ["averageTemperature", "Temperatura media", (v) => n1(v) + " °C"], ["maxTemperature", "Temperatura massima", (v) => n1(v) + " °C"], ["minTemperature", "Temperatura minima", (v) => n1(v) + " °C"],
  ]],
];
const KNOWN = new Set(F.flatMap(([, l]) => l.map((x) => x[0])).concat(["startLatitude", "startLongitude", "endLatitude", "endLongitude", "startTimeLocal", "startTimeGMT", "activityId", "avgElevation"]));

const TYPES = { running: "Corsa", trail_running: "Trail running", treadmill_running: "Corsa su tapis roulant", track_running: "Corsa in pista", cycling: "Bici", road_biking: "Bici da strada", gravel_cycling: "Gravel", mountain_biking: "MTB", indoor_cycling: "Bici indoor", walking: "Camminata", hiking: "Escursione", strength_training: "Forza", lap_swimming: "Nuoto in piscina", open_water_swimming: "Nuoto in acque libere", yoga: "Yoga", breathwork: "Respirazione", fitness_equipment: "Palestra", cardio: "Cardio" };

/** Tabella chilometro per chilometro e campioni ogni 30" dalle serie dei grafici. */
function fromSeries(S) {
  if (!S || !S.dist || !S.t) return { km: [], samples: [] };
  const N = S.dist.length, cad = S.cad2 || (S.cad ? S.cad.map((v) => (v == null ? null : v * (v < 120 ? 2 : 1))) : null);
  const avg = (arr, a, b) => { if (!arr) return null; let s = 0, c = 0; for (let i = a; i <= b; i++) if (arr[i] != null) { s += arr[i]; c++; } return c ? s / c : null; };
  const km = [];
  let start = 0, next = 1000;
  for (let i = 1; i < N; i++) {
    const d = S.dist[i];
    if (d == null) continue;
    if (d >= next || i === N - 1) {
      const dd = d - (S.dist[start] || 0), tt = S.t[i] - S.t[start];
      if (dd > 150 && tt > 0) km.push({ k: d >= next ? Math.round(next / 1000) : +(d / 1000).toFixed(2), time: tt, pace: tt / (dd / 1000), hr: avg(S.hr, start, i), cad: avg(cad, start, i), alt: S.alt ? S.alt[i] : null, up: S.alt ? Math.max(0, (S.alt[i] || 0) - (S.alt[start] || 0)) : null, vo: avg(S.vo, start, i), gct: avg(S.gct, start, i), pow: avg(S.pow, start, i) });
      start = i; next += 1000;
    }
  }
  const samples = [];
  let lastT = -999;
  for (let i = 0; i < N; i++) {
    const t = S.t[i];
    if (t == null || t - lastT < 30) continue;
    lastT = t;
    samples.push({ t, d: S.dist[i], hr: S.hr && S.hr[i], sp: S.speed && S.speed[i], alt: S.alt && S.alt[i], cad: cad && cad[i], vo: S.vo && S.vo[i], gct: S.gct && S.gct[i], pow: S.pow && S.pow[i], sta: S.sta && S.sta[i], pot: S.pot && S.pot[i], pc: S.pc && S.pc[i], bal: S.bal && S.bal[i] });
  }
  return { km, samples };
}

const STATUS = { PRODUCTIVE: "produttivo", MAINTAINING: "mantenimento", PEAKING: "picco di forma", RECOVERY: "recupero", UNPRODUCTIVE: "improduttivo", DETRAINING: "in calo di forma", OVERREACHING: "sovraccarico", STRAINED: "affaticato", NO_STATUS: "nessuno stato", PAUSED: "in pausa" };
const LEV = { PRIME: "ottima", HIGH: "alta", MODERATE: "moderata", LOW: "bassa", POOR: "scarsa" }, HRVS = { BALANCED: "equilibrata", UNBALANCED: "squilibrata", LOW: "bassa", POOR: "scarsa", NONE: "ancora senza stato" };
/** 🧍 I dati dell'atleta prima dell'allenamento; quelli che mancano sono scritti come "non disponibile", così il coach lo sa. */
function beforeText(a, { days = [], weights = null, vo2 = null } = {}) {
  const d = String(a.start || "").slice(0, 10), D = days.find((x) => x.date === d) || {}, B = a.before || {}, no = "non disponibile", bb = ((a.series || {}).bb || []).find((v) => v != null), it = (x) => x.slice(8, 10) + "/" + x.slice(5, 7);
  if (!d || (!Object.keys(D).length && !Object.keys(B).length)) return [];
  const st = B.status != null ? STATUS[String(B.status).replace(/_\d+$/, "")] || String(B.status).replace(/_\d+$/, "").toLowerCase().replace(/_/g, " ") : null, day = B.statusDay ? ` (al ${it(B.statusDay)}, prima di questa attività)` : "";
  const w = weights ? weights.filter((x) => x.date <= d && x.kg).slice(-1)[0] : null, wOld = w ? Math.round((Date.parse(d) - Date.parse(w.date)) / 864e5) : 0, v = B.vo2 || vo2;
  const out = ["", "## Atleta prima dell'allenamento",
    `- VO2max: ${v ? n1(v) + " ml/kg/min" + (B.vo2 ? "" : " (valore attuale)") : no}`,
    `- HRV: ${D.hrv ? "notte " + int(D.hrv) + " ms" : "notte " + no}${D.hrvWeek ? `, media settimanale ${int(D.hrvWeek)} ms` : ""}${D.hrvLow && D.hrvHigh ? `, fascia abituale ${int(D.hrvLow)}-${int(D.hrvHigh)} ms` : ""}${D.hrvStatus ? `, stato ${HRVS[D.hrvStatus] || String(D.hrvStatus).toLowerCase()}` : ""}`,
    `- Frequenza cardiaca a riposo: ${D.rhr ? int(D.rhr) + " bpm" : no}`,
    `- Training Readiness: ${B.ready != null ? `${int(B.ready)}/100${B.readyLevel ? ", " + (LEV[B.readyLevel] || String(B.readyLevel).toLowerCase()) : ""}${B.readyAt ? ` (letta alle ${B.readyAt})` : ""}` : no}`,
    `- Training Status: ${st ? st + day : no}`,
    `- Carico: ${B.acute != null ? "acuto " + int(B.acute) : "acuto " + no}, ${B.chronic != null ? "cronico " + int(B.chronic) : "cronico " + no}${B.acwr != null ? ", rapporto " + n1(B.acwr) : ""}${B.acute != null ? day : ""}`,
    ...(B.recMin ? [`- Recupero ancora da smaltire: ${Math.round(B.recMin / 60)} ore`] : []),
    `- Body Battery: ${bb != null ? "alla partenza " + int(bb) : "alla partenza " + no}${D.bbHigh ? `, massimo del giorno ${int(D.bbHigh)}` : ""}`,
    `- Sonno: ${D.sleepSec ? `${Math.floor(D.sleepSec / 3600)}h${p2(Math.round((D.sleepSec % 3600) / 60))}${D.sleepScore ? `, punteggio ${int(D.sleepScore)}/100` : ""} (profondo ${Math.round((D.deep || 0) / 60)} min, REM ${Math.round((D.rem || 0) / 60)} min, sveglio ${Math.round((D.awake || 0) / 60)} min)${D.bed && D.wake ? `, dalle ${D.bed} alle ${D.wake}` : ""}` : no}`];
  if (weights) out.push(`- Peso corporeo: ${w ? `${n1(w.kg)} kg${wOld > 1 ? ` (pesata del ${it(w.date)}/${w.date.slice(0, 4)}, ${wOld} giorni prima)` : ""}` : no}`);
  return out;
}

/** Il testo completo di un'attività, pronto da incollare. */
export function activityText(a, who = "Cri", ctx = {}) {
  const S = a.summary || {}, L = [];
  const type = TYPES[a.type] || a.type || "Attività";
  const when = (a.start || "").replace("T", " ").slice(0, 16);
  L.push(`ATTIVITÀ GARMIN — ${a.name || type}`);
  L.push(`Atleta: ${who} · Tipo: ${type} · Data e ora: ${when.slice(8, 10)}/${when.slice(5, 7)}/${when.slice(0, 4)} ${when.slice(11)}`);
  const lat = S.startLatitude || (a.meta || {}).startLatitude, lon = S.startLongitude || (a.meta || {}).startLongitude;
  if (a.location || lat) L.push(`Luogo: ${a.location || ""}${lat ? ` (partenza ${(+lat).toFixed(5)}, ${(+lon).toFixed(5)} · https://www.google.com/maps?q=${(+lat).toFixed(5)},${(+lon).toFixed(5)})` : ""}`);
  const w = a.weather || {};
  // il percorso: link a Google Maps con 9 punti lungo il tracciato
  const SS = a.series || {};
  if (SS.lat && SS.lon) {
    const pts = SS.lat.map((la, i) => [la, SS.lon[i]]).filter(([la, lo]) => la != null && lo != null);
    if (pts.length > 10) {
      const pick = Array.from({ length: 9 }, (_, i) => pts[Math.round((i * (pts.length - 1)) / 8)]);
      L.push(`Percorso su Google Maps: https://www.google.com/maps/dir/${pick.map(([la, lo]) => la.toFixed(5) + "," + lo.toFixed(5)).join("/")}/data=!4m2!4m1!3e2`);
    }
  }
  // Garmin dà il meteo dell'attività in °F e mph: converto
  const fc = (f) => Math.round(((f - 32) * 5) / 9);
  const WD = { fair: "sereno", clear: "sereno", sunny: "sole", "mostly sunny": "quasi sereno", "partly cloudy": "poco nuvoloso", "mostly cloudy": "molto nuvoloso", cloudy: "nuvoloso", overcast: "coperto", rain: "pioggia", "light rain": "pioggia debole", "heavy rain": "pioggia forte", showers: "rovesci", drizzle: "pioviggine", fog: "nebbia", haze: "foschia", mist: "foschia", snow: "neve", "light snow": "neve debole", thunderstorm: "temporale", windy: "ventoso" };
  if (w.desc) w.desc = WD[String(w.desc).toLowerCase()] || w.desc;
  if (Object.keys(w).length) L.push(`Meteo alla partenza: ${[w.desc, w.temp != null ? fc(w.temp) + " °C" : "", w.feels != null ? "percepiti " + fc(w.feels) + " °C" : "", w.hum != null ? "umidità " + w.hum + "%" : "", w.wind != null ? "vento " + Math.round(w.wind * 1.609) + " km/h" + (w.windDir ? " da " + w.windDir : "") : ""].filter(Boolean).join(" · ")}`);
  if (ctx.wx) L.push(`Meteo nel punto e nell'ora dell'attività (Open-Meteo): ${ctx.wx}`);
  L.push(...beforeText(a, ctx));
  for (const [title, list] of F) {
    const rows = list.filter(([k]) => S[k] != null && S[k] !== "").map(([k, lab, fmt]) => `- ${lab}: ${fmt(S[k])}`).filter((r) => !/: $/.test(r));
    if (rows.length) { L.push("", `## ${title}`, ...rows); }
  }
  if ((a.zones || []).length) {
    const tot = a.zones.reduce((s, z) => s + (z.sec || 0), 0) || 1;
    L.push("", "## Tempo nelle zone di frequenza cardiaca", ...a.zones.map((z) => `- Z${z.z} (da ${z.from} bpm): ${dur(z.sec)} (${Math.round(((z.sec || 0) / tot) * 100)}%)`));
  }
  if ((a.pzones || []).some((z) => z.sec)) {
    const sum = a.pzones.reduce((s, z) => s + (z.sec || 0), 0), tot = Math.max(sum, S.movingDuration || S.duration || 0) || 1, under = tot - sum;
    L.push("", "## Tempo nelle zone di potenza", ...(under > 5 ? [`- Sotto la Z1 (meno di ${int(a.pzones[0].from)} W): ${dur(under)} (${Math.round((under / tot) * 100)}%)`] : []), ...a.pzones.map((z) => `- Z${z.z} (da ${int(z.from)} W): ${dur(z.sec || 0)} (${Math.round(((z.sec || 0) / tot) * 100)}%)`));
  }
  {
    const PC = (SS.pc || []).filter((v) => v != null), BL = (SS.bal || []).filter((v) => v), sg = (v) => (v > 0 ? "+" : "") + Math.round(v), rec = (a.after || {}).recMin, bal = S.groundContactBalanceLeft || (BL.length ? BL.reduce((s, v) => s + v, 0) / BL.length : null);
    const run = /run|trail/i.test(a.type || "");
    if (run || PC.length || rec != null) L.push("", "## Condizione e recupero",
      PC.length ? `- Performance Condition: iniziale ${sg(PC[0])}, finale ${sg(PC[PC.length - 1])} (minimo ${sg(PC.reduce((x, y) => Math.min(x, y)))}, massimo ${sg(PC.reduce((x, y) => Math.max(x, y)))})` : "- Performance Condition: non disponibile per questa attività",
      rec != null ? `- Tempo di recupero consigliato da Garmin: ${rec > 0 ? Math.round(rec / 60) + " ore" : "nessuno, già recuperato"}` : "- Tempo di recupero consigliato da Garmin: non ancora arrivato",
      ...(run ? [bal ? `- Bilanciamento del contatto al suolo: ${n1(bal)}% sinistro / ${n1(100 - bal)}% destro` : "- Bilanciamento del contatto al suolo: non disponibile (serve una fascia o un sensore compatibile)"] : []));
  }
  if ((a.gear || []).length) L.push("", "## Attrezzatura", ...a.gear.map((g) => `- ${g.name}${g.model && g.model !== g.name ? " (" + g.model + ")" : ""}${g.totalKm ? ` · ${n1(g.totalKm)} km totali` : ""}${g.acts ? ` in ${g.acts} attività` : ""}${g.maxKm ? ` · limite impostato ${g.maxKm} km` : ""}`));
  const laps = a.laps || [];
  if (laps.length) {
    L.push("", "## Lap", "Lap | Distanza | Tempo | Passo | FC media | FC max | Cadenza | D+ | D- | Potenza | Contatto suolo | Oscill. vert. | Lungh. passo");
    laps.forEach((l, i) => L.push([i + 1, n1((l.distance || 0) / 1000, 2) + " km", dur(l.duration), pace(l.averageSpeed), int(l.averageHR), int(l.maxHR), int(l.averageRunCadence), int(l.elevationGain), int(l.elevationLoss), l.averagePower ? int(l.averagePower) + " W" : "", l.groundContactTime ? int(l.groundContactTime) + " ms" : "", l.verticalOscillation ? n1(l.verticalOscillation) + " cm" : "", l.strideLength ? n1(l.strideLength / 100, 2) + " m" : ""].join(" | ")));
  }
  const { km, samples } = fromSeries(a.series);
  if (km.length) {
    L.push("", "## Chilometro per chilometro (dai grafici)", "Km | Tempo | Passo | FC media | Cadenza | Quota | Salita | Oscill. vert. | Contatto suolo | Potenza");
    for (const x of km) L.push([String(x.k).replace(".", ","), dur(x.time), dur(x.pace) + "/km", int(x.hr), int(x.cad), int(x.alt) + " m", x.up != null ? "+" + int(x.up) + " m" : "", x.vo != null ? n1(x.vo) + " cm" : "", x.gct != null ? int(x.gct) + " ms" : "", x.pow != null ? int(x.pow) + " W" : ""].join(" | "));
  }
  if (samples.length) {
    L.push("", "## Grafici: un punto ogni 30 secondi", "Tempo | Km | FC | Passo | Quota | Cadenza | Oscill. vert. | Contatto suolo | Potenza | Stamina % | Stamina potenziale % | Perf. Condition");
    for (const x of samples) L.push([dur(x.t), x.d != null ? n1(x.d / 1000, 2) : "", int(x.hr), pace(x.sp), x.alt != null ? int(x.alt) : "", int(x.cad), x.vo != null ? n1(x.vo) : "", x.gct != null ? int(x.gct) : "", x.pow != null ? int(x.pow) : "", x.sta != null ? int(x.sta) : "", x.pot != null ? int(x.pot) : "", x.pc != null ? int(x.pc) : ""].join(" | "));
  }
  const other = Object.entries(S).filter(([k, v]) => !KNOWN.has(k) && typeof v !== "boolean" && !/id$|Id$|uuid|Pk$/i.test(k));
  if (other.length) L.push("", "## Altri dati Garmin (nomi originali)", ...other.map(([k, v]) => `- ${k}: ${typeof v === "number" ? +v.toFixed(3) : v}`));
  L.push("", "Fonte: Garmin Connect, esportato da MOOT LAB.");
  return L.join("\n");
}

/** Per i grafici di PC e TV: serie ridotte a ~200 punti (più leggere). */
function chartSeries(S) {
  if (!S || !S.dist) return null;
  const step = Math.max(1, Math.floor(S.dist.length / 200));
  const pick = (arr) => (arr ? arr.filter((_, i) => i % step === 0) : null);
  const sp = pick(S.speed);
  return { km: pick(S.dist).map((d) => (d == null ? null : +(d / 1000).toFixed(2))), hr: pick(S.hr), pace: sp ? sp.map((v) => (v > 0.5 ? +(1000 / v / 60).toFixed(2) : null)) : null, alt: pick(S.alt), cad: pick(S.cad2 || (S.cad ? S.cad.map((v) => (v == null ? null : v * (v < 120 ? 2 : 1))) : null)), vo: pick(S.vo), gct: pick(S.gct), pow: pick(S.pow) };
}

export async function actsApi(env, who = "cri") {
  const d = (await env.KV.get(who === "giulia" ? "garmin2_acts_ext" : "garmin_acts_ext", "json")) || {};
  // "di solito": media delle ultime 10 corse prima di questa, per dare un senso ai numeri
  const G = await env.KV.get(who === "giulia" ? "garmin2_ext" : "garmin_ext", "json"), A = (G && G.activities) || [];
  const WX = (await env.KV.get("act_weather", "json")) || {};
  const usual = (a) => { const v = A.filter((x) => x.type === a.type && x.id !== a.id && (x.start || "") < (a.start || "")).slice(-10); if (v.length < 3) return null; const m = (k, dec = 0) => { const q = v.map((x) => x[k]).filter(Boolean); return q.length >= 3 ? +(q.reduce((s, x) => s + x, 0) / q.length).toFixed(dec) : null; }; const sp = m("spd", 3); return { hr: m("hr"), cad: m("cad"), gct: m("gct"), vo: m("vo", 1), pow: m("pw"), pace: sp ? +(1000 / sp / 60).toFixed(2) : null, n: v.length }; };
  const list = (d.list || []).map((a) => {
    const S = a.summary || {};
    return {
      id: a.id, name: a.name, type: TYPES[a.type] || a.type, start: a.start, location: a.location || "",
      km: S.distance ? +(S.distance / 1000).toFixed(2) : null, time: dur(S.movingDuration || S.duration), pace: pace(S.averageMovingSpeed || S.averageSpeed),
      hr: S.averageHR || null, kcal: S.calories || null, up: S.elevationGain || null, laps: (a.laps || []).length,
      chart: chartSeries(a.series), usual: usual(a), text: activityText(a, who === "giulia" ? "Giulia" : "Cri", { days: (G && G.days) || [], weights: who === "giulia" ? null : (G && G.weights) || [], vo2: G && G.profile && G.profile.vo2, wx: wxLine(WX[a.id]) }),
    };
  });
  return { at: d.at || null, list };
}
