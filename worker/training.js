// 🎯 Allenamento "in crescita": ritmi calcolati dai dati veri (Garmin), piano verso la gara,
// consiglio del giorno (sonno, recupero, meteo, turni) e ricalcolo ogni domenica con le frecce.
// Configurazione in D1 (train_cfg), storico settimanale in train_hist. Niente dati personali nel codice.

const DEF = {
  race: { name: "Romeo & Giulietta Run · mezza maratona", date: "2027-02-14", km: 21.0975, target: "1:37:30" },
  goals: [
    { id: "10k", label: "10 km in 40:00", km: 10, sec: 2400 },
    { id: "half", label: "Mezza in 1h24 (4:00/km)", km: 21.0975, sec: 5063 },
  ],
  runs: 4,
  strengthFrom: "", // data del via del medico per la palestra (in D1)
  gym: "Virgin Active",
};

const romeISO = (d = new Date()) => d.toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10);
const addDays = (iso, n) => { const d = new Date(iso + "T12:00:00Z"); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
const dow = (iso) => new Date(iso + "T12:00:00Z").getUTCDay(); // 0 domenica
const days = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 864e5);

// ---------- formule di Jack Daniels (VDOT) ----------
const vo2At = (v) => -4.6 + 0.182258 * v + 0.000104 * v * v; // v in m/min
const pctMax = (t) => 0.8 + 0.1894393 * Math.exp(-0.012778 * t) + 0.2989558 * Math.exp(-0.1932605 * t); // t in minuti
export const vdotFrom = (meters, sec) => { const t = sec / 60, v = meters / t; return vo2At(v) / pctMax(t); };
const speedFor = (vo2) => (-0.182258 + Math.sqrt(0.182258 ** 2 + 4 * 0.000104 * (4.6 + vo2))) / (2 * 0.000104); // m/min
const paceAt = (vdot, frac) => 1000 / speedFor(vdot * frac) * 60; // sec/km
export function raceTime(vdot, meters) { // tempo previsto, per tentativi
  let lo = 60, hi = 60 * 60 * 8;
  for (let i = 0; i < 60; i++) { const mid = (lo + hi) / 2; if (vdotFrom(meters, mid) > vdot) lo = mid; else hi = mid; }
  return Math.round((lo + hi) / 2);
}
export const fmtPace = (s) => `${Math.floor(s / 60)}:${String(Math.round(s % 60)).padStart(2, "0")}`;
export const fmtTime = (s) => { s = Math.round(s); const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60; return (h ? h + ":" + String(m).padStart(2, "0") : m) + ":" + String(x).padStart(2, "0"); };
const parseT = (t) => String(t || "").split(":").map(Number).reduce((a, b) => a * 60 + b, 0);

function paces(vdot) {
  return {
    easy: [paceAt(vdot, 0.74), paceAt(vdot, 0.65)], // da… a…
    long: paceAt(vdot, 0.70),
    marathon: paceAt(vdot, 0.84),
    threshold: paceAt(vdot, 0.88),
    interval: paceAt(vdot, 0.975),
    rep: paceAt(vdot, 1.05),
  };
}

// ---------- dati ----------
const isRun = (a) => /running|trail|treadmill|track/i.test(a.type || "");
function weekKm(acts, endIso, n = 1) {
  const from = addDays(endIso, -7 * n);
  return acts.filter((a) => isRun(a) && (a.start || "").slice(0, 10) > from && (a.start || "").slice(0, 10) <= endIso).reduce((s, a) => s + (a.km || 0), 0) / n;
}

/** VDOT attuale: dalla previsione Garmin sui 10 km se c'è, altrimenti dal VO2max (un po' più prudente). */
function currentVdot(G) {
  const p = (G.profile || {}).pred || {};
  if (p["10k"]) return { vdot: vdotFrom(10000, p["10k"]), src: "previsione Garmin 10 km" };
  if (p.half) return { vdot: vdotFrom(21097.5, p.half), src: "previsione Garmin mezza" };
  const vo2 = (G.profile || {}).vo2;
  return vo2 ? { vdot: vo2 * 0.95, src: "VO2max Garmin" } : null;
}

function phaseFor(today, raceDate, strengthFrom) {
  const left = days(today, raceDate);
  if (left < 0) return { id: "after", name: "Dopo la gara", left };
  if (left <= 6) return { id: "taper", name: "Scarico: si arriva freschi", left };
  if (left <= 20) return { id: "specific", name: "Ritmo gara", left };
  if (strengthFrom && today < strengthFrom) return { id: "base", name: "Base: solo corsa facile", left };
  return { id: "build", name: "Costruzione: soglia e ripetute", left };
}

// settimana tipo: 0 dom lungo, 2 mar qualità, 4 gio facile, 6 sab facile + allunghi; palestra mer e ven
function session(iso, ph, P, wk, cfg, ready) {
  const d = dow(iso), weekN = Math.floor(days("2026-12-14", iso) / 7);
  const gymOk = cfg.strengthFrom && iso >= cfg.strengthFrom;
  const easy = `${fmtPace(P.easy[0])}–${fmtPace(P.easy[1])}/km`;
  const longKm = Math.round(Math.min(ph.id === "base" ? 12 : 19, Math.max(8, wk * 0.32)));
  let s;
  if (d === 2) {
    if (ph.id === "base") s = { kind: "facile", title: "Corsa facile + 6 allunghi", detail: `40' a ${easy}, poi 6 × 20" svelti (non tirati) con 1' di recupero` };
    else if (ph.id === "specific") s = weekN % 2 ? { kind: "qualità", title: "Ritmo gara", detail: `riscaldamento 15', 3 × 3 km a ${fmtPace(P.marathon - 8)}/km con 3' facili, defaticamento 10'` } : { kind: "qualità", title: "Soglia", detail: `riscaldamento 15', 2 × 12' a ${fmtPace(P.threshold)}/km con 3' facili, defaticamento 10'` };
    else if (ph.id === "taper") s = { kind: "qualità", title: "Richiamo breve", detail: `riscaldamento 15', 3 × 1 km a ${fmtPace(P.threshold)}/km, defaticamento 10'` };
    else s = weekN % 2 ? { kind: "qualità", title: "Ripetute VO2max", detail: `riscaldamento 15', 5 × 3' a ${fmtPace(P.interval)}/km con 2' di corsetta, defaticamento 10'` } : { kind: "qualità", title: "Soglia a blocchi", detail: `riscaldamento 15', 3 × 8' a ${fmtPace(P.threshold)}/km con 2' facili, defaticamento 10'` };
  } else if (d === 4) s = { kind: "facile", title: "Corsa facile", detail: `${ph.id === "taper" ? 30 : 45}' a ${easy}` };
  else if (d === 6) s = { kind: "facile", title: "Facile + allunghi", detail: `35' a ${easy} + 6 × 20" svelti` };
  else if (d === 0) s = ph.id === "taper" ? { kind: "gara", title: iso === cfg.race.date ? "🏁 GARA!" : "Riposo", detail: iso === cfg.race.date ? `partenza tranquilla, primi 5 km a ${fmtPace(parseT(cfg.race.target) / cfg.race.km + 5)}/km, poi a sensazione` : "" } : { kind: "lungo", title: "Lungo", detail: `${longKm} km a ${fmtPace(P.long)}/km, tutto in scioltezza${ph.id === "specific" ? ", ultimi 3 km a ritmo gara" : ""}` };
  else if (d === 3 || d === 5) s = gymOk ? { kind: "palestra", title: `${cfg.gym}: forza`, detail: d === 3 ? "gambe e core (mai il giorno prima delle ripetute), 45'" : "parte alta e core, 45' · poi sauna o bagno turco 10–15'" } : { kind: "riposo", title: "Riposo attivo", detail: "camminata o mobilità leggera · la palestra parte dopo il via del medico" };
  else s = { kind: "riposo", title: "Riposo", detail: "recupero: dormi bene e cammina un po'" };
  // il recupero comanda: se hai dormito male o sei carico, la seduta dura diventa facile
  if (ready && ready.low && (s.kind === "qualità" || s.kind === "lungo")) {
    s = { ...s, kind: "facile", swapped: s.title, title: "Facile (oggi recuperi)", detail: `40' a ${easy}: ${ready.why}. La seduta "${s.title}" si sposta a quando stai meglio.` };
  }
  return s;
}

function readiness(G) {
  const d = (G.days || []).slice(-1)[0] || {};
  const prof = G.profile || {};
  const why = [];
  const sleepH = d.sleepSec ? d.sleepSec / 3600 : null;
  if (sleepH != null && sleepH < 6) why.push(`hai dormito ${sleepH.toFixed(1).replace(".", ",")} ore`);
  if (d.ready != null && d.ready < 35) why.push(`prontezza Garmin bassa (${d.ready})`);
  if (prof.acwr && prof.acwr > 1.5) why.push("carico salito troppo in fretta");
  const rhr = (G.days || []).slice(-15, -1).map((x) => x.rhr).filter(Boolean);
  const base = rhr.length ? rhr.reduce((a, b) => a + b, 0) / rhr.length : null;
  if (base && d.rhr && d.rhr >= base + 6) why.push(`battito a riposo alto (${d.rhr} invece di ${Math.round(base)})`);
  const level = why.length ? "basso" : (d.ready >= 70 || (sleepH && sleepH >= 7)) ? "buono" : "medio";
  return { low: why.length > 0, why: why.join(", "), level, sleepH, ready: d.ready, rhr: d.rhr };
}

export async function trainApi(env) {
  const [G, cfgDb, hist, docsDb] = await Promise.all([env.KV.get("garmin_ext", "json"), env.KV.get("train_cfg", "json"), env.KV.get("train_hist", "json"), env.KV.get("sport_docs", "json")]);
  const docs = sportDocs(docsDb);
  const cfg = { ...DEF, ...(cfgDb || {}), race: { ...DEF.race, ...((cfgDb || {}).race || {}) } };
  if (!G) return { empty: true, cfg, docs };
  const today = romeISO(), acts = G.activities || [];
  const V = currentVdot(G);
  if (!V) return { empty: true, cfg, docs };
  const P = paces(V.vdot);
  const ph = phaseFor(today, cfg.race.date, cfg.strengthFrom);
  const wk = Math.max(weekKm(acts, today, 4), 15);
  const R = readiness(G);
  const week = [];
  for (let i = 0; i < 7; i++) { const iso = addDays(today, i); week.push({ date: iso, ...session(iso, phaseFor(iso, cfg.race.date, cfg.strengthFrom), P, wk, cfg, i === 0 ? R : null) }); }
  // obiettivi: dove sono oggi e freccia rispetto a 4 settimane fa
  const H = hist || [];
  const old = H.length ? H.filter((x) => x.date <= addDays(today, -21)).slice(-1)[0] || H[0] : null;
  const goals = [{ id: "race", label: cfg.race.name + " · obiettivo " + cfg.race.target, km: cfg.race.km, sec: parseT(cfg.race.target) }, ...cfg.goals].map((g) => {
    const now = raceTime(V.vdot, g.km * 1000);
    const was = old && old.vdot ? raceTime(old.vdot, g.km * 1000) : null;
    const need = vdotFrom(g.km * 1000, g.sec);
    return { ...g, now, nowTxt: fmtTime(now), pace: fmtPace(now / g.km), gap: now - g.sec, gapTxt: now <= g.sec ? "✅ ci sei!" : "mancano " + fmtTime(now - g.sec), trend: was == null ? "→" : now < was - 15 ? "↗︎" : now > was + 15 ? "↘︎" : "→", needVdot: Math.round(need * 10) / 10, pct: Math.max(0, Math.min(100, Math.round(100 - ((now - g.sec) / g.sec) * 400))) };
  });
  const prof = G.profile || {};
  return {
    at: G.at, day: today, cfg: { race: cfg.race, runs: cfg.runs, gym: cfg.gym, strengthFrom: cfg.strengthFrom },
    vdot: Math.round(V.vdot * 10) / 10, src: V.src, vo2: prof.vo2, vo2Hist: H.map((x) => [x.date, x.vo2]).filter((x) => x[1]),
    paces: Object.fromEntries(Object.entries(P).map(([k, v]) => [k, Array.isArray(v) ? v.map(fmtPace).join("–") : fmtPace(v)])),
    phase: ph, weekKm: Math.round(weekKm(acts, today, 1) * 10) / 10, avgKm4: Math.round(weekKm(acts, today, 4) * 10) / 10,
    load: { status: prof.trainStatus, acute: prof.acute, chronic: prof.chronic, acwr: prof.acwr },
    ready: R, session: week[0], week, goals, hist: H.slice(-16), docs,
  };
}

/** 🪪 Abbonamento palestra, certificato medico, tessera della società: giorni alla scadenza. */
function sportDocs(d) {
  const today = romeISO();
  return ["gym", "cert", "club"].map((k) => {
    const x = (d || {})[k] || {};
    const left = x.to ? days(today, x.to) : null;
    return { k, name: x.name || "", what: x.what || "", card: x.card || "", from: x.from || "", to: x.to || "", hasDoc: !!x.doc, left,
      state: left == null ? "da inserire" : left < 0 ? "scaduto" : x.from && today < x.from ? "parte il " + x.from.split("-").reverse().join("/") : left <= 30 ? "scade tra " + left + " giorni" : "valido" };
  });
}

/** Riga per il buongiorno. */
export async function trainLine(env) {
  const t = await trainApi(env).catch(() => null);
  if (!t || t.empty) return null;
  const s = t.session;
  return { sleep: t.ready.sleepH ? `😴 Dormito ${Math.floor(t.ready.sleepH)}h${String(Math.round((t.ready.sleepH % 1) * 60)).padStart(2, "0")} · recupero <b>${t.ready.level}</b>` : `💪 Recupero <b>${t.ready.level}</b>`, plan: `👟 Oggi: <b>${s.title}</b>${s.detail ? " · " + s.detail : ""}`, kind: s.kind, race: t.phase.left >= 0 ? `🏃 ${t.cfg.race.name.split(" · ")[0]} tra <b>${t.phase.left}</b> giorni` : "" };
}

/** Ogni domenica sera: salva il punto della settimana e manda il riassunto. */
export async function trainWeekly(env, send) {
  const now = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  if (now.getDay() !== 0 || now.getHours() !== 20) return;
  const today = romeISO();
  if ((await env.KV.get("train_week_sent")) === today) return;
  await env.KV.put("train_week_sent", today);
  const t = await trainApi(env);
  if (!t || t.empty) return;
  const H = ((await env.KV.get("train_hist", "json")) || []).filter((x) => x.date !== today);
  H.push({ date: today, vdot: t.vdot, vo2: t.vo2, km: t.weekKm, pred10: t.goals.find((g) => g.id === "10k")?.now, predHalf: t.goals.find((g) => g.id === "half")?.now });
  await env.KV.put("train_hist", JSON.stringify(H.slice(-104)));
  const next = t.week.slice(1).filter((x) => x.kind !== "riposo").map((x) => `• ${["dom", "lun", "mar", "mer", "gio", "ven", "sab"][dow(x.date)]}: <b>${x.title}</b>`).join("\n");
  await send(env, `🎯 <b>La tua settimana</b>\n🏃 ${t.weekKm} km di corsa (media 4 settimane ${t.avgKm4})\n🫀 VO2max <b>${t.vo2 ?? "–"}</b> · livello ${t.vdot}\n\n<b>Obiettivi</b>\n` +
    t.goals.map((g) => `${g.trend} ${g.label}: oggi <b>${g.nowTxt}</b> · ${g.gapTxt}`).join("\n") +
    `\n\n<b>Fase</b>: ${t.phase.name}\n<b>Prossimi giorni</b>\n${next}`);
}
