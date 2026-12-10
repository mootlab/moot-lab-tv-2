// Salute: analisi dei dati Garmin (KV "garmin_ext", privato) → stato del giorno, andamenti, recupero, consigli con fonti.
// Il codice è pubblico: qui solo la logica e testi generici. I dati personali stanno solo nel database.

const SRC = {
  garminHrv: { name: "Garmin · HRV status (manuale)", url: "https://www8.garmin.com/manuals/webhelp/GUID-607F08F6-33FC-40BF-9727-84E54043D82D/EN-US/GUID-9282196F-D969-404D-B678-F48A13D8D0CB.html" },
  aasm: { name: "AASM e SRS · quante ore dormire (2015)", url: "https://aasm.org/advocacy/position-statements/adult-sleep-duration-health-advisory/" },
  aasm2: { name: "AASM · il sonno è essenziale (2021): durata, qualità, orari, regolarità", url: "https://pmc.ncbi.nlm.nih.gov/articles/PMC8494094/" },
  who: { name: "OMS · attività fisica per adulti", url: "https://www.who.int/news-room/fact-sheets/detail/physical-activity" },
  aha: { name: "American Heart Association · frequenza a riposo", url: "https://www.heart.org/en/healthy-living/fitness/fitness-basics/target-heart-rates" },
  bmi: { name: "OMS · indice di massa corporea", url: "https://www.who.int/data/gho/data/themes/topics/topic-details/GHO/body-mass-index" },
};

const avg = (a) => { a = a.filter((x) => x != null && !isNaN(x)); return a.length ? a.reduce((s, x) => s + x, 0) / a.length : null; };
const sd = (a) => { const m = avg(a); a = a.filter((x) => x != null); return m == null || a.length < 3 ? null : Math.sqrt(avg(a.map((x) => (x - m) ** 2))); };
const r1 = (x) => (x == null ? null : Math.round(x * 10) / 10);
const minOf = (t) => { if (!t) return null; const [h, m] = t.split(":").map(Number); let v = h * 60 + m; if (v < 12 * 60) v += 1440; return v; }; // dopo mezzanotte conta come "tardi"
const hm = (v) => (v == null ? "–" : `${String(Math.floor((v % 1440) / 60)).padStart(2, "0")}:${String(Math.round(v % 60)).padStart(2, "0")}`);
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10);
const HRV_IT = { BALANCED: "Bilanciato", UNBALANCED: "Sbilanciato", LOW: "Basso", POOR: "Scarso", NONE: "In calcolo" };
const TYPE_IT = { running: "🏃 Corsa", trail_running: "⛰ Trail", treadmill_running: "🏃 Tapis roulant", cycling: "🚴 Bici", road_biking: "🚴 Bici da strada", gravel_cycling: "🚴 Gravel", mountain_biking: "🚵 MTB", indoor_cycling: "🚴 Rulli", virtual_ride: "🚴 Rulli", walking: "🚶 Camminata", hiking: "🥾 Escursione", strength_training: "🏋 Palestra", fitness_equipment: "🏋 Palestra", indoor_cardio: "🏋 Cardio", yoga: "🧘 Yoga", swimming: "🏊 Nuoto", lap_swimming: "🏊 Piscina", other: "✳️ Altro" };
export const typeIt = (t) => TYPE_IT[t] || "✳️ " + String(t || "altro").replace(/_/g, " ");

export async function healthApi(env) {
  const G = await env.KV.get("garmin_ext", "json");
  const rec = await env.KV.get("recupero", "json"); // {date, label, heavyDays, fullDays}
  if (rec && !rec.src) rec.src = (await env.KV.get("recupero_src", "json")) || [];
  if (!G || !(G.days || []).length) return { empty: true, recovery: rec || null };
  const P = G.profile || {};
  const D = G.days;
  const today = D[D.length - 1].date;
  const last = (n, k) => D.slice(-n).map((x) => x[k]);
  const range = (from, to, k) => D.filter((x) => x.date > from && x.date <= to).map((x) => x[k]);
  const L = D[D.length - 1];
  const night = [...D].reverse().find((x) => x.hrv || x.sleepSec) || L;

  // HRV
  const hrv = { last: night.hrv, avg7: r1(avg(last(7, "hrv"))), prev7: r1(avg(range(add(today, -14), add(today, -7), "hrv"))), low: night.hrvLow, high: night.hrvHigh, status: night.hrvStatus, statusIt: HRV_IT[night.hrvStatus] || "–", avg60: r1(avg(last(60, "hrv"))) };
  hrv.trend = hrv.avg7 != null && hrv.prev7 != null ? r1(hrv.avg7 - hrv.prev7) : null;
  // battiti
  const rhr = { last: L.rhr ?? night.rhr, avg7: r1(avg(last(7, "rhr"))), avg30: r1(avg(last(30, "rhr"))), min30: Math.min(...last(30, "hrMin").filter(Boolean)), max30: Math.max(...last(30, "hrMax").filter(Boolean)) };
  rhr.delta = rhr.avg7 != null && rhr.avg30 != null ? r1(rhr.avg7 - rhr.avg30) : null;
  const rr = rhr.avg30;
  rhr.cls = rr == null ? "" : rr < 50 ? "da atleta di resistenza" : rr < 60 ? "molto allenato" : rr < 70 ? "buono" : rr < 80 ? "nella media" : rr <= 100 ? "alto ma nella norma" : "sopra la norma: parlane col medico";
  // sonno
  const S7 = D.slice(-7).filter((x) => x.sleepSec);
  const sleep = { avg7: r1(avg(S7.map((x) => x.sleepSec / 3600))), avg30: r1(avg(D.slice(-30).filter((x) => x.sleepSec).map((x) => x.sleepSec / 3600))), score7: Math.round(avg(S7.map((x) => x.sleepScore)) || 0) || null,
    bed: hm(avg(S7.map((x) => minOf(x.bed)))), bedSd: Math.round(sd(S7.map((x) => minOf(x.bed))) || 0) || null, wake: hm(avg(S7.map((x) => minOf(x.wake) % 1440))), short: S7.filter((x) => x.sleepSec < 6 * 3600).length,
    deepPct: Math.round(100 * avg(S7.map((x) => x.deep / x.sleepSec)) || 0) || null, remPct: Math.round(100 * avg(S7.map((x) => x.rem / x.sleepSec)) || 0) || null, last: night.sleepSec ? r1(night.sleepSec / 3600) : null, lastScore: night.sleepScore };
  // stress e body battery
  const stress = { avg7: Math.round(avg(last(7, "stress")) || 0) || null, avg30: Math.round(avg(last(30, "stress")) || 0) || null, bb: L.bbHigh, bb7: Math.round(avg(last(7, "bbHigh")) || 0) || null };
  // attività: OMS = 150-300 min moderati (o 75-150 intensi) a settimana; minuti intensi contano doppio
  const week = D.slice(-7), weekMin = week.reduce((s, x) => s + (x.modMin || 0) + 2 * (x.vigMin || 0), 0);
  const A = G.activities || [];
  const aIn = (from) => A.filter((a) => (a.start || "").slice(0, 10) > from);
  const load7 = aIn(add(today, -7)).reduce((s, a) => s + (a.load || 0), 0), load28 = aIn(add(today, -28)).reduce((s, a) => s + (a.load || 0), 0) / 4;
  const byType = {};
  for (const a of aIn(add(today, -30))) { const k = typeIt(a.type); byType[k] = byType[k] || { n: 0, min: 0, km: 0, kcal: 0 }; byType[k].n++; byType[k].min += a.min || 0; byType[k].km += a.km || 0; byType[k].kcal += a.kcal || 0; }
  const weeks = [];
  for (let w = 11; w >= 0; w--) { const to = add(today, -7 * w), from = add(to, -7); const dd = D.filter((x) => x.date > from && x.date <= to); weeks.push({ to, min: dd.reduce((s, x) => s + (x.modMin || 0) + 2 * (x.vigMin || 0), 0), steps: Math.round(avg(dd.map((x) => x.steps)) || 0) }); }
  const act = { weekMin, whoPct: Math.round((weekMin / 150) * 100), steps7: Math.round(avg(last(7, "steps")) || 0), load7: Math.round(load7), load28: Math.round(load28), acwr: P.acwr ?? (load28 ? r1(load7 / load28) : null), byType, weeks, trainStatus: P.trainStatus, vo2: P.vo2, fitnessAge: P.fitnessAge, age: P.age };
  // peso
  const W = G.weights || [];
  const wl = W[W.length - 1], w30 = W.filter((x) => x.date <= add(today, -28)).pop();
  const hM = (P.heightCm || 0) / 100;
  const weight = wl ? { last: wl.kg, date: wl.date, delta30: w30 ? r1(wl.kg - w30.kg) : null, bmi: hM ? r1(wl.kg / (hM * hM)) : wl.bmi, fat: wl.fat, muscle: wl.muscle, series: W.slice(-90).map((x) => [x.date, x.kg]) } : null;
  if (weight && weight.bmi) weight.cls = weight.bmi < 18.5 ? "sotto la soglia OMS (18,5)" : weight.bmi < 25 ? "nella norma OMS" : weight.bmi < 30 ? "sovrappeso" : "obesità";

  // recupero dopo un fermo (intervento, infortunio, malattia): confronto col mese prima
  let recovery = null;
  if (rec && rec.date) {
    const pre = D.filter((x) => x.date < rec.date && x.date >= add(rec.date, -30));
    const days = Math.round((Date.parse(today) - Date.parse(rec.date)) / 864e5);
    const heavy = rec.heavyDays || 14, full = rec.fullDays || 42;
    recovery = { date: rec.date, label: rec.label || "fermo", days, hrvPre: r1(avg(pre.map((x) => x.hrv))), rhrPre: r1(avg(pre.map((x) => x.rhr))), sleepPre: r1(avg(pre.filter((x) => x.sleepSec).map((x) => x.sleepSec / 3600))), stressPre: Math.round(avg(pre.map((x) => x.stress)) || 0) || null,
      hrvNow: hrv.avg7, rhrNow: rhr.avg7, series: D.filter((x) => x.date >= add(rec.date, -21)).map((x) => [x.date, x.hrv, x.rhr]),
      phase: days < heavy ? `Fase 1 (giorno ${days} di ${heavy}): camminate sì, ogni giorno un po' di più; niente corsa, pesi o sforzi intensi.` : days < full ? `Fase 2 (giorno ${days}): ripresa graduale. Allenamenti brevi e facili, aumenta solo se HRV e battiti restano buoni il giorno dopo.` : `Oltre le ${Math.round(full / 7)} settimane: di solito si torna alla normalità. Se i valori sono tornati come prima, puoi riprendere il tuo carico.` };
    recovery.pct = recovery.hrvPre && hrv.avg7 ? Math.round((hrv.avg7 / recovery.hrvPre) * 100) : null;
    recovery.verdict = recovery.pct == null ? "Servono qualche notte di dati per il confronto." : recovery.pct >= 95 && (rhr.avg7 == null || !recovery.rhrPre || rhr.avg7 <= recovery.rhrPre + 2) ? "✅ Sei tornato ai tuoi valori di prima." : recovery.pct >= 80 ? "↗️ Stai recuperando: manca poco ai valori di prima." : "⏳ Il corpo sta ancora recuperando: HRV ancora sotto il livello di prima.";
  }

  // stato di oggi
  let pts = 0; const why = [];
  if (night.hrv && night.hrvLow) { if (night.hrv < night.hrvLow) { pts -= 2; why.push("HRV di stanotte sotto il tuo intervallo"); } else if (night.hrvHigh && night.hrv > night.hrvHigh) { pts -= 1; why.push("HRV sopra il tuo intervallo (succede dopo sforzi o malanni)"); } else { pts += 1; why.push("HRV nel tuo intervallo"); } }
  if (rhr.last && rhr.avg30) { if (rhr.last > rhr.avg30 + 5) { pts -= 2; why.push(`battiti a riposo +${Math.round(rhr.last - rhr.avg30)} sulla tua media`); } else if (rhr.last <= rhr.avg30 + 1) { pts += 1; why.push("battiti a riposo nella tua media"); } }
  if (sleep.last != null) { if (sleep.last < 6) { pts -= 2; why.push(`solo ${sleep.last} ore di sonno`); } else if (sleep.last >= 7) { pts += 1; why.push(`${sleep.last} ore di sonno`); } }
  if (L.bbHigh != null) { if (L.bbHigh < 40) { pts -= 1; why.push(`Body Battery al massimo ${L.bbHigh}`); } else if (L.bbHigh >= 70) pts += 1; }
  if (recovery && recovery.days < (rec.heavyDays || 14)) pts = Math.min(pts, 0);
  const verdict = pts >= 2 ? { level: "ok", title: "🟢 Pronto", text: "Il corpo ha recuperato: oggi va bene anche un allenamento vero." } : pts >= 0 ? { level: "warn", title: "🟡 Vai piano", text: "Recupero a metà: meglio un'attività facile (camminata, bici tranquilla, mobilità)." } : { level: "bad", title: "🔴 Recupera", text: "Oggi il corpo chiede riposo: sonno, acqua, una passeggiata leggera e niente sforzi." };
  verdict.why = why;
  verdict.ready = L.ready;

  // consigli
  const tips = [];
  const T = (icon, title, text, src) => tips.push({ icon, title, text, src: src.map((k) => (typeof k === "string" ? SRC[k] : k)).filter(Boolean) });
  // le fonti sul recupero stanno nel database insieme al fermo (rec.src), non nel codice pubblico
  if (recovery && recovery.days < (rec.fullDays || 42)) T("🩹", "Recupero dopo il fermo", recovery.phase + " Le indicazioni del tuo chirurgo o medico valgono più di questi numeri.", rec.src || []);
  if (sleep.avg7 != null && sleep.avg7 < 7) T("😴", "Dormi meno di 7 ore", `Media della settimana ${sleep.avg7} ore. Gli esperti di medicina del sonno consigliano almeno 7 ore a notte con regolarità. Svegliandoti verso le ${sleep.wake}, punta a essere a letto entro le ${hm(minOf(sleep.wake) + 1440 - 7.5 * 60)}.`, ["aasm"]);
  if (sleep.bedSd && sleep.bedSd > 60) T("🕰", "Orari di sonno ballerini", `L'ora in cui vai a letto cambia di circa ${sleep.bedSd} minuti da una sera all'altra. Anche la regolarità conta: prova a stare entro mezz'ora tutte le sere, weekend compresi.`, ["aasm2"]);
  if (minOf(sleep.bed) != null && minOf(sleep.bed) > 24 * 60 + 30) T("🌙", "A letto tardi", `In media vai a letto alle ${sleep.bed}. Schermi spenti 30-60 minuti prima, luce bassa e camera fresca aiutano ad anticipare.`, ["aasm2"]);
  if (hrv.avg7 && hrv.low && hrv.avg7 < hrv.low) T("💓", "HRV sotto il tuo intervallo", "Segnale di fatica, stress o recupero in corso. Nei prossimi giorni: più sonno, allenamenti facili, pasti regolari e un paio di minuti di respirazione lenta (anche il Relax del Garmin).", ["garminHrv"]);
  if (rhr.delta != null && rhr.delta >= 3) T("❤️", "Battiti a riposo in salita", `Questa settimana ${rhr.avg7} bpm contro ${rhr.avg30} della tua media di 30 giorni. Può essere stanchezza, poco sonno o un malanno in arrivo: alleggerisci per qualche giorno.`, ["aha"]);
  if (stress.avg7 && stress.avg7 >= 45) T("🧘", "Stress alto", `Stress medio ${stress.avg7}/100. Inserisci pause brevi: 5 minuti di respirazione lenta, una camminata all'aperto, meno caffè nel pomeriggio.`, ["garminHrv"]);
  if (!recovery || recovery.days >= (rec.heavyDays || 14)) {
    if (act.weekMin < 150) T("🏃", "Sotto le linee OMS", `${act.weekMin} minuti attivi su 150 a settimana (i minuti intensi contano doppio). Basta aggiungere qualche camminata veloce o un'uscita in bici facile.`, ["who"]);
    if (act.acwr && act.acwr > 1.5) T("⚠️", "Carico in aumento troppo veloce", `Il carico dell'ultima settimana è ${act.acwr} volte quello medio del mese: con aumenti oltre il 50% sale il rischio di infortuni e sovraccarico. Tieni la prossima settimana stabile.`, ["who"]);
  }
  if (act.steps7 && act.steps7 < 5000) T("👟", "Pochi passi", `Media ${act.steps7} passi al giorno. Spezza la sedentarietà: 5 minuti in piedi ogni ora o una passeggiata dopo pranzo.`, ["who"]);
  if (weight && weight.bmi && weight.bmi < 18.5) T("⚖️", "Peso sotto la soglia OMS", "Il tuo indice di massa corporea è sotto 18,5: recupera in modo graduale, con pasti piccoli e regolari, e confrontati col medico su come riprendere peso.", ["bmi"]);
  if (!tips.length) T("✅", "Tutto in equilibrio", "Sonno, battiti, HRV e attività sono nei tuoi valori. Continua così.", ["garminHrv", "who"]);

  // stato di forma complessivo
  const form = hrv.avg7 && hrv.low && hrv.avg7 < hrv.low && act.acwr > 1.3 ? "Sovraccarico: troppo carico per il recupero di adesso" : act.weekMin < 75 ? "Poco allenato in questo periodo" : act.acwr && act.acwr > 1.5 ? "In crescita troppo rapida" : "In equilibrio";

  return { at: G.at, today, profile: P, verdict, form, hrv, rhr, sleep, stress, act, weight, recovery, tips,
    series: D.slice(-90).map((x) => ({ d: x.date, hrv: x.hrv, lo: x.hrvLow, hi: x.hrvHigh, rhr: x.rhr, min: x.hrMin, max: x.hrMax, sleep: x.sleepSec ? r1(x.sleepSec / 3600) : null, deep: x.deep ? r1(x.deep / 3600) : null, rem: x.rem ? r1(x.rem / 3600) : null, light: x.light ? r1(x.light / 3600) : null, score: x.sleepScore, stress: x.stress, bb: x.bbHigh, steps: x.steps, bed: x.bed, wake: x.wake, spo2: x.spo2, resp: x.sleepResp, ready: x.ready })),
    activities: A.slice(-40).reverse().map((a) => ({ ...a, typeIt: typeIt(a.type) })), sources: [...Object.values(SRC), ...((rec && rec.src) || [])] };
}

/** Riga per il buongiorno su Telegram. */
export function healthLine(H) {
  if (!H || H.empty) return "";
  const h = [`${H.verdict.title}`];
  if (H.hrv.last) h.push(`HRV <b>${H.hrv.last}</b> ms (${H.hrv.statusIt})`);
  if (H.rhr.last) h.push(`riposo <b>${H.rhr.last}</b> bpm`);
  if (H.sleep.last) h.push(`sonno <b>${H.sleep.last} h</b>${H.sleep.lastScore ? " (" + H.sleep.lastScore + ")" : ""}`);
  return h.join(" · ") + (H.recovery && H.recovery.pct ? `\n🩹 Recupero: HRV al <b>${H.recovery.pct}%</b> di prima · ${H.recovery.verdict.replace(/^\S+\s/, "")}` : "") + (H.tips[0] && H.tips[0].icon !== "✅" ? `\n💡 ${H.tips[0].title}` : "");
}
