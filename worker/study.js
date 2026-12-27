// 🧠 Il coach studia e tiene la plancia.
// - studyTick: una volta al giorno cerca su Europe PMC (archivio europeo delle riviste scientifiche) le revisioni e
//   meta-analisi più nuove su un argomento a rotazione e le riassume in italiano. Sono "in studio": NON cambiano i consigli.
//   I consigli cambiano solo con le fonti verificate a mano (D1 "coach_sources", controllo settimanale e mensile).
// - coachHub: tutto in una schermata (oggi, settimana, tendenze, obiettivi, studi), uguale su PC, iPhone e TV.
import { bodyApi } from "./body.js";
import { coachApi } from "./coach.js";
import { planApi, planToday } from "./plan.js";

const DAY = 864e5;
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const romeHour = () => +new Date().toLocaleString("en-GB", { timeZone: "Europe/Rome", hour: "2-digit", hour12: false });
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10);
const r1 = (x) => Math.round(x * 10) / 10;

export const TOPICS = [
  ["🏃", "Allenarsi a correre", '(TITLE:running OR TITLE:runners OR TITLE:"endurance training") AND (TITLE:training OR TITLE:performance OR TITLE:interval OR TITLE:economy)'],
  ["🩹", "Infortuni di chi corre", '(TITLE:running OR TITLE:runners) AND (TITLE:injury OR TITLE:injuries OR TITLE:tendinopathy OR TITLE:pain)'],
  ["🏋️", "Forza per la resistenza", '(TITLE:"strength training" OR TITLE:"resistance training" OR TITLE:plyometric) AND (TITLE:endurance OR TITLE:running OR TITLE:runners OR TITLE:athletes)'],
  ["⛰", "Trail e ultra", '(TITLE:ultramarathon OR TITLE:"ultra-endurance" OR TITLE:"trail running" OR TITLE:"mountain running" OR TITLE:"downhill running" OR TITLE:"uphill running")'],
  ["😴", "Sonno e turni", '(TITLE:sleep) AND (TITLE:athletes OR TITLE:"shift work" OR TITLE:"shift workers" OR TITLE:exercise)'],
  ["🥗", "Mangiare e bere", '(TITLE:carbohydrate OR TITLE:protein OR TITLE:hydration OR TITLE:nutrition) AND (TITLE:athletes OR TITLE:endurance OR TITLE:exercise)'],
  ["💓", "HRV e recupero", '(TITLE:"heart rate variability" OR TITLE:recovery) AND (TITLE:athletes OR TITLE:training OR TITLE:endurance)'],
  ["🧘", "Mobilità e benessere", '(TITLE:stretching OR TITLE:mobility OR TITLE:relaxation OR TITLE:"foam rolling") AND (TITLE:athletes OR TITLE:exercise OR TITLE:performance OR TITLE:adults)'],
  ["❤️", "Salute e movimento", '(TITLE:"physical activity" OR TITLE:"cardiorespiratory fitness") AND (TITLE:health OR TITLE:mortality)'],
];
const PROMPT = `Sei un assistente che riassume in italiano studi di scienza dello sport per un corridore amatore.
Usa SOLO quello che c'è scritto nel riassunto che ti do: niente aggiunte, niente numeri inventati, niente consigli medici.
Rispondi solo con JSON: {"utile": true o false (utile a un adulto che corre, fa trail e palestra), "titolo": "titolo breve e semplice in italiano", "dice": "cosa hanno trovato, al massimo 2 frasi semplici", "limiti": "quanto è sicuro il risultato secondo gli autori, 1 frase breve, oppure stringa vuota"}`;
const strip = (s) => String(s || "").replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim();
const jsonIn = (r) => { const v = r && (r.response ?? r.choices?.[0]?.message?.content); if (v && typeof v === "object") return v; const m = String(v || "").match(/\{[\s\S]*\}/); try { return m ? JSON.parse(m[0]) : null; } catch (e) { return null; } };

/** Una lezione al giorno (dalle 4 di notte), al massimo due studi nuovi. */
export async function studyTick(env, f = fetch) {
  const today = romeDay(), S = (await env.KV.get("coach_study", "json")) || { n: 0, items: [], seen: [], days: 0 };
  if (S.day === today || (S.day && romeHour() < 4)) return null;
  const T = TOPICS[S.n % TOPICS.length];
  S.day = today; S.at = Date.now(); S.n++; S.topic = T[1]; S.err = null;
  await env.KV.put("coach_study", JSON.stringify(S)); // segno subito il giorno: se qualcosa va storto non riprovo ogni 5 minuti
  try {
    const q = `(${T[2]}) AND (PUB_TYPE:"systematic review" OR PUB_TYPE:"meta-analysis") AND SRC:MED AND HAS_ABSTRACT:y sort_date:y`;
    const r = await f("https://www.ebi.ac.uk/europepmc/webservices/rest/search?" + new URLSearchParams({ query: q, format: "json", resultType: "core", pageSize: "15" }), { headers: { accept: "application/json" } });
    if (!r.ok) throw new Error("archivio " + r.status);
    const list = ((await r.json()).resultList || {}).result || [], seen = new Set(S.seen);
    S.days++; let k = 0;
    for (const x of list) {
      if (k >= 2) break;
      const id = String(x.pmid || x.id || ""), abs = strip(x.abstractText);
      if (!/^\d+$/.test(id) || seen.has(id) || abs.length < 300) continue;
      seen.add(id); S.seen.push(id); k++;
      let a = null;
      for (const m of ["@cf/meta/llama-3.3-70b-instruct-fp8-fast", "@cf/mistralai/mistral-small-3.1-24b-instruct"]) {
        try { a = jsonIn(await env.AI.run(m, { messages: [{ role: "system", content: PROMPT }, { role: "user", content: strip(x.title) + "\n\n" + abs.slice(0, 5000) }], max_tokens: 500, temperature: 0 })); if (a && a.dice) break; } catch (e) { console.log("studio", String(e).slice(0, 100)); }
      }
      if (!a || !a.dice || a.utile === false) continue;
      S.items.unshift({ id, d: today, icon: T[0], topic: T[1], title: strip(a.titolo).slice(0, 140) || strip(x.title).slice(0, 140), says: strip(a.dice).slice(0, 420), limits: strip(a.limiti).slice(0, 200), orig: strip(x.title).slice(0, 220), journal: strip(x.journalInfo && x.journalInfo.journal && x.journalInfo.journal.title).slice(0, 90), year: String(x.pubYear || ""), pub: x.firstPublicationDate || null, url: "https://pubmed.ncbi.nlm.nih.gov/" + id + "/" });
    }
  } catch (e) { S.err = String(e.message || e).slice(0, 120); }
  S.items = S.items.slice(0, 60); S.seen = S.seen.slice(-600);
  await env.KV.put("coach_study", JSON.stringify(S));
  return S;
}

const avg = (v) => { v = v.filter((x) => x != null); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; };
/** Ultimi 7 giorni contro le 4 settimane prima. up = 1 meglio alto, -1 meglio basso. */
function trend(id, name, unit, rows, i, up, dec, tol) {
  const v = rows.map((x) => x[i]), a = avg(v.slice(-7)), b = avg(v.slice(-35, -7));
  if (a == null) return null;
  const f = (x) => (dec ? r1(x) : Math.round(x)), df = b == null ? null : a - b, big = df != null && Math.abs(df) >= tol;
  return { id, name, unit, now: f(a), before: b == null ? null : f(b), dir: !big ? 0 : df > 0 ? 1 : -1, good: !big ? null : (df > 0 ? 1 : -1) === up, spark: v.slice(-30) };
}

export async function coachHub(env) {
  const X = await coachApi(env), today = romeDay();
  const [B, P, S, W, LIB, mine] = await Promise.all([bodyApi(env, X), planApi(env, add(today, -35), 60), env.KV.get("coach_study", "json"), env.KV.get("coach_week", "json"), env.KV.get("coach_sources", "json"), planToday(env)]);
  const D = (d) => P.days[d] || { races: [], plan: [], done: [] }, T = B.trends, R = B.readiness || {}, rec = B.recovery;
  // 🎙 la frase del giorno
  let say, sub;
  if (rec) { say = "Oggi si recupera."; sub = "Guarire bene è l'allenamento più importante. Corsa, pesi e addominali solo quando il chirurgo dà il via."; }
  else if (mine && (R.level === "red")) { say = "Oggi rallenta."; sub = "In programma c'è " + mine[0].replace(/ · .*/, "") + ", ma i segnali dicono riposo: spostalo o fallo molto facile."; }
  else if (mine) { say = "Oggi tocca a te."; sub = mine.join(" · "); }
  else if (R.level === "red") { say = "Oggi riposo."; sub = "Una passeggiata e a letto presto valgono più di un allenamento fatto stanco."; }
  else { say = R.level === "yellow" ? "Oggi piano." : "Giornata libera."; sub = "In programma non c'è niente" + (R.level === "yellow" ? ": al massimo qualcosa di facile." : ": puoi riposare o farti proporre la settimana dal calendario."); }
  // settimana (oggi + 6) e movimento degli ultimi 7 giorni
  const strip7 = [0, 1, 2, 3, 4, 5, 6].map((i) => { const d = add(today, i), x = D(d); return { d, shift: x.shift || null, races: x.races.map((r) => r.name), plan: x.plan.map((p) => ({ id: p.id, icon: p.icon, name: p.name, km: p.km, min: p.min, note: p.note || "", done: p.done, warn: p.warn })) }; });
  const mv = []; for (let i = -34; i <= 0; i++) { const d = add(today, i), dn = D(d).done.filter((q) => q.f !== "log"); mv.push([d, Math.round(dn.reduce((s, q) => s + q.min, 0))]); }
  const trends = [
    trend("sleep", "Sonno", "ore", T.sleep, 1, 1, true, 0.3), trend("hrv", "HRV", "ms", T.hrv, 1, 1, false, 3), trend("rhr", "Battiti a riposo", "bpm", T.rhr, 1, -1, false, 2),
    trend("stress", "Stress", "", T.stress, 1, -1, false, 4), trend("move", "Movimento", "min al giorno", mv, 1, 1, false, 8),
  ].filter(Boolean);
  if (rec) for (const t of trends) if (t.id === "move") t.good = null; // in recupero muoversi meno è giusto
  const good = trends.filter((t) => t.good === true).map((t) => t.name.toLowerCase()), bad = trends.filter((t) => t.good === false).map((t) => t.name.toLowerCase());
  const how = `${good.length ? "Meglio del solito: " + good.join(", ") + ". " : ""}${bad.length ? "Da tenere d'occhio: " + bad.join(", ") + "." : ""}`.trim() || "Tutto nella tua norma rispetto al mese scorso.";
  const okW = W && W.at && Date.now() - Date.parse(W.at) < 16 * DAY ? W : null;
  return {
    today, at: B.at, say, sub, recovery: rec, ready: { label: R.label || null, score: rec ? null : R.score ?? null, level: R.level || null, why: (R.why || []).slice(0, 3) }, week: strip7, kept: P.kept, next: P.next, trends, how, body: B.line, radar: B.radar, radarNote: B.radarNote, goals: B.goals,
    review: okW ? { at: okW.at, sum: okW.sum || "", good: okW.good || [], better: okW.better || [], next: okW.next || [] } : null,
    study: { days: (S && S.days) || 0, at: (S && S.at) || null, next: TOPICS[((S && S.n) || 0) % TOPICS.length][1], read: ((S && S.seen) || []).length, items: ((S && S.items) || []).slice(0, 12), verified: B.sources.length, verifiedAt: (LIB && LIB.at) || B.sourcesAt },
  };
}
