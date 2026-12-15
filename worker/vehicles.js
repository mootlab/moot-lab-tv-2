// 🔧 Il mio garage: auto e moto (gomme, tagliando, lavori). I dati stanno solo nel KV/D1, mai nel codice.
// Cri: chiave "vehicles"; versione dei miei: "vehicles_fam" (stesso formato, lista separata).
// Formato: { list: [{ id, icon, name, model, year, km, kmAt, tyres: { type, date, brand, size, note }, service: { date, km, everyMonths, everyKm, note }, works: [{ date, what, km, cost }] }] }

const day = 864e5;
const iso = (d) => new Date(d).toISOString().slice(0, 10);
const months = (a, b) => (new Date(b) - new Date(a)) / (30.44 * day);

function romeToday() {
  return new Date(Date.now() + 3600e3).toISOString().slice(0, 10);
}

// in Italia dal 15/11 al 15/4 servono gomme invernali o 4 stagioni sulle strade con l'ordinanza (quasi tutte in Veneto)
function winterSeason(t) {
  const md = t.slice(5);
  return md >= "11-15" || md <= "04-15";
}

export function vehicleStatus(v, today = romeToday()) {
  const checks = [];
  const ty = v.tyres || {};
  const moto = /beverly|scooter|moto|vespa/i.test((v.name || "") + " " + (v.model || ""));
  if (!ty.type && !ty.date) checks.push({ lvl: "info", icon: "🛞", text: "Gomme: aggiungi tipo e data di montaggio" });
  else {
    if (!moto && ty.type) {
      const w = /invern|neve|4 ?stag|quattro|all ?season/i.test(ty.type);
      const s = /estiv/i.test(ty.type);
      if (winterSeason(today) && s) checks.push({ lvl: "warn", icon: "❄️", text: "Siamo nel periodo delle gomme invernali (15/11 – 15/4): hai le estive montate" });
      else if (!winterSeason(today) && /invern|neve/i.test(ty.type) && today.slice(5) > "05-15") checks.push({ lvl: "warn", icon: "☀️", text: "Dopo il 15 maggio con le invernali si rischia la multa (se il codice di velocità è più basso del libretto): passa alle estive" });
      else checks.push({ lvl: "ok", icon: "🛞", text: `Gomme ${ty.type}${w && winterSeason(today) ? " ✓ in regola per l'inverno" : ""}` });
    }
    if (ty.date) {
      const age = months(ty.date, today) / 12;
      if (age >= 6) checks.push({ lvl: "warn", icon: "🛞", text: `Gomme montate da ${age.toFixed(1).replace(".", ",")} anni: la gomma invecchia anche se non si consuma, falla controllare` });
      else if (moto) checks.push({ lvl: "ok", icon: "🛞", text: `Gomme montate da ${age < 1 ? Math.round(age * 12) + " mesi" : age.toFixed(1).replace(".", ",") + " anni"}` });
    }
  }
  const sv = v.service || {};
  if (!sv.date) checks.push({ lvl: "info", icon: "🧰", text: "Tagliando: aggiungi la data dell'ultimo" });
  else {
    const every = sv.everyMonths || (moto ? 12 : 12);
    const next = new Date(sv.date); next.setMonth(next.getMonth() + every);
    const left = Math.round((next - new Date(today)) / day);
    const kmLeft = sv.km != null && v.km != null && sv.everyKm ? sv.km + sv.everyKm - v.km : null;
    const due = left < 0 || (kmLeft != null && kmLeft < 0);
    const soon = !due && (left < 45 || (kmLeft != null && kmLeft < 1000));
    checks.push({ lvl: due ? "bad" : soon ? "warn" : "ok", icon: "🧰", text: due ? `Tagliando scaduto (era da fare il ${iso(next).split("-").reverse().join("/")})` : `Prossimo tagliando entro il ${iso(next).split("-").reverse().join("/")}${kmLeft != null ? " o tra " + kmLeft.toLocaleString("it-IT") + " km" : ""}` });
  }
  const worst = checks.some((c) => c.lvl === "bad") ? "bad" : checks.some((c) => c.lvl === "warn") ? "warn" : checks.every((c) => c.lvl === "info") ? "info" : "ok";
  return { checks, level: worst, moto };
}

export async function vehiclesApi(env, req) {
  const fam = env.FAMILY || (req && new URL(req.url).searchParams.get("fam") === "1");
  const K = fam ? "vehicles_fam" : "vehicles";
  const d = (await env.KV.get(K, "json")) || { list: [] };
  if (req && req.method === "POST") {
    const b = await req.json().catch(() => ({}));
    const v = (d.list || []).find((x) => x.id === b.id);
    if (!v) return { error: "veicolo non trovato" };
    const clean = (s, n = 120) => String(s || "").slice(0, n);
    if (b.op === "work" && b.what) { v.works = v.works || []; v.works.unshift({ date: clean(b.date, 10) || romeToday(), what: clean(b.what), km: b.km ? +b.km : null }); v.works = v.works.slice(0, 60); if (b.km && (!v.km || +b.km > v.km)) { v.km = +b.km; v.kmAt = romeToday(); } }
    if (b.op === "tyres") v.tyres = { ...(v.tyres || {}), type: clean(b.type, 40), date: clean(b.date, 10), note: clean(b.note) };
    if (b.op === "service") { v.service = { ...(v.service || {}), date: clean(b.date, 10), km: b.km ? +b.km : null }; v.works = v.works || []; v.works.unshift({ date: clean(b.date, 10), what: "Tagliando" + (clean(b.note) ? " · " + clean(b.note) : ""), km: b.km ? +b.km : null }); if (b.km && (!v.km || +b.km > v.km)) { v.km = +b.km; v.kmAt = clean(b.date, 10); } }
    if (b.op === "km" && b.km) { v.km = +b.km; v.kmAt = romeToday(); }
    d.updated = romeToday();
    await env.KV.put(K, JSON.stringify(d));
  }
  // scadenze collegate (bollo, revisione, assicurazione) cercate per nome del veicolo
  const dl = ((await env.KV.get(fam ? "deadlines_fam" : "deadlines", "json")) || {});
  const dlist = Array.isArray(dl) ? dl : dl.list || [];
  const today = romeToday();
  const list = (d.list || []).map((v) => {
    const words = [v.name, v.model].filter(Boolean).join(" ").toLowerCase().split(/\s+/).filter((w) => w.length > 3);
    const dead = dlist.filter((x) => words.some((w) => (String(x.title || x.name || "") + " " + String(x.group || "")).toLowerCase().includes(w)))
      .map((x) => ({ title: (x.title || x.name) + (x.group && !String(x.title || "").includes(x.group) ? " " + x.group : ""), date: x.date || x.due, days: Math.round((new Date(x.date || x.due) - new Date(today)) / day) }))
      .filter((x) => x.date).sort((a, b) => a.date.localeCompare(b.date));
    return { ...v, status: vehicleStatus(v, today), deadlines: dead };
  });
  return { list, updated: d.updated || null };
}
