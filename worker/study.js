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
  ["🛡", "Prevenire gli infortuni", '(TITLE:"injury prevention" OR TITLE:"prevention program" OR TITLE:"injury risk") AND (TITLE:exercise OR TITLE:athletes OR TITLE:running OR TITLE:sport OR TITLE:sports)'],
  ["🧑‍⚕️", "Fisioterapia", '(TITLE:physiotherapy OR TITLE:"physical therapy" OR TITLE:"manual therapy" OR TITLE:rehabilitation) AND (TITLE:athletes OR TITLE:running OR TITLE:runners OR TITLE:tendinopathy OR TITLE:sport OR TITLE:"back pain" OR TITLE:"neck pain")'],
  ["🔁", "Tornare a fare sport dopo uno stop", '(TITLE:"return to sport" OR TITLE:"return to running" OR TITLE:"return to exercise" OR TITLE:detraining)'],
  ["🪑", "Schiena, postura e lavoro", '(TITLE:"low back pain" OR TITLE:"neck pain" OR TITLE:sedentary OR TITLE:"office workers") AND (TITLE:exercise OR TITLE:breaks OR TITLE:"physical activity" OR TITLE:stretching)'],
  ["🌿", "Rilassarsi davvero", '(TITLE:"slow breathing" OR TITLE:"slow-paced breathing" OR TITLE:mindfulness OR TITLE:relaxation OR TITLE:yoga) AND (TITLE:stress OR TITLE:sleep OR TITLE:"heart rate variability" OR TITLE:athletes)'],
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

// ⛰ La scalata: disegno originale condiviso da PC e TV (spazio 560×300). way = partenza + 5 tappe, l'ultima è la cima.
export const CLIMB = {
  W: 560, H: 300, way: [[36, 262], [128, 222], [222, 192], [306, 156], [388, 112], [470, 54]],
  ridge: [[0, 276], [36, 262], [84, 236], [128, 222], [172, 218], [222, 192], [262, 180], [306, 156], [346, 146], [388, 112], [428, 92], [470, 54], [498, 96], [524, 112], [560, 158]],
  mid: [[0, 214], [70, 168], [120, 190], [200, 124], [262, 164], [330, 104], [400, 150], [560, 92]], far: [[0, 168], [90, 112], [150, 142], [250, 84], [330, 128], [430, 62], [560, 128]],
  snow: [[470, 54], [454, 66], [462, 74], [472, 70], [480, 80], [490, 84]], stars: [[40, 40], [92, 74], [150, 30], [206, 58], [268, 26], [330, 52], [372, 20], [520, 34], [536, 70], [118, 104]],
};
const SPIRIT = ["La cima si guadagna un giorno normale alla volta.", "Piano oggi, forte domani.", "Chi sa aspettare arriva più in alto.", "La costanza batte il talento quando il talento dorme.", "Non devi essere veloce. Devi esserci.", "Ogni salita è cominciata da un passo corto.", "Allenarsi bene vuol dire anche saper dire basta.", "Il traguardo non sa quanto era brutto il tempo.", "Le gambe seguono la testa, la testa segue il sonno.", "Oggi metti un mattone. La casa viene da sé."];
const secs = (t) => String(t).split(":").map(Number).reduce((s, x) => s * 60 + x, 0);
/** Dove sei sulla montagna: 0 = partenza, 5 = cima. */
function climbPos(g) {
  if (!g.now || !g.best) return 0;
  const n = secs(g.now), v = [g.best, ...g.steps.map((s) => s.t)].map(secs);
  for (let i = 1; i < v.length; i++) if (n > v[i]) return r1(Math.max(0, i - 1 + (v[i - 1] - n) / (v[i - 1] - v[i])));
  return v.length - 1;
}
/** 🏆 Traguardi: calcolati solo da dati veri (Garmin e sedute segnate). */
function badges(G, LOG, B, today) {
  const A = ((G && G.activities) || []).filter((a) => a.start), run = A.filter((a) => /run/i.test(a.type || "")), from = (n) => add(today, -n), dd = (a) => a.start.slice(0, 10);
  const best = (v) => Math.max(0, ...v.map((x) => x || 0)), sum = (v) => v.reduce((s, x) => s + (x || 0), 0);
  const mon = add(today, -((new Date(today + "T12:00:00Z").getUTCDay() + 6) % 7)), days = new Set([...A.map(dd), ...LOG.map((e) => e.d)]);
  let streak = 0; for (let w = 0; w < 60; w++) { const a = add(mon, -7 * w); let n = 0; for (let i = 0; i < 7; i++) if (days.has(add(a, i))) n++; if (n >= 3) streak++; else if (w > 0) break; }
  const gym = new Set([...A.filter((a) => /strength|fitness/i.test(a.type || "")).map(dd), ...LOG.filter((e) => e.ex.length).map((e) => e.d)].filter((d) => d > from(90))).size;
  const nights = B.trends.sleep.slice(-7).filter((x) => x[1] && B.sleepNeed && x[1] >= B.sleepNeed - 0.5).length;
  const M = (icon, name, now, goal, unit, how) => ({ icon, name, now: r1(now), goal, unit, how, pct: Math.round(Math.min(100, (now / goal) * 100)), done: now >= goal });
  return [
    M("👟", "Di nuovo in strada", run.filter((a) => dd(a) > from(28)).length, 4, "corse", "4 corse in 4 settimane"),
    M("🔥", "Un mese di costanza", streak, 4, "settimane", "4 settimane di fila con almeno 3 giorni attivi"),
    M("🛣", "Fondista", best(run.filter((a) => dd(a) > from(120)).map((a) => a.km)), 21.1, "km", "un lungo da mezza maratona negli ultimi 4 mesi"),
    M("⛰", "Capra di Lessinia", best(run.filter((a) => dd(a) > from(120)).map((a) => a.elev)), 800, "m D+", "800 metri di salita in una sola uscita"),
    M("📅", "Mese pieno", sum(run.filter((a) => dd(a) > from(30)).map((a) => a.km)), 120, "km", "120 km di corsa in 30 giorni"),
    M("🏋️", "Gambe d'acciaio", gym, 16, "sedute", "16 sedute di forza in 3 mesi"),
    M("😴", "Campione del sonno", nights, 7, "notti", "7 notti di fila vicino al sonno che ti serve"),
  ];
}

const avg = (v) => { v = v.filter((x) => x != null); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; };
/** 🔎 Ultima corsa spiegata: ritmo, zone, chilometri e confronto con una corsa simile allo stesso passo. */
export function lastRun(G, ACTS, restart) {
  const R = ((G && G.activities) || []).filter((a) => /running|trail|treadmill|track/i.test(a.type || "") && a.start && a.km && a.min), a = R[R.length - 1];
  if (!a) return null;
  const spd = (x) => x.spd || (x.km * 1000) / (x.min * 60), p = (s) => { s = Math.round(s); return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0"); }, z = (a.z || []).slice(0, 5), zt = z.reduce((s, x) => s + x, 0);
  const det = ((ACTS && ACTS.list) || []).find((x) => x.id === a.id), F = (((det && det.zones) || []).find((x) => x.z === 4) || {}).from || null;
  const laps = ((det && det.laps) || []).filter((l) => l.distance >= 900 && l.distance <= 1100).map((l) => [p((l.duration / l.distance) * 1000), Math.round(l.averageHR || 0) || null, (l.duration / l.distance) * 1000]);
  const good = [], fix = [], hard = zt ? Math.round(((z[3] + z[4]) / zt) * 100) : null;
  const twin = R.slice(0, -1).filter((x) => x.hr && a.hr && x.min >= 20 && Math.abs(spd(x) / spd(a) - 1) <= 0.03 && Date.parse(a.start.slice(0, 10)) - Date.parse(x.start.slice(0, 10)) < 75 * DAY).sort((x, y) => Math.abs(x.min - a.min) - Math.abs(y.min - a.min))[0];
  if (laps.length >= 4) { const h = Math.floor(laps.length / 2), m = (v) => v.reduce((s, x) => s + x[2], 0) / v.length, d = m(laps.slice(0, h)) - m(laps.slice(-h)); if (d > 5) good.push(`Hai chiuso più forte di come sei partito: ${Math.round(d)} secondi al km in meno nella seconda metà`); else if (d < -10) fix.push(`Nella seconda metà hai perso ${Math.round(-d)} secondi al km: parti più piano`); else good.push("Passo regolare dall'inizio alla fine"); }
  if (twin) { const d = Math.round(a.hr - twin.hr), w = new Date(twin.start.slice(0, 10) + "T12:00:00Z").toLocaleDateString("it-IT", { day: "numeric", month: "long", timeZone: "UTC" }); (d <= 2 ? good : fix).push(d > 2 ? `Allo stesso passo del ${w} il cuore ha battuto ${d} volte in più al minuto: ${restart ? "normale dopo lo stop, è il fiato da ricostruire" : "stanchezza, caldo o poco sonno possono spiegarlo"}` : d < -2 ? `Allo stesso passo del ${w} il cuore ha battuto ${-d} volte in meno: stai migliorando` : `Stesso passo e stessi battiti del ${w}`); }
  if (hard != null && hard > 30 && (restart || !/interval|x\s?\d|ripet|tempo|soglia/i.test(a.name || ""))) fix.push(`${hard}% del tempo in zona 4-5: per una corsa facile è tanto. La prossima più lenta${F ? `, sotto i ${F} battiti` : ""}`);
  else if (hard != null && hard <= 20) good.push("Quasi tutta in zona facile: è così che si costruisce la base");
  return { d: a.start.slice(0, 10), name: a.name || "Corsa", km: a.km, min: Math.round(a.min), pace: p(1000 / spd(a)), hr: Math.round(a.hr) || null, hrMax: Math.round(a.hrMax) || null, up: Math.round(a.elev || 0), z: zt ? z.map((x) => Math.round((x / zt) * 100)) : null, laps: laps.map((l) => l.slice(0, 2)), good, fix };
}

/** Ultimi 7 giorni contro le 4 settimane prima. up = 1 meglio alto, -1 meglio basso. */
function trend(id, name, unit, rows, i, up, dec, tol) {
  const v = rows.map((x) => x[i]), a = avg(v.slice(-7)), b = avg(v.slice(-35, -7));
  if (a == null) return null;
  const f = (x) => (dec ? r1(x) : Math.round(x)), df = b == null ? null : a - b, big = df != null && Math.abs(df) >= tol;
  return { id, name, unit, now: f(a), before: b == null ? null : f(b), dir: !big ? 0 : df > 0 ? 1 : -1, good: !big ? null : (df > 0 ? 1 : -1) === up, spark: v.slice(-30), full: rows.slice(-90).map((x) => [x[0], x[i] ?? null]), up };
}

/** ⚖️ Confronto prima/dopo una data, dai dati Garmin. Titoli, periodi e note arrivano dal database privato ("job_compare"). */
export function compareBox(J, G, today) {
  if (!J || !J.change || !J.base) return null;
  const D = ((G && G.days) || []).filter((x) => x.date), K = [["hrv", "HRV", "ms", 1, 4, (x) => x.hrv], ["rhr", "Battiti a riposo", "bpm", -1, 2, (x) => x.rhr], ["stress", "Stress", "", -1, 3, (x) => x.stress], ["sleep", "Sonno", "ore", 1, 0.3, (x) => (x.sleepSec ? x.sleepSec / 3600 : null)]];
  const from = add(J.change, 14), mean = (a, z, f) => { const v = D.filter((x) => x.date >= a && x.date <= z).map(f).filter((x) => x != null); return v.length >= 14 ? r1(v.reduce((s, x) => s + x, 0) / v.length) : null; };
  const n = Math.max(0, Math.round((Date.parse(today) - Date.parse(from)) / DAY) + 1), diary = Array.isArray(J.neck) ? J.neck : [];
  const rows = K.map(([id, name, unit, up, tol, f]) => { const was = (J.was && J.was[id]) ?? mean(J.base[0], J.base[1], f), now = mean(add(today, -27), today, f), after = n >= 28 ? mean(from, today, f) : null, x = after != null && was != null ? after - was : null; return { id, name, unit, was, now, after, good: x == null || Math.abs(x) < tol ? null : (x > 0 ? 1 : -1) === up }; });
  const good = rows.filter((x) => x.good === true).length, bad = rows.filter((x) => x.good === false).length, left = Math.round((Date.parse(J.change) - Date.parse(today)) / DAY);
  const say = left > 0 ? `Mancano ${left} giorni al cambio. La base di confronto è già salvata.` : n < 28 ? `Ancora presto: servono almeno sei settimane di dati. Giorni utili raccolti: ${n} su 28.` : good > bad ? "Dopo il cambio i numeri sono migliori." : bad > good ? "Per ora i numeri non sono migliori di prima." : "Per ora i numeri sono simili a prima.";
  return { title: J.title || "Prima e dopo", note: J.note || "", diaryTitle: J.diaryTitle || "Diario", base: J.base, say, rows, diary: diary.slice(-12).reverse(), diary60: diary.filter((x) => x.d > add(today, -60)).length };
}
export async function compareEdit(env, b) {
  const J = (await env.KV.get("job_compare", "json")) || {}, d = /^\d{4}-\d{2}-\d{2}$/.test(b.d || "") ? b.d : romeDay();
  if (!["log", "unlog"].includes(b.op)) return { ok: false, msg: "Operazione non valida" };
  J.neck = (Array.isArray(J.neck) ? J.neck : []).filter((x) => x.d !== d);
  if (b.op === "log") { J.neck.push({ d, l: Math.max(1, Math.min(10, Math.round(+b.l || 5))), n: String(b.n || "").slice(0, 160) }); J.neck.sort((x, y) => x.d.localeCompare(y.d)); }
  await env.KV.put("job_compare", JSON.stringify(J)); return { ok: true, msg: b.op === "log" ? "Segnato" : "Tolto" };
}

export async function coachHub(env) {
  const X = await coachApi(env), today = romeDay();
  const [JC, ACTS, G, LOG, B, P, S, W, LIB, mine] = await Promise.all([env.KV.get("job_compare", "json"), env.KV.get("garmin_acts_ext", "json"), env.KV.get("garmin_ext", "json"), env.KV.get("gym_log", "json"), bodyApi(env, X), planApi(env, add(today, -90), 110), env.KV.get("coach_study", "json"), env.KV.get("coach_week", "json"), env.KV.get("coach_sources", "json"), planToday(env)]);
  const D = (d) => P.days[d] || { races: [], plan: [], done: [] }, T = B.trends, R = B.readiness || {}, rec = B.recovery, RS = B.restart;
  // 🎙 la frase del giorno
  let say, sub;
  if (rec) { say = "Oggi si recupera."; sub = "Guarire bene è l'allenamento più importante. Corsa, pesi solo quando il medico dà il via."; }
  else if (RS && !mine && R.level !== "red") { say = RS.runs ? "Oggi si assorbe." : "Si riparte! 🎉"; const nx = [1, 2, 3, 4].map((i) => D(add(today, i))).findIndex((x) => x.plan.some((p) => p.fam === "run")); sub = (nx === 0 ? "La prossima uscita è domani" : nx > 0 ? `La prossima uscita è tra ${nx + 1} giorni` : "Metti in calendario la prossima uscita") + (RS.lvl > 6 ? ": corsa lenta, a un ritmo in cui riesci a parlare." : ": corsa lenta e cammino, senza guardare il ritmo.") + (B.held ? " I pesi restano fermi." : ""); }
  else if (mine && (R.level === "red")) { say = "Oggi rallenta."; sub = "In programma c'è " + mine[0].replace(/ · .*/, "") + ", ma i segnali dicono riposo: spostalo o fallo molto facile."; }
  else if (mine) { say = "Oggi tocca a te."; sub = mine.join(" · "); }
  else if (R.level === "red") { say = "Oggi riposo."; sub = "Una passeggiata e a letto presto valgono più di un allenamento fatto stanco."; }
  else { say = R.level === "yellow" ? "Oggi piano." : "Giornata libera."; sub = "In programma non c'è niente" + (R.level === "yellow" ? ": al massimo qualcosa di facile." : ": puoi riposare o farti proporre la settimana dal calendario."); }
  if (RS && D(today).done.some((q) => q.f === "run")) { say = "Corsa fatta! 💪"; sub = "Adesso mangia, bevi e dormi: è lì che diventi più forte. Domani niente corsa."; }
  // settimana (oggi + 6) e movimento degli ultimi 7 giorni
  const strip7 = [0, 1, 2, 3, 4, 5, 6].map((i) => { const d = add(today, i), x = D(d); return { d, shift: x.shift || null, wife: x.wife || null, slot: x.slot || null, races: x.races.map((r) => r.name), plan: x.plan.map((p) => ({ id: p.id, icon: p.icon, name: p.name, fam: p.fam, src: p.src, km: p.km, min: p.min, note: p.note || "", done: p.done, warn: p.warn })) }; });
  const mv = []; for (let i = -89; i <= 0; i++) { const d = add(today, i), dn = D(d).done.filter((q) => q.f !== "log"); mv.push([d, Math.round(dn.reduce((s, q) => s + q.min, 0))]); }
  const trends = [
    trend("sleep", "Sonno", "ore", T.sleep, 1, 1, true, 0.3), trend("hrv", "HRV", "ms", T.hrv, 1, 1, false, 3), trend("rhr", "Battiti a riposo", "bpm", T.rhr, 1, -1, false, 2),
    trend("stress", "Stress", "", T.stress, 1, -1, false, 4), trend("move", "Movimento", "min al giorno", mv, 1, 1, false, 8),
  ].filter(Boolean);
  if (rec) for (const t of trends) if (t.id === "move") t.good = null; // in recupero muoversi meno è giusto
  const good = trends.filter((t) => t.good === true).map((t) => t.name.toLowerCase()), bad = trends.filter((t) => t.good === false).map((t) => t.name.toLowerCase());
  const how = `${good.length ? "Meglio del solito: " + good.join(", ") + ". " : ""}${bad.length ? "Da tenere d'occhio: " + bad.join(", ") + "." : ""}`.trim() || "Tutto nella tua norma rispetto al mese scorso.";
  const okW = W && W.at && Date.now() - Date.parse(W.at) < 16 * DAY ? W : null;
  return {
    today, at: B.at, say, sub, auto: (P.auto || []).slice(0, 6), runs: P.runs, compare: compareBox(JC, G, today), recovery: rec, restart: RS, held: B.held, ready: { label: R.label || null, score: rec ? null : R.score ?? null, level: R.level || null, why: (R.why || []).slice(0, 3) }, run: lastRun(G, ACTS, RS), week: strip7, kept: P.kept, next: P.next, trends, hrvBand: B.hrv && B.hrv.lo ? [B.hrv.lo, B.hrv.hi] : null, how, body: B.line, radar: B.radar, radarNote: B.radarNote, goals: B.goals.map((g) => ({ ...g, pos: climbPos(g) })), climb: CLIMB, badges: badges(G, Array.isArray(LOG) ? LOG : [], B, today), spirit: SPIRIT[Math.floor(Date.parse(today) / DAY) % SPIRIT.length],
    review: okW ? { at: okW.at, sum: okW.sum || "", good: okW.good || [], better: okW.better || [], next: okW.next || [], learned: (okW.learned || []).slice(0, 3) } : null,
    study: { days: (S && S.days) || 0, at: (S && S.at) || null, next: TOPICS[((S && S.n) || 0) % TOPICS.length][1], read: ((S && S.seen) || []).length, items: ((S && S.items) || []).slice(0, 12), verified: B.sources.length, verifiedAt: (LIB && LIB.at) || B.sourcesAt },
  };
}
