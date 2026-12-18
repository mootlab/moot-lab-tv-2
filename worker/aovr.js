// Albo pretorio dell'AOUI di Verona (docs.aovr.veneto.it/pubblicazione.xml): delibere e determine in pubblicazione.
// Tengo quelle che possono interessare a un operatore tecnico magazziniere: magazzino e logistica, personale tecnico,
// concorsi e mobilità, pensionamenti, contratto e soldi, Borgo Trento. Alle 14 e alle 20 avviso su Telegram delle nuove.

import { romeParts } from "./city.js";

const URL_XML = "https://docs.aovr.veneto.it/pubblicazione.xml";
const BASE = "https://docs.aovr.veneto.it/";

const RULES = [
  // livello 1: ci riguarda direttamente (profilo di Cri: OTS magazziniere, area degli operatori, ruolo tecnico)
  { tag: "🪪 Il mio profilo (OTS)", lv: 1, w: 8, re: /operator[ei] tecnic[oi] specializzat|\bo\.?t\.?s\.?\b|area degli operatori|magazzinier|scorriment[oi].{0,80}(operator[ei] tecnic|magazzinier|\bo\.?t\.?s\.?\b)|magazzino farmac/i },
  { tag: "🔀 Mobilità e progressioni", lv: 1, w: 6, re: /progression[ei].{0,80}(area|operator|assistent)|passaggi[oi]? .{0,40}area degli assistenti|differenziali? economic.{0,60}operator|mobilit[aà] (intern|interaziendal|compartimental|volontari)/i },
  { tag: "📦 Magazzino e logistica", lv: 1, w: 6, re: /magazzin|logistica (di|del|interna|ospedaliera|sanitaria|dei)|servizio di logistica|economato|movimentazione merci|scaffal|automazione (del )?magazzin|stoccaggio|deposito (centrale|farmac)|gestionale (di )?magazzin|software .*(magazzin|logistic)/i },
  { tag: "👷 Operatori tecnici", lv: 1, w: 6, re: /operator[ei] tecnic[oi](?! .*socio)|magazzinier|autist[ai]|collaborator[ei] tecnic|ruolo tecnico|personale tecnico/i },
  // livello 2: utile da dipendente
  // solo il NOSTRO contratto (comparto, personale dipendente): "CCNL dell'area sanità" è quello dei dirigenti medici → no
  { tag: "💶 Contratto e soldi", lv: 2, w: 4, re: /ccnl (del |del personale del )?comparto|comparto sanit|contratt[oi] (collettivo|integrativ).{0,60}(comparto|personale|dipendent)|contrattazione integrativa|fondi? contrattual.{0,40}comparto|fondo .{0,40}(premialit|produttivit|condizioni di lavoro)|produttivit[aà] .{0,40}(personale|comparto|dipendent)|premi[oa]? .{0,40}(personale|dipendent|comparto)|differenziali? economic|arretrat.{0,40}(personale|comparto)|indennit[aà] .{0,40}(personale del comparto|dipendent)|aumenti? (retributiv|salarial)|\brsu\b|sciopero/i },
  { tag: "🎁 Welfare e servizi", lv: 2, w: 4, re: /welfare|benefit|buoni pasto|mensa (aziendale|dipendenti|del personale)|servizio di ristorazione (per il|del) personale|asilo nido aziendale|parcheggi? (per il|del|dei|riservat\w* al) (personale|dipendenti)|convenzion\w* .{0,40}(per il personale|per i dipendenti|a favore de[il] (personale|dipendenti))|agevolazion\w* .{0,40}(dipendent|personale)|scont[oi] .{0,40}dipendent|fondo pensione|perseo|previdenza complementare|cral|circolo ricreativo/i },
  { tag: "🏗 Investimenti", lv: 2, w: 3, re: /pnrr|nuov[oa] (ospedale|padiglione|polo)|ristrutturazione|investiment|piano triennale (dei lavori|degli acquisti)|ammodernamento/i },
  { tag: "🎓 Formazione", lv: 2, w: 3, re: /formazione (del personale|obbligatori|aziendal)|piano (annuale )?(della )?formazione|corso (di|per) (aggiornamento|formazione)|sicurezza sul lavoro|d\.?lgs\.? 81|carrellist|patentino/i },
  { tag: "📈 Concorsi tecnici", lv: 2, w: 3, re: /(concors|avviso|mobilit[aà]|graduatori|assunzion|stabilizzazion|progressione).{0,80}(tecnic|operator[ei] tecnic|magazzin|amministrativ|comparto)/i },
  { tag: "🏥 Borgo Trento", lv: 3, w: 1, re: /borgo trento|ospedale civile maggiore|polo chirurgico confortini|piazzale stefani/i },
];
// acquisti di beni e servizi sanitari (gare, forniture, noleggi): non sono lavoro di magazzino, a meno che parlino proprio di magazzino/logistica
const PROCURE = /fornitur|procedura (aperta|negoziata)|gara (centralizzata|regionale)|aggiudicazion|accordo quadro|noleggio|appalto|presa d.atto .*gara|affidamento del servizio/i;
const WH = /magazzin|logistica (di|del|interna|ospedaliera|sanitaria|dei)|servizio di logistica|economato|stoccaggio|movimentazione merci|automazione/i;
// atti che parlano di medici, dirigenti, ricerca: mai per il profilo OTS
const DOCS = /dirigent[ei]|medic[oi]|incarico professionale|alta specializzazione|struttura (complessa|semplice)|direttore (della |di )?u\.?o\.?[cs]|comitato etico|sperimentazion|studio clinico|ricerca|universit|specializzand|borsa di studio|professore|docen/i;
// cose che non ci riguardano: pensionamenti singoli, OSS, infermieri, medici
const SKIP = /libera professione|intramoenia|struttura sanitaria privata|resa di prestazioni sanitarie|area sanit[aà]\b|convenzion\w* .{0,60}prestazioni|collocamento a riposo|quiescenza|pensionament|cessazion[ei] dal servizio|dimissioni volontarie|risoluzione del rapporto|o\.?s\.?s\.?\b|operator[ei] socio[- ]sanitari|infermier|dirigent[ei] medic|medico|specializzand|ostetric|tecnic[oi] (di radiologia|sanitari|della prevenzione|di laboratorio)|fisioterapist|universit[aà] .*professor/i;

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
    let lv = 9;
    for (const r of RULES) if (r.re.test(text)) { score += r.w; tags.push(r.tag); lv = Math.min(lv, r.lv); }
    if (/provveditorato|logistica|economato|acquisti/i.test(it.office) && /magazzin|scaffal|stoccaggio/i.test(it.title)) { score += 2; lv = Math.min(lv, 1); }
    // il mio profilo per davvero: parole esplicite sul profilo OTS / magazziniere / area operatori
    const strong = /operator[ei] tecnic[oi] specializzat|\bo\.?t\.?s\.?\b|magazzinier|area degli operatori/i.test(it.title);
    // gare e forniture senza parole di magazzino: fuori; atti su medici, dirigenti e ricerca: fuori (se non nominano il mio profilo)
    if (PROCURE.test(it.title) && !WH.test(it.title) && !strong && !/mensa|ristorazione .{0,30}personale|buoni pasto|parcheggi .{0,30}(personale|dipendent)|asilo nido/i.test(it.title)) score = 0;
    if (DOCS.test(it.title) && !strong) score = 0;
    // OSS e ruolo socio-sanitario: stessa area degli operatori ma non è il mio profilo (tecnico)
    if (/socio ?-?sanitar|\bo\.?s\.?s\.?\b/i.test(it.title) && !/tecnic|magazzin/i.test(it.title)) score = 0;
    // escludo le cose chiaramente mediche (professori, convenzioni con altri enti) se non toccano il personale tecnico
    if (/inserimento in attivit[aà] assistenziale|convenzion[ei] .*(universit|irccs|ulss)/i.test(it.title) && lv > 1) score = 0;
    if (SKIP.test(it.title) && !strong) score = 0;
    if (lv === 3 && score < 4) score = 0; // solo "Borgo Trento" non basta
    // 🎯 occasioni di carriera per me: selezioni interne, progressioni, differenziali, incarichi di funzione,
    // concorsi da assistente tecnico/amministrativo (non medici, non dirigenti, non OSS)
    const careerRe = /progression[ei] (vertical|tra (le )?aree|economic)|selezion[ei] intern|avvis[oi] intern|procedur[ae] (comparativ|selettiv)[ae]? (intern|riservat)|riservat[oa] al personale|differenziali? economic|incarich?[io] di funzione|passaggio all.?area|area degli assistenti|assistent[ei] (tecnic|amministrativ)|(concors|avviso).{0,60}(operator[ei] tecnic|magazzinier|assistent[ei] tecnic|collaborator[ei] (tecnic|amministrativ))/i;
    it.career = careerRe.test(it.title) && !DOCS.test(it.title) && !/socio ?-?sanitar|\bo\.?s\.?s\.?\b|infermier|ostetric|fisioterap|tecnic[oi] sanitar|dirigent/i.test(it.title);
    if (it.career) { score = Math.max(score, 10); lv = 1; if (!tags.includes("🎯 Puoi partecipare")) tags.unshift("🎯 Puoi partecipare"); }
    it.score = score;
    it.lv = score ? lv : 9;
    it.level = it.lv === 1 ? "Ci riguarda direttamente" : it.lv === 2 ? "Utile come dipendente" : "";
    it.tags = tags;
    out.push(it);
  }
  return out;
}

// 🪪 Il mio lavoro: profilo, inizio, contratto (dati solo nel KV "my_job", mai nel codice) + conto alla rovescia
export async function jobCard(env) {
  const j = await env.KV.get("my_job", "json").catch(() => null);
  if (!j) return null;
  const today = new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10);
  const d = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 864e5);
  const out = { ...j };
  if (j.start) out.startIn = d(today, j.start);
  if (j.start && j.stayYears) { const e = new Date(j.start); e.setFullYear(e.getFullYear() + j.stayYears); out.stayUntil = e.toISOString().slice(0, 10); }
  if (j.gradUntil) out.gradIn = d(today, j.gradUntil);
  // ⏱ periodo di prova (date in D1 "my_job".probation; la regola è quella del contratto nazionale)
  const P = j.probation;
  if (P && P.from && P.to) {
    const fixed = new Date(Date.parse(P.to) + 864e5).toISOString().slice(0, 10);
    const tot = d(P.from, P.to) + 1, left = d(today, P.to) + 1;
    out.probation = { ...P, fixed, total: tot, toStart: d(today, P.from), left: Math.max(0, left), pct: Math.max(0, Math.min(100, Math.round(((tot - left) / tot) * 100))),
      state: today < P.from ? "before" : today <= P.to ? "during" : "done",
      detail: [
        ["Quanto dura", `${P.months || 2} mesi per chi è nell'area degli operatori (${P.rule || "CCNL Comparto Sanità"}). Gli assistenti ne fanno 4, le qualifiche più alte 6.`],
        ["Cosa conta", "Contano i giorni lavorati davvero: malattia, permessi lunghi e altre assenze spostano in avanti la fine. In caso di malattia grave la prova si può prolungare fino a 6 mesi."],
        ["Come finisce", "Alla fine della prova sei confermato in automatico, senza firmare niente: sei a tempo indeterminato e l'anzianità conta dal primo giorno. Durante la prova, l'ospedale o tu potete chiudere il rapporto senza preavviso."],
        ["Per il mutuo", "Il contratto è a tempo indeterminato già dal primo giorno; molte banche però chiedono che la prova sia superata. Dal giorno della conferma sei a posto; prima, chiedi in banca se basta il contratto firmato."],
        ["Dopo", out.stayUntil ? `Resta solo il vincolo per la mobilità verso altri enti pubblici fino al ${out.stayUntil.slice(8, 10)}/${out.stayUntil.slice(5, 7)}/${out.stayUntil.slice(0, 4)}. Licenziarti o vincere un concorso altrove puoi sempre.` : "Licenziarti o vincere un concorso altrove puoi sempre."],
      ] };
  }
  return out;
}

export async function alboApi(env, force) {
  const c = await env.KV.get("aovr", "json");
  const job = await jobCard(env);
  if (c && !force && Date.now() - c.at < 2 * 3600000) return { ...c, job };
  const r = await fetch(URL_XML, { headers: { "user-agent": "Mozilla/5.0 MootLab" } }).catch(() => null);
  if (!r || !r.ok) return c || { at: Date.now(), items: [], all: 0, err: "albo non raggiungibile" };
  const all = parseAlbo(await r.text());
  const items = all.filter((x) => x.score >= 3 && x.lv <= 2).sort((a, b) => (b.career ? 1 : 0) - (a.career ? 1 : 0) || a.lv - b.lv || b.score - a.score || (+b.n || 0) - (+a.n || 0));
  const out = { at: Date.now(), all: all.length, items, mine: items.filter((x) => x.lv === 1).length, career: items.filter((x) => x.career).length, latest: all.slice(-40).reverse().map(({ id, kind, n, date, title, office, pdf }) => ({ id, kind, n, date, title, office, pdf })) };
  await env.KV.put("aovr", JSON.stringify(out));
  return { ...out, job };
}

/** 🎯 Ogni ora (8-21): se compare un'occasione di carriera (selezione interna, progressione, concorso da assistente…)
 * lo dico SUBITO su Telegram, ben visibile, senza aspettare il giro delle 14 e delle 20. */
async function careerTick(env, send) {
  const p = romeParts();
  if (p.mm >= 10 || p.hh < 8 || p.hh > 21 || p.hh === 14 || p.hh === 20) return;
  const flag = `aovr_career_${p.iso}_${p.hh}`;
  if (await env.KV.get(flag)) return;
  await env.KV.put(flag, "1", { expirationTtl: 86400 });
  const d = await alboApi(env, true);
  await careerSend(env, send, d);
}

/** Quale delle "Strade in ospedale" c'entra con l'atto (per capire subito di cosa si tratta). */
function strada(t) {
  const x = String(t || "").toLowerCase();
  if (/assistent[ei] tecnic/.test(x)) return "🔧 Strada: <b>Assistente tecnico</b> (area degli assistenti, ✅ basta il diploma di perito).";
  if (/assistent[ei] amministrativ/.test(x)) return "🧾 Strada: <b>Assistente amministrativo</b> (area degli assistenti, ✅ basta il diploma).";
  if (/incaric\w* di funzion/.test(x)) return "📌 Strada: <b>Incarico di funzione</b> (indennità in più finché dura l'incarico).";
  if (/differenzial/.test(x)) return "🪜 Strada: <b>Differenziale economico (DEP)</b>: aumento stabile restando nel tuo ruolo.";
  if (/progression\w* (vertical|tra (le )?aree)|passaggio all.?area/.test(x)) return "⬆️ Strada: <b>Passaggio di area</b> (selezione interna riservata ai dipendenti).";
  if (/collaborator/.test(x)) return "🎓 Strada: <b>Collaboratore / funzionario</b> (di solito serve la laurea: controlla i requisiti).";
  return "";
}

async function careerSend(env, send, d) {
  const seen = new Set((await env.KV.get("aovr_career_seen", "json")) || []);
  const first = seen.size === 0 && !(await env.KV.get("aovr_career_init"));
  const fresh = d.items.filter((x) => x.career && !seen.has(x.id));
  for (const x of d.items) if (x.career) seen.add(x.id);
  await env.KV.put("aovr_career_seen", JSON.stringify([...seen].slice(-300)));
  if (first) { await env.KV.put("aovr_career_init", "1"); return; } // al primo giro non mando gli atti vecchi
  if (!fresh.length) return;
  const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
  for (const x of fresh.slice(0, 5)) {
    await send(env, `🔴🔴 <b>OCCASIONE DI CARRIERA IN AOUI</b> 🔴🔴
🎯 <b><u>PUOI PARTECIPARE ANCHE TU</u></b> (controlla requisiti e scadenza)

<b>${h(x.kind.replace(/e$/, "a"))} n. ${h(x.n)}</b> del ${h(x.date)}
<b>${h(x.title).slice(0, 300)}</b>${x.pdf ? `

📄 <a href="${h(x.pdf)}">Apri il bando / l'atto</a>` : ""}

${strada(x.title)}
Sulla TV e sul PC lo trovi in alto in rosso in Lavoro AOUI.
💬 Scrivimi in chat (anche con il PDF) e lo valutiamo insieme: soldi in più, orario, requisiti, se conviene.`);
  }
}

/** Dal cron: alle 14 e alle 20 controllo l'albo e mando su Telegram le novità che ci riguardano. */
export async function alboTick(env, send) {
  await careerTick(env, send).catch(() => {});
  const p = romeParts();
  if (!((p.hh === 14 || p.hh === 20) && p.mm < 10)) return;
  const flag = `aovr_run_${p.iso}_${p.hh}`;
  if (await env.KV.get(flag)) return;
  await env.KV.put(flag, "1", { expirationTtl: 86400 });
  const d = await alboApi(env, true);
  await careerSend(env, send, d).catch(() => {});
  const seen = new Set((await env.KV.get("aovr_seen", "json")) || []);
  const first = seen.size === 0;
  // su Telegram solo quello che riguarda davvero il mio profilo, il magazzino o il contratto/welfare del comparto
  const fresh = d.items.filter((x) => !seen.has(x.id) && !x.career && (x.lv === 1 || x.tags.some((t) => /Contratto|Welfare/.test(t))));
  for (const x of d.items) seen.add(x.id);
  await env.KV.put("aovr_seen", JSON.stringify([...seen].slice(-800)));
  if (first || !fresh.length) return;
  const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
  const lines = fresh.slice(0, 10).map((x) => `${x.lv === 1 ? "📦" : "•"} <b>${h(x.kind.replace(/e$/, "a"))} n. ${h(x.n)}</b> del ${h(x.date)} ${x.tags.join(" ")}\n${h(x.title).slice(0, 220)}${x.pdf ? `\n<a href="${h(x.pdf)}">📄 apri il PDF</a>` : ""}`);
  await send(env, `🏥 <b>Albo AOUI Verona: ${fresh.length} ${fresh.length === 1 ? "atto che ci può interessare" : "atti che ci possono interessare"}</b>\n\n${lines.join("\n\n")}${fresh.length > 10 ? `\n\n…e altri ${fresh.length - 10} nel pannello (Lavoro AOUI).` : ""}`);
}
