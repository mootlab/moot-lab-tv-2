// 🔬 Lettura fine delle corse, dai grafici Garmin già salvati: passo equivalente, deriva del cuore, efficienza, pendenze, tenuta.
// Sono STIME, utili per confrontare te con te nel tempo. Costo della corsa in pendenza: Minetti e altri, J Appl Physiol 2002.
const r1 = (x) => Math.round(x * 10) / 10, avg = (v) => (v.length ? v.reduce((a, b) => a + b, 0) / v.length : null), cl = (x, a, b) => Math.max(a, Math.min(b, x));
const DEG = { nord: 0, "nord-est": 45, est: 90, "sud-est": 135, sud: 180, "sud-ovest": 225, ovest: 270, "nord-ovest": 315 };
export const isRun = (a) => /running|trail|treadmill|track/i.test((a && a.type) || "");
/** Quanto costa correre a pendenza i rispetto al piano. In discesa il guadagno vero è più piccolo di quello di laboratorio: lo limito. */
export const cost = (i) => { i = cl(i, -0.4, 0.4); return Math.max(i < 0 ? 0.88 : 1, (155.4 * i ** 5 - 30.4 * i ** 4 - 43.3 * i ** 3 + 46.3 * i ** 2 + 19.5 * i + 3.6) / 3.6); };
/** Rallentamento stimato dal caldo (quota della velocità). Sotto i 12 gradi percepiti niente. */
export const heat = (t) => (t == null || t <= 12 ? 0 : Math.min(0.15, (Math.min(t, 25) - 12) * 0.0035 + Math.max(0, t - 25) * 0.007));
export const paceTxt = (v) => { if (!(v > 0.5)) return null; const s = Math.round(1000 / v); return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0"); };

/** Punti della corsa con pendenza lisciata su circa 150 metri. */
function points(a, c, path) {
  const n = (c.km || []).length; if (n < 20 || !c.spd || !a.min) return [];
  const dt = (a.min * 60) / (n - 1), P = [], hasP = Array.isArray(path) && path.length === n;
  for (let i = 0; i < n; i++) {
    const A = Math.max(0, i - 3), B = Math.min(n - 1, i + 3), dx = (c.km[B] - c.km[A]) * 1000, g = c.alt && c.alt[A] != null && c.alt[B] != null && dx >= 50 ? cl((c.alt[B] - c.alt[A]) / dx, -0.45, 0.45) : 0;
    let dir = null; if (hasP && path[A] && path[B]) { const y = path[B][0] - path[A][0], x = (path[B][1] - path[A][1]) * Math.cos((path[A][0] * Math.PI) / 180); if (Math.abs(x) + Math.abs(y) > 1e-5) dir = Math.atan2(x, y); }
    P.push({ t: i * dt, dt, v: c.spd[i] || 0, hr: c.hr ? c.hr[i] : null, cad: c.cad ? c.cad[i] : null, g, dir });
  }
  return P;
}
export function runMetrics(a, X, wx) {
  if (!isRun(a) || !X || !X.chart) return null;
  const P = points(a, X.chart, X.path), M = P.filter((p) => p.v > 0.8); if (M.length < 15) return null;
  const v = avg(M.map((p) => p.v)), vg = avg(M.map((p) => p.v * cost(p.g))), o = { v, vg };
  // vento: spesa dell'aria con e senza, nella direzione di corsa (a terra arriva circa metà del vento misurato a 10 metri)
  let fw = 0; const W = wx && wx.t != null ? wx : null;
  if (W && W.wind >= 4 && W.dir in DEG && M.some((p) => p.dir != null)) { const from = (DEG[W.dir] * Math.PI) / 180, w = (W.wind / 3.6) * 0.5; fw = avg(M.filter((p) => p.dir != null).map((p) => { const h = p.v + w * Math.cos(p.dir - from); return 0.0016 * (h * Math.abs(h) - p.v * p.v); })); }
  const fh = W ? heat(W.feel != null ? W.feel : W.t) : 0, ve = vg * (1 + fw + fh), sec = (x, y) => Math.round(1000 / x - 1000 / y);
  o.eq = { pace: paceTxt(v), eq: paceTxt(ve), v: ve, up: sec(v, vg), wind: sec(vg, vg * (1 + fw)), heat: sec(vg * (1 + fw), ve), wx: !!W };
  // deriva: metri per battito nella prima e nella seconda metà, senza partenza e finale; solo corse regolari
  const T = P.length ? P[P.length - 1].t : 0, S = P.filter((p) => p.t > 360 && p.t < T - 180 && p.v > 1.5 && p.hr > 90), span = S.length ? S[S.length - 1].t - S[0].t : 0;
  if (S.length >= 40 && span >= 1300) {
    const mid = S[0].t + span / 2, ef = (q) => (avg(q.map((p) => p.v * cost(p.g))) * 60) / avg(q.map((p) => p.hr)), A = ef(S.filter((p) => p.t < mid)), B = ef(S.filter((p) => p.t >= mid)), sp = S.map((p) => p.v), m = avg(sp), cv = Math.sqrt(avg(sp.map((x) => (x - m) ** 2))) / m;
    o.ef = Math.round(ef(S) * 1000) / 1000; if (cv < 0.16) o.drift = r1((1 - B / A) * 100);
  }
  // pendenze: tempo, passo e cammino
  const bins = [["discesa ripida", -1, -0.1], ["discesa", -0.1, -0.03], ["piano", -0.03, 0.03], ["salita", 0.03, 0.1], ["salita ripida", 0.1, 1]];
  o.g = bins.map(([n, lo, hi]) => { const q = P.filter((p) => p.g > lo && p.g <= hi && p.v > 0.3); return { n, s: Math.round(q.reduce((s, p) => s + p.dt, 0)), m: Math.round(q.reduce((s, p) => s + p.v * p.dt, 0)), up: Math.round(q.reduce((s, p) => s + p.v * p.dt * p.g, 0)), walk: Math.round(q.filter((p) => p.v < 1.9 && (p.cad == null || p.cad < 140)).reduce((s, p) => s + p.dt, 0)) }; });
  return o;
}
/** Tenuta: quanto sei preparato a reggere una distanza, dai km settimanali (due terzi) e dal lungo (un terzo). Riferimenti indicativi. */
const NEED = [["Trail 16 km", 28, 13], ["Mezza maratona", 35, 17], ["Trail 30 km", 45, 22], ["50 km", 60, 32], ["60 km e oltre", 70, 38]];
export function stamina(A, today) {
  const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10), from = add(today, -56), R = A.filter((a) => isRun(a) && a.km && a.start.slice(0, 10) > from), wk = r1(R.reduce((s, a) => s + a.km, 0) / 8), long = r1(Math.max(0, ...R.map((a) => a.km)));
  return { wk, long, list: NEED.map(([n, w, l]) => ({ n, w, l, pct: Math.round((Math.min(1, wk / w) * 2 + Math.min(1, long / l)) * 33.34) })) };
}
/** Tutto insieme, per pagine e foglio del Coach. */
export async function metricsApi(env) {
  const [G, RX, W, K] = await Promise.all([env.KV.get("garmin_ext", "json"), env.KV.get("garmin_runs_ext", "json"), env.KV.get("act_weather", "json"), env.KV.get("plan", "json")]);
  const A = ((G && G.activities) || []).filter((a) => a.start && a.id), L = (RX && RX.list) || {}, today = new Date().toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
  const hard = new Set((K || []).filter((p) => ["quality", "hills"].includes(p.kind)).map((p) => p.d));
  const runs = A.filter(isRun).map((a) => { const m = runMetrics(a, L[a.id], (W || {})[a.id]); return m && { id: a.id, d: a.start.slice(0, 10), km: a.km, hr: Math.round(a.hr) || null, ...m, hard: hard.has(a.start.slice(0, 10)) }; }).filter(Boolean);
  const easy = runs.filter((r) => r.ef && !r.hard), last = easy.slice(-3), prev = easy.slice(-13, -3), efN = avg(last.map((r) => r.ef)), efP = avg(prev.map((r) => r.ef));
  const g0 = runs.slice(-40).reduce((s, r) => { r.g.forEach((b, i) => { for (const k of ["s", "m", "up", "walk"]) s[i][k] += b[k]; }); return s; }, ["Discesa ripida", "Discesa", "Piano", "Salita", "Salita ripida"].map((n) => ({ n, s: 0, m: 0, up: 0, walk: 0 })));
  const grades = g0.map((b) => ({ n: b.n, min: Math.round(b.s / 60), km: r1(b.m / 1000), pace: b.s >= 240 ? paceTxt(b.m / b.s) : null, vam: b.up > 0 && b.s >= 240 && /Salita/.test(b.n) ? Math.round((b.up / b.s) * 3600) : null, walk: b.s >= 240 ? Math.round((100 * b.walk) / b.s) : null, few: b.s < 240 }));
  return { today, runs: runs.slice(-30).map(({ id, d, km, hr, eq, ef, drift, hard }) => ({ id, d, km, hr, eq, ef: ef || null, drift: drift ?? null, hard })), eff: efN ? { now: Math.round(efN * 1000) / 1000, before: efP ? Math.round(efP * 1000) / 1000 : null, pct: efP ? r1((efN / efP - 1) * 100) : null, n: last.length, m: prev.length } : null, grades, stamina: stamina(A, today) };
}
export const driftTxt = (d) => (d == null ? null : d <= 5 ? "cuore stabile: la base regge questa durata" : d <= 10 ? "il cuore è salito un po': normale quando la base è da costruire" : "il cuore è salito parecchio: parti più piano o accorcia");
