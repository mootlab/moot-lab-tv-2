// 🏁 Dopo la gara: i fatti prima delle opinioni. Dove più svelto, dove più lento (a parità di salita), com'è andata rispetto al piano.
// Il giudizio lo scrive il Coach ("race_reviews"); prima della gara ci sono obiettivi A/B/C e parole chiave ("race_prep"). Qui solo calcoli.
import { cost, isRun, paceTxt } from "./metrics.js";
import { routesApi } from "./routes.js";

const avg = (v) => { v = v.filter((x) => x != null && !isNaN(x)); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; }, r1 = (x) => Math.round(x * 10) / 10;
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" }), gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / 864e5);
const str = (x, n) => (typeof x === "string" ? x.replace(/[\u0000-\u001f<>]/g, " ").replace(/\s+/g, " ").trim().slice(0, n) : ""), arr = (x, k, n) => (Array.isArray(x) ? x : typeof x === "string" ? [x] : []).map((s) => str(s, n)).filter(Boolean).slice(0, k);
export const raceAct = (race, acts) => (acts || []).filter((a) => isRun(a) && a.start && a.start.slice(0, 10) === race.date && a.km && (!race.km || a.km > race.km * 0.6)).sort((a, b) => b.km - a.km)[0] || null;
export function analyse(a, X, plan) {
  const c = X && X.chart; if (!c || (c.km || []).length < 30) return null; const n = c.km.length, dt = (a.min * 60) / (n - 1), S = [];
  for (let i = 1; i < n; i++) { const A = Math.max(0, i - 3), B = Math.min(n - 1, i + 2), dx = (c.km[B] - c.km[A]) * 1000, g = c.alt && dx >= 50 ? Math.max(-0.45, Math.min(0.45, (c.alt[B] - c.alt[A]) / dx)) : 0; S.push({ k: c.km[i], m: Math.max(0, (c.km[i] - c.km[i - 1]) * 1000), t: dt, g, hr: c.hr ? c.hr[i] : null }); }
  const sum = (q) => { const m = q.reduce((s, x) => s + x.m, 0), t = q.reduce((s, x) => s + x.t, 0), e = q.reduce((s, x) => s + x.m * cost(x.g), 0); return { m, t, v: m / t, ve: e / t, up: Math.round(q.reduce((s, x) => s + Math.max(0, x.g) * x.m, 0)), down: Math.round(q.reduce((s, x) => s + Math.max(0, -x.g) * x.m, 0)), hr: Math.round(avg(q.map((x) => x.hr)) || 0) || null }; }, K = c.km[n - 1], cut = (lo, hi) => S.filter((x) => x.k > lo && x.k <= hi);
  const quarters = [0, 1, 2, 3].map((i) => { const s = sum(cut((K * i) / 4, (K * (i + 1)) / 4)); return { from: r1((K * i) / 4), to: r1((K * (i + 1)) / 4), pace: paceTxt(s.v), eq: paceTxt(s.ve), ve: s.ve, hr: s.hr, up: s.up }; });
  const step = K > 30 ? 2 : 1, kms = []; for (let k = 0; k + step <= K + 0.05; k += step) { const q = cut(k, k + step); if (q.length < 3) continue; const s = sum(q); kms.push({ from: k, to: k + step, pace: paceTxt(s.v), eq: paceTxt(s.ve), ve: s.ve, up: s.up, down: s.down, hr: s.hr }); }
  const all = sum(S), rk = [...kms].sort((x, y) => y.ve - x.ve), why = (x, fast) => (x.up > 25 * step ? `salita di ${x.up} m` : x.down > 25 * step ? `discesa di ${x.down} m` : x.to >= K * 0.8 ? "finale" : x.from < K * 0.15 ? "partenza" : "tratto piano"), lab = (x, f) => ({ from: x.from, to: x.to, pace: x.pace, eq: x.eq, d: Math.round(1000 / x.ve - 1000 / all.ve), why: why(x, f), hr: x.hr });
  const fade = Math.round((quarters[3].ve / quarters[0].ve - 1) * 1000) / 10; let vs = null;
  if (plan && plan.rows) { let t0 = 0; vs = plan.rows.map((w) => { const q = S.filter((x) => x.k > w.from * (K / plan.km) && x.k <= w.to * (K / plan.km)), t = q.reduce((s, x) => s + x.t, 0); t0 += t; return { name: w.name, to: w.to, plan: w.tot, real: Math.round(t0), d: Math.round(t - w.sec - 0) }; }); }
  return { id: String(a.id), km: a.km, time: Math.round(a.min * 60), pace: paceTxt(all.v), eq: paceTxt(all.ve), hr: a.hr ? Math.round(a.hr) : null, hrMax: a.hrMax ? Math.round(a.hrMax) : null, up: Math.round(a.elev || all.up), quarters: quarters.map(({ ve, ...x }) => x), fast: rk.slice(0, 2).map((x) => lab(x, 1)), slow: rk.slice(-2).reverse().map((x) => lab(x, 0)), fade, fadeTxt: fade <= -8 ? "calo netto nel finale: partenza troppo svelta, energia o tenuta da allenare" : fade <= -3 ? "un po' di calo nel finale, normale in gara" : fade >= 3 ? "hai chiuso più forte di come sei partito: gestione prudente e lucida" : "ritmo regolare dall'inizio alla fine", vs };
}
export async function debriefOf(env, id) {
  const g = (k) => env.KV.get(k, "json"), [RC, G, RX, RV, PR, FU, RT] = await Promise.all([g("races"), g("garmin_ext"), g("garmin_runs_ext"), g("race_reviews"), g("race_prep"), g("fuel_run"), g("routes")]), r = (RC || []).find((x) => x.id === id); if (!r) return {};
  const a = raceAct(r, G && G.activities), rt = (RT || []).find((x) => x.race === id), P = rt && a ? (await routesApi(env, rt.id)).plan : null;
  return { prep: (PR && PR[id]) || null, review: (RV && RV[id]) || null, auto: a ? analyse(a, ((RX && RX.list) || {})[a.id], P) : null, fuel: a && FU && FU[a.id] ? FU[a.id] : null, route: rt ? rt.id : null };
}
/** Dal Coach: "prep" prima, "race" dopo. */
export async function raceSave(env, k, b) {
  const L = (await env.KV.get("races", "json")) || [], r = L.find((x) => x.id === String(b.id)); if (!r) return { ok: false, msg: "gara non trovata: usa l'id scritto nel foglio" }; const key = k === "prep" ? "race_prep" : "race_reviews", M = (await env.KV.get(key, "json")) || {};
  if (k === "race" && r.date > romeDay()) return { ok: false, msg: "la gara non c'è ancora stata" };
  const o = k === "prep" ? { at: Date.now(), a: str(b.a, 160), b: str(b.b, 160), c: str(b.c, 160), plan: arr(b.plan, 6, 220), eat: str(b.eat, 300), cues: arr(b.cues, 3, 60) } : { at: Date.now(), sum: str(b.sum, 500), built: str(b.built, 400), body: str(b.body, 400), next: str(b.next, 300), prize: str(b.prize, 200), was: str(b.was, 300), good: arr(b.good, 4, 260), bad: arr(b.bad, 4, 260), why: str(b.why, 400), keep: str(b.keep, 200), change: arr(b.change, 2, 220), work: arr(b.work, 3, 240) };
  if (k === "prep" ? !o.a && !o.plan.length : !o.sum) return { ok: false, msg: k === "prep" ? "servono almeno l'obiettivo a o il piano" : "serve almeno sum" };
  M[r.id] = o; await env.KV.put(key, JSON.stringify(M)); return { ok: true, msg: k === "prep" ? "preparazione gara salvata" : "analisi della gara salvata" };
}
export async function raceLines(env) {
  const g = (k) => env.KV.get(k, "json"), d = romeDay(), [RC, RV, PR] = await Promise.all([g("races"), g("race_reviews"), g("race_prep")]), o = [];
  for (const r of (RC || []).filter((x) => x.date)) { const k = gap(d, r.date); if (k >= 0 && k <= 21 && !(PR && PR[r.id])) o.push(`🏁 Tra ${k} giorni ${r.name} (id ${r.id}): PREPARAZIONE DA FARE con lui, poi salvala con "prep".`);
    if (k < 0 && k >= -14 && !(RV && RV[r.id])) { const z = (await debriefOf(env, r.id)).auto; o.push(`🏁 ${r.name} corsa ${-k} giorni fa (id ${r.id}): ANALISI DA FARE. Prima chiedi a lui com'è andata, poi salvala con "race".`); if (z) o.push(`Fatti: ${Math.floor(z.time / 60)} minuti, ${z.pace}/km, equivalente ${z.eq}, battiti ${z.hr || "–"}. Quarti (equivalente e battiti): ${z.quarters.map((q) => `${q.eq} ${q.hr || "–"}`).join(", ")}. ${z.fadeTxt}. Più svelto: ${z.fast.map((x) => `km ${x.from}-${x.to} ${x.why}`).join(", ")}. Più lento: ${z.slow.map((x) => `km ${x.from}-${x.to} ${x.why}`).join(", ")}.${z.vs ? " Contro il piano: " + z.vs.map((v) => `${v.name} ${v.d > 0 ? "+" : ""}${Math.round(v.d / 60)} min`).join(", ") + "." : ""}`); } }
  return o;
}
