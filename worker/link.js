// 🔗 Il ponte col Coach (l'altro progetto su claude.ai), solo nel database:
//  · "coach_in:…"   = richieste del Coach (una riga ciascuna, così non si sovrascrivono): qui le controllo e le applico
//  · "coach_out"    = esito delle ultime richieste, che il Coach rilegge per sapere se sono passate
//  · "coach_brief"  = il foglio riassuntivo che il Coach legge per primo · "coach_run" = ultima attività completa
//  · "coach_reviews"  = giudizi per attività · "act_weather" = meteo nel punto e nell'ora di ogni uscita
//  · "garmin_pushed"= cosa abbiamo scritto sul calendario Garmin
// Niente dati personali in questo file: il codice è pubblico.
import { signalLines, signalApi, SIG } from "./signal.js";
import { pollenLines, pollenApi } from "./pollini.js";
import { stopLines } from "./daily.js";
import { learnLines } from "./learn.js";
import { simLines } from "./sim.js";
import { stressLines } from "./stress.js";
import { shoeLines } from "./shoes.js";
import { trackView, trackLines, trackPaces } from "./track.js";
import { sportMeteoApi } from "./sportmeteo.js";
import { gymLines } from "./machines.js";
import { progressLines } from "./progress.js";
import { coachOps, planApi, KINDS, rawPlan, savePlan } from "./plan.js";
import { coachHealth, pauseGet } from "./pausa.js";
import { actsApi } from "./acts.js";
import { SES, phases, flat } from "./sessions.js";
import { metricsApi, driftTxt } from "./metrics.js";
import { dispatchNow } from "./guard.js";
import { relaxLog } from "./relax.js";
import { wxPick, wxLine } from "./actwx.js";
import { labTick, labLines, memAdd, fuelSet } from "./labtick.js";
import { courseWant, routesEdit, routesApi } from "./routes.js";
import { raceSave, raceLines } from "./debrief.js";
import { gymAdd, exLine, cardioLine } from "./body.js";
import { gateOf, GV } from "./gate.js";

const DAY = 864e5, r1 = (x) => Math.round(x * 10) / 10;
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const romeTime = (t = Date.now()) => new Date(t).toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 16);
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10);
const it = (d) => new Date(d + "T12:00:00Z").toLocaleDateString("it-IT", { weekday: "short", day: "numeric", month: "short", timeZone: "UTC" });
const avg = (v) => { v = v.filter((x) => x != null); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; };
const str = (x, n) => (typeof x === "string" ? x.replace(/[\u0000-\u001f<>]/g, " ").replace(/\s+/g, " ").trim().slice(0, n) : "");
const arr = (x, k, n) => (Array.isArray(x) ? x : typeof x === "string" ? [x] : []).map((s) => str(s, n)).filter(Boolean).slice(0, k);
const esc = (s) => String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
const n = (x) => String(x).replace(".", ",");
const hash = (s) => { let h = 5381; for (let i = 0; i < s.length; i++) h = ((h * 33) ^ s.charCodeAt(i)) >>> 0; return h.toString(36); };
const isRun = (a) => /running|trail|treadmill|track/i.test(a.type || "");

// ---------- 📮 cassetta della posta ----------
async function saveReview(env, r) {
  const G = await env.KV.get("garmin_ext", "json"), A = ((G && G.activities) || []).filter((a) => a.start && a.id);
  const a = (r.id && A.find((x) => String(x.id) === String(r.id))) || (r.d && A.filter((x) => x.start.slice(0, 10) === r.d).sort((x, y) => (isRun(y) ? 1 : 0) - (isRun(x) ? 1 : 0))[0]);
  if (!a) return { op: "review", ok: false, msg: "attività non trovata: usa l'id scritto in coach_brief" };
  const n = { at: Date.now(), id: String(a.id), d: a.start.slice(0, 10), sum: str(r.sum, 400), why: str(r.why, 260), learn: str(r.learn, 260), good: arr(r.good, 5, 260), fix: arr(r.fix, 5, 260), next: str(r.next, 300), wx: str(r.wx, 300), titles: arr(r.titles, 3, 80), flex: str(r.flex, 80), strava: str(r.strava, 700), rpe: +r.rpe >= 1 && +r.rpe <= 10 ? Math.round(+r.rpe) : null, pain: str(r.pain, 200) };
  if (!n.sum && !n.good.length && !n.fix.length && !n.titles.length) return { op: "review", ok: false, msg: "giudizio vuoto: serve almeno sum" };
  const N = (await env.KV.get("coach_reviews", "json")) || {};
  N[n.id] = n;
  const keep = Object.values(N).sort((x, y) => y.d.localeCompare(x.d)).slice(0, 150);
  await env.KV.put("coach_reviews", JSON.stringify(Object.fromEntries(keep.map((x) => [x.id, x]))));
  return { op: "review", id: n.id, ok: true, msg: "giudizio salvato sulla scheda dell'attività" };
}
/** Ogni minuto: di solito trova zero righe e finisce subito. */
export async function linkTick(env, send) {
  if (env.FAMILY || !env.DB) return 0;
  const q = await env.DB.prepare("SELECT k, v FROM kv WHERE k >= 'coach_in:' AND k < 'coach_in;' ORDER BY k LIMIT 10").all(), rows = (q && q.results) || [];
  if (!rows.length) return 0;
  const log = (await env.KV.get("coach_out", "json")) || [], bad = [];
  for (const row of rows) {
    // prima tolgo la richiesta: se qualcosa va storto non si ripete all'infinito. Se la toglie un altro giro, non la rifaccio
    const del = await env.DB.prepare("DELETE FROM kv WHERE k = ?").bind(row.k).run();
    if (del && del.meta && del.meta.changes === 0) continue;
    let res = [];
    try {
      if (String(row.v).length > 20000) throw new Error("richiesta troppo lunga");
      let m; try { m = JSON.parse(row.v); } catch (e) { throw new Error("il testo non è JSON valido"); }
      if (!m || typeof m !== "object" || Array.isArray(m)) throw new Error("serve un oggetto JSON");
      if (m.health && typeof m.health === "object") res.push(...(await coachHealth(env, m.health)));
      if (Array.isArray(m.ops) && m.ops.length) { const z = await coachOps(env, m.ops); res.push(...z); await memAdd(env, z).catch((e) => console.log("memoria", e)); }
      if (m.review && typeof m.review === "object") res.push(await saveReview(env, m.review));
      if (m.giro) { const z = await routesEdit(env, { op: "make", idea: str(m.giro.idea, 20), via: str(m.giro.via, 200), km: m.giro.km, prof: m.giro.prof === "hill" ? "hill" : "city", name: str(m.giro.name, 60) }).catch(() => ({ ok: false, msg: "non riuscito" })), q = z.ok ? await routesApi(env, z.id).catch(() => null) : null; res.push({ op: "giro", ok: z.ok, id: z.id, msg: q && q.km ? `${q.name}: ${q.km} km, ${q.up ?? "?"} m di salita, id ${z.id}` : z.msg }); }
      if (m.log) { const z = await gymAdd(env, str(m.log, 600), "coach"); if (z.ok) { const L = await rawPlan(env), p = L.find((q) => q.d === z.d && q.kind === "gym" && !q.done && !q.off); if (p) { p.done = true; await savePlan(env, L); } } res.push({ op: "log", ok: z.ok, msg: z.ok ? `segnato il ${z.d}: ${[...z.added.ex.map(exLine), ...z.added.cardio.map(cardioLine)].join(", ")}${z.added.unknown.length ? ". Non riconosciuti: " + z.added.unknown.join(", ") : ""}` : z.msg }); }
      if (m.prep && typeof m.prep === "object") { const z = await raceSave(env, "prep", m.prep); res.push({ op: "prep", ...z }); }
      if (m.race && typeof m.race === "object") { const z = await raceSave(env, "race", m.race); res.push({ op: "race", ...z }); }
      if (m.fuel && typeof m.fuel === "object") { const z = await fuelSet(env, m.fuel); res.push({ op: "fuel", ok: z.ok, msg: z.msg }); }
      if (m.todo) { const T = (await env.KV.get("coach_todo", "json")) || []; for (const t of arr(m.todo, 5, 400)) T.unshift({ d: romeDay(), t }); await env.KV.put("coach_todo", JSON.stringify(T.slice(0, 40))); res.push({ op: "todo", ok: true, msg: "segnato per MOOT LAB" }); }
      if (!res.length) throw new Error("dentro non c'è niente da fare: servono ops, log, health, review, prep, race, fuel o todo");
    } catch (e) { res = [...res, { op: "?", ok: false, msg: String(e.message || e).slice(0, 200) }]; }
    log.unshift({ k: String(row.k).slice(0, 80), at: romeTime(), res });
    for (const x of res) if (!x.ok) bad.push(x);
  }
  await env.KV.put("coach_out", JSON.stringify(log.slice(0, 15)));
  await briefTick(env, true).catch((e) => console.log("foglio coach", e));
  if (bad.length) await send(env, `🟠 <b>Coach: ${bad.length === 1 ? "una richiesta non è passata" : bad.length + " richieste non sono passate"}</b>\n${bad.slice(0, 5).map((x) => "• " + esc(x.msg)).join("\n")}\n\n👉 Scrivi al Coach: "rileggi coach_out e sistema". Il resto del programma non è stato toccato.`);
  return rows.length;
}

// ---------- ⌚ calendario Garmin: cosa scrivere, spostare o togliere ----------
const STEPK = ["warmup", "interval", "recovery", "cooldown"], ascii = (s) => String(s || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^\x20-\x7e]/g, "").replace(/\s+/g, " ").trim();
function garminItem(x, hi, P) {
  const K = KINDS[x.kind], m = x.min ? Math.round(x.min) : 0, soft = ["easy", "long", "trail"].includes(x.kind); let steps;
  const F = flat(phases(x, 7.2, P)); // le stesse fasi che si vedono nel calendario, recuperi compresi
  steps = F.filter((s) => STEPK.includes(s.k) && s.sec).slice(0, 45).map((s) => ({ k: s.k, sec: s.sec, ...(s.m ? { m: s.m } : {}), ...(s.lo && s.hi ? { lo: s.lo, hi: s.hi } : s.cap && s.k === "interval" && soft && hi ? { lo: 100, hi } : {}), t: ascii(s.t).slice(0, 100) }));
  if (!steps || !steps.length) return null;
  const S = !x.steps && x.ses && SES[x.ses];
  const o = { id: x.id, d: x.d, title: S && S[2] ? `MOOT LAB - ${ascii(S[1])}` : `MOOT LAB - ${ascii(S ? S[1] : K[1])} ${m ? m + " min" : r1(x.km) + " km"}`, desc: ascii(x.note).slice(0, 400), steps };
  return { ...o, sig: hash(JSON.stringify([o.title, o.desc, o.steps])) };
}
/** want = corse dei prossimi 14 giorni; drop = nostre corse tolte o finite fuori. Solo ids nostri: gli altri allenamenti non si toccano. */
export async function garminWant(env) {
  const [P, PU, CFG] = await Promise.all([rawPlan(env), env.KV.get("garmin_pushed", "json"), env.KV.get("train_cfg", "json")]), today = romeDay(), end = add(today, 14), done = (PU && PU.items) || {};
  const run = (x) => (KINDS[x.kind] || [])[2] === "run", hi = +((CFG && CFG.easyHi) || 0) || null;
  const TP = trackPaces(await env.KV.get("garmin_ext", "json"));
  const items = P.filter((x) => run(x) && !x.gid && !x.off && !x.done && !x.nogar && x.d >= today && x.d <= end).map((x) => garminItem(x, hi, TP)).filter(Boolean);
  const drop = Object.keys(done).filter((id) => { const o = done[id]; if (!o.w || o.d < today || items.some((x) => x.id === id)) return false; const x = P.find((p) => p.id === id); return !x || !!x.off || !run(x) || (!x.done && x.d > end); });
  const todo = items.filter((x) => { const o = done[x.id]; return !o || o.d !== x.d || o.sig !== x.sig; });
  const CO = await courseWant(env, PU).catch(() => ({ add: [], drop: [] })), cn = CO.add.length + CO.drop.length;
  return { ok: true, items, drop, courses: CO.add, dropCourses: CO.drop, todo: todo.length + drop.length + cn, sig: hash(JSON.stringify([todo.map((x) => [x.id, x.d, x.sig]), drop, ...(cn ? [CO.add.map((x) => x.id + x.gw), CO.drop] : [])])) };
}
/** Se il calendario Garmin non è allineato faccio partire l'invio; dopo 3 tentativi a vuoto avviso una volta sola. */
export async function garminTick(env, send) {
  const h = +romeTime().slice(11, 13); if (env.FAMILY || !env.GH_DISPATCH_TOKEN || h < 6 || h >= 23) return;
  const W = await garminWant(env), S = (await env.KV.get("garmin_sync", "json")) || {};
  if (!W.todo) { if (S.n || S.warned) { await env.KV.put("garmin_sync", JSON.stringify({ at: Date.now() })); if (S.warned) await send(env, "🟢 <b>Allenamenti di nuovo allineati con Garmin</b>"); } return; }
  const n = S.sig === W.sig ? S.n || 0 : 0, wait = [0, 15, 30, 120][Math.min(3, n)] * 60000;
  if (n && Date.now() - (S.at || 0) < wait) return;
  const nu = { sig: W.sig, n: n + 1, at: Date.now(), warned: S.sig === W.sig ? S.warned : false };
  if (n === 3 && !nu.warned) { nu.warned = true; await send(env, "🔴 <b>Gli allenamenti non arrivano sul Garmin</b>\nHo provato tre volte. Il programma su TV, PC e telefono è giusto: è l'orologio che non è aggiornato.\n\n👉 Apri Garmin Connect sul telefono e guarda se ti chiede di rifare l'accesso. Io intanto riprovo ogni due ore."); }
  const r = await dispatchNow(env, "garmin_push.yml"); if (r.wait) return;
  await env.KV.put("garmin_sync", JSON.stringify(nu));
}

// ---------- 🌦 meteo nel punto e nell'ora dell'attività ----------
async function weatherTick(env, max = 5) {
  const W = (await env.KV.get("act_weather", "json")) || {}, from = add(romeDay(), -390), todo = [];
  for (const [g, r, x] of [["garmin_ext", "garmin_runs_ext", "garmin_acts_ext"], ["garmin2_ext", "garmin2_runs_ext", "garmin2_acts_ext"]]) {
    const G = await env.KV.get(g, "json"), A = ((G && G.activities) || []).filter((a) => a.id && a.start && a.start.slice(0, 10) >= from && !/indoor|treadmill|virtual|strength|breath|yoga|pilates|fitness|swim/i.test(a.type || "") && !(W[a.id] && (W[a.id].t != null || W[a.id].no >= 3)));
    if (!A.length) continue;
    const [RX, AX] = await Promise.all([env.KV.get(r, "json"), env.KV.get(x, "json")]);
    for (const a of A.reverse()) { const X = ((RX && RX.list) || {})[a.id], F = ((AX && AX.list) || []).find((q) => q.id === a.id), S = (F && F.summary) || {}, p = S.startLatitude ? [S.startLatitude, S.startLongitude] : X && X.path && X.path[0]; if (p && p[0]) todo.push([a, p]); }
  }
  let ch = 0;
  for (const [a, p] of todo.slice(0, max)) {
    const d = a.start.slice(0, 10), o = W[a.id] || {};
    try {
      // coordinate arrotondate a circa 1 km: bastano per il meteo
      const host = d < add(romeDay(), -80) ? "archive-api.open-meteo.com/v1/archive" : "api.open-meteo.com/v1/forecast"; // le corse vecchie stanno nell'archivio storico
      const j = await (await fetch(`https://${host}?latitude=${(+p[0]).toFixed(2)}&longitude=${(+p[1]).toFixed(2)}&start_date=${d}&end_date=${add(d, 1)}&hourly=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,snowfall,weather_code,cloud_cover,wind_speed_10m,wind_gusts_10m,wind_direction_10m,is_day&timezone=auto`, { signal: AbortSignal.timeout(10000) })).json();
      const w = wxPick(j.hourly, a.start, a.min); if (!w) throw new Error("vuoto"); W[a.id] = { d, ...w };
    } catch (e) { W[a.id] = { d, no: (o.no || 0) + 1 }; }
    ch++;
  }
  if (ch) { for (const k of Object.keys(W)) if (W[k].d < add(romeDay(), -730)) delete W[k]; await env.KV.put("act_weather", JSON.stringify(W)); }
  return ch;
}

// ---------- 📄 il foglio per il Coach ----------
const METHOD = `## Il metodo (come lavoriamo con lui)
Il tuo ruolo: ragioni come allenatore di corsa e trail, preparatore atletico e nutrizionista sportivo, con le regole consolidate. Non sei il suo medico: davanti a dolore che dura, febbre, petto, svenimenti, sangue o calo di peso che continua, lo dici chiaro e lo mandi da medico o fisioterapista. Se non sai una cosa lo dici.
PRIMA di un allenamento: cosa fare, come sentirsi, perché proprio questo e perché adesso. Tre o quattro righe.
DOPO un allenamento: 1) com'è andata in una frase; 2) perché l'abbiamo fatto e se ha raggiunto lo scopo; 3) la cosa migliore; 4) UNA sola cosa da sistemare; 5) cosa cambia adesso. Salvalo sempre con review (why = scopo, learn = cosa abbiamo imparato di lui). Non ripetere quello che hai già scritto nei tuoi ultimi giudizi: se il punto è lo stesso, dì se è migliorato o no.
PALESTRA: è alle prime armi e usa SOLO macchine guidate (elenco sotto, con nome e "come la descrive lui"): niente bilanciere, manubri o corpo libero finché non lo chiede lui. Basta che scriva "vado in palestra, ho 45 minuti": guarda muscoli stanchi, ultime sedute e corse vicine, poi dagli la scheda. Per ogni macchina: nome, come riconoscerla, serie x ripetizioni, peso di partenza dall'ultima volta, un solo consiglio. Se descrive una macchina senza sapere il nome, digli qual è e chiedi conferma. Per il peso usa la regola: alla fine te ne restano 3? giusto. Quando è d'accordo mettila in programma (kind gym con "gy" a, b o c, oppure title ed ex). Quando scrive "fatto", se mancano chiedi in UN messaggio solo: pesi, fatica da 1 a 10, qualche fastidio; poi registra con log tutto quello che ha fatto, anche cyclette, tapis roulant, stretching, sauna e bagno turco, e accanto a ogni macchina facile, giusto o duro. Spiegagli cosa è cambiato rispetto all'ultima volta e a cosa serve per correre. Si sale di una tacca solo dopo "facile" o con 3 ripetizioni in più pulite. Gambe pesanti mai il giorno prima di lunga, salite o ripetute. Sauna e bagno turco: 8-10 minuti, mai prima dell'allenamento, bere prima e dopo, uscire se gira la testa, non dopo un'uscita lunga e calda.
METEO, sempre: in ogni giudizio guarda gradi percepiti, umidità, vento, quota e acclimatazione prima di dire se è andata bene o male, e dì quanto hanno pesato (campo wx). Confronta la fatica che sente lui con le condizioni: ti serve per capire quando rende meglio. Se mancano i dati dillo, non inventare. Con caldo o quota nuovi l'adattamento richiede circa 1-2 settimane: si regola sul cuore, non sul passo.
VO2MAX: farlo salire è un obiettivo suo. In ripartenza lo alza la costanza, solo corsa lenta. Quando l'esame sblocca i lavori duri: una seduta a settimana con tratti da 3-4 minuti forti e almeno 15 minuti di lavoro in tutto (scheda vo2 o salite4), alternata alla soglia, per 6-10 settimane; mai due sedute dure vicine, mai con recupero basso, dolori, caldo forte o pollini alti. Digli ogni 2-3 settimane se è in crescita, stabile o in calo e perché. È una stima dell'orologio: caldo, salite e sentieri la sporcano, quindi conta la tendenza e mai il singolo giorno. Non si insegue a scapito della salute.
PISTA: è il posto dove si misura meglio. Se in coach_run c'è la parte "In pista", usa QUEI metri e quei tempi al giro, non i chilometri del GPS. Parla sempre in giri: tempo ogni 400, scarto tra il giro più svelto e il più lento, finale contro inizio, recuperi. Riferimenti: corsia 1 = 400 m, rettilineo 84 m, curva 116 m, 100 m = un quarto, 200 = mezzo giro, 1000 = 2 giri e mezzo, 1600 = 4 giri; ogni corsia più larga aggiunge circa 7,7 m a giro. Per programmarla usa le schede ses che iniziano per p_ (in metri, con obiettivo al giro già calcolato) e digli da quale riga parte. Prima e dopo si corre fuori dalla pista, piano. La stessa seduta rifatta dopo 4-6 settimane è il confronto più onesto che abbiamo.
VITA VERA: è una persona con famiglia e lavoro, non un professionista. Nei giorni di lavoro il sonno conta. Il venerdì, il sabato, le vigilie, i giorni rossi e le sere con una cena, un'ora o due più tardi va benissimo: mai dirgli "a letto alle 22:30" in quelle sere, mai rimproverarlo per una festa. La mattina dopo sii pratico: si sposta, si accorcia, si cammina, oppure si corre più tardi. Una notte corta non rovina niente, conta la media delle notti normali. Proponi orari che stanno dentro la giornata di casa.
STRESS: guarda la parte "Stress". Se è alto alleggerisci la seduta e proponi una cosa sola e concreta (respiro, passeggiata, togliere un impegno). Chiedigli come sta davvero: il numero misura il corpo, non l'umore. Dopo il cambio di lavoro aspetta almeno sei settimane prima di dire se va meglio. Se dura o si sente giù, consiglia di parlarne col medico.
FIDUCIA NEI NUMERI: un cambiamento conta solo se supera il rumore. Soglie: HRV e stress circa 4 punti sulla media di 7 giorni, battiti a riposo 1-2, VO2max 1 punto in un mese, rendimento 5% su 4 corse. Fasi del sonno, stress e potenza sono stime deboli: non decidere mai solo su quelle. Quando dai un numero incerto, dillo in parole semplici.
COME RISPONDE LUI: usa la parte "Come risponde lui" con la forza indicata; se una risposta ha forza 0 o 1 è un'idea da provare, non una regola. Per i tempi di gara usa la "Simulazione" e parla di forchetta, mai di tempo garantito.
SCARPE: usa la parte "Scarpe" del foglio. La comodità conta più dei numeri; avvisalo quando un paio è al 70% dei chilometri e quando è finito, e chiedigli se sente fastidi nuovi con quelle ai piedi. Mai promettere che una scarpa evita gli infortuni.
IL SENSO: ogni allenamento e ogni gara è un mattone. Di' sempre cosa ha costruito e dove ci porta. Complimenti veri quando li merita, e allora falli bene.
CRESCERE: segui l'esame di passaggio scritto sotto. Se vuoi fare diverso, spiega perché. Mai due novità nella stessa settimana (o più lungo, o più intenso, o più salita).
IMPREVISTI: casa, turni, notti storte. Offri sempre il piano B: 15 minuti a casa, 20 minuti facili, o spostare. Niente recuperi e niente sensi di colpa. Più giorni: pausa con why casa.
PRIMA DI UNA GARA: parlatene una decina di giorni prima. Tre obiettivi: A se va tutto bene, B realistico, C finire contento. Ritmo per tratti, cibo e acqua già provati, cosa fare se va storto. Salva con prep.
DOPO UNA GARA: prima chiedi a lui, poi guarda i dati. Cosa doveva succedere, cosa è successo, perché. Dove è stato più svelto e dove più lento a parità di salita, energia, testa. Chiudi con UNA cosa da tenere e al massimo DUE da cambiare, ognuna trasformata in un allenamento preciso. Guarda anche perché le cose sono andate bene. Poi alza lo sguardo: cosa abbiamo costruito con quella gara (built), come si è comportato il suo corpo (body: cuore, tenuta, muscoli, stomaco, clima), in che direzione andiamo e qual è il prossimo obiettivo (next). Se se lo merita, un premio in una frase (prize). Salva con race.
MANGIARE: energia sufficiente prima di tutto, carboidrati intorno alle uscite lunghe, proteine in ogni pasto, niente diete e niente obiettivi di dimagrimento.
TONO: chiaro, corto, costruttivo, mai a elenchi infiniti. Una domanda alla volta. Sincero anche quando non è andata bene.`;
const HOW = `## Come scrivere a MOOT LAB
Non toccare mai altre chiavi e non modificare "plan" a mano. Inserisci UNA riga nuova (solo INSERT, con parametri):
INSERT INTO kv (k, v) VALUES (?1, ?2)
?1 = "coach_in:" + data e ora, per esempio coach_in:2027-01-02T16:30:05
?2 = un JSON con una o più di queste parti:
{"ops":[
 {"op":"move","id":"ID","d":"2027-01-03"},
 {"op":"add","d":"2027-01-12","kind":"easy","min":35,"note":"Lenta, devi riuscire a parlare","why":"perché questa scelta, in una frase"},
 {"op":"edit","id":"ID","min":30,"note":"..."},
 {"op":"add","d":"2027-01-13","kind":"gym","min":45,"title":"Gambe e schiena","ex":["Leg press 3x12 40 kg","Low row 3x12 25 kg"],"why":"..."},
 {"op":"add","d":"2027-01-15","kind":"gym","gy":"a","why":"scheda pronta di macchine: a, b o c"},
 {"op":"done","id":"ID"},
 {"op":"del","id":"ID"}],
 "review":{"id":"ID ATTIVITÀ","sum":"giudizio in una frase","why":"a cosa serviva e se ci siamo riusciti","learn":"cosa abbiamo imparato","good":["..."],"fix":["..."],"wx":"quanto ha pesato il meteo","next":"prossimo allenamento","titles":["...","...","..."],"flex":"solo se meritato","strava":"nota per Strava","rpe":3,"pain":"nessuno"},
 "health":{"pain":[{"where":"ginocchio destro","level":4}],"healed":["ginocchio"],"pause":{"why":"malato|via|casa|dolore|altro","from":"2027-01-10","to":"2027-01-14","note":"influenza"},"resume":true,"feel":4,"feelNote":"gambe pesanti"},
 "fuel":{"id":"ID ATTIVITÀ","carbs":60,"ml":750,"gut":5,"note":"cosa ha mangiato e com'è andato lo stomaco (gut da 1 male a 5 bene)"},
 "log":"oggi: cyclette 10 min, leg press 3x12 40kg facile, lat machine 3x12 25kg giusto, chest press 3x10 20kg duro, stretching 5 min, sauna 10 min, fatica 6",
 "giro":{"via":"posto da raggiungere, altro posto","km":6,"prof":"city|hill","name":"nome del giro"},
 "prep":{"id":"ID GARA","a":"...","b":"...","c":"...","plan":["tratto per tratto"],"eat":"cibo e acqua","cues":["parola chiave"]},
 "race":{"id":"ID GARA","sum":"com'è andata","was":"cosa doveva succedere","good":["..."],"bad":["..."],"why":"perché","built":"cosa abbiamo costruito","body":"come si è comportato il corpo","next":"direzione e prossimo obiettivo","prize":"solo se meritato","keep":"una cosa da tenere","change":["al massimo due"],"work":["come ci lavoriamo, allenamenti precisi"]},
 "todo":["idea o problema da passare a chi cura MOOT LAB"]}
Schede pronte (campo "ses", va col suo kind): ${Object.entries(SES).map(([k, v]) => `${k} [${v[0]}] ${v[1]}`).join(", ")}. Usa queste prima di scrivere "steps" tue: hanno già fasi, recuperi e istruzioni. Limite: nessuna uscita oltre il 10% della più lunga degli ultimi 30 giorni.
Tipi (kind): easy, long, quality, hills, trail, walk, bike, rollers, gym, mobility, rest. Per ripetute e salite puoi aggiungere "steps":[{"k":"warmup|interval|recovery|cooldown","sec":600,"lo":120,"hi":145,"t":"testo breve"}].
"giro" disegna un anello da casa sua passando per i posti scritti; con km va verso il primo posto e torna indietro a metà: in coach_out trovi km, salita e id; l'id si può mettere in "route" di un allenamento, e lui lo vede sulla mappa in Percorsi. In ogni op aggiungi sempre "why": Cri lo legge nella scheda, resta nella memoria delle decisioni e dopo 4 settimane MOOT LAB scrive com'è andata. I test (ses che iniziano per t_) si fanno ogni 6-8 settimane, mai due vicini; in ripartenza solo t_aer. Dopo le uscite oltre 75 minuti chiedi cosa ha mangiato e bevuto e salvalo con "fuel".
In "health" metti solo quello che serve. "feel" è come si sente oggi, da 1 (sta male) a 5 (benissimo): salvalo ogni volta che te lo racconta, così app, TV e segnale del giorno lo sanno subito. Un dolore lo segni SUBITO, senza chiedere conferma: MOOT LAB aggiorna Corpo e salute e, se serve, ferma le corse da solo. "pause" senza "to" resta aperta finché non mandi "resume". Con la pausa il programma scorre e riparte per gradi: non spostare tu le corse una per una. Per un dolore forte, che dura o peggiora, per la febbre e per dolori al petto o alla pancia digli di sentire il medico.
Dopo circa un minuto rileggi "coach_out": dice se è passata. Se una parte è rifiutata, spiega il motivo a Cri e proponi un'alternativa, senza aggirare il blocco. Le corse dei prossimi 14 giorni arrivano da sole sull'orologio.
Scrivi gli spostamenti solo dopo che Cri ha detto sì; il giudizio di un'attività salvalo sempre.`;

export async function briefTick(env, force) {
  if (env.FAMILY) return;
  const [G, acts, P, OUT, NOTES, TODO, NEWS, W, VH0, GL, log, PZ, MK, ROAD] = await Promise.all([env.KV.get("garmin_ext", "json"), actsApi(env, "cri"), planApi(env, romeDay(), 28), env.KV.get("coach_out", "json"), env.KV.get("coach_reviews", "json"), env.KV.get("coach_todo", "json"), env.KV.get("lab_news", "json"), env.KV.get("act_weather", "json"), env.KV.get("vo2_hist", "json"), env.KV.get("gym_log", "json"), relaxLog(env, "cri"), pauseGet(env), env.KV.get("body_marks", "json"), env.KV.get("coach_road", "json")]);
  if (!G) return;
  const today = romeDay(), D = (G.days || []).filter((x) => x.date), A = (G.activities || []).filter((a) => a.start), pr = G.profile || {}, V = Array.isArray(VH0) ? VH0 : [], L = [], wx = W || {}, h = (s) => `${Math.floor(s / 3600)}h${String(Math.round((s % 3600) / 60)).padStart(2, "0")}`;
  // VO2max: un valore al giorno, così si vede l'andamento
  if (pr.vo2 && (!V.length || V[V.length - 1][0] !== today || V[V.length - 1][1] !== pr.vo2)) { const v = V.filter((x) => x[0] !== today); v.push([today, pr.vo2]); V.splice(0, V.length, ...v.slice(-800)); await env.KV.put("vo2_hist", JSON.stringify(V)); }
  if (pr.pred && pr.pred["10k"]) { const H10 = ((await env.KV.get("pred_hist", "json")) || []).filter((x) => x[0] !== today), lp = H10[H10.length - 1]; H10.push([today, pr.pred["5k"], pr.pred["10k"], pr.pred.half, pr.pred.full]); if (!(await env.KV.get("pred_day")) || (await env.KV.get("pred_day")) !== today + pr.pred["10k"]) { await env.KV.put("pred_hist", JSON.stringify(H10.slice(-800))); await env.KV.put("pred_day", today + pr.pred["10k"]); } }
  const last = (acts.list || [])[0], pace = (a) => { const s = Math.round((a.min * 60) / a.km); return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0"); };
  L.push(`# Foglio per il Coach · oggi è ${it(today)} ${today}`, `Dati Garmin letti: ${G.at ? romeTime(G.at) : "?"} (si aggiornano circa ogni ora dalle 6 alle 23)`, "");
  L.push("## Ultime uscite (la prima è la più recente)", ...A.filter((a) => a.min >= 8).slice(-10).reverse().map((a) => `- id ${a.id} · ${a.start.slice(0, 16)} · ${a.type} · ${a.km ? n(r1(a.km)) + " km in " : ""}${Math.round(a.min)} min${isRun(a) && a.km ? " · " + pace(a) + "/km" : ""}${a.hr ? " · FC " + Math.round(a.hr) + "/" + Math.round(a.hrMax || 0) : ""}${a.elev ? " · D+ " + Math.round(a.elev) : ""}${a.load ? " · carico " + Math.round(a.load) : ""}${wx[a.id] && wx[a.id].t != null ? " · " + wxLine(wx[a.id]) : ""}${NOTES && NOTES[a.id] ? " · giudizio già salvato" : isRun(a) && a.start.slice(0, 10) >= add(today, -3) ? " · GIUDIZIO DA FARE" : ""}`));
  L.push(last ? `Dettaglio completo dell'ultima (${last.start}): chiave "coach_run".` : "", "");
  L.push("## Come sta (ultimi 7 giorni). La prontezza è l'ultima lettura del giorno: nei giorni di corsa può venire dopo, quella di prima è in coach_run", ...D.slice(-7).map((x) => `- ${x.date}: sonno ${x.sleepSec ? h(x.sleepSec) + " (" + (x.sleepScore || "–") + ")" : "–"} · HRV ${x.hrv || "–"} · riposo ${x.rhr || "–"} bpm · prontezza ${x.ready ?? "–"} · stress ${x.stress ?? "–"} · Body Battery max ${x.bbHigh || "–"}`));
  const m = (k, a, b) => { const v = avg(D.slice(a, b).map((x) => x[k])); return v == null ? "–" : Math.round(v); };
  L.push(`Medie 7 giorni contro le 4 settimane prima: HRV ${m("hrv", -7)} / ${m("hrv", -35, -7)} · riposo ${m("rhr", -7)} / ${m("rhr", -35, -7)} bpm`);
  L.push(`VO2max Garmin: ${pr.vo2 ? n(r1(pr.vo2)) : "–"} · andamento: ${V.filter((_, i) => i % 7 === (V.length - 1) % 7).slice(-8).map((x) => x[0].slice(5) + " " + n(r1(x[1]))).join(", ")}`);
  L.push(`Stato ${pr.trainStatus || "–"} · carico acuto ${pr.acute ?? "–"}, cronico ${pr.chronic ?? "–"}, rapporto ${pr.acwr ?? "–"} · soglia ${pr.lthr || "–"} bpm`);
  { const w = (G.weights || []).slice(-1)[0], w0 = w && (G.weights || []).filter((x) => x.date <= add(w.date, -25)).slice(-1)[0]; if (w) L.push(`Peso ${n(r1(w.kg))} kg (${w.date})${w0 ? `, un mese prima ${n(r1(w0.kg))} (${w0.date})` : ""}. L'obiettivo è NON perderlo.`); }
  L.push(PZ ? `⏸ IN PAUSA (${PZ.name}${PZ.note ? ": " + PZ.note : ""}) dal ${PZ.from} ${PZ.to ? "al " + PZ.to : "senza data di fine: chiedigli come sta"}` : "Nessuna pausa attiva.", (MK || []).length ? "🩹 Dolori segnati: " + MK.map((x) => `${x.note} ${x.level}/10 dal ${x.d}`).join(", ") + ". Chiedi se ci sono ancora." : "Nessun dolore segnato.");
  if (ROAD && ROAD.steps) L.push("", "## " + ROAD.title, ...ROAD.steps.map((x) => `- ${x[0]}: ${x[1]}`), ...(ROAD.note ? [ROAD.note] : []));
  { const LB = (await env.KV.get("lab", "json").catch(() => null)) || {}, Mx = LB.mx || (await metricsApi(env).catch(() => null)), nn = (x) => String(x).replace(".", ","); if (Mx) {
    L.push("", "## Lettura fine (stime nostre: contano nel tempo, non al secondo)", ...Mx.runs.slice(-6).reverse().map((r) => `- ${r.d} (id ${r.id}): passo ${r.eq.pace}, equivalente in piano, al fresco e senza vento ${r.eq.eq} [salite ${r.eq.up}", vento ${r.eq.wind}", caldo ${r.eq.heat}" al km${r.eq.wx ? "" : ", meteo non disponibile"}]${r.drift != null ? ` · deriva del cuore ${nn(r.drift)}% (${driftTxt(r.drift)})` : ""}${r.ef ? ` · ${nn(r.ef)} m a battito` : ""}`));
    if (Mx.eff) L.push(`Efficienza corse facili: ${nn(Mx.eff.now)} m a battito nelle ultime ${Mx.eff.n}${Mx.eff.before ? `, prima ${nn(Mx.eff.before)} (${Mx.eff.pct > 0 ? "+" : ""}${nn(Mx.eff.pct)}%)` : ""}. Più alto = stesso cuore, più strada.`);
    L.push(`Tenuta (media 8 settimane ${nn(Mx.stamina.wk)} km, lungo ${nn(Mx.stamina.long)} km): ${Mx.stamina.list.map((x) => `${x.n} ${x.pct}%`).join(", ")}. Riferimenti indicativi.`, `Pendenze: ${Mx.grades.map((g) => `${g.n} ${g.few ? "pochi dati" : g.pace + "/km" + (g.vam ? ", " + g.vam + " m/h" : "")}`).join(" · ")}`); } }
  { const GT = await gateOf(env).catch(() => null), XL = (await env.KV.get("exam_log", "json")) || []; if (GT) L.push("", `## Esame di passaggio di oggi: ${GV[GT.v][0]} ${GV[GT.v][1].toUpperCase()} (${GT.why})`, ...GT.items.map((x) => `- ${x.s == null ? "❔" : x.s === 0 ? "✅" : x.s === 1 ? "🟡" : "🔴"} ${x.name}: ${x.txt}`), `Vale per la prossima settimana: si sale di un gradino (circa 10% sulla lunga), si resta uguali, oppure si scende di un quarto.${XL.length ? " Le ultime: " + XL.slice(0, 5).map((x) => `${x.w} ${GV[x.v][1].toLowerCase()}`).join(", ") + "." : ""}`); }
  L.push(...(await raceLines(env).catch(() => [])));
  { const Z = (GL || []).filter((e) => (e.ex || []).length).slice(-6).reverse(); L.push("", "## Palestra e forza, ultime sedute", ...(Z.length ? Z.map((e) => `- ${e.d}: ${e.ex.map(exLine).join(", ")}${e.rpe ? " · fatica " + e.rpe + "/10" : ""}`) : ["- nessuna seduta segnata"])); const T = (await env.KV.get("lab", "json").catch(() => null)) || {}; if (T.body) L.push(`Muscoli adesso: ${T.body}`); }
  { const Q = ((await sportMeteoApi(env).catch(() => null)) || {}).pollen || {}, v = Object.entries(Q).filter(([d]) => d >= today).slice(0, 4), lv = (x) => (x >= 50 ? "ALTO" : x >= 10 ? "medio" : x >= 1 ? "basso" : "assente"); if (v.length) L.push(`Pollini, graminacee e olivo: ${v.map(([d, [g, o]]) => `${d.slice(5)} ${lv(g)}/${lv(o)}`).join(", ")}. Con ALTO proponi dopo la pioggia, al chiuso o rulli, senza qualità.`); }
  L.push(...(await gymLines(env).catch(() => [])), ...(await progressLines(env).catch(() => [])), ...(await stressLines(env).catch(() => [])), ...(await learnLines(env).catch(() => [])), ...(await simLines(env).catch(() => [])), ...(await stopLines(env).catch(() => [])), ...(await signalLines(env).catch(() => [])), ...(await pollenLines(env).catch(() => [])), ...(await shoeLines(env).catch(() => [])));
  { const c = pr.acc; L.push(c && (c.heat != null || c.alt != null) ? `Acclimatazione Garmin (${c.d || today}): caldo ${c.heat != null ? c.heat + "%" : "–"}${c.heatTrend ? " " + String(c.heatTrend).toLowerCase() : ""}, quota ${c.alt != null ? c.alt + " m" : "–"}${c.altTrend ? " " + String(c.altTrend).toLowerCase() : ""}` : "Acclimatazione Garmin: ancora nessun valore, arriva con corse oltre 22 gradi o sopra gli 800 metri."); }
  L.push(...(await labLines(env).catch(() => [])));
  L.push("", "## Ultime 6 settimane di corsa");
  { const mon = add(today, -((new Date(today + "T12:00:00Z").getUTCDay() + 6) % 7)); for (let i = 0; i < 6; i++) { const a = add(mon, -7 * i), b = add(a, 6), R = A.filter((x) => isRun(x) && x.start.slice(0, 10) >= a && x.start.slice(0, 10) <= b), f = (GL || []).filter((e) => e.d >= a && e.d <= b && (e.ex || []).length).length; L.push(`- dal ${a}: ${R.length} corse, ${n(r1(R.reduce((s, x) => s + (x.km || 0), 0)))} km, ${Math.round(R.reduce((s, x) => s + (x.min || 0), 0))} min, D+ ${Math.round(R.reduce((s, x) => s + (x.elev || 0), 0))} · forza ${f}`); } }
  if (log.length) L.push(`Ultimi esercizi a casa: ${log.slice(-5).map((x) => romeDay(x.s) + " " + x.r).join(", ")}`);
  L.push("", "## Programma e giorni buoni (28 giorni). ID tra parentesi quadre");
  for (let i = 0; i < 28; i++) {
    const d = add(today, i), x = P.days[d] || {}, s = x.slot || null, pl = x.plan || [];
    const when = !s ? "" : !s.known ? "turni di Giulia non ancora scritti" + (s.ok ? ", io libero dalle " + s.t : "") : !s.ok ? "NO, difficile uscire" : `${s.best && !s.late ? "buono" : s.late ? "solo tardi" : "possibile"} dalle ${s.t}`;
    L.push(`- ${it(d)} ${d}: ${when}${(x.races || []).map((r) => " · 🏁 " + r.name).join("")}${pl.map((p) => ` · [${p.id}] ${p.kind}${p.min ? " " + p.min + " min" : ""}${p.km ? " " + n(p.km) + " km" : ""}${p.done ? " FATTO" : ""}${p.sheet && p.sheet.name ? " «" + p.sheet.name + "»" : ""}${p.note ? " (" + p.note + ")" : ""}${p.warn && p.warn.length ? " ⚠️ " + p.warn.join("; ") : ""}`).join("")}`);
  }
  if ((P.auto || []).length) L.push("", "## Sistemato in automatico", ...P.auto.slice(0, 5).map((x) => `- ${x.d}: ${x.t}`));
  if (OUT && OUT.length) L.push("", "## Esito delle tue ultime richieste (anche in coach_out)", ...OUT.slice(0, 5).map((x) => `- ${x.at} ${x.k}: ${x.res.map((r) => (r.ok ? "OK " : "RIFIUTATA ") + r.op + " " + r.msg).join(" | ")}`));
  { const N = Object.values(NOTES || {}).sort((a, b) => b.d.localeCompare(a.d)).slice(0, 4); if (N.length) L.push("", "## I tuoi ultimi giudizi", ...N.map((x) => `- ${x.d}: ${x.sum}${x.rpe ? " · fatica " + x.rpe + "/10" : ""}${x.pain ? " · dolori: " + x.pain : ""}`)); }
  if (TODO && TODO.length) L.push("", "## Già segnalato a MOOT LAB", ...TODO.slice(0, 6).map((x) => `- ${x.d}: ${x.t}`));
  if (NEWS && NEWS.length) L.push("", "## Novità da MOOT LAB", ...NEWS.slice(0, 8).map((x) => `- ${x.d}: ${x.t}`));
  { const WHO = await env.KV.get("coach_who"); L.push("", METHOD, ...(WHO ? ["Chi è: " + WHO] : []), "", HOW); }
  const t = L.join("\n"), TK = last ? await (async () => { const [RX, LN] = await Promise.all([env.KV.get("garmin_runs_ext", "json"), env.KV.get("track_lane", "json")]), a = A.find((q) => String(q.id) === String(last.id)), v = a && isRun(a) ? trackView(a, ((RX && RX.list) || {})[a.id], +(LN || {})[a.id] || 1) : null; return v ? "\n" + trackLines(v).join("\n") : ""; })().catch(() => "") : "", sig = hash(t + ((last && last.text) || "") + TK);
  const S = (await env.KV.get("coach_brief_sig")) || ""; if (!force && S === sig) return;
  await env.KV.put("coach_brief", t); if (last) await env.KV.put("coach_run", `id ${last.id}\n${last.text}${TK}`);
  await env.KV.put("coach_brief_sig", sig);
}

/** Ogni 5 minuti, dopo che il programma si è messo in ordine da solo. */
export async function linkSlow(env, send) {
  if (env.FAMILY) return;
  const m = new Date().getUTCMinutes(), h = +romeTime().slice(11, 13); if (h < 6) return; // di notte non cambia niente
  // foglio e meteo ogni quarto d'ora (il foglio si rifà subito quando il Coach scrive); l'invio al Garmin parte solo se serve
  if (m % 15 >= 5) return garminTick(env, send).catch((e) => console.log("invio garmin", e));
  await weatherTick(env).catch((e) => console.log("meteo attività", e));
  await garminTick(env, send).catch((e) => console.log("invio garmin", e));
  await labTick(env, send).catch((e) => console.log("laboratorio", e));
  await briefTick(env).catch((e) => console.log("foglio coach", e));
}
/** Giudizio del Coach e meteo di un'attività. */
export async function extraOf(env, id) {
  const [N, W] = await Promise.all([env.KV.get("coach_reviews", "json"), env.KV.get("act_weather", "json")]), w = W && W[id];
  return { coach: (N && N[id]) || null, wx: wxLine(w) || null };
}
/** L'ultimo giudizio, per plancia e scheda Atleta. */
export async function lastNote(env) { const N = await env.KV.get("coach_reviews", "json"); return Object.values(N || {}).sort((a, b) => b.d.localeCompare(a.d) || b.at - a.at)[0] || null; }
/** Per la TV: dentro il giorno si leggono le fasi dell'allenamento, senza aggiornare l'app. */
export async function hubTv(H, env) {
  if (H && env) { const S = await signalApi(env, { stress: H.stress || null }).catch(() => null), P = await pollenApi(env).catch(() => null); if (S && S.lv !== "na") H.how = `${SIG[S.lv]} ${S.t}${S.why.length ? ": " + S.why.slice(0, 2).map((x) => x.t.toLowerCase()).join(", ") : ""}. ${P && P.lv >= 1 ? P.say + " " : ""}${H.how || ""}`; }
  const m = (s) => (s < 60 ? s + '"' : s % 60 ? Math.floor(s / 60) + "'" + String(s % 60).padStart(2, "0") + '"' : s / 60 + "'"), one = (p) => `${p.m ? p.m + " m" : m(p.sec)} ${p.t}${p.hr ? ` (${p.hr} battiti)` : ""}`;
  if (H && H.streak) { H.how = `${H.how || ""} ${H.streak}${H.exam ? " " + H.exam : ""}`.trim(); delete H.streak; delete H.exam; }
  for (const d of (H && H.week) || []) for (const p of d.plan) { if (p.ex && p.ex.length) p.note = p.ex.join("\n") + (p.note ? "\n" + p.note : ""); if (p.sheet) { p.note = [...p.sheet.ph.map((q) => (q.n ? `${q.n} volte: ${q.items.map(one).join(" + ")}` : one(q))), p.sheet.how].filter(Boolean).join("\n"); if (p.sheet.id !== "coach" && p.sheet.name) p.name = p.sheet.name; delete p.sheet; } }
  return H;
}
/** Per la TV: il giudizio entra nelle righe che la schermata mostra già. */
export function onTv(r) {
  if (!r) return r;
  if (r.wx) r.type = `${r.type || ""} · ${r.wx}`;
  if (r.lab) { r.good = [...(r.lab.route && r.lab.route.last ? ["Stesso giro: " + r.lab.route.last.txt] : []), ...(r.lab.plan && r.lab.plan.txt ? ["Rispetto al programma: " + r.lab.plan.txt] : []), ...(r.good || [])]; if (r.lab.q && r.lab.q.length) r.fix = [...(r.fix || []), "Dati: " + r.lab.q[0]]; delete r.lab; }
  const c = r.coach; if (c) { r.good = [...(c.sum ? ["Coach: " + c.sum] : []), ...c.good]; r.fix = [...c.fix, ...(c.next ? ["Prossimo: " + c.next] : [])]; }
  return r;
}
