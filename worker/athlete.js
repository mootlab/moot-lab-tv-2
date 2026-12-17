// 📁 Documenti dell'atleta: tessere, certificati, abbonamenti (da "sport_docs") e i dati che servono per
// compilare le iscrizioni alle gare ("athlete": società, codice FIDAL, numero tessera, taglia…). Solo in D1,
// solo per Cri: mai nel codice e mai nell'app dei miei.

const romeISO = (d = new Date()) => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(d);
const days = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / 864e5);
const ISO = /^\d{4}-\d{2}-\d{2}$/;

// campi del modulo d'iscrizione, nell'ordine in cui di solito li chiedono
export const ATHLETE_FIELDS = [
  ["name", "Nome e cognome"], ["birth", "Data di nascita"], ["birthplace", "Luogo di nascita"], ["sex", "Sesso"], ["cf", "Codice fiscale"],
  ["club", "Società"], ["clubCode", "Codice società FIDAL"], ["fidal", "Numero tessera FIDAL"], ["category", "Categoria"],
  ["email", "Email"], ["phone", "Telefono"], ["shirt", "Taglia maglia"], ["emergency", "Contatto d'emergenza"], ["chip", "Chip personale (ChampionChip/MySDAM)"], ["utmb", "Profilo UTMB / ITRA"], ["notes", "Note (allergie, gruppo sanguigno…)"],
];

function category(birth, sex) {
  if (!ISO.test(birth || "")) return "";
  const age = new Date().getFullYear() - +birth.slice(0, 4); // FIDAL: conta l'anno, non il compleanno
  const s = /^f/i.test(sex || "") ? "SF" : "SM";
  if (age < 35) return age >= 23 ? s : "";
  return s + Math.floor(age / 5) * 5;
}

export async function athleteApi(env) {
  const [D, A, job] = await Promise.all([env.KV.get("sport_docs", "json"), env.KV.get("athlete", "json"), env.KV.get("my_job", "json")]);
  const today = romeISO();
  const order = ["cert", "club", "gym", "pool"];
  const keys = order.concat(Object.keys(D || {}).filter((k) => !order.includes(k)));
  const docs = keys.filter((k) => (D || {})[k] || order.includes(k)).map((k) => {
    const x = (D || {})[k] || {};
    const left = x.to ? days(today, x.to) : null;
    return { k, name: x.name || "", what: x.what || "", card: x.card || "", code: x.code || "", from: x.from || "", to: x.to || "", hasDoc: !!x.doc, left,
      state: left == null ? "da inserire" : left < 0 ? "scaduto" : x.from && today < x.from ? "parte il " + x.from.split("-").reverse().join("/") : left <= 30 ? "scade tra " + left + " giorni" : "valido" };
  });
  const a = { ...(A || {}) };
  if (!a.birth && job && job.birth) a.birth = job.birth;
  const club = (D || {}).club || {};
  if (!a.club && club.name) a.club = club.name;
  if (!a.clubCode && club.code) a.clubCode = club.code;
  if (!a.fidal && club.card) a.fidal = club.card;
  if (!a.category) a.category = category(a.birth, a.sex || "M");
  const fields = ATHLETE_FIELDS.map(([k, label]) => ({ k, label, v: a[k] || "" }));
  const cert = docs.find((d) => d.k === "cert");
  return { at: Date.now(), docs, fields, ready: { cert: cert && cert.state, missing: fields.filter((f) => ["name", "birth", "club", "clubCode", "fidal"].includes(f.k) && !f.v).map((f) => f.label) } };
}

export async function athleteEdit(env, b) {
  const A = (await env.KV.get("athlete", "json")) || {};
  for (const [k] of ATHLETE_FIELDS) if (typeof b[k] === "string") A[k] = b[k].trim().slice(0, 200);
  await env.KV.put("athlete", JSON.stringify(A));
  return { ok: true, msg: "Dati per le iscrizioni salvati" };
}
