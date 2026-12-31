import { eveOf, freeMorning, partyNight, redDay, nightOut } from "./feste.js";
// Salute: analisi dei dati Garmin (KV "garmin_ext", privato) → stato del giorno, andamenti, recupero, consigli con fonti.
// Il codice è pubblico: qui solo la logica e testi generici. I dati personali stanno solo nel database.

const SRC = {
  garminHrv: { name: "Garmin · HRV status (manuale)", url: "https://www8.garmin.com/manuals/webhelp/GUID-607F08F6-33FC-40BF-9727-84E54043D82D/EN-US/GUID-9282196F-D969-404D-B678-F48A13D8D0CB.html" },
  aasm: { name: "AASM e SRS · quante ore dormire (2015)", url: "https://aasm.org/advocacy/position-statements/adult-sleep-duration-health-advisory/" },
  aasm2: { name: "AASM · il sonno è essenziale (2021): durata, qualità, orari, regolarità", url: "https://pmc.ncbi.nlm.nih.gov/articles/PMC8494094/" },
  who: { name: "OMS · attività fisica per adulti", url: "https://www.who.int/news-room/fact-sheets/detail/physical-activity" },
  aha: { name: "American Heart Association · frequenza a riposo", url: "https://www.heart.org/en/healthy-living/fitness/fitness-basics/target-heart-rates" },
  efsa: { name: "EFSA · fabbisogno di acqua (2,5 litri al giorno per gli uomini, cibo compreso)", url: "https://www.efsa.europa.eu/en/press/news/nda100326" },
  caffe: { name: "Drake e coll. 2013 · caffè 6 ore prima di dormire toglie quasi un'ora di sonno", url: "https://pmc.ncbi.nlm.nih.gov/articles/PMC3805807/" },
  alcol: { name: "PLOS Digital Health 2026 · alcol: battiti notturni più alti, HRV più bassa, meno sonno", url: "https://pmc.ncbi.nlm.nih.gov/articles/PMC12970902/" },
  iss: { name: "Istituto Superiore di Sanità (EpiCentro) · attività fisica: 150-300 minuti a settimana", url: "https://www.epicentro.iss.it/attivita_fisica/livelli-consigliati" },
  salute: { name: "Ministero della Salute · linee di indirizzo sull'attività fisica", url: "https://www.salute.gov.it/new/it/news-e-media/notizie/prime-linee-di-indirizzo-nazionali-sullattivita-fisica/" },
  garminStress: { name: "Garmin · livelli di stress (0-25 riposo, 26-50 basso, 51-75 medio, 76-100 alto)", url: "https://www8.garmin.com/manuals/webhelp/venu/EN-US/GUID-9282196F-D969-404D-B678-F48A13D8D0CB.html" },
  nhsReflux: { name: "NHS · bruciore di stomaco e reflusso", url: "https://www.nhs.uk/conditions/heartburn-and-acid-reflux/" },
  nhsIron: { name: "NHS · carenza di ferro", url: "https://www.nhs.uk/conditions/iron-deficiency-anaemia/" },
  bmi: { name: "OMS · indice di massa corporea", url: "https://www.who.int/data/gho/data/themes/topics/topic-details/GHO/body-mass-index" },
};

const avg = (a) => { a = a.filter((x) => x != null && !isNaN(x)); return a.length ? a.reduce((s, x) => s + x, 0) / a.length : null; };
const sd = (a) => { const m = avg(a); a = a.filter((x) => x != null); return m == null || a.length < 3 ? null : Math.sqrt(avg(a.map((x) => (x - m) ** 2))); };
const it = (x) => String(x).replace(".", ",");
const N0 = (x) => (x == null ? "–" : Math.round(x).toLocaleString("it-IT"));
const r1 = (x) => (x == null ? null : Math.round(x * 10) / 10);
const minOf = (t) => { if (!t) return null; const [h, m] = t.split(":").map(Number); let v = h * 60 + m; if (v < 12 * 60) v += 1440; return v; }; // dopo mezzanotte conta come "tardi"
const hm = (v) => (v == null ? "–" : `${String(Math.floor((v % 1440) / 60)).padStart(2, "0")}:${String(Math.round(v % 60)).padStart(2, "0")}`);
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10);
const HRV_IT = { BALANCED: "Bilanciato", UNBALANCED: "Sbilanciato", LOW: "Basso", POOR: "Scarso", NONE: "In calcolo" };
const TYPE_IT = { running: "🏃 Corsa", trail_running: "⛰ Trail", treadmill_running: "🏃 Tapis roulant", cycling: "🚴 Bici", road_biking: "🚴 Bici da strada", gravel_cycling: "🚴 Gravel", mountain_biking: "🚵 MTB", indoor_cycling: "🚴 Rulli", virtual_ride: "🚴 Rulli", walking: "🚶 Camminata", hiking: "🥾 Escursione", strength_training: "🏋 Palestra", fitness_equipment: "🏋 Palestra", indoor_cardio: "🏋 Cardio", yoga: "🧘 Yoga", swimming: "🏊 Nuoto", lap_swimming: "🏊 Piscina", other: "✳️ Altro" };
export const typeIt = (t) => TYPE_IT[t] || "✳️ " + String(t || "altro").replace(/_/g, " ");

// pagelle: da insufficiente a top, per ogni misura (valori indicativi, fonti nel dettaglio)
const R5 = (lbl, cls) => ({ lbl, cls });
const RATE = {
  hrv: (v, x) => { const lo = x && x.lo, hi = x && x.hi; if (v == null || !lo || !hi) return R5("in calcolo", ""); if (v < lo * 0.9) return R5("Insufficiente", "bad"); if (v < lo) return R5("Sufficiente", "warn"); if (v > hi) return R5("Alto (sopra il tuo intervallo)", "warn"); return v < (lo + hi) / 2 ? R5("Buono", "ok") : v < hi - (hi - lo) * 0.15 ? R5("Ottimo", "ok") : R5("Top", "ok"); },
  rhr: (v) => v == null ? R5("–", "") : v < 45 ? R5("Top", "ok") : v < 55 ? R5("Ottimo", "ok") : v < 62 ? R5("Buono", "ok") : v < 72 ? R5("Sufficiente", "warn") : R5("Insufficiente", "bad"),
  sleep: (v) => v == null ? R5("–", "") : v < 6 ? R5("Insufficiente", "bad") : v < 7 ? R5("Sufficiente", "warn") : v < 7.5 ? R5("Buono", "ok") : v <= 9 ? R5("Ottimo", "ok") : R5("Tanto (oltre 9 ore)", "warn"),
  score: (v) => v == null ? R5("–", "") : v >= 90 ? R5("Top", "ok") : v >= 80 ? R5("Buono", "ok") : v >= 60 ? R5("Sufficiente", "warn") : R5("Insufficiente", "bad"),
  bb: (v) => v == null ? R5("–", "") : v >= 90 ? R5("Top", "ok") : v >= 76 ? R5("Ottimo", "ok") : v >= 51 ? R5("Buono", "ok") : v >= 26 ? R5("Sufficiente", "warn") : R5("Insufficiente", "bad"),
  stress: (v) => v == null ? R5("–", "") : v <= 20 ? R5("Top", "ok") : v <= 25 ? R5("Ottimo", "ok") : v <= 35 ? R5("Buono", "ok") : v <= 50 ? R5("Sufficiente", "warn") : R5("Insufficiente", "bad"),
  active: (v) => v == null ? R5("–", "") : v >= 450 ? R5("Top", "ok") : v >= 300 ? R5("Ottimo", "ok") : v >= 150 ? R5("Buono", "ok") : v >= 75 ? R5("Sufficiente", "warn") : R5("Insufficiente", "bad"),
  steps: (v) => v == null ? R5("–", "") : v >= 10000 ? R5("Ottimo", "ok") : v >= 7500 ? R5("Buono", "ok") : v >= 5000 ? R5("Sufficiente", "warn") : R5("Insufficiente", "bad"),
  weight: (v, x) => { if (v == null || !x || !x.h) return R5("–", ""); const b = v / (x.h * x.h); return b < 18.5 ? R5("Sotto soglia OMS", "bad") : b < 19.5 ? R5("Sufficiente", "warn") : b < 25 ? R5("Nella norma", "ok") : R5("Sopra la norma", "warn"); },
  ready: (v) => v == null ? R5("–", "") : v >= 95 ? R5("Top", "ok") : v >= 75 ? R5("Ottimo", "ok") : v >= 50 ? R5("Sufficiente", "warn") : v >= 25 ? R5("Insufficiente", "bad") : R5("Scarso", "bad"),
};
const MINFO = {
  ready: { name: "Prontezza", unit: "/100", better: "up", what: "La prontezza all'allenamento di Garmin mette insieme sonno, recupero dagli allenamenti, HRV, stress e carico recente. Il nostro semaforo (Pronto, Vai piano, Recupera) usa anche i battiti a riposo e la Body Battery.", how: ["Dormire almeno 7 ore con orari regolari", "Alternare giorni duri e giorni facili", "Dopo una giornata pesante, il giorno dopo solo attività leggera"], src: ["garminHrv", "aasm"] },
  hrv: { name: "HRV notturna", unit: "ms", better: "up", what: "È la variazione di tempo tra un battito e l'altro, misurata mentre dormi. Conta il confronto con te stesso: Garmin calcola un tuo intervallo personale e la media di 7 giorni dovrebbe stare dentro. Più alta di solito vuol dire sistema nervoso rilassato e buon recupero; molto sopra l'intervallo può capitare dopo sforzi o malanni.", how: ["Sonno regolare, stessa ora a letto", "Niente alcol la sera", "Cena leggera almeno 2-3 ore prima di dormire", "Respirazione lenta 3-5 minuti al giorno", "Allenamenti facili nei giorni di HRV bassa"], src: ["garminHrv", "alcol"] },
  rhr: { name: "Battiti a riposo", unit: "bpm", better: "down", what: "Quante volte batte il cuore a riposo. Più è basso (nei limiti), più il cuore è efficiente: per un adulto è normale tra 60 e 100, chi fa sport di resistenza sta spesso sotto i 60. Un aumento di 3-5 battiti sulla tua media può voler dire stanchezza, poco sonno o un malanno in arrivo.", how: ["Attività aerobica regolare (camminata veloce, bici, corsa facile)", "Sonno sufficiente", "Poca caffeina e niente alcol la sera", "Bere abbastanza"], src: ["aha", "iss"] },
  sleep: { name: "Ore di sonno", unit: "h", better: "up", what: "Le ore dormite davvero (senza i risvegli). Per un adulto si consigliano almeno 7 ore a notte, con regolarità; contano anche orari stabili e qualità.", how: ["Stessa ora a letto e sveglia nei giorni di lavoro; nel weekend e nelle feste un'ora o due in più va bene", "Schermi spenti 30-60 minuti prima", "Ultimo caffè almeno 6 ore prima di dormire", "Camera fresca, buia e silenziosa", "Luce del giorno al mattino"], src: ["aasm", "aasm2", "caffe"] },
  score: { name: "Punteggio sonno", unit: "/100", better: "up", what: "Il voto di Garmin al sonno: durata, fasi (profondo, REM), risvegli e stress notturno. 90-100 eccellente, 80-89 buono, 60-79 discreto, sotto 60 scarso.", how: ["Più sonno profondo: allenamento di giorno, non a tarda sera", "Meno risvegli: niente alcol e cena non pesante", "Orari regolari"], src: ["aasm2"] },
  bb: { name: "Body Battery", unit: "/100", better: "up", what: "L'energia stimata da Garmin: si ricarica dormendo e rilassandoti, si consuma con attività e stress. Conta il massimo che raggiungi al mattino: 76-100 alto, 51-75 medio, 26-50 basso, sotto 25 molto basso.", how: ["Più sonno di qualità", "Pause vere durante il giorno", "Meno stress serale", "Non allenarti forte quando parte sotto 50"], src: ["garminStress"] },
  stress: { name: "Stress", unit: "/100", better: "down", what: "Lo stress di Garmin si calcola dall'HRV quando sei fermo: 0-25 riposo, 26-50 basso, 51-75 medio, 76-100 alto. La media del giorno sotto 25 vuol dire molto tempo in riposo.", how: ["Respirazione lenta (anche il Relax del Garmin)", "Camminate all'aperto", "Meno caffè nel pomeriggio", "Staccare dallo schermo prima di dormire"], src: ["garminStress"] },
  active: { name: "Minuti attivi a settimana", unit: "min", better: "up", what: "Somma degli ultimi 7 giorni dei minuti moderati più il doppio di quelli intensi, come fanno l'OMS e l'Istituto Superiore di Sanità: almeno 150 minuti a settimana (meglio 150-300), più 2 giorni di rinforzo muscolare.", how: ["Camminata veloce 30 minuti 5 giorni a settimana", "Andare al lavoro a piedi o in bici quando si può", "2 sedute di forza a settimana (anche a corpo libero)"], src: ["iss", "salute", "who"] },
  weight: { name: "Peso", unit: "kg", better: "up", what: "Le tue pesate su Garmin (bilancia o inserite a mano), con lo storico da febbraio. Il voto guarda l'indice di massa corporea dell'OMS: tra 18,5 e 24,9 è nella norma.", how: ["Pesati sempre nello stesso modo: mattino, dopo il bagno, prima di colazione", "Recupero graduale: pasti regolari con proteine e spuntini nutrienti", "Allenamento di forza leggero quando il medico dà l'ok"], src: ["bmi"] },
  steps: { name: "Passi", unit: "", better: "up", what: "I passi del giorno. Non c'è un numero ufficiale, ma muoversi spezzando la sedentarietà conta: ogni movimento aiuta, anche in brevi sessioni.", how: ["5 minuti in piedi ogni ora", "Una passeggiata dopo pranzo o cena", "Scale invece dell'ascensore"], src: ["iss"] },
};
function metric(D, key, get, rateKey, extra = {}) {
  const vals = D.map((x) => [x.date, get(x)]).filter(([, v]) => v != null && !isNaN(v));
  if (!vals.length) return null;
  const L2 = (n) => vals.filter(([d]) => d > add(D[D.length - 1].date, -n)).map(([, v]) => v);
  const P2 = (from, to) => vals.filter(([d]) => d > add(D[D.length - 1].date, -from) && d <= add(D[D.length - 1].date, -to)).map(([, v]) => v);
  const v30 = vals.filter(([d]) => d > add(D[D.length - 1].date, -30));
  const mn = v30.reduce((a, b) => (b[1] < a[1] ? b : a), v30[0] || vals[0]), mx = v30.reduce((a, b) => (b[1] > a[1] ? b : a), v30[0] || vals[0]);
  const rate = RATE[rateKey];
  const o = { key, ...MINFO[key], src: (MINFO[key].src || []).map((k) => SRC[k]).filter(Boolean), today: vals[vals.length - 1][1], todayDate: vals[vals.length - 1][0], avg7: r1(avg(L2(7))), prev7: r1(avg(P2(14, 7))), avg30: r1(avg(L2(30))), avg90: r1(avg(L2(90))), min30: mn, max30: mx, days: vals.length, series: vals.slice(-90), ...extra };
  o.trend = o.avg7 != null && o.prev7 != null ? r1(o.avg7 - o.prev7) : null;
  o.rateToday = rate(o.today, extra.band); o.rate7 = rate(o.avg7, extra.band); o.rate30 = rate(o.avg30, extra.band);
  o.improving = o.trend == null ? null : o.better === "up" ? o.trend > 0 : o.trend < 0;
  return o;
}

// cibi utili per obiettivo; "tag" = cosa contiene, per togliere quello che non va (le esclusioni stanno nel database)
const FOODS = {
  proteine: [["Pesce (merluzzo, orata, salmone, sgombro)", ["pesce"]], ["Pollo e tacchino", []], ["Legumi (lenticchie, ceci, piselli)", ["legumi"]], ["Tofu e tempeh", ["soia"]], ["Yogurt di soia", ["soia"]], ["Uova", ["uova"]], ["Yogurt e latte", ["lattosio"]], ["Formaggi freschi", ["lattosio"]], ["Parmigiano / Grana stagionato", ["uova"]], ["Prosciutto crudo magro, bresaola", []], ["Carne rossa magra (1-2 volte a settimana)", []]],
  carboidrati: [["Riso, pasta, cous cous", []], ["Patate", []], ["Pane e cracker", []], ["Fiocchi d'avena (con bevanda vegetale)", []], ["Frutta (banane, mele, kiwi, agrumi)", []]],
  sonno: [["Cena entro 2-3 ore da quando vai a letto", []], ["Carboidrati a cena (riso, pasta, patate) aiutano a rilassarsi", []], ["Tisane senza teina (camomilla, melissa)", []], ["Latte caldo", ["lattosio"]]],
  idratazione: [["Acqua a piccoli sorsi durante il giorno", []], ["Brodo vegetale, minestre e zuppe", []], ["Frutta e verdura ricche d'acqua (agrumi, kiwi, cetrioli, finocchi)", []], ["Dopo sudate lunghe: acqua con un pizzico di sale o sali minerali", []]],
};
const pick = (k, ex) => FOODS[k].filter(([, tags]) => !tags.some((t) => ex.includes(t))).map(([n]) => n);
const season = (m, d) => (m === 12 || m <= 2 ? "inverno" : m <= 5 ? "primavera" : m <= 8 ? "estate" : "autunno");
// ultima domenica di marzo e di ottobre: cambio dell'ora
const lastSunday = (y, m) => { const d = new Date(Date.UTC(y, m, 0)); d.setUTCDate(d.getUTCDate() - d.getUTCDay()); return d.toISOString().slice(0, 10); };

/** who: "cri" (garmin_ext) oppure "giulia" (garmin2_ext). Preferenze e condizioni stanno solo nel database. */
export async function healthApi(env, who = "cri", opt = {}) {
  const me = who !== "giulia";
  const G = await env.KV.get(me ? "garmin_ext" : "garmin2_ext", "json");
  const rec = me ? await env.KV.get("recupero", "json") : null; // {date, label, heavyDays, fullDays}
  if (rec && !rec.src) rec.src = (await env.KV.get("recupero_src", "json")) || [];
  if (!G || !(G.days || []).length) return { empty: true, who, recovery: rec || null };
  const prefs = (await env.KV.get(me ? "salute_prefs" : "salute_prefs_g", "json")) || {};
  const HI = me ? (await env.KV.get("garmin_hist", "json")) || null : null; // storico lungo importato dagli export di Garmin Connect
  const ex = (prefs.exclude || []).map((x) => String(x).toLowerCase());
  const workStart = me ? (await env.KV.get("lavoro_inizio")) || "2027-02-01" : "2000-01-01";
  let wx = null;
  try { wx = (await (await fetch("https://api.open-meteo.com/v1/forecast?latitude=45.43&longitude=11.04&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset&timezone=Europe%2FRome&forecast_days=3", { cf: { cacheTtl: 1800 } })).json()).daily; } catch (e) { /* senza meteo i consigli restano validi */ }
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
  const S7 = D.slice(-7).filter((x) => x.sleepSec), WN = D.slice(-14).filter((x) => x.sleepSec && !partyNight(x.date) && (who !== "cri" || !freeMorning(x.date))).slice(-7); // notti normali: senza feste, e senza i weekend di Cri
  const sleep = { avg7: r1(avg(S7.map((x) => x.sleepSec / 3600))), avg30: r1(avg(D.slice(-30).filter((x) => x.sleepSec).map((x) => x.sleepSec / 3600))), score7: Math.round(avg(S7.map((x) => x.sleepScore)) || 0) || null,
    bed: hm(avg((WN.length >= 3 ? WN : S7).map((x) => minOf(x.bed)))), workH: WN.length >= 3 ? r1(avg(WN.map((x) => x.sleepSec / 3600))) : null, bedSd: WN.length >= 3 ? Math.round(sd(WN.map((x) => minOf(x.bed))) || 0) || null : null, wake: hm(avg(S7.map((x) => minOf(x.wake) % 1440))), short: S7.filter((x) => x.sleepSec < 6 * 3600).length,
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
  const moveMin7 = Math.round(aIn(add(today, -7)).reduce((s2, a) => s2 + (a.min || 0), 0));
  const act = { weekMin, moveMin7, acts7: aIn(add(today, -7)).length, whoPct: Math.round((weekMin / 150) * 100), steps7: Math.round(avg(last(7, "steps")) || 0), load7: Math.round(load7), load28: Math.round(load28), acwr: P.acwr ?? (load28 ? r1(load7 / load28) : null), byType, weeks, trainStatus: P.trainStatus, vo2: P.vo2, fitnessAge: P.fitnessAge, age: P.age };
  // peso
  const W = Object.values(Object.fromEntries([...((HI && HI.weights) || []), ...(G.weights || [])].map((w) => [w.date, w]))).sort((a, b) => a.date.localeCompare(b.date));
  const wl = W[W.length - 1], w30 = W.filter((x) => x.date <= add(today, -28)).pop();
  const hM = (P.heightCm || 0) / 100;
  const wb = W.find((w) => w.bmi && w.kg); // altezza ricavata dal BMI di Garmin se il profilo non la dà
  const hFromBmi = wb ? Math.round(Math.sqrt(wb.kg / wb.bmi) * 100) / 100 : 0;
  const weight = wl ? { last: wl.kg, date: wl.date, delta30: w30 ? r1(wl.kg - w30.kg) : null, bmi: hM ? r1(wl.kg / (hM * hM)) : wl.bmi || (hFromBmi ? r1(wl.kg / (hFromBmi * hFromBmi)) : null), fat: wl.fat, muscle: wl.muscle, series: W.map((x) => [x.date, x.kg]) } : null;
  if (weight && weight.bmi) weight.cls = weight.bmi < 18.5 ? "sotto la soglia OMS (18,5)" : weight.bmi < 25 ? "nella norma OMS" : weight.bmi < 30 ? "sovrappeso" : "obesità";

  // recupero dopo un fermo (intervento, infortunio, malattia): confronto col mese prima
  let recovery = null;
  if (rec && rec.date) {
    const pre = D.filter((x) => x.date < rec.date && x.date >= add(rec.date, -30));
    const days = Math.round((Date.parse(today) - Date.parse(rec.date)) / 864e5);
    const heavy = rec.heavyDays || 14, full = rec.fullDays || 42;
    recovery = { date: rec.date, label: rec.label || "fermo", days, hrvPre: r1(avg(pre.map((x) => x.hrv))), rhrPre: r1(avg(pre.map((x) => x.rhr))), sleepPre: r1(avg(pre.filter((x) => x.sleepSec).map((x) => x.sleepSec / 3600))), stressPre: Math.round(avg(pre.map((x) => x.stress)) || 0) || null,
      hrvNow: hrv.avg7, rhrNow: rhr.avg7, series: D.filter((x) => x.date >= add(rec.date, -21)).map((x) => [x.date, x.hrv, x.rhr]),
      phase: days < heavy ? `Fase 1 (giorno ${days} di ${heavy}): camminate sì, ogni giorno un po' di più; niente corsa, pesi o sforzi intensi.` : rec.cleared ? `Via libera alla corsa${(rec.hold || []).includes("gym") ? " (pesi ancora fermi)" : ""}: si riparte piano, alternando corsa lenta e cammino.` : days < full ? `Fase 2 (giorno ${days}): ripresa graduale. Allenamenti brevi e facili, aumenta solo se HRV e battiti restano buoni il giorno dopo.` : `Oltre le ${Math.round(full / 7)} settimane: di solito si torna alla normalità. Se i valori sono tornati come prima, puoi riprendere il tuo carico.` };
    recovery.pct = recovery.hrvPre && hrv.avg7 ? Math.round((hrv.avg7 / recovery.hrvPre) * 100) : null;
    recovery.verdict = recovery.pct == null ? "Servono qualche notte di dati per il confronto." : recovery.pct >= 95 && (rhr.avg7 == null || !recovery.rhrPre || rhr.avg7 <= recovery.rhrPre + 2) ? "✅ Sei tornato ai tuoi valori di prima." : recovery.pct >= 80 ? "↗️ Stai recuperando: manca poco ai valori di prima." : "⏳ Il corpo sta ancora recuperando: HRV ancora sotto il livello di prima.";
  }

  // stato di oggi
  let pts = 0; const why = [];
  if (night.hrv && night.hrvLow) { if (night.hrv < night.hrvLow) { pts -= 2; why.push("HRV di stanotte sotto il tuo intervallo"); } else if (night.hrvHigh && night.hrv > night.hrvHigh) { pts -= 1; why.push("HRV sopra il tuo intervallo (succede dopo sforzi o malanni)"); } else { pts += 1; why.push("HRV nel tuo intervallo"); } }
  if (rhr.last && rhr.avg30) { if (rhr.last > rhr.avg30 + 5) { pts -= 2; why.push(`battiti a riposo +${Math.round(rhr.last - rhr.avg30)} sulla tua media`); } else if (rhr.last <= rhr.avg30 + 1) { pts += 1; why.push("battiti a riposo nella tua media"); } }
  if (sleep.last != null) { if (sleep.last < 6) { pts -= 2; why.push(`solo ${it(sleep.last)} ore di sonno`); } else if (sleep.last >= 7) { pts += 1; why.push(`${it(sleep.last)} ore di sonno`); } }
  if (L.bbHigh != null) { if (L.bbHigh < 40) { pts -= 1; why.push(`Body Battery al massimo ${L.bbHigh}`); } else if (L.bbHigh >= 70) pts += 1; }
  if (recovery && recovery.days < (rec.heavyDays || 14)) pts = Math.min(pts, 0);
  const verdict = pts >= 2 ? { level: "ok", title: "🟢 Pronto", text: "Il corpo ha recuperato: oggi va bene anche un allenamento vero." } : pts >= 0 ? { level: "warn", title: "🟡 Vai piano", text: "Recupero a metà: meglio un'attività facile (camminata, bici tranquilla, mobilità)." } : { level: "bad", title: "🔴 Recupera", text: "Oggi il corpo chiede riposo: sonno, acqua, una passeggiata leggera e niente sforzi." };
  verdict.why = why;
  verdict.ready = L.ready;

  // consigli
  const tips = [];
  const T = (icon, title, text, src) => tips.push({ icon, title, text, src: src.map((k) => (typeof k === "string" ? SRC[k] : k)).filter(Boolean) });
  // le fonti sul recupero stanno nel database insieme al fermo (rec.src), non nel codice pubblico
  if (recovery && recovery.days < (rec.fullDays || 42)) T("🩹", "Recupero dopo il fermo", recovery.phase + " Le indicazioni del tuo medico valgono più di questi numeri.", rec.src || []);
  if (sleep.avg7 != null && sleep.avg7 < 7 && (sleep.workH ?? sleep.avg7) < 7) T("😴", "Dormi meno di 7 ore", `Nelle notti normali fai in media ${it(sleep.workH ?? sleep.avg7)} ore. Feste e weekend non li conto. Gli esperti di medicina del sonno consigliano almeno 7 ore a notte con regolarità. Svegliandoti verso le ${sleep.wake}, punta a essere a letto entro le ${hm(minOf(sleep.wake) + 1440 - 7.5 * 60)}.`, ["aasm"]);
  if (sleep.bedSd && sleep.bedSd > 60) T("🕰", "Orari di sonno ballerini", `L'ora in cui vai a letto cambia di circa ${sleep.bedSd} minuti tra una sera normale e l'altra. Prova a stare entro mezz'ora nei giorni di lavoro: nel weekend un'ora o due in più va bene.`, ["aasm2"]);
  if (minOf(sleep.bed) != null && minOf(sleep.bed) > 24 * 60 + 30) T("🌙", "A letto tardi", `In media vai a letto alle ${sleep.bed}. Schermi spenti 30-60 minuti prima, luce bassa e camera fresca aiutano ad anticipare.`, ["aasm2"]);
  if (hrv.avg7 && hrv.low && hrv.avg7 < hrv.low) T("💓", "HRV sotto il tuo intervallo", "Segnale di fatica, stress o recupero in corso. Nei prossimi giorni: più sonno, allenamenti facili, pasti regolari e un paio di minuti di respirazione lenta (anche il Relax del Garmin).", ["garminHrv"]);
  if (rhr.delta != null && rhr.delta >= 3) T("❤️", "Battiti a riposo in salita", `Questa settimana ${rhr.avg7} bpm contro ${rhr.avg30} della tua media di 30 giorni. Può essere stanchezza, poco sonno o un malanno in arrivo: alleggerisci per qualche giorno.`, ["aha"]);
  if (stress.avg7 && stress.avg7 >= 45) T("🧘", "Stress alto", `Stress medio ${stress.avg7}/100. Inserisci pause brevi: 5 minuti di respirazione lenta, una camminata all'aperto, meno caffè nel pomeriggio.`, ["garminHrv"]);
  if (!recovery || recovery.days >= (rec.heavyDays || 14)) {
    if (act.weekMin < 150) T("🏃", "Sotto le linee OMS", `${act.weekMin} minuti attivi su 150 a settimana (i minuti intensi contano doppio). Basta aggiungere qualche camminata veloce o un'uscita in bici facile.`, ["who"]);
    if (act.acwr && act.acwr > 1.5) T("⚠️", "Settimana molto più carica del solito", `Il carico dell'ultima settimana è ${act.acwr} volte quello medio del mese: è un segno di fatica alta: tieni la prossima settimana stabile. Per gli infortuni conta soprattutto non allungare di colpo una singola uscita.`, []);
  }
  if (act.steps7 && act.steps7 < 5000) T("👟", "Pochi passi", `Media ${act.steps7} passi al giorno. Spezza la sedentarietà: 5 minuti in piedi ogni ora o una passeggiata dopo pranzo.`, ["who"]);
  if (weight && weight.bmi && weight.bmi < 18.5) T("⚖️", "Peso sotto la soglia OMS", "Il tuo indice di massa corporea è sotto 18,5: recupera in modo graduale, con pasti piccoli e regolari, e confrontati col medico su come riprendere peso.", ["bmi"]);
  // stile di vita (flag nel database): lavoro sedentario, fumo, reflusso, ferro basso
  if (prefs.sedentary) T("🪑", "Lavoro da seduti", `Media ${N0(act.steps7)} passi al giorno. Ogni ora alzati 3-5 minuti (anche per una telefonata in piedi), una camminata di 15-20 minuti in pausa pranzo, e 2 volte a settimana un'attività dolce: camminata veloce, nuoto o acquagym. Bastano 150 minuti a settimana per stare meglio.`, ["iss", "who"]);
  if (prefs.smoke) T("🚭", "Sigarette", "Anche 4-5 sigarette al giorno alzano battiti a riposo e abbassano l'HRV e la qualità del sonno, e peggiorano il reflusso. Ridurre a poco a poco funziona meglio se c'è un aiuto: il Telefono Verde contro il Fumo dell'Istituto Superiore di Sanità è gratuito (800 554 088) e il medico di base può indicare il centro antifumo più vicino. Qui vedrai i valori migliorare giorno dopo giorno.", ["salute"]);
  if (prefs.reflux) T("🫖", "Reflusso la sera", "Se arriva anche aspettando 3 ore dopo cena: porzioni piccole e cena leggera (meno grassi, fritti, pomodoro, cioccolato, menta, caffè e bibite gassate la sera), una passeggiata di 10-15 minuti dopo cena, niente vestiti stretti in vita, dormire sul fianco sinistro con la testata del letto rialzata di 15-20 cm (meglio un cuneo sotto il materasso che tanti cuscini). Il fumo lo peggiora molto. Se succede spesso nonostante tutto, parlane col medico: può proporre una terapia o altri esami.", ["nhsReflux"]);
  if (!me) T("🧘", "Stress e respiro", "Nei momenti di ansia: 5 minuti di respiro lento (inspira 4 secondi, espira 6) abbassano il battito e lo stress che vedi sull'orologio. Funziona anche la sera prima di dormire. Il movimento regolare (camminata, nuoto, acquagym) è uno dei modi migliori per gestire l'ansia.", ["who"]);
  if (!me) T("🏊", "Movimento che fa bene", "Non serve diventare sportivi: 2 volte a settimana nuoto o acquagym (leggeri sullo stomaco e ottimi contro lo stress) e ogni giorno una camminata, meglio dopo cena. Ogni settimana guardiamo insieme i passi e i minuti attivi che salgono.", ["who"]);
  if (prefs.ironLow) T("🥩", "Ferro", "Cibi ricchi di ferro: carne rossa e bianca, pesce, legumi (lenticchie, ceci), verdure a foglia verde, insieme a frutta con vitamina C (agrumi, kiwi) che ne aiuta l'assorbimento. Tè e caffè lontano dai pasti. Le riserve basse possono dare stanchezza: chiedi al medico se serve un integratore e quando ricontrollare gli esami.", ["nhsIron"]);
  if (!tips.length) T("✅", "Tutto in equilibrio", "Sonno, battiti, HRV e attività sono nei tuoi valori. Continua così.", ["garminHrv", "who"]);

  // punteggio salute del giorno (0-100): HRV 30, battiti 20, sonno 25, stress 15, movimento 10
  const rhrBase = rhr.avg30 || 60;
  const scoreOf = (x) => {
    if (!x) return null;
    let sc = 0, w = 0;
    if (x.hrv && x.hrvLow) { w += 30; sc += x.hrv >= x.hrvLow && (!x.hrvHigh || x.hrv <= x.hrvHigh) ? 30 : x.hrv >= x.hrvLow * 0.9 ? 18 : 6; }
    if (x.rhr) { w += 20; sc += Math.max(0, 20 - Math.max(0, x.rhr - rhrBase) * 4); }
    if (x.sleepSec) { w += 25; sc += Math.min(25, (x.sleepSec / 3600 / 7.5) * 25); }
    if (x.stress != null) { w += 15; sc += Math.max(0, 15 - Math.max(0, x.stress - 25) * 0.5); }
    if (x.steps != null) { w += 10; sc += Math.min(10, ((x.steps || 0) / 8000) * 10); }
    return w >= 45 ? Math.round((sc / w) * 100) : null;
  };
  const scoreSeries = D.slice(-30).map((x) => [x.date, scoreOf(x)]);
  const score = { today: scoreOf(L) ?? scoreOf(night), avg7: Math.round(avg(D.slice(-7).map(scoreOf)) || 0) || null, prev7: Math.round(avg(D.slice(-14, -7).map(scoreOf)) || 0) || null, series: scoreSeries };

  // pagella: questa settimana contro la scorsa
  const wkA = D.slice(-7), wkB = D.slice(-14, -7);
  const cmp = (label, k, unit, better, f = (v) => v) => { const a = avg(wkA.map((x) => f(x[k], x))), b = avg(wkB.map((x) => f(x[k], x))); return a == null ? null : { label, now: r1(a), prev: r1(b), unit, delta: b == null ? null : r1(a - b), good: b == null ? null : better === "up" ? a >= b : a <= b }; };
  const wkW = (a) => W.filter((x) => x.date > add(today, a - 7) && x.date <= add(today, a)).map((x) => x.kg);
  const report = [cmp("HRV", "hrv", "ms", "up"), cmp("Battiti a riposo", "rhr", "bpm", "down"), cmp("Sonno", "sleepSec", "h", "up", (v) => (v ? v / 3600 : null)), cmp("Punteggio sonno", "sleepScore", "", "up"), cmp("Stress", "stress", "", "down"), cmp("Body Battery", "bbHigh", "", "up"), cmp("Passi", "steps", "", "up"), cmp("Minuti attivi", "modMin", "min/g", "up", (v, x) => (v || 0) + 2 * (x.vigMin || 0))].filter(Boolean);
  if (wkW(0).length) report.push({ label: "Peso", now: r1(avg(wkW(0))), prev: wkW(-7).length ? r1(avg(wkW(-7))) : null, unit: "kg", delta: wkW(-7).length ? r1(avg(wkW(0)) - avg(wkW(-7))) : null, good: null });

  // contesto: stagione, meteo, cambio dell'ora, periodi impegnativi
  const m = +today.slice(5, 7), y = +today.slice(0, 4), sea = season(m);
  const tmax = wx ? Math.round(wx.temperature_2m_max[0]) : null, tmin = wx ? Math.round(wx.temperature_2m_min[0]) : null;
  const dst = [[lastSunday(y, 3), "torna l'ora legale: si dorme un'ora in meno", -1], [lastSunday(y, 10), "torna l'ora solare: un'ora in più", 1]].map(([d, t, s2]) => ({ d, t, s: s2, in: Math.round((Date.parse(d) - Date.parse(today)) / 864e5) })).find((x) => x.in >= 0 && x.in <= 7);
  const workIn = Math.round((Date.parse(workStart) - Date.parse(today)) / 864e5);
  const stressUp = stress.avg7 && stress.avg30 && stress.avg7 >= stress.avg30 + 5;
  const context = { season: sea, tmax, tmin, sunrise: wx && wx.sunrise ? wx.sunrise[0].slice(11) : null, sunset: wx && wx.sunset ? wx.sunset[0].slice(11) : null, dst: dst || null, workIn: workIn >= 0 && workIn <= 60 ? workIn : null, stressUp };

  // acqua: 2,5 litri al giorno (EFSA, cibo compreso: ~1,8-2 da bere) + sport + caldo
  const sportH = (aIn(add(today, -1)).reduce((s2, a) => s2 + (a.min || 0), 0)) / 60;
  const water = r1(2 + sportH * 0.6 + (tmax != null && tmax >= 28 ? 0.5 : 0) + (tmax != null && tmax >= 33 ? 0.5 : 0));
  const bedTarget = minOf(sleep.wake) != null ? hm(minOf(sleep.wake) + 1440 - 7.5 * 60) : "23:00";
  const coffeeBy = hm((minOf(bedTarget) ?? 23 * 60) - 6 * 60);

  // piano di oggi
  const inHeavy = recovery && recovery.days < (rec.heavyDays || 14), inBuild = recovery && !inHeavy && recovery.days < (rec.fullDays || 42);
  const move = inHeavy ? "Camminata tranquilla 20-40 minuti, anche divisa in due" : verdict.level === "bad" ? "Solo camminata leggera o mobilità 20-30 minuti" : verdict.level === "warn" || inBuild ? "Attività facile 30-45 minuti: camminata veloce, bici tranquilla o corsa lenta a chiacchiera" : act.weekMin < 150 ? "Allenamento vero: corsa o bici 45-60 minuti, oppure palestra" : "Libero: se ti va un allenamento di qualità, oggi il corpo è pronto";
  const plan = [
    { icon: "🏃", k: "Movimento", v: move + (tmax != null && tmax >= 28 ? " · fallo presto la mattina o la sera, fa caldo" : tmax != null && tmax <= 3 ? " · fuori fa freddo: riscaldamento più lungo, strati e collo coperto" : "") },
    { icon: "💧", k: "Acqua", v: `circa ${it(water)} litri da bere oggi (stima)` },
    { icon: "☕", k: "Caffè", v: `l'ultimo entro le ${coffeeBy}` },
    { icon: "🛏", k: "A letto", v: (eveOf(today) || (who === "cri" && freeMorning(add(today, 1)))) ? "senza fretta: domani niente sveglia" : `entro le ${bedTarget} per dormire 7 ore e mezza` },
    { icon: "🍽", k: "Pasti", v: recovery && recovery.days < (rec.fullDays || 42) && prefs.recoveryFood ? prefs.recoveryFood : "3 pasti + 1-2 spuntini, con una fonte di proteine a ogni pasto" },
  ];
  if (sea === "inverno" || sea === "autunno") plan.push({ icon: "☀️", k: "Luce", v: `esci alla luce del giorno appena puoi al mattino${context.sunrise ? " (alba " + context.sunrise + ")" : ""}: aiuta il ritmo sonno-veglia e l'umore nei mesi bui` });

  // cibo: cosa aiuta, già filtrato da quello che non puoi mangiare
  const food = { exclude: ex.length ? ex : [], proteine: pick("proteine", ex), carboidrati: pick("carboidrati", ex), sonno: pick("sonno", ex), idratazione: pick("idratazione", ex) };
  if (weight && weight.bmi && weight.bmi < 20) food.goal = "Recuperare peso in modo sano: porzioni normali ma regolari, spuntini nutrienti, proteine a ogni pasto e allenamento di forza leggero quando potrai.";
  else food.goal = "Mantenere: piatto bilanciato con metà verdura, un quarto proteine e un quarto carboidrati.";

  // consigli aggiuntivi: cibo, acqua, caffè, alcol, stagione, periodi impegnativi
  if (recovery && recovery.days < (rec.fullDays || 42) && prefs.recoveryFood) T("🥣", "A tavola durante il recupero", prefs.recoveryFood, prefs.recoveryFoodSrc || []);
  if (minOf(sleep.bed) != null && (sleep.avg7 < 7 || minOf(sleep.bed) > 24 * 60)) T("☕", "Caffè e sonno", `Per andare a letto verso le ${bedTarget}, l'ultimo caffè (anche tè, cola, energy drink) entro le ${coffeeBy}: la caffeina presa anche 6 ore prima di dormire riduce il sonno.`, ["caffe"]);
  if (hrv.last && hrv.avg7 && hrv.last < hrv.avg7 * 0.85) T("🍷", "HRV giù stanotte", `Stanotte ${hrv.last} ms contro ${hrv.avg7} di media. Succede dopo allenamenti duri, poco sonno, cene tardi e anche dopo vino o alcolici: i battiti notturni salgono e l'HRV scende. Stasera cena leggera e presto, niente alcol.`, ["alcol", "garminHrv"]);
  if (tmax != null && tmax >= 28) T("🥵", "Caldo", `Oggi ${tmax}°: bevi prima di avere sete, allenati al fresco e conta più acqua (circa ${it(water)} l). Dopo sudate lunghe reintegra anche i sali.`, ["efsa"]);
  else T("💧", "Acqua", `Il riferimento europeo per un uomo è di circa 2,5 litri al giorno compreso il cibo: vuol dire più o meno 1,8-2 litri da bere, di più nei giorni di sport. Oggi: circa ${it(water)} litri. Un'idea: una borraccia da 0,5 l da finire entro metà mattina, pranzo, metà pomeriggio e cena.`, ["efsa"]);
  if (dst) T("🕐", "Cambio dell'ora", `Tra ${dst.in} giorni ${dst.t}. Sposta sveglia e ora di andare a letto di 15 minuti al giorno da adesso, così il sonno non ne risente.`, ["aasm2"]);
  if (context.workIn != null && context.workIn <= 21) T("🏥", "Si avvicina il lavoro", `Tra ${context.workIn} giorni inizi: porta già da ora sveglia e ora di andare a letto agli orari che avrai, un quarto d'ora alla volta.`, ["aasm2"]);
  if (stressUp) T("📈", "Periodo più stressante", `Stress medio della settimana ${stress.avg7} contro ${stress.avg30} del mese. Nei periodi pesanti proteggi prima di tutto il sonno, tieni gli allenamenti facili e inserisci 2-3 pause di respirazione da 3-5 minuti.`, ["garminHrv"]);
  if (sea === "inverno") T("❄️", "Inverno", "Giornate corte: luce del mattino appena puoi, attività all'aperto nelle ore di sole, e se ti alleni al freddo fai un riscaldamento più lungo al chiuso.", []);
  else if (sea === "primavera") T("🌸", "Primavera", "Stagione dei pollini e del cambio dell'ora: guarda il riquadro pollini nel Meteo e anticipa piano piano gli orari.", []);
  else if (sea === "estate") T("☀️", "Estate", "Allenati al mattino presto o la sera, bevi di più e occhio al sonno nelle notti calde (camera fresca e buia).", ["efsa"]);
  else T("🍂", "Autunno", "Il buio arriva prima: luce al mattino, orari regolari, e attenzione al cambio dell'ora a fine ottobre.", ["aasm2"]);

  // il tuo anno: storico lungo (export Garmin) + dati recenti
  let history = null;
  if (HI) {
    const rw = HI.rhrWeekly || [], vo = HI.vo2Monthly || [], sw = HI.sleepWeekly || [];
    const best = rw.reduce((a, b) => (b[1] < a[1] ? b : a), rw[0] || [null, null]);
    const sumAct = (HI.actMonthly || []).map(([m, o]) => [m, Object.values(o).reduce((a, b) => a + b, 0), o]);
    const vPeak = vo.reduce((a, b) => (b[1] > a[1] ? b : a), vo[0] || [null, null]);
    const runs = (HI.activities || []).filter((a) => /corsa/i.test(a.type) && a.cad);
    const ravg = (k) => r1(avg(runs.map((a) => a[k])));
    history = {
      rhr: { series: rw, best, first: rw[0] || null, now: rw[rw.length - 1] || null, summer: r1(avg(rw.filter(([d]) => d >= "2026-06-15" && d <= "2026-09-15").map((x) => x[1]))) },
      vo2: { series: vo, first: vo[0] || null, peak: vPeak, now: vo[vo.length - 1] || null },
      sleep: { series: sw, avgH: r1(avg(sw.map((x) => x.h))), avgScore: Math.round(avg(sw.map((x) => x.score)) || 0), avgNeed: r1(avg(sw.map((x) => x.need))), bed: hm(avg(sw.map((x) => minOf(x.bed)))), wake: hm(avg(sw.map((x) => minOf(x.wake) % 1440))), good: sw.filter((x) => x.score >= 80).length, weeks: sw.length },
      activity: { months: sumAct, total: sumAct.reduce((a, b) => a + b[1], 0), runs: sumAct.reduce((a, b) => a + (b[2].Corsa || 0), 0), bestMonth: sumAct.reduce((a, b) => (b[1] > a[1] ? b : a), sumAct[0] || [null, 0]) },
      weight: W.length ? { first: W[0], now: W[W.length - 1], max: W.reduce((a, b) => (b.kg > a.kg ? b : a), W[0]) } : null,
      running: runs.length ? { n: runs.length, cad: ravg("cad"), gct: ravg("gct"), vr: ravg("vr"), vo: ravg("vo"), stride: ravg("stride"), power: ravg("power"), hr: ravg("hr"), list: runs.slice(0, 12) } : null,
      imported: HI.imported,
    };
    if (!P.vo2 && vo.length) P.vo2 = vo[vo.length - 1][1];
  }

  // misure con pagella e storico, per i riquadri cliccabili
  const band = { lo: night.hrvLow, hi: night.hrvHigh };
  const act7 = D.map((x, i) => ({ date: x.date, v: D.slice(Math.max(0, i - 6), i + 1).reduce((s2, y) => s2 + (y.modMin || 0) + 2 * (y.vigMin || 0), 0) }));
  const metrics = {
    ready: metric(D, "ready", (x) => x.ready, "ready"),
    hrv: metric(D, "hrv", (x) => x.hrv, "hrv", { band }),
    rhr: metric(D, "rhr", (x) => x.rhr, "rhr"),
    sleep: metric(D, "sleep", (x) => (x.sleepSec ? r1(x.sleepSec / 3600) : null), "sleep"),
    score: metric(D, "score", (x) => x.sleepScore, "score"),
    bb: metric(D, "bb", (x) => x.bbHigh, "bb"),
    stress: metric(D, "stress", (x) => x.stress, "stress"),
    active: metric(act7.map((x) => ({ date: x.date, a: x.v })), "active", (x) => x.a, "active"),
    steps: metric(D, "steps", (x) => x.steps, "steps"),
    weight: W.length > 1 ? metric(W.map((w) => ({ date: w.date, kg: w.kg })), "weight", (x) => x.kg, "weight", { band: { h: hM || hFromBmi } }) : null,
  };
  for (const k in metrics) if (!metrics[k]) delete metrics[k];

  // stato di forma complessivo
  const form = hrv.avg7 && hrv.low && hrv.avg7 < hrv.low && act.acwr > 1.3 ? "Sovraccarico: troppo carico per il recupero di adesso" : act.weekMin < 75 ? "Poco allenato in questo periodo" : act.acwr && act.acwr > 1.5 ? "Più carico del solito" : "In equilibrio";

  if (!me && prefs.reflux) plan.push({ icon: "🫖", k: "Cena", v: `leggera ed entro le ${hm((minOf(bedTarget) ?? 23 * 60) - 3 * 60)} (3 ore prima di dormire) per il reflusso` });
  // 🌙 la notte: risvegli, battito, ora di letto e (se c'è) il diario di cena e reflusso
  const diary = me ? {} : (await env.KV.get("diary_g", "json")) || {};
  const nights = D.filter((x) => x.sleepSec).slice(-21);
  const NL = nights[nights.length - 1] || {};
  const bedMin = (b) => { const m = minOf(b); return m == null ? null : m < 12 * 60 ? m + 24 * 60 : m; };
  const earlyWakes = (x) => (x.wakes || []).filter(([t]) => { const b = bedMin(x.bed), w = bedMin(t); return b != null && w != null && w - b <= 180; }).length;
  const nightInfo = nights.length ? {
    date: NL.date, bed: NL.bed, wake: NL.wake, hours: NL.sleepSec ? r1(NL.sleepSec / 3600) : null, awake: Math.max(NL.awakeCount || 0, (NL.wakes || []).length), wakes: NL.wakes || [],
    hrAvg: NL.nightHrAvg, hrPeak: NL.nightHrPeak, hrPeakAt: NL.nightHrPeakAt, early: earlyWakes(NL),
    avgWakes14: r1(avg(nights.slice(-14).map((x) => Math.max(x.awakeCount || 0, (x.wakes || []).length)))),
    avgHours14: r1(avg(nights.slice(-14).map((x) => x.sleepSec / 3600))),
    bedAvg14: (() => { const v = nights.slice(-14).map((x) => bedMin(x.bed)).filter((x) => x != null); if (!v.length) return null; const m = Math.round(avg(v)) % (24 * 60); return String(Math.floor(m / 60)).padStart(2, "0") + ":" + String(m % 60).padStart(2, "0"); })(),
    list: nights.slice(-14).map((x) => ({ date: x.date, h: x.sleepSec ? r1(x.sleepSec / 3600) : null, awake: Math.max(x.awakeCount || 0, (x.wakes || []).length), early: earlyWakes(x), bed: x.bed, peak: x.nightHrPeak, reflux: (diary[x.date] || {}).reflux ?? null, dinner: (diary[x.date] || {}).dinner || null })),
  } : null;
  if (nightInfo && !me) {
    // cosa dice il diario: notti con reflusso contro notti tranquille
    const withD = nightInfo.list.filter((x) => x.reflux != null);
    if (withD.length >= 4) {
      const r = withD.filter((x) => x.reflux), ok = withD.filter((x) => !x.reflux);
      const gap = (x) => { const dm = minOf(x.dinner), bm = bedMin(x.bed); return dm != null && bm != null ? bm - dm : null; };
      const g1 = avg(r.map(gap).filter((x) => x != null)), g0 = avg(ok.map(gap).filter((x) => x != null));
      nightInfo.diary = { nights: withD.length, reflux: r.length, wakesReflux: r1(avg(r.map((x) => x.awake))), wakesOk: r1(avg(ok.map((x) => x.awake))),
        text: r.length && ok.length && g1 != null && g0 != null ? (g0 - g1 >= 30 ? `Nelle notti senza reflusso tra cena e letto sono passati in media ${Math.round(g0 - g1)} minuti in più: cenare un po' prima sembra aiutarti.` : "Per ora l'orario della cena non fa una grande differenza: vediamo con qualche settimana in più di diario.") : "" };
    }
    nightInfo.tip = nightInfo.early >= 2 ? "Stanotte ti sei svegliata un paio di volte nelle prime ore dopo esserti coricata: è il momento tipico del reflusso. Prova cena più leggera, fianco sinistro e testata un po' rialzata." : nightInfo.awake <= 2 ? "Notte tranquilla 🌙" : "Qualche risveglio: capita. Guardiamo come va nei prossimi giorni.";
  }
  // stesso cervello del Piano: la frase di oggi segue la seduta prevista
  let todayPlan = null, sleepPlan = null;
  if (me && !opt.noTrain) {
    try {
      const { trainApi } = await import("./training.js");
      const T = await trainApi(env, { verdict });
      if (T && !T.empty && T.session) {
        const s = T.session, nx = (T.week || [])[1];
        todayPlan = { title: s.title, kind: s.kind, detail: s.detail || "" };
        const after = nx && nx.kind !== "riposo" ? ` Domani: ${nx.title.toLowerCase()}.` : "";
        if (s.kind === "riposo") verdict.text = (verdict.level === "ok" ? "Il corpo ha recuperato. " : "") + "Oggi da piano: riposo. Fa parte della costruzione: si cresce mentre si recupera." + (s.detail ? " Per oggi: " + s.detail.split(" · ")[0] + "." : "") + after;
        else if (s.swapped) verdict.text = `Oggi da piano era "${s.swapped}", ma il corpo chiede di andare piano: ${s.title.toLowerCase()}.`;
        else verdict.text = (verdict.level === "ok" ? "Pronto per la seduta di oggi: " : "Seduta di oggi, ascoltando il corpo: ") + s.title.toLowerCase() + (s.detail ? " (" + s.detail + ")" : "") + ".";
      }
    } catch (e) { /* piano non disponibile */ }
    sleepPlan = await sleepAdvice(env, D).catch(() => null);
  }
  if (!me) {
    // tono tranquillo per Giulia: niente rossi allarmanti
    if (verdict.level === "bad") { verdict.title = "🌙 Giornata da prendere con calma"; verdict.text = "Il corpo oggi è un po' stanco: una passeggiata tranquilla, acqua e a letto un po' prima. Domani va meglio."; }
    else if (verdict.level === "warn") { verdict.title = "🌤 Giornata normale"; verdict.text = "Va tutto bene: una camminata di 20-30 minuti ti farà bene, anche dopo cena."; }
    else { verdict.title = "🌞 Stai bene oggi"; verdict.text = "Hai recuperato bene: oggi è perfetto per muoverti un po' di più, per esempio nuoto o acquagym."; }
  }
  return { at: G.at, who, name: me ? "Cri" : prefs.name || "Giulia", today, profile: P, night: nightInfo, verdict, todayPlan, sleepPlan, form, hrv, rhr, sleep, stress, act, weight, recovery, tips, score, report, context, plan, food, water, metrics, history,
    series: D.slice(-90).map((x) => ({ d: x.date, hrv: x.hrv, lo: x.hrvLow, hi: x.hrvHigh, rhr: x.rhr, min: x.hrMin, max: x.hrMax, sleep: x.sleepSec ? r1(x.sleepSec / 3600) : null, deep: x.deep ? r1(x.deep / 3600) : null, rem: x.rem ? r1(x.rem / 3600) : null, light: x.light ? r1(x.light / 3600) : null, score: x.sleepScore, stress: x.stress, bb: x.bbHigh, steps: x.steps, bed: x.bed, wake: x.wake, spo2: x.spo2, resp: x.sleepResp, ready: x.ready })),
    activities: A.slice(-40).reverse().map((a) => ({ ...a, typeIt: typeIt(a.type) })), sources: [...Object.values(SRC), ...((rec && rec.src) || [])] };
}

/** Riga per il buongiorno su Telegram. */
export function healthLine(H) {
  if (!H || H.empty) return "";
  const h = [`${H.verdict.title}${H.score && H.score.today != null ? " · punteggio <b>" + H.score.today + "</b>/100" : ""}`];
  if (H.hrv.last) h.push(`HRV <b>${H.hrv.last}</b> ms (${H.hrv.statusIt})`);
  if (H.rhr.last) h.push(`riposo <b>${H.rhr.last}</b> bpm`);
  if (H.sleep.last) h.push(`sonno <b>${it(H.sleep.last)} h</b>${H.sleep.lastScore ? " (" + H.sleep.lastScore + ")" : ""}`);
  return h.join(" · ") + (H.recovery && H.recovery.pct ? `\n🩹 Recupero: HRV al <b>${H.recovery.pct}%</b> di prima · ${H.recovery.verdict.replace(/^\S+\s/, "")}` : "") + (H.plan ? `\n💧 ~${it(H.water)} l · ☕ entro ${H.plan[2].v.replace(/\D*(\d\d:\d\d).*/, "$1")} · 🛏 entro ${H.plan[3].v.replace(/\D*(\d\d:\d\d).*/, "$1")}` : "") + (H.tips[0] && H.tips[0].icon !== "✅" ? `\n💡 ${H.tips[0].title}` : "");
}


// 🛏 a che ora andare a letto stasera, in base al turno di domani e alle abitudini (in D1: sleep_habits)
async function sleepAdvice(env, D) {
  const hab = (await env.KV.get("sleep_habits", "json")) || {};
  const { myShifts } = await import("./myshifts.js");
  const now = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
  const today = iso(now), tom = iso(new Date(now.getTime() + 864e5));
  const ms = await myShifts(env, today, 3).catch(() => null);
  const sh = ms && ms.days ? ms.days[tom] : null;
  const m = sh && sh.v ? String(sh.v).match(/(\d{1,2})(?:[:.](\d{2}))?\s*[-–]/) : null;
  const start = m ? +m[1] : null;
  const wakeMap = hab.wake || {};
  const wake = start != null ? (wakeMap[String(start)] || `${String(Math.max(0, start - 1)).padStart(2, "0")}:15`) : (hab.freeWake || "07:30");
  // 🎉 weekend, giorni rossi, vigilie e cene: si vive anche. Niente orari da caserma
  const EV = eveOf(today), cal = await env.KV.get("calendar", "json").catch(() => null), out = nightOut(cal && cal.events, today), freeTom = freeMorning(tom, sh);
  if (EV || out || freeTom) {
    const hhmm = (x) => { x = ((x % 1440) + 1440) % 1440; return String(Math.floor(x / 60)).padStart(2, "0") + ":" + String(x % 60).padStart(2, "0"); }, wk = (D || []).slice(-28).filter((x) => x.bed && !partyNight(x.date) && !freeMorning(x.date)).map((x) => { const [h, q] = x.bed.split(":").map(Number); return (h < 12 ? h + 24 : h) * 60 + q; }).sort((a, b) => a - b), usual = wk.length ? wk[Math.floor(wk.length / 2)] : 22 * 60 + 45;
    const bed = EV ? EV[1] : hhmm(Math.min(25 * 60, Math.max(23 * 60 + 30, Math.round((usual + 90) / 15) * 15))), red = redDay(tom), w = freeTom ? hab.freeWake || "08:00" : wake;
    const text = EV ? `Stasera è ${EV[0]}: goditela con la famiglia, nessun orario da rispettare. Domani niente sveglia se si può, un bicchiere d'acqua prima di dormire e, se serve, venti minuti di pisolino. Una notte così non cambia niente.` : out ? `Stasera hai "${String(out).slice(0, 60)}": divertiti. ${freeTom ? "Domani sei a casa, si recupera con calma." : `Domani sveglia alle ${wake}: se torni entro mezzanotte sei a posto, e la sera dopo si va a letto un po' prima.`}` : `Domani ${red ? "è " + red : "sei a casa"}: un'ora o due più tardi del solito va benissimo, fino verso le ${bed}. Se poi hai sonno prima, tanto meglio.`;
    return { free: true, title: EV ? "Stasera si festeggia" : out ? "Stasera si esce" : "Stasera senza fretta", tomorrow: red || (sh && sh.v) || "a casa", wake: w, bed, wind: "quando vuoi", need: hab.need || 7.75, debtMin: 0, text };
  }
  const need = hab.need || 7.75; // ore di sonno vero che ti servono
  // se nelle ultime 3 notti hai dormito meno del bisogno, anticipo un po' (al massimo 30 minuti)
  const last3 = (D || []).filter((d) => d.sleepSec).slice(-3).map((d) => d.sleepSec / 3600);
  const debt = last3.length ? Math.max(0, need - last3.reduce((a, b) => a + b, 0) / last3.length) : 0;
  const extra = Math.min(30, Math.round(debt * 60 / 2 / 5) * 5);
  const [wh, wm] = wake.split(":").map(Number);
  const lightsOff = wh * 60 + wm - Math.round(need * 60) - 15 - extra; // 15 minuti per addormentarsi
  const t = (x) => { x = ((x % 1440) + 1440) % 1440; return String(Math.floor(x / 60)).padStart(2, "0") + ":" + String(x % 60).padStart(2, "0"); };
  return {
    title: "Stasera luce spenta entro le " + t(lightsOff), tomorrow: sh ? (sh.v ? sh.v : sh.off || "a casa") : "a casa", wake, bed: t(lightsOff), wind: t(lightsOff - 30), need, debtMin: Math.round(debt * 60),
    text: `Domani ${sh && sh.v ? "lavori " + sh.v : "sei a casa"}: sveglia alle ${wake}. Per dormire ${String(need).replace(".75", " ore e 45").replace(".5", " ore e mezza")}${need % 1 === 0 ? " ore" : ""} spegni la luce entro le ${t(lightsOff)}${extra ? ` (${extra} minuti prima del solito: nelle ultime notti hai dormito poco)` : ""}. Dalle ${t(lightsOff - 30)} niente schermi: 5 minuti di respirazione o stretching.`,
  };
}
