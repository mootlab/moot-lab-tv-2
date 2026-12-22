// 🪪 La mia carriera: periodi di lavoro (da estratto INPS, senza retribuzioni), contatori, conto alla rovescia AOUI e anniversari.
// I dati stanno solo nel database ("my_job".career), mai nel codice.

const DAY = 864e5;
const romeISO = () => new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10);
const days = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / DAY);
const it = (d) => (d ? d.slice(8, 10) + "/" + d.slice(5, 7) + "/" + d.slice(0, 4) : "");

/** Differenza in anni, mesi e giorni di calendario. */
export function ymd(from, to) {
  const a = new Date(from + "T12:00:00Z"), b = new Date(to + "T12:00:00Z");
  let y = b.getUTCFullYear() - a.getUTCFullYear(), m = b.getUTCMonth() - a.getUTCMonth(), d = b.getUTCDate() - a.getUTCDate();
  if (d < 0) { m--; d += new Date(Date.UTC(b.getUTCFullYear(), b.getUTCMonth(), 0)).getUTCDate(); }
  if (m < 0) { y--; m += 12; }
  return { y, m, d };
}
export function ymdTxt(o) {
  const p = [];
  if (o.y) p.push(o.y + (o.y === 1 ? " anno" : " anni"));
  if (o.m) p.push(o.m + (o.m === 1 ? " mese" : " mesi"));
  if (o.d || !p.length) p.push(o.d + (o.d === 1 ? " giorno" : " giorni"));
  return p.length > 1 ? p.slice(0, -1).join(", ") + " e " + p[p.length - 1] : p[0];
}

const KEY = (who) => (who === "giulia" ? "my_job_g" : "my_job");

/** 🧓 Stima indicativa della pensione con le regole salvate in D1 ("pension_rules", aggiornate dal guardiano mensile). */
export function pensionEstimate(R, birth, female, contribMonthsNow, firstContrib, today) {
  if (!R || !birth) return null;
  const req = (steps, y, fut) => {
    let m = 0;
    for (const s of steps || []) if (y >= s.from) m = s.m;
    if (fut && R.future && y >= R.future.fromYear) m += Math.floor((y - R.future.fromYear) / R.future.everyYears + 1) * R.future.months;
    return m;
  };
  const addM = (iso, n) => { const d = new Date(iso + "T12:00:00Z"); d.setUTCMonth(d.getUTCMonth() + n); return d.toISOString().slice(0, 10); };
  const mDiff = (a, b) => { const x = new Date(a + "T12:00:00Z"), y = new Date(b + "T12:00:00Z"); return (y.getUTCFullYear() - x.getUTCFullYear()) * 12 + (y.getUTCMonth() - x.getUTCMonth()); };
  const out = {};
  for (const fut of [false, true]) {
    const res = {};
    // scorro mese per mese da oggi (contributi continui da qui in avanti)
    for (let k = 0; k < 12 * 45; k++) {
      const d = addM(today, k), y = +d.slice(0, 4), age = mDiff(birth, d), contrib = contribMonthsNow + k;
      if (!res.anticipata) { const need = req(R.anticipata.men, y, fut) - (female ? R.anticipata.womenLess || 0 : 0); if (contrib >= need) res.anticipata = { date: addM(d, R.anticipata.windowMonths || 0), age: Math.floor((age + (R.anticipata.windowMonths || 0)) / 12), contribY: Math.floor(contrib / 12), need: need }; }
      if (!res.vecchiaia && age >= req(R.vecchiaia.steps, y, fut) && contrib >= (R.vecchiaia.minContribYears || 20) * 12) res.vecchiaia = { date: d, age: Math.floor(age / 12), contribY: Math.floor(contrib / 12), need: req(R.vecchiaia.steps, y, fut) };
      if (!res.contributiva && R.contributiva && firstContrib >= (R.contributiva.onlyIfFirstAfter || "1996-01-01") && age >= req(R.contributiva.steps, y, fut) && contrib >= (R.contributiva.minContribYears || 20) * 12) res.contributiva = { date: d, age: Math.floor(age / 12), contribY: Math.floor(contrib / 12), need: req(R.contributiva.steps, y, fut) };
      if (res.anticipata && res.vecchiaia && (res.contributiva || !R.contributiva)) break;
    }
    out[fut ? "future" : "now"] = res;
  }
  return { ...out, rulesAt: R.updated, source: R.source, futureNote: R.future && R.future.note, contribNote: R.contributiva && R.contributiva.note, links: R.links || [] };
}

export async function careerApi(env, who = "cri") {
  const J = (await env.KV.get(KEY(who), "json")) || {};
  if (who === "cri") { const me = (await env.KV.get("me", "json")) || {}; if (me.birth) J.birth = me.birth; } // dati base di Cri: valgono ovunque
  const C = J.career || { periods: [] };
  const today = romeISO();
  let weeks = 0, estWeeks = 0;
  const periods = (C.periods || []).map((p) => {
    const end = p.to && p.to < today ? p.to : today;
    const started = p.from <= today;
    const span = started ? ymd(p.from, end) : null;
    // settimane: quelle registrate INPS + stima per i mesi non ancora registrati (fino a oggi)
    const reg = p.weeks || 0;
    const after = p.weeksTo || (reg ? null : p.from);
    const est = started && after && after < end ? Math.max(0, Math.round(days(after, end) / 7)) : 0;
    weeks += reg; estWeeks += est;
    return { ...p, current: started && (!p.to || p.to >= today), started, span: span ? ymdTxt(span) : null, days: started ? days(p.from, end) + 1 : 0, regWeeks: reg, estWeeks: est };
  });
  // 🏛 dati ufficiali INPS ("La mia pensione futura"): settimane per il diritto e montante. Se ci sono, il totale ufficiale
  // vale più della somma dei periodi (l'INPS toglie le sovrapposizioni); dopo la data dell'estratto si stima.
  const I = C.inps || null;
  if (I && I.weeksRight) {
    const cur = periods.some((p) => p.current);
    weeks = I.weeksRight;
    estWeeks = cur && I.to && I.to < today ? Math.max(0, Math.round(days(I.to, today) / 7)) : 0;
  }
  const totWeeks = weeks + estWeeks;
  const totYears = totWeeks / 52.18;
  const aoui = periods.find((p) => p.id === "aoui");
  const startIn = aoui ? days(today, aoui.from) : null;
  // traguardi
  const miles = [];
  const add = (date, text) => { if (date >= today) miles.push({ date, in: days(today, date), text }); };
  for (const y of [20, 25, 30]) {
    const need = y * 52 - totWeeks;
    if (need > 0) { const d = new Date(Date.parse(today) + need * 7 * DAY).toISOString().slice(0, 10); add(d, `${y} anni di contributi (circa)`); }
  }
  if (aoui) {
    for (const y of [1, 5, 10]) add(String(+aoui.from.slice(0, 4) + y) + aoui.from.slice(4), `${y} ${y === 1 ? "anno" : "anni"} all'AOUI${y === 5 ? " · fine permanenza minima" : ""}`);
  }
  miles.sort((a, b) => a.date.localeCompare(b.date));
  // tabella anno per anno: settimane registrate (estratto INPS) + stima per gli anni non ancora registrati
  const byYear = { ...(C.weeksByYear || {}) };
  const years = Object.keys(byYear).map(Number);
  const y0 = years.length ? Math.min(...years) : (periods[0] ? +periods[0].from.slice(0, 4) : +today.slice(0, 4));
  let run = 0;
  const table = [];
  for (let y = y0; y <= +today.slice(0, 4); y++) {
    let w = byYear[y], est = false;
    if (w == null) { const active = periods.some((p) => p.started && p.from.slice(0, 4) <= String(y) && (!p.to || p.to.slice(0, 4) >= String(y))); w = active ? (y === +today.slice(0, 4) ? Math.round(days(y + "-01-01", today) / 7) : 52) : 0; est = true; }
    else if (y === +today.slice(0, 4) && C.periods && estWeeks) { w += estWeeks; est = true; }
    run += w;
    const who2 = periods.filter((p) => p.started && p.from.slice(0, 4) <= String(y) && (!p.to || p.to.slice(0, 4) >= String(y))).map((p) => p.employer.replace(/ S\.p\.A\.?/, ""));
    table.push({ y, weeks: w, est, totWeeks: run, totTxt: ymdTxt({ y: Math.floor(run / 52.18), m: Math.floor(((run / 52.18) % 1) * 12), d: 0 }).replace(/ e 0 giorni|, 0 giorni/, ""), who: who2.join(" + ") });
  }
  const R = await env.KV.get("pension_rules", "json").catch(() => null);
  const first = periods[0] ? periods[0].from : today;
  const pension = J.birth && periods.length ? pensionEstimate(R, J.birth, !!J.female, Math.round((totWeeks / 52.18) * 12), first, today) : null;
  // ⏳ conto alla rovescia: anticipata (per contributi) e vecchiaia (per età), con le regole e gli aumenti stimati
  const cm = Math.round((totWeeks / 52.18) * 12);
  const countdown = [];
  for (const [k, label, what] of [["anticipata", "🏁 Pensione anticipata", "per gli anni di contributi, a qualsiasi età"], ["vecchiaia", "🎂 Pensione di vecchiaia", "quella \"normale\", per età (con almeno 20 anni di contributi)"]]) {
    const f = pension && pension.future && pension.future[k], n = pension && pension.now && pension.now[k];
    const x = f || n;
    if (!x || !x.date) continue;
    const left = x.date > today ? ymd(today, x.date) : { y: 0, m: 0, d: 0 }, dl = Math.max(0, days(today, x.date));
    const monthsLeft = left.y * 12 + left.m;
    countdown.push({ k, label, what, date: x.date, age: x.age, contribY: x.contribY, left, leftTxt: ymdTxt(left), days: dl, pct: Math.round((cm / Math.max(1, cm + monthsLeft)) * 100), todayRules: n ? { date: n.date, age: n.age } : null, withIncreases: !!f });
  }
  // 💰 montante e stima indicativa dell'importo (sistema contributivo): montante di oggi + contributi di un anno come l'ultimo,
  // fino alla data della pensione, × coefficiente di trasformazione per l'età (circa quelli 2025-26). Euro di oggi, lordi.
  let inps = null;
  if (I && I.montante) {
    const COEF = { 57: 4.204, 58: 4.304, 59: 4.414, 60: 4.532, 61: 4.657, 62: 4.79, 63: 4.932, 64: 5.084, 65: 5.247, 66: 5.422, 67: 5.608, 68: 5.808, 69: 6.024, 70: 6.257, 71: 6.509 };
    const est = countdown.map((c) => {
      const yrs = Math.max(0, days(I.to || today, c.date) / 365.25);
      const mont = I.montante + (I.yearContrib || 0) * yrs;
      const coef = COEF[Math.max(57, Math.min(71, c.age))] || 5.6;
      const year = mont * coef / 100;
      return { k: c.k, label: c.label, date: c.date, age: c.age, montante: Math.round(mont), coef, yearGross: Math.round(year), monthGross: Math.round(year / 13) };
    });
    inps = { at: I.at || null, to: I.to || null, weeksRight: I.weeksRight || null, weeksCalc: I.weeksCalc || null, montante: I.montante, montantePrev: I.montantePrev || null, montanteYear: I.montanteYear || null, funds: I.funds || [], yearContrib: I.yearContrib || null, est,
      note: "Stima a spanne in euro di oggi: stipendio come adesso, senza aumenti né rivalutazione del montante, coefficienti di trasformazione circa quelli 2025-26. Il calcolo vero lo fa il simulatore INPS \"La mia pensione futura\"." };
  }
  return {
    who, name: J.name || (who === "giulia" ? "Giulia" : "Cri"), empty: !periods.length, inps, weeksNote: I && I.weeksRight ? "Totale ufficiale INPS: " + I.weeksRight + " settimane per il diritto al " + it(I.to) + " (la tabella anno per anno viene dall'estratto e può contare due volte i periodi sovrapposti)." : "", birth: J.birth || null, table, pension, countdown,
    today, periods, regWeeks: weeks, estWeeks, totWeeks, totYearsTxt: ymdTxt({ y: Math.floor(totYears), m: Math.floor((totYears % 1) * 12), d: 0 }),
    inpsAt: C.inpsAt || null, source: C.source || "", startIn, aouiFrom: aoui ? aoui.from : null, probTo: (J.probation && J.probation.to) || null, job: J.job ? { ...J.job, news: who === "giulia" ? ((await privateContractNews(env).catch(() => null)) || {}).items || [] : [] } : null, aouiSpan: aoui && aoui.started ? ymdTxt(ymd(aoui.from, today)) : null, miles: miles.slice(0, 5),
  };
}

/** Riga per il buongiorno. who = "cri" (sempre fino al primo giorno, poi anniversari) o "giulia" (solo l'ultima settimana). */
export async function careerLine(env, who = "cri") {
  const J = (await env.KV.get("my_job", "json")) || {};
  const C = J.career || {};
  const aoui = (C.periods || []).find((p) => p.id === "aoui") || (J.start ? { from: J.start } : null);
  if (!aoui) return null;
  const today = romeISO(), n = days(today, aoui.from);
  const P0 = J.probation, fixed0 = P0 && P0.to ? new Date(Date.parse(P0.to) + 864e5).toISOString().slice(0, 10) : null;
  if (who === "giulia") {
    if (fixed0 === today) return "✅🟢 <b>DA OGGI CRI È FISSO ALL'OSPEDALE!</b> 🟢✅\nPeriodo di prova superato all'AOUI di Borgo Trento: a tempo indeterminato. 🎉🥳";
    if (n > 7 || n < 0) return null;
    return n === 0 ? "🏥 <b>Oggi Cri inizia all'AOUI di Borgo Trento</b>: un grande in bocca al lupo! 🍀" : n === 1 ? "🏥 <b>Domani Cri inizia all'AOUI</b> di Borgo Trento" : `🏥 Cri inizia all'AOUI tra <b>${n}</b> giorni`;
  }
  // ⏱ fine del periodo di prova
  const P = J.probation;
  if (P && P.to) {
    const fixed = new Date(Date.parse(P.to) + 864e5).toISOString().slice(0, 10), m = days(today, fixed);
    if (m === 0) return "✅🟢 <b>DA OGGI SEI FISSO ALL'OSPEDALE!</b> 🟢✅\n🎉 Periodo di prova superato: a tempo indeterminato all'AOUI, senza più prova. Complimenti Cri! 🥳";
    if (m > 0 && m <= 7 && today >= P.from) return `⏱ Periodo di prova: tra <b>${m}</b> ${m === 1 ? "giorno" : "giorni"} sei confermato a tempo indeterminato`;
  }
  if (n > 1) return `🏥 Nuovo lavoro all'<b>AOUI Borgo Trento</b> tra <b>${n}</b> giorni`;
  if (n === 1) return "🏥 <b>Domani si comincia all'AOUI!</b> 8:00–15:42 · stasera a letto presto";
  if (n === 0) return "🎉 <b>Oggi primo giorno all'AOUI Borgo Trento</b>: in bocca al lupo, Cri! 🍀";
  // anniversari
  if (today.slice(5) === aoui.from.slice(5)) { const y = +today.slice(0, 4) - +aoui.from.slice(0, 4); return `🎉 <b>Oggi ${y} ${y === 1 ? "anno" : "anni"} all'AOUI</b>!`; }
  const fed = (C.periods || []).find((p) => p.id === "fedrigoni");
  if (fed && fed.to === today) return `🏭 <b>Ultimo giorno in cartiera</b>: ${ymdTxt(ymd(fed.from, fed.to))} di Fedrigoni. Grazie e avanti! 👏`;
  return null;
}

/** La sera prima (alle 20): promemoria per il primo giorno. */
export async function careerEvening(env, send) {
  const J = (await env.KV.get("my_job", "json")) || {};
  const aoui = ((J.career || {}).periods || []).find((p) => p.id === "aoui") || (J.start ? { from: J.start } : null);
  if (!aoui) return;
  const p = new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" });
  const today = p.slice(0, 10), hh = +p.slice(11, 13);
  if (hh !== 20 || days(today, aoui.from) !== 1) return;
  const k = "career_eve_" + today;
  if (await env.KV.get(k)) return;
  await env.KV.put(k, "1", { expirationTtl: 2 * 86400 });
  await send(env, `🏥 <b>Domani si comincia all'AOUI di Borgo Trento!</b>\n🕗 Orario 8:00–15:42\n⏰ Sveglia consigliata alle 6:30\n🛏 A letto entro le 22:15\n🚌 Da Porta Vescovo passano 91, 32 e 31: vanno tutti all'ospedale (fermata Ospedale Maggiore)\n\nIn bocca al lupo, Cri! 🍀`);
}
export { it as itDate };

/** Modifiche dal PC: aggiungi, correggi o togli un periodo; aggiorna le settimane INPS. */
export async function careerEdit(env, b) {
  const K = KEY(b.who);
  const J = (await env.KV.get(K, "json")) || (b.who === "giulia" ? { name: "Giulia", female: true } : {});
  J.career = J.career || { periods: [] };
  const P = J.career.periods;
  const clean = (x, n = 120) => String(x || "").slice(0, n).trim();
  const date = (x) => (/^\d{4}-\d{2}-\d{2}$/.test(x || "") ? x : null);
  if (b.op === "del") J.career.periods = P.filter((p) => p.id !== b.id);
  else if (b.op === "save") {
    const id = b.id || "p" + Date.now().toString(36);
    const cur = P.find((p) => p.id === id);
    const v = { id, icon: clean(b.icon, 4) || "💼", employer: clean(b.employer), where: clean(b.where), role: clean(b.role, 200), from: date(b.from), to: date(b.to), weeks: b.weeks ? +b.weeks : null, weeksTo: date(b.weeksTo) || (cur && cur.weeksTo) || null, contract: clean(b.contract), color: (cur && cur.color) || "#8e7cc3", notes: clean(b.note, 300) ? [clean(b.note, 300)] : (cur && cur.notes) || [] };
    if (!v.employer || !v.from) return { ok: false, msg: "Servono almeno datore di lavoro e data di inizio" };
    if (cur) Object.assign(cur, v); else P.push(v);
    J.career.periods.sort((a, c) => a.from.localeCompare(c.from));
  }
  if (b.inpsAt && date(b.inpsAt)) J.career.inpsAt = b.inpsAt;
  if (b.birth && date(b.birth)) {
    J.birth = b.birth;
    if (K === KEY("cri")) { const me = (await env.KV.get("me", "json")) || {}; me.birth = b.birth; await env.KV.put("me", JSON.stringify(me)); }
  }
  if (b.op === "weeks" && /^\d{4}$/.test(String(b.year || ""))) { J.career.weeksByYear = J.career.weeksByYear || {}; if (b.weeks === "" || b.weeks == null) delete J.career.weeksByYear[b.year]; else J.career.weeksByYear[b.year] = Math.max(0, Math.min(53, +b.weeks)); }
  await env.KV.put(K, JSON.stringify(J));
  return { ok: true, msg: "Salvato" };
}


// 👩 Contratto di Giulia (sanità privata religiosa): il contratto pubblico non vale per lei. Seguo le notizie sul rinnovo
// del CCNL della sanità privata (AIOP-ARIS, personale non medico) e scrivo su Telegram solo quando c'è una firma o un accordo.
const PRIV_KEEP = /(aris|aiop|sanit[aà] privata|ospedalit[aà] privata|religios)/i;
const PRIV_SIGN = /(firmat|siglat|sottoscritt|accordo raggiunto|ipotesi di accordo|intesa raggiunta|rinnovato)/i;
const PRIV_DROP = /\brsa\b|residenz|dirigen|medic[io] |anaao|cimop|unimpresa|uninpresa|confail/i;

export async function privateContractNews(env) {
  const c = await env.KV.get("contract_g_news", "json");
  if (c && Date.now() - c.at < 6 * 3600_000) return c;
  const items = [], seen = new Set();
  for (const q of ["contratto sanità privata Aris Aiop personale non medico", "ccnl sanità privata rinnovo Aris", "Aris contratto personale non medico ospedali religiosi"]) {
    try {
      const x = await (await fetch("https://news.google.com/rss/search?q=" + encodeURIComponent(q + " when:90d") + "&hl=it&gl=IT&ceid=IT:it", { cf: { cacheTtl: 3600 } })).text();
      for (const m of x.matchAll(/<item>([\s\S]*?)<\/item>/g)) {
        const g = (t) => ((m[1].match(new RegExp("<" + t + "[^>]*>([\\s\\S]*?)</" + t + ">")) || [])[1] || "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#39;/g, "'").trim();
        let title = g("title"); const src = g("source");
        if (src && title.endsWith(" - " + src)) title = title.slice(0, -(src.length + 3));
        const k = title.toLowerCase().slice(0, 60);
        if (seen.has(k) || !PRIV_KEEP.test(title) || PRIV_DROP.test(title)) continue;
        seen.add(k);
        items.push({ title, link: g("link"), source: src, at: Date.parse(g("pubDate")) || 0, signed: PRIV_SIGN.test(title) });
      }
    } catch (e) { /* prossima */ }
  }
  items.sort((a, b) => b.at - a.at);
  const out = { at: Date.now(), items: items.slice(0, 12) };
  await env.KV.put("contract_g_news", JSON.stringify(out), { expirationTtl: 3 * 86400 });
  return out;
}

/** Ogni 6 ore (8-21): se esce una notizia di firma/accordo sul contratto della sanità privata, una riga a Giulia e a Cri. */
export async function privateContractTick(env, sendCri, sendGiulia) {
  const p = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  if (p.getMinutes() >= 10 || p.getHours() < 8 || p.getHours() > 21 || p.getHours() % 6 !== 2) return;
  const J = await env.KV.get("my_job_g", "json");
  if (!J || !J.job || !J.job.watchContract) return;
  const N = await privateContractNews(env).catch(() => null);
  if (!N) return;
  const seen = new Set((await env.KV.get("contract_g_seen", "json")) || []);
  const first = !(await env.KV.get("contract_g_init"));
  const fresh = N.items.filter((x) => x.signed && !seen.has(x.title.slice(0, 80)) && Date.now() - x.at < 14 * 864e5);
  for (const x of N.items) seen.add(x.title.slice(0, 80));
  await env.KV.put("contract_g_seen", JSON.stringify([...seen].slice(-200)));
  if (first) { await env.KV.put("contract_g_init", "1"); return; } // la prima volta solo memorizzo, niente messaggi vecchi
  if (!fresh.length) return;
  const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
  const msg = `👩‍⚕️ <b>Contratto della sanità privata (quello di Giulia)</b>\n${fresh.slice(0, 2).map((x) => "📰 " + h(x.title) + (x.source ? " · " + h(x.source) : "")).join("\n")}\n\nDettagli: TV o PC → Storico lavoro → Giulia.`;
  await sendCri(env, msg);
  if (sendGiulia) await sendGiulia(env, msg);
}
