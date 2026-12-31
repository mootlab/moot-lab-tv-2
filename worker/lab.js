// 🔬 Il laboratorio: legge le corse già salvate e risponde a poche domande. Stesso giro, qualità dei dati, curva, tecnica, durata, clima, risposta.
// Regole: 1) dati misurati, calcolati e previsti sono sempre distinti; 2) sotto un numero minimo di corse NON si danno risposte;
// 3) due cose che vanno insieme non sono causa ed effetto, e lo scriviamo. Funzioni pure: niente dati personali nel codice.
import { cost, isRun, paceTxt, runMetrics, stamina } from "./metrics.js";

export const r1 = (x) => Math.round(x * 10) / 10, r3 = (x) => Math.round(x * 1000) / 1000;
export const avg = (v) => { v = v.filter((x) => x != null && !isNaN(x)); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; };
export const med = (v) => { v = v.filter((x) => x != null && !isNaN(x)).sort((a, b) => a - b); return v.length ? (v[(v.length - 1) >> 1] + v[v.length >> 1]) / 2 : null; };
export const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10);
export const gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / 864e5);
const day = (a) => a.start.slice(0, 10), n1 = (x) => String(r1(x)).replace(".", ",");
const M = (a, b) => { const k = Math.cos((a[0] * Math.PI) / 180), y = (a[0] - b[0]) * 111320, x = (a[1] - b[1]) * 111320 * k; return Math.sqrt(x * x + y * y); };

// ---------- 🩺 qualità dei dati ----------
/** Controlla sensori e GPS. hr/gps = false → quella parte non entra nelle analisi. */
export function quality(a, X) {
  const c = (X && X.chart) || {}, n = (c.km || []).length, o = { hr: true, gps: true, notes: [] }; if (n < 20) return { ...o, few: true };
  const dt = (a.min * 60) / (n - 1), sp = c.spd || [], mv = [...Array(n).keys()].filter((i) => sp[i] > 1.5);
  if (!c.hr || !c.hr.some((x) => x)) { o.hr = false; o.notes.push("Battiti non registrati: niente efficienza e deriva per questa corsa."); }
  else {
    const miss = c.hr.filter((x) => !x).length / n; if (miss > 0.15) { o.hr = false; o.notes.push(`Battiti mancanti per il ${Math.round(miss * 100)}% del tempo.`); }
    const near = c.cad ? mv.filter((i) => c.hr[i] && c.cad[i] > 140 && Math.abs(c.hr[i] - c.cad[i]) <= 3).length / (mv.length || 1) : 0;
    if (near > 0.45) { o.hr = false; o.notes.push("Battiti quasi uguali alla cadenza: è possibile che il sensore al polso abbia contato i passi."); }
    let j = 0; for (let i = 1; i < n; i++) if (i * dt > 240 && c.hr[i] && c.hr[i - 1] && Math.abs(c.hr[i] - c.hr[i - 1]) >= Math.max(22, dt * 1.1)) j++;
    if (j >= 3) { o.hr = false; o.notes.push(`${j} salti improvvisi dei battiti: stringi meglio l'orologio, due dita sopra il polso.`); }
  }
  if (sp.length) { const f = sp.filter((v) => v > 6.7).length; if (f >= 2) { o.gps = false; o.notes.push("Velocità impossibili in alcuni punti: segnale GPS disturbato."); } }
  const P = X.path || [];
  if (P.length === n) { let b = 0; for (let i = 1; i < n; i++) { const m = M(P[i - 1], P[i]), k = (c.km[i] - c.km[i - 1]) * 1000; if (m > 60 && m > k * 1.6 + 30) b++; } if (b >= 2) { o.gps = false; o.notes.push("La traccia fa dei salti: distanza e passo sono poco affidabili."); } }
  else if (!P.length && !/treadmill|indoor/i.test(a.type || "")) o.notes.push("Traccia GPS non disponibile.");
  return o;
}

// ---------- 🔁 stesso giro ----------
const thin = (P, n = 28) => (P.length <= n ? P : [...Array(n)].map((_, i) => P[Math.round((i * (P.length - 1)) / (n - 1))]));
const near = (A, B) => { const d = thin(A).map((p) => Math.min(...B.map((q) => M(p, q)))); return { m: avg(d), far: d.filter((x) => x > 160).length / d.length }; };
/** Stesso percorso: partenza vicina, lunghezza simile e tracce sovrapposte (anche al contrario). */
export function sameRoute(a, b) {
  if (!a.km || !b.km || a.P.length < 20 || b.P.length < 20 || Math.abs(a.km / b.km - 1) > 0.12 || M(a.P[0], b.P[0]) > 350) return false;
  const x = near(a.P, b.P); if (x.m > 75 || x.far > 0.12) return false; const y = near(b.P, a.P); return y.m <= 75 && y.far <= 0.12;
}
const reversed = (a, b) => { const q = (P, f) => P[Math.round((P.length - 1) * f)]; return M(q(a.P, 0.25), q(b.P, 0.75)) + M(q(a.P, 0.75), q(b.P, 0.25)) < M(q(a.P, 0.25), q(b.P, 0.25)) + M(q(a.P, 0.75), q(b.P, 0.75)) - 150; };
export function routesOf(A, L) {
  const R = [];
  for (const a of A.filter((x) => isRun(x) && x.km)) { const P = (L[a.id] || {}).path || []; if (P.length < 20) continue; const o = { id: a.id, d: day(a), km: a.km, P, up: Math.round(a.elev || 0) }, g = R.find((q) => sameRoute(o, q.ref)); if (g) g.runs.push({ id: a.id, rev: reversed(o, g.ref) }); else R.push({ ref: o, runs: [{ id: a.id, rev: false }] }); }
  return R;
}
/** Confronto tra due corse sullo stesso giro: dice solo quello che i numeri permettono. */
export function verdict(now, old) {
  const s = Math.round(1000 / now.ve - 1000 / old.ve), h = now.hr && old.hr ? now.hr - old.hr : null, W = now.feel != null && old.feel != null ? Math.abs(now.feel - old.feel) : null, sim = W != null && W <= 7;
  const ef = now.ef && old.ef ? r1((now.ef / old.ef - 1) * 100) : null, c = sim ? "A condizioni simili" : W == null ? "Meteo non confrontabile" : `Con ${Math.round(W)} gradi di differenza`;
  let t, k = 0;
  if (ef == null) t = `${s < -3 ? `più veloce di ${-s} secondi al km` : s > 3 ? `più lenta di ${s} secondi al km` : "stesso passo"}; senza battiti affidabili non dico di più`;
  else if (ef >= 2) { k = 1; t = `con lo stesso cuore hai fatto più strada (+${n1(ef)}%): ${sim ? "la base cresce" : "buon segno"}`; }
  else if (ef <= -2) { k = -1; t = `serve più cuore per lo stesso passo (${n1(ef)}%)${old.stop ? `, normale dopo ${old.stop} giorni senza correre` : ": stanchezza, caldo o poco sonno pesano così"}`; }
  else t = "rendimento uguale: base stabile";
  return { txt: `${c}: ${t}.`, k, pace: s, hr: h, ef };
}

// ---------- 📐 una corsa riassunta (resta in archivio per sempre) ----------
const pts = (a, c) => { const n = c.km.length, dt = (a.min * 60) / (n - 1); return c.km.map((k, i) => { const A = Math.max(0, i - 3), B = Math.min(n - 1, i + 3), dx = (c.km[B] - c.km[A]) * 1000, g = c.alt && dx >= 50 ? Math.max(-0.45, Math.min(0.45, (c.alt[B] - c.alt[A]) / dx)) : 0; return { t: i * dt, dt, k, v: (c.spd || [])[i] || 0, hr: (c.hr || [])[i], cad: (c.cad || [])[i], gct: (c.gct || [])[i], vo: (c.vo || [])[i], st: (c.stride || [])[i], pw: (c.pow || [])[i], alt: (c.alt || [])[i], g }; }); };
const T4 = ["cad", "gct", "vo", "st"];
/** Tecnica alla stessa velocità (vref ± 6%), solo in piano. */
const techAt = (P, vref) => { const q = P.filter((p) => p.t > 300 && Math.abs(p.v / vref - 1) <= 0.06 && Math.abs(p.g) < 0.02 && p.gct); return q.length >= 10 ? { ...Object.fromEntries(T4.map((k) => [k, r1(avg(q.map((p) => p[k])))])), n: q.length } : null; };
/** Durata: metri per battito a finestre di 10 minuti rispetto ai minuti 10-20. Il cedimento vale se resta anche nella finestra dopo. */
export function durable(P) {
  const T = P[P.length - 1].t; if (T < 2700) return null;
  const w = (x, f) => { const q = P.filter((p) => p.t >= x && p.t < x + 600 && p.v > 1.5); return q.length >= 6 ? f(q) : null; }, ef = (q) => { const h = avg(q.map((p) => p.hr)); return h ? (avg(q.map((p) => p.v * cost(p.g))) * 60) / h : null; };
  const b = w(600, ef), st = w(600, (q) => avg(q.map((p) => p.st))), gc = w(600, (q) => avg(q.map((p) => p.gct))), vv = w(600, (q) => avg(q.map((p) => p.v))); if (!b) return null;
  const R = []; for (let x = 1200; x + 540 <= T; x += 600) R.push({ min: x / 60, km: r1((P.find((p) => p.t >= x) || {}).k || 0), ef: r1((w(x, ef) / b - 1) * 100), st: st ? r1((w(x, (q) => avg(q.map((p) => p.st))) / st - 1) * 100) : null, gct: gc ? r1((w(x, (q) => avg(q.map((p) => p.gct))) / gc - 1) * 100) : null, v: r1((w(x, (q) => avg(q.map((p) => p.v))) / vv - 1) * 100) });
  const G = R.filter((x) => !isNaN(x.ef)); if (G.length < 2) return null;
  const i = G.findIndex((x, k) => x.ef <= -5 && (k === G.length - 1 || G[k + 1].ef <= -5)), hit = i >= 0 && i < G.length - (G.length > 2 ? 0 : 1) ? G[i] : null;
  return { min: Math.round(T / 60), at: hit ? hit.min : null, km: hit ? hit.km : null, end: G[G.length - 1], w: G.map((x) => [x.min, x.ef]) };
}
/** Salite riconosciute: almeno 20 metri di dislivello e 4% di media. */
export function climbs(P, kg) {
  const O = []; let s = -1;
  for (let i = 0; i <= P.length; i++) { const up = i < P.length && P[i].g > 0.025; if (up && s < 0) s = i; else if (!up && s >= 0) { if (i < P.length - 3 && P.slice(i, i + 3).some((p) => p.g > 0.025)) continue; const a = P[s], b = P[Math.min(i, P.length - 1)], m = (b.k - a.k) * 1000, h = b.alt - a.alt, t = b.t - a.t; if (h >= 20 && m > 80 && h / m >= 0.04 && t > 40) { const w = avg(P.slice(s, i).map((p) => p.pw)); O.push({ km: r1(a.k), m: Math.round(m), up: Math.round(h), g: r1((100 * h) / m), s: Math.round(t), vam: Math.round((h / t) * 3600), w: w ? Math.round(w) : null, wkg: w && kg ? r1(w / kg) : null, hr: Math.round(avg(P.slice(s, i).map((p) => p.hr)) || 0) || null }); } s = -1; } }
  return O;
}
export const DUR = [30, 60, 180, 300, 600, 1200, 1800, 3600];
/** Migliori sforzi continui. Dai dati pieni se ci sono (X.best), altrimenti dal grafico, solo dove è abbastanza fitto. */
export function bestOf(P, X) {
  if (X.best && X.best.v) return { v: X.best.v, w: X.best.w || {}, d: X.best.d || {}, src: "full" };
  const dt = P[1].t, v = {}, w = {};
  for (const D of DUR) { const n = Math.round(D / dt); if (n < 4 || n >= P.length) continue; let b = 0, bw = 0; for (let i = n; i < P.length; i++) { b = Math.max(b, ((P[i].k - P[i - n].k) * 1000) / (n * dt)); const q = avg(P.slice(i - n, i).map((p) => p.pw)); if (q) bw = Math.max(bw, q); } v[D] = r3(b); if (bw) w[D] = Math.round(bw); }
  return { v, w, d: {}, src: "chart" };
}
export function digest(a, X, wx, { vref, kg, plan, cap, fuel, note } = {}) {
  const c = X && X.chart; if (!isRun(a) || !c || (c.km || []).length < 20 || !a.min) return null;
  const Q = quality(a, X), P = pts(a, c), m = Q.gps ? runMetrics(a, X, wx) : null, D = P.length ? P[P.length - 1].t : 0, B = Q.gps ? bestOf(P, X) : null;
  const o = { id: String(a.id), d: day(a), h: a.start.slice(11, 16), name: String(a.name || "Corsa").slice(0, 60), km: a.km, min: Math.round(a.min), pace: paceTxt((a.km * 1000) / (a.min * 60)), hr: a.hr ? Math.round(a.hr) : null, up: Math.round(a.elev || 0), load: a.load ? Math.round(a.load) : null, pw: a.pw || null, shoe: ((X.gear || [])[0] || {}).name || null, q: Q };
  if (wx && wx.t != null) Object.assign(o, { t: wx.t, feel: wx.feel ?? wx.t, wind: wx.wind, hum: wx.hum ?? null });
  if (m) Object.assign(o, { eq: m.eq.eq, ve: r3(m.eq.v), ef: Q.hr && m.ef ? m.ef : null, drift: Q.hr ? m.drift ?? null : null });
  if (vref && Q.gps) o.tec = techAt(P, vref);
  if (Q.gps && D >= 2400 && vref) { const f = (lo, hi) => { const q = P.filter((p) => p.t >= D * lo && p.t < D * hi && Math.abs(p.v / avg(P.filter((x) => x.v > 1.5).map((x) => x.v)) - 1) <= 0.07 && p.gct); return q.length >= 8 ? q : null; }, A = f(0.12, 0.4), Z = f(0.7, 0.97); if (A && Z) o.tired = Object.fromEntries(T4.map((k) => [k, r1((avg(Z.map((p) => p[k])) / avg(A.map((p) => p[k])) - 1) * 100)])); }
  if (Q.hr && Q.gps) { const u = durable(P); if (u) o.dur = u; }
  if (Q.gps) { const s = climbs(P, kg); if (s.length) o.climb = s.sort((x, y) => y.up - x.up).slice(0, 5); }
  if (B) o.best = B;
  if (plan) o.plan = comply(plan, a, P, cap);
  { const h = ((c.alt || []).filter((x) => x != null)); if (h.length) o.alt = Math.round(avg(h)); }
  if (fuel) o.fuel = fuel; if (note && note.rpe) o.rpe = note.rpe;
  return o;
}
// ---------- ✅ programmato contro fatto ----------
export function comply(p, a, P, cap) {
  const want = p.min || (p.km ? Math.round(p.km * 7) : null), pct = want ? Math.round((a.min / want) * 100) : null, soft = ["easy", "long"].includes(p.kind), hs = P.filter((x) => x.hr && x.t > 300), over = soft && cap && hs.length ? Math.round((100 * hs.filter((x) => x.hr > cap).length) / hs.length) : null;
  const t = []; if (pct != null) t.push(pct < 80 ? `più corta del previsto (${Math.round(a.min)} minuti su ${want})` : pct > 120 ? `più lunga del previsto (${Math.round(a.min)} minuti su ${want})` : `durata giusta (${Math.round(a.min)} minuti su ${want})`);
  if (over != null) t.push(over <= 12 ? "battiti sotto il limite" : `${over}% del tempo sopra i ${cap} battiti`);
  return { id: p.id, kind: p.kind, ses: p.ses || null, want, pct, over, ok: (pct == null || (pct >= 80 && pct <= 120)) && (over == null || over <= 12), txt: t.join(", ") };
}

// ---------- 🧪 test ----------
export const TESTS = {
  t_aer: ["Test aerobico", "a cuore fisso", "passo equivalente nei minuti centrali, a parità di battiti"], t_1k: ["Test 1 km", "velocità", "miglior chilometro"], t_5k: ["Test 5 km", "motore", "migliori 5 km"],
  t_soglia: ["Test soglia 30'", "soglia", "passo e battiti medi degli ultimi 20 minuti"], t_salita: ["Test salita 10'", "salita", "metri di salita all'ora"],
};
export function testResult(ses, a, X) {
  const c = X && X.chart; if (!c || !TESTS[ses]) return null; const P = pts(a, c), D = P[P.length - 1].t, B = bestOf(P, X);
  const w = (n) => { let b = null; const k = Math.round(n / P[1].t); for (let i = k; i < P.length; i++) { const v = (P[i].k - P[i - k].k) * 1000 / (P[i].t - P[i - k].t); if (!b || v > b.v) b = { v, q: P.slice(i - k, i + 1) }; } return b; };
  if (ses === "t_aer") { const q = P.filter((p) => p.t >= 720 && p.t < Math.min(D - 240, 1920) && p.v > 1.5 && p.hr); if (q.length < 15) return null; const v = avg(q.map((p) => p.v * cost(p.g))), h = Math.round(avg(q.map((p) => p.hr))); return { v: r3(v / h), txt: `${paceTxt(v)}/km a ${h} battiti`, up: true, val: r3((v * 60) / h) }; }
  if (ses === "t_1k" || ses === "t_5k") { const m = ses === "t_1k" ? 1000 : 5000, s = B.d[m] || (ses === "t_5k" && a.km >= 5 ? Math.round(5000 / Math.max(...[1200, 1800].map((x) => B.v[x] || 0))) : null); return s && isFinite(s) ? { val: s, txt: `${Math.floor(s / 60)}:${String(Math.round(s % 60)).padStart(2, "0")}`, up: false } : null; }
  if (ses === "t_soglia") { const b = w(1800); if (!b) return null; const L = b.q.slice(Math.floor(b.q.length / 3)); return { val: r3(avg(L.map((p) => p.v * cost(p.g)))), txt: `${paceTxt(avg(L.map((p) => p.v * cost(p.g))))}/km · ${Math.round(avg(L.map((p) => p.hr)))} battiti`, up: true }; }
  const b = (() => { let z = null; const k = Math.round(600 / P[1].t); for (let i = k; i < P.length; i++) { const h = P[i].alt - P[i - k].alt; if (!z || h > z.h) z = { h, t: P[i].t - P[i - k].t, q: P.slice(i - k, i + 1) }; } return z; })();
  return b && b.h > 20 ? { val: Math.round((b.h / b.t) * 3600), txt: `${Math.round((b.h / b.t) * 3600)} metri all'ora`, up: true } : null;
}

// ---------- 🧬 letture d'insieme ----------
const share = (a, b) => (a && b ? r1((a / b - 1) * 100) : null);
/** Tecnica: ultime 5 corse contro le precedenti, alla stessa velocità, e quanto cambia da stanchi. */
export function techView(R, vref) {
  const T = R.filter((r) => r.tec), now = T.slice(-5), was = T.slice(0, -5).slice(-20), F = R.filter((r) => r.tired).slice(-12), mean = (Q, k, f) => { const v = avg(Q.map((r) => r[f][k])); return v == null ? null : r1(v); };
  if (T.length < 4) return { few: T.length };
  return { vref: paceTxt(vref), n: T.length, now: Object.fromEntries(T4.map((k) => [k, mean(now, k, "tec")])), was: was.length >= 4 ? Object.fromEntries(T4.map((k) => [k, mean(was, k, "tec")])) : null, nNow: now.length, nWas: was.length, s: T.slice(-40).map((r) => [r.d, r.tec.cad, r.tec.gct, r.tec.vo, r.tec.st]), tired: F.length >= 3 ? { n: F.length, ...Object.fromEntries(T4.map((k) => [k, mean(F, k, "tired")])) } : null };
}
/** Curva: migliori sforzi degli ultimi 90 giorni e di sempre (nelle corse in archivio). */
export function curveView(R, today, lthr, kg) {
  const from = add(today, -90), U = R.filter((r) => r.best && r.q.gps), pick = (Q, f, D) => Q.reduce((b, r) => ((r.best[f] || {})[D] > (b ? b.x : 0) ? { x: r.best[f][D], d: r.d, id: r.id, hr: r.hr } : b), null);
  const row = (D) => { const a = pick(U.filter((r) => r.d > from), "v", D), z = pick(U, "v", D), w = pick(U.filter((r) => r.d > from), "w", D), wz = pick(U, "w", D); return { s: D, now: a && { pace: paceTxt(a.x), v: a.x, d: a.d, id: a.id }, all: z && { pace: paceTxt(z.x), v: z.x, d: z.d, id: z.id }, w: w ? w.x : null, wAll: wz ? wz.x : null, wkg: w && kg ? r1(w.x / kg) : null }; };
  const rows = DUR.map(row), fit = (f, k) => { const p = rows.filter((x) => x.s >= 180 && x.s <= 1200 && (f === "v" ? x.now : x.w)).map((x) => [x.s, (f === "v" ? x.now.v : x.w) * x.s]); if (p.length < 3) return null; const mx = avg(p.map((q) => q[0])), my = avg(p.map((q) => q[1])), b = p.reduce((s, q) => s + (q[0] - mx) * (q[1] - my), 0) / p.reduce((s, q) => s + (q[0] - mx) ** 2, 0); return b > 0 ? { x: b, extra: Math.round(my - b * mx) } : null; };
  const cs = fit("v"), cp = fit("w"), hard = rows.filter((x) => x.now && x.s >= 180 && x.s <= 1200).some((x) => { const r = R.find((q) => q.id === x.now.id); return r && r.plan && /^t_/.test(r.plan.ses || ""); });
  return { rows, cs: cs ? paceTxt(cs.x) : null, cp: cp ? Math.round(cp.x) : null, tested: hard, full: U.filter((r) => r.best.src === "full").length, n: U.length };
}
export function durView(R) {
  const L = R.filter((r) => r.dur), P = L.slice(-12); if (P.length < 3) return { few: P.length, runs: P.map((r) => ({ id: r.id, d: r.d, tot: r.km, ...r.dur })) };
  const held = P.map((r) => r.dur.at || r.dur.min); return { n: P.length, med: Math.round(med(held)), max: Math.max(...held), runs: P.map((r) => ({ id: r.id, d: r.d, tot: r.km, ...r.dur })).reverse() };
}
/** Clima: solo corse regolari e fuori dalla ripartenza, per non scambiare lo stop con il freddo. */
export function climaView(R, stop) {
  const Q = R.filter((r) => r.ef && r.feel != null && (!stop || r.d < stop) && r.up / r.km < 15), B = [["Fresco", "sotto i 10°", -40, 10], ["Mite", "10-18°", 10, 18], ["Caldo", "oltre 18°", 18, 60]].map(([n, t, a, b]) => { const v = Q.filter((r) => r.feel >= a && r.feel < b); return { n, t, runs: v.length, rpe: v.filter((r) => r.rpe).length >= 3 ? r1(avg(v.filter((r) => r.rpe).map((r) => r.rpe))) : null, ef: v.length >= 4 ? r3(avg(v.map((r) => r.ef))) : null, hr: v.length >= 4 ? Math.round(avg(v.map((r) => r.hr))) : null, drift: v.length >= 4 && avg(v.map((r) => r.drift)) != null ? r1(avg(v.map((r) => r.drift))) : null }; });
  // umidità e quota: contano solo se ci sono almeno 4 corse per fascia
  const by = (k, G) => G.map(([n, a, b]) => { const v = Q.filter((r) => r[k] != null && r[k] >= a && r[k] < b); return { n, runs: v.length, ef: v.length >= 4 ? r3(avg(v.map((r) => r.ef))) : null }; }), H = by("hum", [["Aria secca, sotto 60%", 0, 60], ["Normale, 60-80%", 60, 80], ["Umida, oltre 80%", 80, 101]]), Z = by("alt", [["Pianura, sotto 300 m", -100, 300], ["Collina, 300-1000 m", 300, 1000], ["Montagna, oltre 1000 m", 1000, 5000]]);
  const cell = Q.filter((r) => r.hum != null).reduce((o, r) => { const k = Math.floor(r.feel / 6) * 6; (o[k] = o[k] || []).push(r); return o; }, {}), top = Object.entries(cell).filter(([, v]) => v.length >= 4).map(([k, v]) => ({ a: +k, b: +k + 6, n: v.length, ef: avg(v.map((r) => r.ef)), hum: Math.round(avg(v.map((r) => r.hum))) })).sort((x, y) => y.ef - x.ef), best = top.length >= 2 ? { a: top[0].a, b: top[0].b, n: top[0].n, hum: top[0].hum } : null;
  const ok = B.filter((x) => x.ef); return { hum: H, alt: Z, best, rows: B, n: Q.length, diff: ok.length >= 2 ? { a: ok[0].n, b: ok[ok.length - 1].n, pct: share(ok[ok.length - 1].ef, ok[0].ef) } : null };
}
export function shoeView(R, stop) {
  const S = {}; for (const r of R) if (r.shoe) (S[r.shoe] = S[r.shoe] || []).push(r);
  return Object.entries(S).map(([n, v]) => { const q = v.filter((r) => !stop || r.d < stop), E = q.filter((r) => r.ef), T = q.filter((r) => r.tec); return { n, runs: v.length, km: r1(v.reduce((s, r) => s + r.km, 0)), last: v[v.length - 1].d, used: q.length, ef: E.length >= 4 ? r3(avg(E.map((r) => r.ef))) : null, gct: T.length >= 4 ? Math.round(avg(T.map((r) => r.tec.gct))) : null, cad: T.length >= 4 ? Math.round(avg(T.map((r) => r.tec.cad))) : null, feel: E.length ? Math.round(avg(E.map((r) => r.feel))) : null }; }).sort((a, b) => b.last.localeCompare(a.last));
}
export function climbView(R, A, today, race, kg) {
  const C = R.flatMap((r) => (r.climb || []).map((c) => ({ ...c, id: r.id, d: r.d }))), best = (f) => C.filter((c) => c[f]).sort((a, b) => b[f] - a[f])[0] || null, W = A.filter((a) => isRun(a) && a.km && day(a) > add(today, -28)), km = W.reduce((s, a) => s + a.km, 0), up = W.reduce((s, a) => s + (a.elev || 0), 0);
  return { n: C.length, top: C.sort((a, b) => b.up - a.up).slice(0, 6), vam: best("vam"), wkg: best("wkg"), kg: kg || null, mi: km ? Math.round(up / km) : null, km: r1(km), up: Math.round(up), race: race && race.km ? { name: race.name, d: race.date, mi: Math.round((race.dplus || 0) / race.km) } : null };
}
/** Cosa funziona su di te: blocchi di 4 settimane di tutta la storia, e recupero nelle notti dopo i carichi forti. */
export function response(LIFE, DAYS, stop) {
  const E = LIFE.filter((a) => isRun(a) && a.km >= 3 && a.min >= 20 && a.hr >= 115 && a.hr <= 162 && (a.elev || 0) / a.km < 14), ef = (v) => (v.length >= 4 ? med(v.map((a) => (a.km * 1000) / a.min / a.hr)) : null), out = {};
  if (LIFE.length) {
    const B = [], last = day(LIFE[LIFE.length - 1]);
    for (let e = last; e > day(LIFE[0]); e = add(e, -28)) { const s = add(e, -28), I = (a) => day(a) > s && day(a) <= e, R = LIFE.filter((a) => isRun(a) && a.km && I(a)), hrs = R.filter((a) => a.hr); if (R.length < 4) { B.unshift(null); continue; } B.unshift({ to: e, n: R.length, wk: r1(R.reduce((x, a) => x + a.km, 0) / 4), per: r1(R.length / 4), long: r1(Math.max(...R.map((a) => a.km))), up: Math.round(R.reduce((x, a) => x + (a.elev || 0), 0) / 4), hard: hrs.length ? Math.round((100 * hrs.filter((a) => a.hr > 158).length) / hrs.length) : null, ef: ef(E.filter(I)) }); }
    const G = []; for (let i = 0; i + 1 < B.length; i++) if (B[i] && B[i + 1] && B[i].ef && B[i + 1].ef) G.push({ ...B[i], gain: r1((B[i + 1].ef / B[i].ef - 1) * 100) });
    out.blocks = G.length;
    if (G.length >= 12) { const S = [...G].sort((a, b) => b.gain - a.gain), k = Math.floor(S.length / 3), m = (v) => ({ wk: r1(avg(v.map((x) => x.wk))), per: r1(avg(v.map((x) => x.per))), long: r1(avg(v.map((x) => x.long))), up: Math.round(avg(v.map((x) => x.up))), hard: Math.round(avg(v.map((x) => x.hard)) || 0), gain: r1(avg(v.map((x) => x.gain))) }); out.top = m(S.slice(0, k)); out.low = m(S.slice(-k)); out.k = k; }
  }
  const D = Object.fromEntries((DAYS || []).filter((x) => x.date && (!stop || x.date < stop)).map((x) => [x.date, x])), A = LIFE.filter((a) => isRun(a) && a.load && D[day(a)]), th = A.length >= 12 ? A.map((a) => a.load).sort((x, y) => x - y)[Math.floor(A.length * 0.65)] : null;
  if (th) { const H = A.filter((a) => a.load >= th), base = { hrv: med(Object.values(D).map((x) => x.hrv)), rhr: med(Object.values(D).map((x) => x.rhr)) }; out.rec = { n: H.length, th: Math.round(th), base: { hrv: Math.round(base.hrv), rhr: Math.round(base.rhr) }, days: [1, 2, 3].map((i) => { const v = H.map((a) => D[add(day(a), i)]).filter(Boolean); return { i, n: v.length, hrv: avg(v.map((x) => x.hrv)) == null ? null : r1(avg(v.map((x) => x.hrv)) - base.hrv), rhr: avg(v.map((x) => x.rhr)) == null ? null : r1(avg(v.map((x) => x.rhr)) - base.rhr) }; }) }; }
  return out;
}
/** La tua normalità, mese per mese. */
export function baseline(DAYS, HIST) {
  const m = {}; for (const x of DAYS || []) if (x.date) (m[x.date.slice(0, 7)] = m[x.date.slice(0, 7)] || []).push(x);
  const o = Object.entries(m).filter(([, v]) => v.length >= 7).map(([k, v]) => ({ m: k, n: v.length, rhr: Math.round(med(v.map((x) => x.rhr))) || null, hrv: Math.round(med(v.map((x) => x.hrv))) || null, sleep: med(v.map((x) => x.sleepSec)) ? r1(med(v.map((x) => x.sleepSec)) / 3600) : null, stress: Math.round(med(v.map((x) => x.stress))) || null }));
  const old = {}; for (const [d, v] of (HIST && HIST.rhrWeekly) || []) if (!m[d.slice(0, 7)]) (old[d.slice(0, 7)] = old[d.slice(0, 7)] || []).push(v);
  return [...Object.entries(old).map(([k, v]) => ({ m: k, rhr: Math.round(med(v)), hrv: null, sleep: null, stress: null })), ...o].sort((a, b) => a.m.localeCompare(b.m)).slice(-13);
}
/** La storia: anni, tappe, pause lunghe. Solo fatti presi dalle attività. */
export function story(LIFE) {
  const R = LIFE.filter((a) => isRun(a) && a.km); if (!R.length) return null; const Y = {}, E = [], put = (d, icon, t, id) => E.push({ d, icon, t, ...(id ? { id: String(id) } : {}) });
  for (const a of R) { const y = day(a).slice(0, 4), o = (Y[y] = Y[y] || { y, n: 0, km: 0, up: 0, min: 0, long: 0, days: new Set() }); o.n++; o.km += a.km; o.up += a.elev || 0; o.min += a.min; o.long = Math.max(o.long, a.km); o.days.add(day(a)); }
  put(day(R[0]), "🏁", `Prima corsa registrata: ${n1(R[0].km)} km`);
  let L = 0, U = 0; for (const a of R) { for (const k of [10, 21, 30, 42, 50]) if (a.km >= k && L < k) put(day(a), "🛣", `Primi ${k} km (${n1(a.km)})`, a.id); L = Math.max(L, a.km); for (const k of [500, 1000, 2000]) if ((a.elev || 0) >= k && U < k) put(day(a), "⛰", `Primi ${k} metri di salita in una corsa (${Math.round(a.elev)})`, a.id); U = Math.max(U, a.elev || 0); }
  for (let i = 1; i < R.length; i++) { const g = gap(day(R[i - 1]), day(R[i])); if (g >= 28) put(day(R[i]), "⏸", `Ripartenza dopo ${g >= 60 ? Math.round(g / 30) + " mesi" : g + " giorni"} senza corse`); }
  const mo = {}; for (const a of R) mo[day(a).slice(0, 7)] = (mo[day(a).slice(0, 7)] || 0) + a.km; const bm = Object.entries(mo).sort((a, b) => b[1] - a[1])[0]; put(bm[0] + "-28", "🔥", `Il mese con più chilometri: ${Math.round(bm[1])} km`);
  const lng = [...R].sort((a, b) => b.km - a.km)[0], hi = [...R].sort((a, b) => (b.elev || 0) - (a.elev || 0))[0]; put(day(lng), "🏆", `La corsa più lunga: ${n1(lng.km)} km`, lng.id); if (hi.elev > 300) put(day(hi), "🏔", `La corsa con più salita: ${Math.round(hi.elev)} metri`, hi.id);
  // i periodi di corsa costante: quanto durano prima di uno stop
  const runs = []; let s = R[0]; for (let i = 1; i <= R.length; i++) if (i === R.length || gap(day(R[i - 1]), day(R[i])) >= 21) { const w = gap(day(s), day(R[i - 1])) / 7; if (w >= 2) runs.push(r1(w)); s = R[i]; }
  const u = {}; return { from: day(R[0]), tot: { n: R.length, km: Math.round(R.reduce((x, a) => x + a.km, 0)), up: Math.round(R.reduce((x, a) => x + (a.elev || 0), 0)) }, years: Object.values(Y).map((o) => ({ y: o.y, n: o.n, km: Math.round(o.km), up: Math.round(o.up), h: Math.round(o.min / 60), long: r1(o.long), days: o.days.size })), ev: E.filter((x) => { const k = x.d + x.t; return u[k] ? false : (u[k] = 1); }).sort((a, b) => b.d.localeCompare(a.d)).slice(0, 60), streaks: runs.length >= 3 ? { n: runs.length, med: Math.round(med(runs.slice(0, -1))), max: Math.round(Math.max(...runs)) } : null, months: Object.keys(mo).sort().slice(-24).map((m) => { const v = R.filter((a) => day(a).slice(0, 7) === m), e = v.filter((a) => a.km >= 3 && a.hr >= 115 && a.hr <= 162 && (a.elev || 0) / a.km < 14); return { m, n: v.length, km: Math.round(mo[m]), up: Math.round(v.reduce((x, a) => x + (a.elev || 0), 0)), h: r1(v.reduce((x, a) => x + a.min, 0) / 60), long: r1(Math.max(...v.map((a) => a.km))), ef: e.length >= 2 ? r3(med(e.map((a) => (a.km * 1000) / a.min / a.hr))) : null }; }) };
}

// ---------- 🧱 tutto insieme ----------
export function build({ G, L, W, PLAN, CFG, RACES, LIFE, HIST, ARCH, NOTES, FUEL, REC, today }) {
  const A = ((G && G.activities) || []).filter((a) => a.start && a.id), runs = A.filter(isRun), ids = new Set(A.map((a) => String(a.id))), old = ((LIFE && LIFE.list) || []).filter((a) => a.start && !ids.has(String(a.id))), ALL = [...old, ...A].sort((a, b) => a.start.localeCompare(b.start));
  const wOf = (d) => { const w = ((G && G.weights) || []).filter((x) => x.date <= d).pop() || ((G && G.weights) || [])[0]; return w ? w.kg : null; }, vref = med(runs.filter((a) => a.min >= 20).slice(-25).map((a) => (a.km * 1000) / (a.min * 60))), cap = +((CFG && CFG.easyHi) || 0) || null;
  const stop = REC && REC.date ? REC.date : null, arch = { ...(ARCH || {}) };
  for (const a of runs) { const X = L[a.id]; if (!X) continue; const plan = (PLAN || []).filter((p) => p.d === day(a) && ["easy", "long", "quality", "hills", "trail"].includes(p.kind) && !p.off).sort((x, y) => Math.abs((x.min || 0) - a.min) - Math.abs((y.min || 0) - a.min))[0], g = digest(a, X, (W || {})[a.id], { vref, kg: wOf(day(a)), plan, cap, fuel: (FUEL || {})[a.id], note: (NOTES || {})[a.id] }); if (!g) continue; if (g.plan && g.plan.ses) g.plan.ses = g.plan.ses.replace(/^p_(1k|5k)$/, "t_$1"); if (g.plan && /^t_/.test(g.plan.ses || "")) g.test = { ses: g.plan.ses, ...(testResult(g.plan.ses, a, X) || { txt: "non riuscito: servono dati completi", bad: true }) }; arch[g.id] = g; }
  const R = Object.values(arch).sort((a, b) => (a.d + a.h).localeCompare(b.d + b.h)), byId = Object.fromEntries(R.map((r) => [r.id, r]));
  const routes = routesOf(runs, L).filter((g) => g.runs.length >= 2).map((g) => { const v = g.runs.map((x) => ({ ...byId[x.id], rev: x.rev })).filter((x) => x.id && x.ve), l = v[v.length - 1], p = v.slice(0, -1); if (v.length < 2) return null; const pr = p[p.length - 1], idle = (o) => { const S = R.filter((r) => r.d >= o.d && r.d <= l.d); let g = 0; for (let i = 1; i < S.length; i++) g = Math.max(g, gap(S[i - 1].d, S[i].d)); return { ...o, stop: g >= 21 ? g : 0 }; }, best = p.filter((x) => x.ef).sort((a, b) => b.ef - a.ef)[0]; return { ref: g.ref.id, km: r1(avg(v.map((x) => x.km))), up: Math.round(avg(v.map((x) => x.up))), n: v.length, runs: v.map(({ id, d, km, pace, eq, hr, ef, drift, feel, rev, shoe }) => ({ id, d, km, pace, eq, hr, ef, drift, feel: feel ?? null, rev, shoe })).reverse(), last: verdict(l, idle(pr)), lastTo: pr.d, best: best && best.id !== pr.id ? { ...verdict(l, idle(best)), d: best.d } : null }; }).filter(Boolean).sort((a, b) => b.runs[0].d.localeCompare(a.runs[0].d));
  const nx = (RACES || []).filter((r) => r.date >= today && r.trail).sort((a, b) => a.date.localeCompare(b.date))[0], kg = wOf(today), life = ALL.filter((a) => a.min), C = R.filter((r) => r.plan), last28 = C.filter((r) => r.d > add(today, -28));
  const tests = R.filter((r) => r.test).map((r) => ({ id: r.id, d: r.d, ...r.test })), warn = R.filter((r) => r.q.notes.length).slice(-6).reverse().map((r) => ({ id: r.id, d: r.d, name: r.name, notes: r.q.notes }));
  const out = { v: 1, today, n: R.length, vref: paceTxt(vref), routes, tech: techView(R, vref), curve: curveView(R, today, ((G.profile || {}).lthr), kg), dur: durView(R), clima: { ...climaView(R, stop), acc: (G.profile || {}).acc || null }, shoes: shoeView(R, stop), climb: climbView(R, A, today, nx, kg), resp: response(life, G.days, stop), base: baseline(G.days, HIST), story: story(life), tests, quality: { bad: R.filter((r) => !r.q.hr || !r.q.gps).length, n: R.length, list: warn }, comply: { n: last28.length, ok: last28.filter((r) => r.plan.ok).length, list: C.slice(-8).reverse().map((r) => ({ id: r.id, d: r.d, ...r.plan })) }, stamina: stamina(A, today), back: !!(stop && gap(stop, today) < 100) };
  return { out, arch };
}
