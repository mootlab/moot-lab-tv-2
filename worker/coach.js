// 🏅 Profilo atleta (Cri e Giulia): tutto quello che dicono Garmin (e Strava) messo insieme e spiegato.
// Calcoli di scienza dello sport consolidati, in parole semplici:
//  · Forma / fatica / freschezza (modello di Banister: carico cronico 42 gg, acuto 7 gg) e velocità di crescita
//  · Distribuzione dell'intensità (80/20 di Seiler) dalle zone di frequenza cardiaca
//  · HRV confrontata con la TUA fascia normale (media e deviazione degli ultimi 60 giorni, metodo di Plews)
//  · Sonno: bisogno, debito della settimana, regolarità; le TUE notti migliori
//  · Zone FC da soglia (Friel), passi da VDOT (Daniels), tecnica di corsa, salite, gare in arrivo
// Mai diagnosi mediche: con dolore o sintomi il consiglio è sempre "senti il medico".
// Dati personali solo nel database: qui nessun valore, solo i calcoli.

import { freeMorning, partyNight } from "./feste.js";
import { restart } from "./restart.js";
import { EXER } from "./body.js";
import { raceTime, fmtPace, fmtTime, paces, currentVdot, isRun } from "./training.js";

const DAY = 86400000;
const iso = (t) => new Date(t).toISOString().slice(0, 10);
const add = (d, n) => iso(Date.parse(d + "T12:00:00Z") + n * DAY);
const daysBetween = (a, b) => Math.round((Date.parse(b.slice(0, 10) + "T12:00:00Z") - Date.parse(a.slice(0, 10) + "T12:00:00Z")) / 864e5);
const avg = (v) => { v = v.filter((x) => x != null && !isNaN(x)); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; };
const sd = (v) => { v = v.filter((x) => x != null && !isNaN(x)); if (v.length < 3) return null; const m = avg(v); return Math.sqrt(avg(v.map((x) => (x - m) ** 2))); };
const r0 = (x) => (x == null ? null : Math.round(x));
const r1 = (x) => (x == null ? null : Math.round(x * 10) / 10);
const clamp = (x, a, b) => Math.max(a, Math.min(b, x));
const hm = (h) => (h == null ? "–" : `${Math.floor(h)}h${String(Math.round((h % 1) * 60)).padStart(2, "0")}`);
const minOf = (s) => { if (!s) return null; const m = String(s).match(/(\d{1,2}):(\d{2})/); if (!m) return null; let v = +m[1] * 60 + +m[2]; if (v < 720) v += 1440; return v; }; // orari della sera dopo mezzanotte = +24h
const clock = (m) => ((m = m == null ? null : Math.round(m)) == null ? "–" : `${String(Math.floor((m % 1440) / 60)).padStart(2, "0")}:${String(Math.round(m % 60)).padStart(2, "0")}`);
const isBike = (a) => /cycl|bik|ride|gravel/i.test(a.type || "");
const isGym = (a) => /strength|fitness_equipment|hiit/i.test(a.type || "");
const PR_NAMES = { 1: "1 km", 2: "1 miglio", 3: "5 km", 4: "10 km", 5: "Mezza maratona", 6: "Maratona", 7: "Corsa più lunga", 8: "Uscita in bici più lunga" };

export async function coachApi(env, who = "cri") {
  const me = who !== "giulia";
  const G = await env.KV.get(me ? "garmin_ext" : "garmin2_ext", "json");
  if (!G || !(G.days || []).length) return { empty: true, who };
  const [HI, REC, races, cfg, prefs, state] = await Promise.all([
    me ? env.KV.get("garmin_hist", "json") : null,
    me ? env.KV.get("recupero", "json") : null,
    me ? env.KV.get("races", "json") : null,
    me ? env.KV.get("train_cfg", "json") : null,
    env.KV.get(me ? "salute_prefs" : "salute_prefs_g", "json"),
    me ? env.KV.get("state", "json") : null,
  ]);
  const P = G.profile || {}, D = G.days, A = (G.activities || []).filter((a) => a.start);
  const today = D[D.length - 1].date;
  const day = (a) => (a.start || "").slice(0, 10);
  const since = (n) => A.filter((a) => day(a) > add(today, -n));
  const advice = [];
  const tip = (prio, icon, area, title, why, todo) => advice.push({ prio, icon, area, title, why, do: todo });

  // ---------- 🩹 recupero dopo un intervento: finché c'è, il coach resta prudente ----------
  let recovery = null;
  const RS = restart(REC, G.activities, today), gymHold = RS.hold.includes("gym");
  if (REC && REC.date) {
    const d = daysBetween(REC.date, today), full = REC.fullDays || 42, heavy = REC.heavyDays || 14;
    if (d >= 0 && d < full && !REC.cleared) recovery = { active: true, day: d, total: full, heavy, left: full - d, pct: Math.round((100 * d) / full), label: REC.label || "intervento", phase: d < heavy ? "riposo" : "ripresa dolce" };
  }

  // ---------- 📈 forma, fatica, freschezza (carico giornaliero = training load di Garmin) ----------
  const loadBy = {};
  for (const a of A) loadBy[day(a)] = (loadBy[day(a)] || 0) + (a.load || (a.te ? a.te * 25 * (a.min || 0) / 45 : 0));
  const first = A.length ? day(A[0]) : today;
  let ctl = 0, atl = 0;
  const series = [];
  for (let d = first; d <= today; d = add(d, 1)) {
    const L = loadBy[d] || 0;
    const tsb = ctl - atl; // freschezza di stamattina (prima dell'allenamento del giorno)
    ctl += (L - ctl) / 42;
    atl += (L - atl) / 7;
    series.push({ d, load: Math.round(L), ctl: r1(ctl), atl: r1(atl), tsb: r1(tsb) });
  }
  // 🔮 forma futura: come cambiano forma e fatica se fai quello che c'è in programma (carico al minuto preso dalle tue corse)
  const future = [];
  if (me) {
    const RR = A.filter((a) => isRun(a) && a.load && a.min >= 20).slice(-15), lpm = RR.length ? RR.reduce((s, a) => s + a.load / a.min, 0) / RR.length : 1.8, KF = { easy: 0.9, long: 1, trail: 1, quality: 1.5, hills: 1.4, gym: 0.4, bike: 0.7, rollers: 0.7, walk: 0.25 };
    const PL = ((await env.KV.get("plan", "json")) || []).filter((p) => !p.off && !p.done && p.d > today), end = PL.map((p) => p.d).sort().pop(); let c = ctl, f = atl;
    if (end) for (let d = add(today, 1), i = 0; d <= end && i < 42; d = add(d, 1), i++) { const l = PL.filter((p) => p.d === d).reduce((s, p) => s + (p.min || (p.km || 0) * 7) * lpm * (KF[p.kind] || 0), 0); c += (l - c) / 42; f += (l - f) / 7; future.push([d, r1(c), r1(f), r1(c - f), Math.round(l)]); }
  }
  const S = series.slice(-90);
  const cur = S[S.length - 1] || { ctl: 0, atl: 0, tsb: 0 };
  const wk = S.slice(-8)[0] || cur;
  const ramp = r1(cur.ctl - wk.ctl);
  const last7 = S.slice(-7).map((x) => x.load);
  const monotony = sd(last7) ? r1(avg(last7) / sd(last7)) : null;
  const strain = monotony ? Math.round(last7.reduce((a, b) => a + b, 0) * monotony) : null;
  const acwr = P.acwr != null ? r1(P.acwr) : cur.ctl ? r1(cur.atl / cur.ctl) : null;
  const tsbNow = r1(cur.ctl - cur.atl);
  const formLabel = tsbNow == null ? "–" : tsbNow < -25 ? "🔴 Molto affaticato" : tsbNow < -10 ? "🟠 Stai caricando (fatica produttiva)" : tsbNow <= 5 ? "🟢 Equilibrio" : tsbNow <= 20 ? "🔵 Fresco: pronto per dare il massimo" : "⚪ Molto riposato (la forma cala se dura)";
  const load = { ctl: cur.ctl, atl: cur.atl, tsb: tsbNow, ramp, acwr, monotony, strain, label: formLabel, future, series: S.map((x) => [x.d, x.ctl, x.atl, x.tsb, x.load]), days: series.length };

  // ---------- 🎚 intensità: quanto vai piano e quanto forte (ultime 4 settimane, corsa + bici) ----------
  const zsum = [0, 0, 0, 0, 0];
  for (const a of since(28)) if ((isRun(a) || isBike(a)) && Array.isArray(a.z)) a.z.forEach((m, i) => (zsum[i] += m || 0));
  const zt = zsum.reduce((a, b) => a + b, 0);
  const intensity = zt > 30 ? { low: Math.round((100 * (zsum[0] + zsum[1])) / zt), mid: Math.round((100 * zsum[2]) / zt), high: Math.round((100 * (zsum[3] + zsum[4])) / zt), min: zsum.map(Math.round) } : null;

  // ---------- 💓 HRV e battiti: confronto con la TUA normalità ----------
  const hv = D.filter((x) => x.hrv).map((x) => ({ d: x.date, v: x.hrv }));
  const base = hv.filter((x) => x.d > add(today, -60) && x.d <= add(today, -1));
  const ln = (v) => Math.log(v);
  const bm = avg(base.map((x) => ln(x.v))), bs = sd(base.map((x) => ln(x.v)));
  const h7 = avg(hv.slice(-7).map((x) => ln(x.v)));
  const hrv = { last: hv.length ? hv[hv.length - 1].v : null, avg7: h7 != null ? r0(Math.exp(h7)) : null, base: bm != null ? r0(Math.exp(bm)) : null, lo: bm != null && bs ? r0(Math.exp(bm - bs)) : null, hi: bm != null && bs ? r0(Math.exp(bm + bs)) : null, n: base.length, series: hv.slice(-60).map((x) => [x.d, x.v]) };
  hrv.state = hrv.avg7 == null || hrv.lo == null ? "pochi dati" : hrv.avg7 < hrv.lo ? "sotto la tua norma" : hrv.avg7 > hrv.hi ? "sopra la tua norma" : "nella tua norma";
  const rv = D.filter((x) => x.rhr).map((x) => ({ d: x.date, v: x.rhr }));
  const rb = avg(rv.filter((x) => x.d > add(today, -60) && x.d <= add(today, -7)).map((x) => x.v));
  const rhr = { last: rv.length ? rv[rv.length - 1].v : null, avg7: r1(avg(rv.slice(-7).map((x) => x.v))), base: r1(rb), series: rv.slice(-60).map((x) => [x.d, x.v]) };
  rhr.delta = rhr.avg7 != null && rhr.base != null ? r1(rhr.avg7 - rhr.base) : null;

  // ---------- 😴 sonno: bisogno, debito, regolarità e le TUE notti migliori ----------
  const nights = D.filter((x) => x.sleepSec).map((x) => ({ d: x.date, h: x.sleepSec / 3600, bed: minOf(x.bed), wake: minOf(x.wake), score: x.sleepScore, ready: x.ready, hrv: x.hrv }));
  // le mattine migliori (prontezza o HRV nel quarto più alto): quanto avevi dormito?
  const withR = nights.filter((n) => n.ready != null || n.hrv != null).slice(-90);
  const key = (n) => (n.ready != null ? n.ready : n.hrv);
  const sorted = [...withR].sort((x, y) => key(y) - key(x));
  const best = sorted.slice(0, Math.max(3, Math.floor(sorted.length / 4)));
  const personalNeed = best.length >= 5 ? clamp(avg(best.map((n) => n.h)), 7, 9) : 8;
  const need = r1(personalNeed);
  const n7 = nights.slice(-7);
  const easyN = (n) => (partyNight(n.d) ? 0 : freeMorning(n.d) ? need - 1 : need); // weekend e feste pesano meno: si vive anche
  const debt = r1(n7.reduce((s, n) => s + Math.max(0, easyN(n) - n.h), 0));
  const nW = nights.slice(-14).filter((n) => !partyNight(n.d) && !freeMorning(n.d)).slice(-7), bedSd = nW.length >= 3 ? r0(sd(nW.map((n) => n.bed))) : null;
  const wakeAvg = avg(n7.map((n) => n.wake));
  const sleep = { need, last: nights.length ? r1(nights[nights.length - 1].h) : null, avg7: r1(avg(n7.map((n) => n.h))), avg30: r1(avg(nights.slice(-30).map((n) => n.h))), debt, bedSd, bed: clock(avg(n7.map((n) => n.bed))), wake: clock(wakeAvg), bestNights: best.length, idealBed: wakeAvg != null ? clock(wakeAvg - need * 60 - 15) : null, series: nights.slice(-30).map((n) => [n.d, r1(n.h), n.score || null]) };

  // ---------- 🚦 prontezza di oggi (0-100) con il perché ----------
  const parts = [];
  const L = D[D.length - 1];
  const nightT = nights.length ? nights[nights.length - 1] : null;
  if (hrv.avg7 != null && hrv.lo != null) parts.push({ k: "HRV", w: 30, s: hrv.avg7 < hrv.lo ? 30 : hrv.avg7 > hrv.hi ? 85 : 75, t: `HRV ${hrv.avg7} ms, ${hrv.state} (${hrv.lo}–${hrv.hi})` });
  if (rhr.delta != null) parts.push({ k: "Battiti", w: 15, s: clamp(80 - rhr.delta * 10, 10, 100), t: `battiti a riposo ${rhr.avg7} (${rhr.delta > 0 ? "+" : ""}${rhr.delta} rispetto al solito)` });
  if (nightT) parts.push({ k: "Sonno", w: 20, s: partyNight(nightT.d) ? Math.max(60, clamp(((nightT.h - (need - 2)) / 2) * 100, 0, 100)) : clamp(((nightT.h - (easyN(nightT) - 2)) / 2) * 100, 0, 100), t: `stanotte ${hm(nightT.h)} su ${hm(need)} che ti servono` });
  if (debt != null) parts.push({ k: "Debito", w: 10, s: clamp(100 - debt * 15, 0, 100), t: `debito di sonno della settimana ${hm(debt)}` });
  if (tsbNow != null && load.days > 20) parts.push({ k: "Freschezza", w: 15, s: clamp(70 + tsbNow * 2, 0, 100), t: `freschezza ${tsbNow > 0 ? "+" : ""}${tsbNow}` });
  if (L.bbHigh != null) parts.push({ k: "Energia", w: 10, s: clamp(L.bbHigh, 0, 100), t: `Body Battery al mattino ${L.bbHigh}` });
  let score = parts.length ? Math.round(parts.reduce((s, p) => s + p.s * p.w, 0) / parts.reduce((s, p) => s + p.w, 0)) : null;
  const garmin = L.ready ?? null;
  if (score != null && garmin != null) score = Math.round(score * 0.6 + garmin * 0.4);
  const level = score == null ? "–" : score >= 75 ? "green" : score >= 50 ? "yellow" : "red";
  const readiness = { score, garmin, level, label: { green: "🟢 Pronto: oggi puoi spingere", yellow: "🟡 Così così: allenamento facile o tecnica", red: "🔴 Recupera: riposo o passeggiata", "–": "–" }[level], why: parts.sort((a, b) => a.s - b.s).map((p) => p.t) };
  if (RS.active && readiness.level === "green") readiness.label = "🟢 Pronto per un'uscita dolce";
  if (recovery) { readiness.label = "🩹 In recupero: segui le indicazioni del medico"; load.label = "⚪ A riposo per il recupero: la forma riparte dopo il via"; }

  // ---------- ❤️ zone e passi personali ----------
  const lthr = P.ltHr || P.lthr || null;
  const obsMax = Math.max(0, ...A.filter((a) => day(a) > add(today, -180)).map((a) => a.hrMax || 0));
  const maxHr = P.maxHr || (obsMax > 150 ? obsMax : P.age ? Math.round(208 - 0.7 * P.age) : null);
  const zoneSet = (lt, delta = 0) => !lt ? null : [
    { z: 1, name: "Recupero", from: null, to: Math.round((lt - delta) * 0.81) - 1, use: "riscaldamento, defaticamento, giorni dopo le gare" },
    { z: 2, name: "Fondo facile", from: Math.round((lt - delta) * 0.81), to: Math.round((lt - delta) * 0.89), use: "la base: l'80% del tempo dovrebbe stare qui o sotto" },
    { z: 3, name: "Medio", from: Math.round((lt - delta) * 0.9), to: Math.round((lt - delta) * 0.93), use: "ritmo maratona, lunghi progressivi (con misura)" },
    { z: 4, name: "Soglia", from: Math.round((lt - delta) * 0.94), to: Math.round((lt - delta) * 0.99), use: "ripetute lunghe, ritmo mezza/10 km: alza la soglia" },
    { z: 5, name: "VO2max", from: Math.round((lt - delta) * 1.0), to: maxHr, use: "ripetute brevi e salite: alzano il motore, poche alla settimana" }];
  const zones = { lthr, maxHr, run: zoneSet(lthr), bike: zoneSet(lthr, 7), note: lthr ? "Zone dalla tua frequenza di soglia misurata da Garmin (metodo Friel). In bici la soglia è di solito ~7 battiti più bassa." : "Serve la soglia: fai il test della soglia del lattato sul Garmin (Prestazioni → Soglia del lattato)." };
  const V = currentVdot(G);
  const pc = V ? paces(V.vdot) : null;
  const pacesOut = pc ? { vdot: r1(V.vdot), src: V.src, easy: `${fmtPace(pc.easy[0])}–${fmtPace(pc.easy[1])}`, long: fmtPace(pc.long), marathon: fmtPace(pc.marathon), threshold: fmtPace(pc.threshold), interval: fmtPace(pc.interval), rep: fmtPace(pc.rep), lt: P.ltSpeed ? fmtPace(1000 / (P.ltSpeed < 1.5 ? P.ltSpeed * 10 : P.ltSpeed)) : null } : null;

  // ---------- 🦶 tecnica di corsa (ultime 8 settimane) ----------
  const runs = A.filter(isRun);
  const r8 = runs.filter((a) => day(a) > add(today, -56));
  const tech = { n: r8.length, cad: r0(avg(r8.map((a) => a.cad))), stride: r1(avg(r8.map((a) => (a.stride ? a.stride / 100 : null)))), gct: r0(avg(r8.map((a) => a.gct))), vo: r1(avg(r8.map((a) => a.vo))), vr: r1(avg(r8.map((a) => a.vr))) };
  // efficienza (velocità per battito) nelle uscite facili: se sale, a parità di cuore vai più forte
  const ef = (list) => avg(list.filter((a) => a.spd && a.hr && (!lthr || a.hr < lthr * 0.92) && (a.min || 0) >= 20).map((a) => (a.spd * 60) / a.hr));
  tech.ef = r1(ef(runs.filter((a) => day(a) > add(today, -28))) * 100) / 100 || null;
  tech.efPrev = r1(ef(runs.filter((a) => day(a) > add(today, -56) && day(a) <= add(today, -28))) * 100) / 100 || null;
  tech.efTrend = tech.ef && tech.efPrev ? Math.round(((tech.ef - tech.efPrev) / tech.efPrev) * 1000) / 10 : null;
  tech.has = tech.cad != null || tech.gct != null;
  // salite: metri di dislivello per km nelle uscite e la più dura
  const hilly = runs.filter((a) => (a.elev || 0) >= 80 && a.km);
  const climb = { best: hilly.length ? Math.max(...hilly.map((a) => a.elev)) : 0, perKm: r1(avg(hilly.filter((a) => day(a) > add(today, -56)).map((a) => a.elev / a.km))), n8: hilly.filter((a) => day(a) > add(today, -56)).length, hill: P.hill || null, hillStr: P.hillStr || null, hillEnd: P.hillEnd || null };

  // ---------- 📊 volume e costanza (12 settimane) ----------
  const weeks = [];
  for (let w = 11; w >= 0; w--) {
    const to = add(today, -7 * w), from = add(to, -7);
    const inW = A.filter((a) => day(a) > from && day(a) <= to);
    weeks.push({ to, runKm: r1(inW.filter(isRun).reduce((s, a) => s + (a.km || 0), 0)), bikeKm: r1(inW.filter(isBike).reduce((s, a) => s + (a.km || 0), 0)), gym: inW.filter(isGym).length, min: Math.round(inW.reduce((s, a) => s + (a.min || 0), 0)), load: Math.round(inW.reduce((s, a) => s + (a.load || 0), 0)), elev: Math.round(inW.filter(isRun).reduce((s, a) => s + (a.elev || 0), 0)) });
  }
  const long4 = Math.max(0, ...runs.filter((a) => day(a) > add(today, -28)).map((a) => a.km || 0));

  // ---------- 🏋️ palestra ----------
  const gym = since(28).filter(isGym);
  const groups = {};
  const realSet = (s) => s.sets && s.ex && !/^(unknown|nessun)/i.test(s.ex);
  for (const a of gym) for (const s of a.sets || []) if (realSet(s)) groups[s.cat || s.ex] = (groups[s.cat || s.ex] || 0) + s.sets;
  // 🏋️ sedute scritte a mano (bot, PC, chat): si uniscono a quelle del Garmin dello stesso giorno
  const manual = me ? ((await env.KV.get("gym_log", "json")) || []).filter((e) => e.d > add(today, -28) && (e.ex || []).length) : [];
  for (const e of manual) for (const x of e.ex) if (EXER[x.i]) groups[x.n] = (groups[x.n] || 0) + x.sets;
  const gymN = new Set([...gym.map(day), ...manual.map((e) => e.d)]).size;
  const strength = { n4w: gymN, perWeek: r1(gymN / 4), min4w: Math.round(gym.reduce((s, a) => s + (a.min || 0), 0)), groups: Object.entries(groups).sort((a, b) => b[1] - a[1]).slice(0, 10), last: gym.length ? { date: day(gym[gym.length - 1]), sets: (gym[gym.length - 1].sets || []).filter(realSet) } : null, logged: gym.some((a) => (a.sets || []).some(realSet)) };
  const legs = Object.keys(groups).some((k) => /pressa|step-up|balzi|squat|lunge|deadlift|leg|calf|polpacc|gamb|hip|glute|stacco|affondi/i.test(k));
  const core = Object.keys(groups).some((k) => /core|plank|crunch|abs|addom/i.test(k));

  // ---------- 🏁 gare in arrivo ----------
  const raceList = (Array.isArray(races) ? races : []).filter((r) => r.date >= today).sort((a, b) => a.date.localeCompare(b.date)).slice(0, 4).map((r) => {
    const days = daysBetween(today, r.date), m = (r.km || 0) * 1000;
    let pred = V && m ? raceTime(V.vdot, m) : null;
    if (pred && r.dplus) pred += (r.dplus / 100) * (r.trail ? 360 : 240); // regola pratica: ~4-6 minuti ogni 100 m di salita
    if (pred && r.trail && r.km) pred *= 1.06; // sentiero e discese tecniche
    const tgt = r.easy ? null : (cfg && cfg.race && cfg.race.date === r.date) ? (cfg && cfg.race && cfg.race.target) || null : r.target || null;
    const tSec = tgt ? tgt.split(":").map(Number).reduce((s, x) => s * 60 + x, 0) : null;
    const phase = days > 84 ? "base" : days > 42 ? "costruzione" : days > 14 ? "specifico" : days > 3 ? "scarico" : "gara";
    return { id: r.id, name: r.name, date: r.date, days, km: r.km, dplus: r.dplus || 0, trail: !!r.trail, easy: !!r.easy, registered: !!r.registered, pred: pred ? fmtTime(pred) : null, predPace: pred && r.km ? fmtPace(pred / r.km) : null, target: tgt, targetPace: tSec && r.km ? fmtPace(tSec / r.km) : null, gapMin: pred && tSec ? Math.round((pred - tSec) / 60) : null, phase, weeks: Math.floor(days / 7) };
  });

  // ---------- ⚖️ corpo ed energia (solo Cri: niente numeri sul peso per Giulia) ----------
  let body = null;
  const W = (G.weights || []).filter((w) => w.kg);
  if (me && W.length) {
    const kg = W[W.length - 1].kg, h = P.heightCm || null, age = P.age || null, male = String(P.sex || "").toUpperCase() !== "FEMALE";
    const old = W.filter((w) => w.date <= add(today, -28)).slice(-1)[0];
    const bmr = h && age ? Math.round(10 * kg + 6.25 * h - 5 * age + (male ? 5 : -161)) : null; // Mifflin-St Jeor
    const activeAvg = avg(D.slice(-14).map((x) => x.activeKcal));
    body = { kg, date: W[W.length - 1].date, bmi: h ? r1(kg / (h / 100) ** 2) : r1(W[W.length - 1].bmi), trend28: old ? r1(kg - old.kg) : null, fat: W[W.length - 1].fat || null, muscle: W[W.length - 1].muscle || null, bmr, kcalRest: bmr ? Math.round((bmr * 1.25) / 10) * 10 : null, kcalTrain: bmr ? Math.round((bmr * 1.25 + (activeAvg || 400)) / 10) * 10 : null, protein: [Math.round(kg * 1.6), Math.round(kg * 2.0)], carbsEasy: [Math.round(kg * 3), Math.round(kg * 5)], carbsHard: [Math.round(kg * 6), Math.round(kg * 8)], water: [r1((kg * 30) / 1000), r1((kg * 35) / 1000)], food: (prefs && prefs.recoveryFood && recovery) ? prefs.recoveryFood : null, exclude: (prefs && prefs.exclude) || [], series: W.slice(-20).map((w) => [w.date, w.kg]) };
  }

  // ---------- 🏆 record e punteggi ----------
  const records = (P.records || []).map((r) => ({ name: PR_NAMES[r.t] || "Record", date: r.d, value: r.t <= 6 ? fmtTime(r.v) : r.t >= 7 ? r1(r.v / 1000) + " km" : r.v }));
  const scores = { vo2: P.vo2 || null, vo2Bike: P.vo2Bike || null, fitnessAge: P.fitnessAge || null, age: P.age || null, endurance: P.endurance || null, enduranceCls: P.enduranceCls || null, hill: P.hill || null, trainStatus: P.trainStatus || null, pred: P.pred || {} };
  const progress = {
    vo2Monthly: ((HI && HI.vo2Monthly) || []).slice(-24), rhrWeekly: ((HI && HI.rhrWeekly) || []).slice(-52), sleepWeekly: ((HI && HI.sleepWeekly) || []).slice(-52),
    weeks,
  };
  const strava = me && state && state.strava ? { bikes: ((state.strava.bike || {}).bikes || []).map((b) => ({ name: b.name, km: b.km })) } : null;

  // ---------- 🧠 consigli: i più importanti per primi, ognuno col suo perché ----------
  if (recovery) {
    tip(0, "🩹", "Recupero", recovery.phase === "riposo" ? "Fase di riposo" : "Ripresa dolce",
      `Sono passati ${recovery.day} giorni su ${recovery.total} del recupero completo.`,
      "Segui solo quello che dice il medico: camminate e movimento leggero se te li ha consigliati, niente sforzi, pesi o corse finché non ti dà il via. Dopo la visita dimmi cosa ti ha detto e aggiorno il piano.");
  }
  if (RS.active) tip(0, "🌱", "Ripartenza", "Via libera alla corsa: si riparte piano", `Corse fatte dal via libera: ${RS.runs}. Il fiato torna prima di tendini e muscoli.`, (RS.lvl > 6 ? "Tre uscite a settimana di corsa lenta, a un ritmo in cui riesci a parlare, mai due giorni di fila. " : "Tre uscite a settimana di corsa lenta e cammino, mai due giorni di fila. ") + (gymHold ? "I pesi restano fermi finché il medico non dice sì. " : "") + "Se senti dolore fermati e senti il medico.");
  if (hrv.state === "sotto la tua norma") tip(1, "💓", "Recupero", "HRV sotto la tua norma", `Media di 7 giorni ${hrv.avg7} ms, sotto la tua fascia normale ${hrv.lo}–${hrv.hi}. Di solito vuol dire fatica accumulata, poco sonno, stress o un malanno in arrivo.`, "Oggi e domani solo facile (zona 1-2) o riposo; più sonno; niente ripetute finché non torna nella fascia.");
  if (rhr.delta != null && rhr.delta >= 5) tip(1, "❤️", "Recupero", "Battiti a riposo più alti del solito", `+${rhr.delta} battiti rispetto alla tua media.`, "Giornata leggera. Se resta alto più di 3-4 giorni o ti senti poco bene, senti il medico.");
  if (debt >= 3) tip(2, "😴", "Sonno", `Debito di sonno: ${hm(debt)} questa settimana`, `Ti servono circa ${hm(need)} a notte (calcolato sulle tue mattine migliori); ultimi 7 giorni media ${hm(sleep.avg7)}.`, sleep.idealBed ? `Prova ad andare a letto verso le ${sleep.idealBed} per 3-4 sere: è l'allenamento che rende di più.` : "Anticipa di 30 minuti l'ora di andare a letto.");
  if (bedSd != null && bedSd > 45) tip(3, "🕰", "Sonno", "Orari di sonno irregolari", `Nei giorni di lavoro l'ora di andare a letto cambia di circa ${bedSd} minuti.`, "Prova a stare entro mezz'ora nei giorni di lavoro. Weekend e feste restano liberi.");
  // 📏 regola sugli infortuni: conta la singola uscita rispetto alla più lunga dei 30 giorni prima (BJSM 2025, 5.205 runner), non il rapporto acuto/cronico
  const lastRun = [...A].reverse().find((a) => isRun(a) && a.km);
  if (!recovery && lastRun && daysBetween(day(lastRun), today) <= 7) {
    const prev = Math.max(0, ...A.filter((a) => isRun(a) && a.km && a.start < lastRun.start && day(a) > add(day(lastRun), -30)).map((a) => a.km));
    if (prev && lastRun.km > prev * 1.1) tip(1, "📏", "Carico", `Uscita molto più lunga del solito: ${r1(lastRun.km)} km`, `La più lunga dei 30 giorni prima era di ${r1(prev)} km (+${Math.round((lastRun.km / prev - 1) * 100)}%). Oltre il 10% in più in una volta sola il rischio di infortunio sale.`, `Per qualche giorno facile; il prossimo lungo tienilo intorno a ${r1(prev * 1.1)} km.`);
  }
  if (!recovery && acwr != null && acwr > 1.5) tip(1, "📈", "Carico", "Settimana molto più carica del solito", `Rapporto carico acuto/cronico ${acwr}: vuol dire fatica alta in questi giorni (da solo non dice se ti farai male).`, "Questa settimana tieni il volume uguale o un po' più basso, niente doppie qualità.");
  else if (!recovery && ramp != null && ramp > 6) tip(2, "📈", "Carico", "Crescita rapida della forma", `Forma (carico cronico) +${ramp} in una settimana: oltre 5-8 è tanto.`, "Bene la voglia, ma consolida: una settimana più leggera ogni 3-4.");
  if (!recovery && tsbNow != null && tsbNow < -25) tip(1, "🔋", "Carico", "Fatica alta", `Freschezza ${tsbNow}: stai accumulando più di quanto recuperi.`, "Due giorni facili o di riposo, poi riparti.");
  if (!RS.active && !recovery && intensity && intensity.low < 70) tip(2, "🎚", "Intensità", `Troppo tempo "nel mezzo": solo ${intensity.low}% facile`, `Ultime 4 settimane: ${intensity.low}% facile, ${intensity.mid}% medio, ${intensity.high}% forte. I migliori fanno circa 80% facile e 20% forte.`, zones.run ? `Nelle uscite facili resta sotto i ${zones.run[1].to} battiti, anche se ti sembra di andare piano: è così che cresce il motore.` : "Rallenta le uscite facili: devi poter parlare senza fiato corto.");
  if (tech.cad && tech.cad < 165 && isRunCadence(tech)) tip(3, "🦶", "Tecnica", `Cadenza bassa: ${tech.cad} passi/min`, "Con la cadenza bassa il passo è più lungo e si 'atterra' davanti al corpo: più impatto su ginocchia e tibie.", "Prova +5% (circa " + Math.round(tech.cad * 1.05) + ") per qualche settimana: passi più corti e rapidi, con il metronomo del Garmin.");
  if (tech.gct && tech.gct > 280) tip(3, "🦶", "Tecnica", `Contatto col terreno lungo: ${tech.gct} ms`, "Più tempo a terra = meno elasticità.", "Allunghi (4-6 × 20\") a fine uscita e saltelli (skip, corda) 2 volte a settimana.");
  if (tech.vr && tech.vr > 9) tip(4, "🦶", "Tecnica", `Rimbalzi troppo: rapporto verticale ${tech.vr}%`, "Parte dell'energia va in su invece che in avanti.", "Busto leggermente in avanti, passi più corti, pensa a 'spingere indietro' il terreno.");
  if (tech.efTrend != null && tech.efTrend >= 2) tip(5, "🚀", "Progressi", `Più efficiente del ${tech.efTrend}%`, "Nelle uscite facili, a parità di battiti, vai più veloce di un mese fa.", "Continua così: è il segno che il fondo sta funzionando.");
  if (!recovery && !gymHold && strength.perWeek < 1.5) tip(3, "🏋️", "Forza", "Più forza per correre meglio e non farti male", `Palestra ultime 4 settimane: ${strength.n4w} sedute.`, "Due sedute da 30-40 minuti a settimana: squat o affondi, stacchi rumeni, polpacci, step-up, plank e laterali. Sono la miglior prevenzione degli infortuni per chi corre.");
  else if (!recovery && !gymHold && strength.logged && (!legs || !core)) tip(4, "🏋️", "Forza", "Completa la scheda", `Nelle ultime sedute ${!legs ? "mancano gli esercizi per le gambe" : ""}${!legs && !core ? " e " : ""}${!core ? "manca il core" : ""}.`, !legs ? "Aggiungi squat/affondi, stacchi rumeni e polpacci." : "Aggiungi plank, plank laterali e dead bug.");
  for (const r of raceList.slice(0, 2)) {
    if (recovery && r.days > recovery.left) { tip(2, "🏁", "Gare", `${r.name}: tra ${r.days} giorni`, `Prima viene il recupero (mancano ${recovery.left} giorni), poi restano circa ${Math.floor((r.days - recovery.left) / 7)} settimane di allenamento.`, r.target ? `L'obiettivo ${r.target} va valutato dopo il via del medico: ripartiamo graduali e vediamo.` : "Ripartiamo graduali dopo il via del medico."); continue; }
    if (r.days <= 14) tip(1, "🏁", "Gare", `${r.name}: settimane di scarico`, `Mancano ${r.days} giorni.`, "Riduci il volume del 30-50% ma tieni qualche allungo veloce; dormi tanto; niente cose nuove (scarpe, cibo) il giorno della gara.");
    else if (r.target && r.gapMin != null) tip(2, "🏁", "Gare", `${r.name}: ${r.gapMin <= 0 ? "obiettivo alla portata" : `mancano ~${r.gapMin} minuti all'obiettivo`}`, `Previsione oggi ${r.pred} (${r.predPace}/km), obiettivo ${r.target} (${r.targetPace}/km). Fase: ${r.phase}, ${r.weeks} settimane.`, r.gapMin <= 0 ? "Tieni la costanza e lavora sul ritmo gara nei lunghi." : "Servono costanza e un lavoro di soglia a settimana (es. 3 × 10' al ritmo soglia " + (pacesOut ? pacesOut.threshold : "") + ").");
    if (r.easy && !recovery) {
      const need = Math.round(r.km * 0.7), ok = long4 >= need;
      tip(3, "🏁", "Gare", `${r.name.split(" · ")[0]}: lungo tranquillo, senza tempo`, `Mancano ${r.days} giorni. La tua uscita più lunga delle ultime 4 settimane è ${r1(long4)} km.`, ok ? "Ci arrivi con la base giusta: ritmo in cui riesci a parlare e un minuto di cammino ai ristori." : `Per farla tutta serve aver corso bene almeno ${need} km entro due settimane prima. Se non ci arriviamo, quel giorno facciamo solo una parte del percorso: 21 km senza base sono il modo più facile per farsi male.`);
      continue;
    }
    if (!RS.active && r.km >= 15 && long4 < r.km * 0.75 && r.days < 60 && !recovery) tip(2, "🏁", "Gare", `Allunga il lungo per ${r.name}`, `Il lungo più lungo delle ultime 4 settimane è di ${r1(long4)} km.`, `Aumenta di 1-2 km a settimana fino a ${Math.round(r.km * 0.85)}-${Math.round(r.km)} km almeno 3 settimane prima.`);
    if (!RS.active && r.trail && r.dplus && !recovery && r.days < 90) tip(3, "⛰", "Gare", `Salite per ${r.name} (${r.dplus} m D+)`, `Nelle ultime 8 settimane: ${climb.n8} uscite con salita.`, "Una uscita a settimana con salite (Torricelle, colline): ripetute in salita camminando forte e corsa in discesa controllata.");
  }
  if (body && body.trend28 != null && body.trend28 <= -1.5 && !recovery) tip(2, "⚖️", "Energia", "Stai perdendo peso", `${body.trend28} kg in 4 settimane.`, "Se non lo stai cercando, mangia di più nei giorni di allenamento (carboidrati prima e dopo, proteine a ogni pasto): con poca energia si recupera male.");
  if (body && body.trend28 != null && body.trend28 <= -1.5 && recovery) tip(3, "⚖️", "Energia", `Peso: ${body.trend28} kg nelle ultime 4 settimane`, "Dopo uno stop può capitare.", "Segui le indicazioni sull'alimentazione e chiedi al controllo quando puoi tornare a mangiare come prima: per ripartire con gli allenamenti servirà energia.");
  if (!advice.some((x) => x.prio <= 2)) tip(5, "✅", "In generale", "Tutto in equilibrio", "Nessun segnale da correggere.", "Continua con costanza: è lei che fa crescere tutto il resto.");
  advice.sort((a, b) => a.prio - b.prio);

  return { who, at: G.at, today, recovery, hold: RS.hold, protect: (REC && Array.isArray(REC.protect) && REC.protect) || [], restart: RS.active ? { runs: RS.runs, lvl: RS.lvl, at: RS.at } : null, readiness, load, intensity, hrv, rhr, sleep, zones, paces: pacesOut, tech, climb, weeks, long4: r1(long4), strength, races: raceList, body, records, scores, progress, strava, advice: advice.slice(0, 12) };
}

const isRunCadence = (t) => t.cad > 120; // la cadenza in bici (giri) è molto più bassa: non la confondo

