// Albo pretorio dell'AOUI di Verona (docs.aovr.veneto.it/pubblicazione.xml): delibere e determine in pubblicazione.
// Tengo quelle che possono interessare a un operatore tecnico magazziniere: magazzino e logistica, personale tecnico,
// concorsi e mobilità, pensionamenti, contratto e soldi, Borgo Trento. Alle 14 e alle 20 avviso su Telegram delle nuove.

import { romeParts } from "./city.js";

const URL_XML = "https://docs.aovr.veneto.it/pubblicazione.xml";
const BASE = "https://docs.aovr.veneto.it/";

const RULES = [
  { tag: "📦 Magazzino e logistica", w: 5, re: /magazzin|logistic|economato|movimentazione|scaffal|carrell|automazione|trasporti? interni|beni di consumo|approvvigion|stoccaggio|deposito/i },
  { tag: "👷 Operatori tecnici", w: 5, re: /operator[ei] tecnic|o\.?t\.?s\.?\b|magazzinier|autist|collaborator[ei] tecnic|ruolo tecnico|area degli operatori|personale tecnico/i },
  { tag: "📈 Concorsi e mobilità", w: 3, re: /concors|avviso (pubblico|interno|di mobilit)|mobilit[aà]|graduatori|selezion|assunzion|tempo indeterminato|stabilizzazion|reclutamento|incarich[io] di funzione|progression/i },
  { tag: "🧓 Pensioni e cessazioni", w: 2, re: /collocamento a riposo|quiescenza|pensionament|cessazion|dimission|risoluzione del rapporto/i },
  { tag: "💶 Contratto e soldi", w: 4, re: /ccnl|contratt[oi] (collettivo|integrativ)|contrattazione|comparto sanit|fondi? contrattual|produttivit|premial|differenzial|fasc[ei] (retributiv|economic)|arretrat|indennit|buoni pasto|welfare|sindacal|rsu\b|sciopero|straordinar/i },
  { tag: "🏥 Borgo Trento", w: 1, re: /borgo trento|ospedale civile maggiore|polo chirurgico confortini|piazzale stefani/i },
];

function decode(s) {
  return String(s || "").replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1").replace(/&amp;/g, "&").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#39;|&apos;/g, "'").replace(/\s+/g, " ").trim();
}

export function parseAlbo(xml) {
  const out = [];
  const re = /<atto\s+id="(\d+)"[^>]*>([\s\S]*?)<\/atto>/g;
  let m;
  while ((m = re.exec(xml))) {
    const b = m[2];
    const tag = (n) => decode((b.match(new RegExp(`<${n}>([\\s\\S]*?)</${n}>`)) || [])[1]);
    const att = [...b.matchAll(/<allegato\s+id="([^"]+)"/g)].map((x) => BASE + x[1].replace(/^\/+/, ""));
    const it = { id: m[1], kind: tag("tipologia") || "", n: tag("ndelibera"), date: tag("ddelibera"), title: tag("oggetto"), from: tag("dpubblicazione"), to: tag("d_pubblicazioneal"), office: tag("ufficio"), pdf: att[0] || "" };
    const text = it.title + " " + it.office;
    let score = 0;
    const tags = [];
    for (const r of RULES) if (r.re.test(text)) { score += r.w; tags.push(r.tag); }
    if (/risorse umane|personale/i.test(it.office) && /tecnic|operator|comparto/i.test(it.title)) { score += 2; if (!tags.includes("👷 Operatori tecnici")) tags.push("👷 Operatori tecnici"); }
    if (/provveditorato|logistica|economato|acquisti/i.test(it.office) && /magazzin|logistic|deposit|scaffal|carrell/i.test(it.title)) score += 2;
    // escludo le cose chiaramente mediche (professori, convenzioni con altri enti) se non toccano il personale tecnico
    if (/inserimento in attivit[aà] assistenziale|convenzion[ei] .*(universit|irccs|ulss)/i.test(it.title) && score < 5) score = 0;
    it.score = score;
    it.tags = tags;
    out.push(it);
  }
  return out;
}

export async function alboApi(env, force) {
  const c = await env.KV.get("aovr", "json");
  if (c && !force && Date.now() - c.at < 2 * 3600000) return c;
  const r = await fetch(URL_XML, { headers: { "user-agent": "Mozilla/5.0 MootLab" } }).catch(() => null);
  if (!r || !r.ok) return c || { at: Date.now(), items: [], all: 0, err: "albo non raggiungibile" };
  const all = parseAlbo(await r.text());
  const items = all.filter((x) => x.score >= 2).sort((a, b) => b.score - a.score || (+b.n || 0) - (+a.n || 0));
  const out = { at: Date.now(), all: all.length, items, latest: all.slice(-40).reverse().map(({ id, kind, n, date, title, office, pdf }) => ({ id, kind, n, date, title, office, pdf })) };
  await env.KV.put("aovr", JSON.stringify(out));
  return out;
}

/** Dal cron: alle 14 e alle 20 controllo l'albo e mando su Telegram le novità che ci riguardano. */
export async function alboTick(env, send) {
  const p = romeParts();
  if (!((p.hh === 14 || p.hh === 20) && p.mm < 10)) return;
  const flag = `aovr_run_${p.iso}_${p.hh}`;
  if (await env.KV.get(flag)) return;
  await env.KV.put(flag, "1", { expirationTtl: 86400 });
  const d = await alboApi(env, true);
  const seen = new Set((await env.KV.get("aovr_seen", "json")) || []);
  const first = seen.size === 0;
  const fresh = d.items.filter((x) => !seen.has(x.id));
  for (const x of d.items) seen.add(x.id);
  await env.KV.put("aovr_seen", JSON.stringify([...seen].slice(-800)));
  if (first || !fresh.length) return;
  const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
  const lines = fresh.slice(0, 10).map((x) => `• <b>${h(x.kind.replace(/e$/, "a"))} n. ${h(x.n)}</b> del ${h(x.date)} ${x.tags.join(" ")}\n${h(x.title).slice(0, 220)}${x.pdf ? `\n<a href="${h(x.pdf)}">📄 apri il PDF</a>` : ""}`);
  await send(env, `🏥 <b>Albo AOUI Verona: ${fresh.length} ${fresh.length === 1 ? "atto che ci può interessare" : "atti che ci possono interessare"}</b>\n\n${lines.join("\n\n")}${fresh.length > 10 ? `\n\n…e altri ${fresh.length - 10} nel pannello (Lavoro AOUI).` : ""}`);
}
