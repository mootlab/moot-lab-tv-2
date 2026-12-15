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

export async function careerApi(env) {
  const J = (await env.KV.get("my_job", "json")) || {};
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
  return {
    today, periods, regWeeks: weeks, estWeeks, totWeeks, totYearsTxt: ymdTxt({ y: Math.floor(totYears), m: Math.floor((totYears % 1) * 12), d: 0 }),
    inpsAt: C.inpsAt || null, source: C.source || "", startIn, aouiFrom: aoui ? aoui.from : null, aouiSpan: aoui && aoui.started ? ymdTxt(ymd(aoui.from, today)) : null, miles: miles.slice(0, 5),
  };
}

/** Riga per il buongiorno. who = "cri" (sempre fino al primo giorno, poi anniversari) o "giulia" (solo l'ultima settimana). */
export async function careerLine(env, who = "cri") {
  const J = (await env.KV.get("my_job", "json")) || {};
  const C = J.career || {};
  const aoui = (C.periods || []).find((p) => p.id === "aoui") || (J.start ? { from: J.start } : null);
  if (!aoui) return null;
  const today = romeISO(), n = days(today, aoui.from);
  if (who === "giulia") {
    if (n > 7 || n < 0) return null;
    return n === 0 ? "🏥 <b>Oggi Cri inizia all'AOUI di Borgo Trento</b>: un grande in bocca al lupo! 🍀" : n === 1 ? "🏥 <b>Domani Cri inizia all'AOUI</b> di Borgo Trento" : `🏥 Cri inizia all'AOUI tra <b>${n}</b> giorni`;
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
  const J = (await env.KV.get("my_job", "json")) || {};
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
  await env.KV.put("my_job", JSON.stringify(J));
  return { ok: true, msg: "Salvato" };
}
