// 🔬 Il laboratorio al lavoro: ricalcola SOLO quando arriva qualcosa di nuovo e salva il risultato pronto ("lab"), così le pagine si aprono subito.
//  · "lab"      = letture pronte per pagine e Coach        · "lab_runs"  = archivio permanente, una riga per corsa
//  · "dna_hist" = il profilo dell'atleta mese per mese     · "coach_mem" = decisioni del Coach, con motivo e verifica dopo 4 settimane
//  · "fuel_run" = cosa ho mangiato e bevuto nei lunghi     · "tests_man" = test di forza segnati a mano · "month_rep" = rapporti mensili
import { learnTick } from "./learn.js";
import { simCal } from "./sim.js";
import { relApi } from "./rel.js";
import { build, add, gap, avg, r1, TESTS } from "./lab.js";
import { metricsApi } from "./metrics.js";
import { rawPlan, planApi } from "./plan.js";
import { bodyApi } from "./body.js";
import { coachApi } from "./coach.js";
import { seasonApi, streakTxt } from "./season.js";

const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const romeHour = () => +new Date().toLocaleString("en-GB", { timeZone: "Europe/Rome", hour: "2-digit", hour12: false });
const n = (x) => String(x).replace(".", ","), sg = (x, u = "") => (x > 0 ? "+" : "") + n(x) + u, esc = (s) => String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
const txt = (x, k) => String(x || "").replace(/[<>\u0000-\u001f]/g, " ").replace(/\s+/g, " ").trim().slice(0, k);
const hash = (s) => { let h = 5381; for (let i = 0; i < s.length; i++) h = ((h * 33) ^ s.charCodeAt(i)) >>> 0; return h.toString(36); };
const VER = 6; // cambia quando cambiano i calcoli
const head = async (env, k) => { const r = await env.DB.prepare("SELECT substr(v,1,40) h, length(v) n FROM kv WHERE k = ?").bind(k).first().catch(() => null); return r ? r.h + r.n : ""; };

export async function labTick(env, send, force) {
  if (env.FAMILY || !env.DB) return null;
  const today = romeDay(), P = await rawPlan(env), past = P.filter((p) => p.d <= today && p.d > add(today, -60)).map((p) => [p.id, p.d, p.kind, p.min, p.ses, p.off]);
  const sig = hash(JSON.stringify([VER, today, past, ...(await Promise.all(["garmin_runs_ext", "garmin_life_ext", "act_weather", "coach_reviews", "fuel_run", "rpe_run", "tests_man", "races", "train_cfg"].map((k) => (["garmin_runs_ext", "garmin_life_ext"].includes(k) ? head(env, k) : env.KV.get(k)))))]));
  if (!force && (await env.KV.get("lab_sig")) === sig) return null;
  const g = (k) => env.KV.get(k, "json");
  const [G, RX, W, CFG, RACES, LIFE, HIST, ARCH, NOTES, FUEL, REC, MAN, mx] = await Promise.all([g("garmin_ext"), g("garmin_runs_ext"), g("act_weather"), g("train_cfg"), g("races"), g("garmin_life_ext"), g("garmin_hist"), g("lab_runs"), g("coach_reviews"), g("fuel_run"), g("recupero"), g("tests_man"), metricsApi(env)]), RPE = (await g("rpe_run")) || {};
  if (!G) return null;
  const { out, arch } = build({ G, L: (RX && RX.list) || {}, W, PLAN: P, CFG, RACES, LIFE, HIST, ARCH, NOTES: { ...(NOTES || {}), ...Object.fromEntries(Object.entries(RPE).map(([k, v]) => [k, { rpe: v.r }])) }, FUEL, REC, today });
  // 🧬 il profilo di questo mese: una fotografia sola, aggiornata finché il mese non finisce
  const H = (await g("dna_hist")) || {}; try { const B = await bodyApi(env, await coachApi(env)); if (B && B.radar) { out.body = B.line; H[today.slice(0, 7)] = Object.fromEntries(B.radar.map((x) => [x.k, x.few ? null : x.v])); await env.KV.put("dna_hist", JSON.stringify(Object.fromEntries(Object.entries(H).sort().slice(-60)))); } } catch (e) { console.log("profilo", e); }
  await memCheck(env, out, mx, G, today).catch((e) => console.log("verifica", e));
  await learnTick(env, { LIFE: [...((LIFE && LIFE.list) || []).filter((a) => a.start && !(G.activities || []).some((x) => String(x.id) === String(a.id))), ...(G.activities || []).filter((a) => a.start)], DAYS: G.days, REC, today }).catch((e) => console.log("impara", String(e).slice(0, 120)));
  await simCal(env, today).catch((e) => console.log("taratura", String(e).slice(0, 120)));
  const L = { at: Date.now(), ...out, mx, dna: H, manual: (Array.isArray(MAN) ? MAN : []).slice(-40) };
  await env.KV.put("lab_runs", JSON.stringify(arch)); await env.KV.put("lab", JSON.stringify(L)); await env.KV.put("lab_sig", sig);
  return L;
}
export async function labApi(env) {
  const [L, MEM, REP, F] = await Promise.all([env.KV.get("lab", "json"), env.KV.get("coach_mem", "json"), env.KV.get("month_rep", "json"), env.KV.get("fuel_run", "json")]);
  if (!L) return { empty: true };
  const [LN, RL, LG] = await Promise.all([env.KV.get("learn", "json"), relApi(env).catch(() => null), env.KV.get("learn_log", "json")]);
  return { ...L, learn: LN && LN.list ? { ...LN, log: (LG || []).slice(0, 8) } : null, rel: RL && RL.list ? RL : null, mem: (MEM || []).slice(0, 25), reports: (REP || []).slice(0, 12), fuel: Object.values(F || {}).sort((a, b) => b.d.localeCompare(a.d)).slice(0, 12), tests0: Object.entries(TESTS).map(([k, v]) => [k, v[0], v[1], v[2]]) };
}
/** Dentro un'attività: stesso giro, qualità, programma, durata, salite. Dall'archivio: niente ricalcoli. */
export async function labRun(env, id) {
  const RP = ((await env.KV.get("rpe_run", "json")) || {})[id] || null;
  const [L, A] = await Promise.all([env.KV.get("lab", "json"), env.KV.get("lab_runs", "json")]), r = A && A[id]; if (!r) return null;
  const R = ((L && L.routes) || []).find((x) => x.runs.some((q) => q.id === String(id)));
  return { q: r.q && r.q.notes, plan: r.plan || null, dur: r.dur || null, climb: r.climb || null, fuel: r.fuel || null, test: r.test || null, felt: RP, tired: r.tired || null, route: R ? { ref: R.ref, n: R.n, km: R.km, last: R.runs[0].id === String(id) ? R.last : null, to: R.lastTo } : null };
}
/** 🔁 Le curve sovrapposte: ogni corsa in 60 punti lungo il giro, così si confrontano gli stessi posti. */
export async function compareApi(env, ids) {
  const I = String(ids || "").split(",").filter((x) => /^\d{5,20}$/.test(x)).slice(0, 4), [RX, G, A] = await Promise.all([env.KV.get("garmin_runs_ext", "json"), env.KV.get("garmin_ext", "json"), env.KV.get("lab_runs", "json")]), L = (RX && RX.list) || {}, at = (c, k, f) => { const x = c.km[c.km.length - 1] * f; let i = c.km.findIndex((q) => q >= x); if (i < 0) i = c.km.length - 1; const v = (c[k] || []).slice(Math.max(0, i - 1), i + 2).filter((q) => q != null); return v.length ? v.reduce((s, q) => s + q, 0) / v.length : null; };
  const list = I.map((id) => { const X = L[id], a = ((G && G.activities) || []).find((x) => String(x.id) === id), r = A && A[id]; if (!X || !X.chart || !X.chart.km || !r) return null; const F = [...Array(60)].map((_, i) => i / 59), s = (k, d = 0) => (X.chart[k] ? F.map((f) => { const v = at(X.chart, k, f); return v == null ? null : +v.toFixed(d); }) : null), sp = s("spd", 3); return { id, d: r.d, km: r.km, name: a ? a.name : r.name, pace: r.pace, eq: r.eq, hr: r.hr, drift: r.drift ?? null, ef: r.ef, t: r.t ?? null, cad: a ? a.cad : null, load: r.load, shoe: r.shoe, s: { pace: sp && sp.map((v) => (v > 0.6 ? +(1000 / v / 60).toFixed(2) : null)), hr: s("hr"), pow: s("pow"), alt: s("alt"), gct: s("gct") } }; }).filter(Boolean);
  return { list };
}
// ---------- 🥤 cosa ho mangiato e bevuto ----------
export async function fuelSet(env, b) {
  const G = await env.KV.get("garmin_ext", "json"), a = ((G && G.activities) || []).find((x) => String(x.id) === String(b.id)); if (!a) return { ok: false, msg: "attività non trovata" };
  const num = (v, m) => { const x = parseFloat(String(v ?? "").replace(",", ".")); return x >= 0 ? Math.min(m, Math.round(x)) : null; }, F = (await env.KV.get("fuel_run", "json")) || {}, h = a.min / 60;
  const o = { id: String(a.id), d: a.start.slice(0, 10), min: Math.round(a.min), km: a.km || null, carbs: num(b.carbs, 1000), ml: num(b.ml, 15000), gut: num(b.gut, 5) || null, note: txt(b.note, 160) };
  if (o.carbs == null && o.ml == null && !o.gut && !o.note) delete F[o.id]; else { if (o.carbs != null) o.ch = Math.round(o.carbs / h); if (o.ml != null) o.mh = Math.round(o.ml / h); F[o.id] = o; }
  await env.KV.put("fuel_run", JSON.stringify(F)); return { ok: true, msg: "Segnato" };
}
// ---------- 🏋️ test di forza a mano ----------
export async function labEdit(env, b) {
  if (b.op === "fuel") return fuelSet(env, b);
  if (b.op === "lane") { const M = (await env.KV.get("track_lane", "json")) || {}, n = Math.round(+b.lane); if (!/^\d{5,20}$/.test(String(b.id)) || !(n >= 1 && n <= 8)) return { ok: false, msg: "Corsia non valida" }; M[b.id] = n; await env.KV.put("track_lane", JSON.stringify(Object.fromEntries(Object.entries(M).slice(-80)))); return { ok: true, msg: `Corsia ${n}: tempi ricalcolati` }; }
  if (b.op === "feel") { // sforzo percepito con un tocco: lo legge il Coach e serve a capire se le facili sono davvero facili
    const G = await env.KV.get("garmin_ext", "json"), a = ((G && G.activities) || []).find((x) => String(x.id) === String(b.id)), r = Math.round(+b.r); if (!a || !(r >= 1 && r <= 10)) return { ok: false, msg: "Corsa non trovata" };
    const R = (await env.KV.get("rpe_run", "json")) || {}, d = a.start.slice(0, 10), p = (await rawPlan(env)).find((q) => q.d === d && ["easy", "long"].includes(q.kind)); R[a.id] = { r, d }; await env.KV.put("rpe_run", JSON.stringify(R));
    return { ok: true, msg: p && r >= 6 ? "Segnato. Per una corsa facile è tanto: la prossima ancora più piano" : r >= 9 ? "Segnato. Domani solo riposo o cammino" : "Segnato" };
  }
  if (b.op === "force") { const M = (await env.KV.get("tests_man", "json")) || [], num = (v, m) => { const x = Math.round(+v); return x > 0 ? Math.min(m, x) : null; }, o = { d: romeDay(), plank: num(b.plank, 900), calfL: num(b.calfL, 100), calfR: num(b.calfR, 100), squat: num(b.squat, 150) }; if (!o.plank && !o.calfL && !o.calfR && !o.squat) return { ok: false, msg: "Scrivi almeno un risultato" }; const v = M.filter((x) => x.d !== o.d); v.push(o); await env.KV.put("tests_man", JSON.stringify(v.slice(-80))); await labTick(env, null, true).catch(() => null); return { ok: true, msg: "Test salvato" }; }
  if (b.op === "refresh") { await labTick(env, null, true); return { ok: true, msg: "Ricalcolato" }; }
  return { ok: false, msg: "Operazione non valida" };
}
// ---------- 🧠 memoria delle decisioni ----------
const snap = (lab, mx, G, today) => { const D = ((G && G.days) || []).filter((x) => x.date).slice(-7), R = ((G && G.activities) || []).filter((a) => /run|trail/i.test(a.type || "") && a.km && a.start.slice(0, 10) > add(today, -28)), m = (k) => { const v = avg(D.map((x) => x[k])); return v == null ? null : Math.round(v); }; return { ef: mx && mx.eff ? mx.eff.now : null, hrv: m("hrv"), rhr: m("rhr"), km: r1(R.reduce((s, a) => s + a.km, 0)), n: R.length }; };
export async function memAdd(env, res) {
  const ok = (res || []).filter((x) => x.ok && ["move", "add", "edit", "del"].includes(x.op)); if (!ok.length) return;
  const [L, G, M] = await Promise.all([env.KV.get("lab", "json"), env.KV.get("garmin_ext", "json"), env.KV.get("coach_mem", "json")]), d = romeDay();
  const v = [{ d, items: ok.slice(0, 12).map((x) => ({ op: x.op, t: x.msg })), why: [...new Set(ok.map((x) => x.why).filter(Boolean))].slice(0, 4), was: snap(L, L && L.mx, G, d) }, ...(M || [])];
  await env.KV.put("coach_mem", JSON.stringify(v.slice(0, 120)));
}
async function memCheck(env, lab, mx, G, today) {
  const M = (await env.KV.get("coach_mem", "json")) || []; let ch = 0;
  for (const m of M) if (!m.then && gap(m.d, today) >= 28) { const z = snap(lab, mx, G, today), w = m.was || {}, t = [];
    if (z.ef && w.ef) { const p = r1((z.ef / w.ef - 1) * 100); t.push(`efficienza ${sg(p, "%")}`); } if (z.hrv && w.hrv) t.push(`HRV ${sg(z.hrv - w.hrv)}`); if (z.rhr && w.rhr) t.push(`battiti a riposo ${sg(z.rhr - w.rhr)}`); t.push(`${n(z.km)} km in 4 settimane (prima ${n(w.km)})`); m.then = { d: today, t: t.join(" · ") }; ch = 1; }
  if (ch) await env.KV.put("coach_mem", JSON.stringify(M));
}
// ---------- 📄 per il foglio del Coach ----------
export async function labLines(env) {
  const [L, MEM, F] = await Promise.all([env.KV.get("lab", "json"), env.KV.get("coach_mem", "json"), env.KV.get("fuel_run", "json")]); if (!L) return [];
  const o = ["", "## Laboratorio (dati misurati dall'orologio, letture calcolate da noi)"], R = L.routes[0];
  if (R) o.push(`Stesso giro di ${n(R.km)} km (${R.n} volte): ultima ${R.runs[0].d} contro ${R.lastTo}: ${R.last.txt}`);
  if (L.tech && L.tech.now && L.tech.was) o.push(`Tecnica a ${L.tech.vref}/km, ultime ${L.tech.nNow} corse contro le ${L.tech.nWas} prima: cadenza ${n(L.tech.now.cad)} (${n(L.tech.was.cad)}), contatto ${n(L.tech.now.gct)} ms (${n(L.tech.was.gct)}), oscillazione ${n(L.tech.now.vo)} cm (${n(L.tech.was.vo)}), passo ${n(L.tech.now.st)} cm (${n(L.tech.was.st)})`);
  if (L.dur && L.dur.med) o.push(`Durata: nelle uscite oltre i 45 minuti il rendimento tiene fino a circa ${L.dur.med} minuti (mediana), massimo visto ${L.dur.max}`);
  if (L.climb && L.climb.mi != null) o.push(`Salita: ${L.climb.mi} metri per km nelle ultime 4 settimane${L.climb.race ? `, la prossima gara trail ne ha ${L.climb.race.mi}` : ""}`);
  if (L.resp && L.resp.top) o.push(`Blocchi di 4 settimane (${L.resp.blocks}): prima dei miglioramenti in media ${n(L.resp.top.wk)} km, ${n(L.resp.top.per)} corse e ${n(L.resp.top.up)} m di salita a settimana; prima dei cali ${n(L.resp.low.wk)} km, ${n(L.resp.low.per)} corse e ${n(L.resp.low.up)} m. Indizio debole, è un'associazione e non una causa: non usarlo per forzare i carichi.`);
  if (L.story && L.story.streaks) o.push(`Costanza: i periodi senza uno stop di 3 settimane durano di solito ${n(L.story.streaks.med)} settimane, il più lungo ${n(L.story.streaks.max)}. Superare la durata solita è un traguardo.`);
  { const v = Object.values((await env.KV.get("rpe_run", "json")) || {}).sort((a, b) => b.d.localeCompare(a.d)).slice(0, 5); if (v.length) o.push("Fatica detta da lui dopo le corse (1-10): " + v.map((x) => `${x.d} ${x.r}`).join(", ")); }
  { const S = await seasonApi(env).catch(() => null); if (S) { if (S.streak.w) o.push(streakTxt(S.streak)); if (S.race) o.push(`Traccia fino a ${S.race.name} (${S.race.left} giorni), indicativa: ` + S.weeks.slice(0, 8).map((w) => `${w.a} ${w.ph.toLowerCase()}${w.light ? " leggera" : ""} ${n(w.km)} km${w.long ? " lungo " + n(w.long) : ""}${w.mi ? " " + w.mi + " m/km" : ""}`).join(" · ")); } }
  if (L.comply && L.comply.list.length) o.push("Programmato contro fatto:", ...L.comply.list.slice(0, 5).map((x) => `- ${x.d}: ${x.txt || "fatto"}`));
  if (L.tests && L.tests.length) o.push("Test:", ...L.tests.slice(-4).map((x) => `- ${x.d} ${(TESTS[x.ses] || [""])[0]}: ${x.txt}`)); else o.push("Test: ancora nessuno. Quando la base è regolare proponi t_aer.");
  if (L.quality && L.quality.list.length) o.push("Dati da prendere con le pinze:", ...L.quality.list.slice(0, 3).map((x) => `- ${x.d} (id ${x.id}): ${x.notes.join(" ")}`));
  { const v = Object.values(F || {}).sort((a, b) => b.d.localeCompare(a.d)).slice(0, 4); if (v.length) o.push("Mangiare e bere nei lunghi:", ...v.map((x) => `- ${x.d}, ${x.min} min: ${x.ch != null ? x.ch + " g di carboidrati all'ora" : ""} ${x.mh != null ? x.mh + " ml all'ora" : ""} stomaco ${x.gut || "–"}/5 ${x.note}`)); }
  if ((MEM || []).length) o.push("Le tue ultime decisioni e com'è andata:", ...MEM.slice(0, 5).map((m) => `- ${m.d}: ${m.items.map((x) => x.t).slice(0, 3).join("; ")}${m.why.length ? " · perché: " + m.why.join("; ") : ""}${m.then ? " · dopo 4 settimane: " + m.then.t : ""}`));
  return o;
}
// ---------- 📬 rapporti su Telegram ----------
/** Righe in più per il punto della domenica: programma fatto, stesso giro, dati strani. */
export async function weekLines(env) {
  const d = romeDay(), [L, P] = await Promise.all([env.KV.get("lab", "json"), planApi(env, add(d, -6), 7)]), I = Object.entries(P.days || {}).filter(([k]) => k <= d).flatMap(([, x]) => x.plan).filter((p) => p.kind !== "rest"), ok = I.filter((p) => p.done).length, o = [];
  if (I.length) o.push(`✅ Programma: <b>${ok} su ${I.length}</b>`);
  { const S = await seasonApi(env).catch(() => null); if (S && S.streak.w) o.push("🔥 " + streakTxt(S.streak)); }
  if (L && L.mx && L.mx.eff && L.mx.eff.pct != null) o.push(`🫀 Efficienza ${sg(L.mx.eff.pct, "%")} rispetto alle corse di prima`);
  const R = L && L.routes.find((x) => x.runs[0].d >= add(d, -6)); if (R) o.push(`🔁 Giro da ${n(R.km)} km: ${esc(R.last.txt)}`);
  return o;
}
/** 📅 Il primo del mese, una volta sola: com'è andato il mese appena finito. */
export async function monthTick(env, send) {
  if (env.FAMILY) return; const d = romeDay(); if (d.slice(8) !== "01" || romeHour() !== 19) return; const m = add(d, -1).slice(0, 7), pm = add(m + "-01", -1).slice(0, 7), REP = (await env.KV.get("month_rep", "json")) || []; if (REP.some((x) => x.m === m)) return;
  const L = await env.KV.get("lab", "json"); if (!L || !L.story) return; const S = (q) => L.story.months.find((x) => x.m === q) || { n: 0, km: 0, up: 0, h: 0, long: 0, ef: null }, B = (q) => L.base.find((x) => x.m === q) || {}, a = S(m), b = S(pm), c = B(m), e = B(pm), D = L.dna || {}, now = D[m] || {}, was = D[pm] || {};
  const T = [`🏃 ${a.n} ${a.n === 1 ? "corsa" : "corse"} · ${a.km} km · ${n(a.h)} ore · ${a.up} m di salita${b.n ? ` (mese prima ${b.n} ${b.n === 1 ? "corsa" : "corse"}, ${b.km} km)` : ""}`]; if (a.ef && b.ef) T.push(`🫀 Rendimento ${sg(r1((a.ef / b.ef - 1) * 100), "%")} sul mese prima`);
  if (c.rhr) T.push(`❤️ Battiti a riposo ${c.rhr}${e.rhr ? ` (prima ${e.rhr})` : ""}${c.hrv ? ` · HRV ${c.hrv}${e.hrv ? ` (prima ${e.hrv})` : ""}` : ""}${c.sleep ? ` · sonno ${n(c.sleep)} ore` : ""}`);
  const ch = Object.keys(now).filter((k) => now[k] != null && was[k] != null && Math.abs(now[k] - was[k]) >= 3).map((k) => `${k} ${sg(now[k] - was[k])}`); if (ch.length) T.push(`🧬 Profilo: ${esc(ch.join(", "))}`);
  const C = L.comply.list.filter((x) => x.d.slice(0, 7) === m); if (C.length) T.push(`✅ Corse come da programma: ${C.filter((x) => x.ok).length} su ${C.length}`);
  { const XL = ((await env.KV.get("exam_log", "json")) || []).filter((x) => x.w.slice(0, 7) === m), k = (v) => XL.filter((x) => x.v === v).length; if (XL.length) T.push(`🚦 Settimane: ${k("up")} in salita, ${k("hold")} uguali, ${k("down")} più leggere`); }
  REP.unshift({ m, at: Date.now(), t: T }); await env.KV.put("month_rep", JSON.stringify(REP.slice(0, 60)));
  const nm = new Date(m + "-15T12:00:00Z").toLocaleDateString("it-IT", { month: "long", timeZone: "UTC" });
  await send(env, `📅 <b>Com'è andato ${nm}</b>\n${T.join("\n")}\n\n<i>Resta in Atleta → La mia storia.</i>`);
}
/** ⬇️ Tutte le corse in un file che si apre con qualunque foglio di calcolo. */
export async function labCsv(env) {
  const [A, LIFE, G] = await Promise.all([env.KV.get("lab_runs", "json"), env.KV.get("garmin_life_ext", "json"), env.KV.get("garmin_ext", "json")]), M = new Map(); for (const a of [...((LIFE && LIFE.list) || []), ...((G && G.activities) || [])]) if (a.id && a.start) M.set(String(a.id), a);
  const q = (x) => { if (x == null) return ""; let s = typeof x === "number" ? String(x).replace(".", ",") : String(x); if (/^[=+\-@]/.test(s) && typeof x !== "number") s = "'" + s; return /[;"\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s; }, H = ["data", "ora", "nome", "tipo", "km", "minuti", "battiti_medi", "battiti_massimi", "salita_m", "discesa_m", "carico", "potenza_w", "cadenza", "contatto_ms", "oscillazione_cm", "passo_cm", "vo2max", "passo_equivalente", "metri_a_battito", "deriva_pct", "temperatura", "percepita", "vento_kmh", "scarpe", "note_qualita"];
  const rows = [...M.values()].sort((a, b) => a.start.localeCompare(b.start)).map((a) => { const r = (A && A[a.id]) || {}; return [a.start.slice(0, 10), a.start.slice(11, 16), a.name, a.type, a.km, a.min, a.hr && Math.round(a.hr), a.hrMax && Math.round(a.hrMax), a.elev && Math.round(a.elev), a.loss && Math.round(a.loss), a.load && Math.round(a.load), a.pw, a.cad, a.gct, a.vo, a.stride, a.vo2a, r.eq, r.ef, r.drift, r.t, r.feel, r.wind, r.shoe, r.q ? r.q.notes.join(" ") : ""].map(q).join(";"); });
  return "\ufeff" + H.join(";") + "\n" + rows.join("\n");
}
