import { benefitsData } from "./benefits.js";
// 💶 Stipendio, contratto e carriera in AOUI (solo per Cri, mai nell'app dei miei).
// - Netto stimato dal tabellare (IRPEF 2026, contributi del dipendente pubblico, cuneo fiscale, addizionali Veneto/Verona).
// - Quanto può crescere restando OTS magazziniere (differenziali economici) e con i passaggi di area.
// - Il contratto CCNL Comparto Sanità: a che punto è, quanto cambia il netto, benefit; notizie molto filtrate.
// Le cifre vere della busta paga (quando arriva) stanno solo in D1 ("salary_cfg"), mai nel codice.

const romeISO = (d = new Date()) => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(d);
const r0 = (v) => Math.round(v);

// valori di partenza (pubblici: tabelle CCNL); sovrascrivibili da D1 "salary_cfg"
export const SAL_DEFAULT = {
  tab: 21545.34,          // tabellare annuo area operatori (12 mensilità), CCNL 2022-2024 dal 1/1/2024
  tabNew: 22896.54,       // ipotesi CCNL 2025-2027, dal 1/1/2027 (quando sarà firmato in via definitiva)
  extraYear: 0,           // altre voci fisse annue lorde (indennità, DEP già maturati…)
  premio: 600,            // premio di produttività / risultato annuo lordo (stima, dipende dal fondo aziendale)
  tfrCut: 2,              // riduzione del lordo per chi è in regime TFR (assunti dal 2001): 2,5% sull'80% dello stipendio
  contrib: 9.15,          // % contributi a carico del dipendente (pensione 8,80% + fondo credito 0,35%)
  addReg: 1.23,           // addizionale regionale Veneto %
  addCom: 0.8,            // addizionale comunale Verona % (stima)
  calib: 1,               // correzione dopo la prima busta paga vera (netto vero / netto stimato)
  depValue: 800,          // un differenziale economico di professionalità, area operatori (€/anno lordi, circa)
  depMax: 6,
  depEvery: 3,            // anni tra un differenziale e l'altro (di solito servono 3 anni nel precedente)
};

/** Netto annuo da lordo annuo (lavoro dipendente, 2026). Restituisce anche il dettaglio. */
export function netFromGross(g, c = SAL_DEFAULT) {
  const contrib = g * c.contrib / 100;
  const cut = Math.max(0, g - (c.premio || 0)) * (c.tfrCut || 0) / 100;
  const R = g - contrib - cut;
  const irpefL = Math.min(R, 28000) * 0.23 + Math.max(0, Math.min(R, 50000) - 28000) * 0.33 + Math.max(0, R - 50000) * 0.43;
  let detr = R <= 15000 ? 1955 : R <= 28000 ? 1910 + 1190 * (28000 - R) / 13000 : R <= 50000 ? 1910 * (50000 - R) / 22000 : 0;
  if (R > 25000 && R <= 35000) detr += 65;
  // cuneo fiscale 2025+: sotto 20.000 € un bonus esente, tra 20.000 e 40.000 € una detrazione in più
  const bonus = R <= 8500 ? R * 0.071 : R <= 15000 ? R * 0.053 : R <= 20000 ? R * 0.048 : 0;
  const detrCuneo = R > 20000 && R <= 32000 ? 1000 : R > 32000 && R <= 40000 ? 1000 * (40000 - R) / 8000 : 0;
  const irpef = Math.max(0, irpefL - detr - detrCuneo);
  const add = R * (c.addReg + c.addCom) / 100;
  const net = (g - contrib - cut - irpef - add + bonus) * (c.calib || 1);
  return { gross: r0(g), contrib: r0(contrib), cut: r0(cut), irpef: r0(irpef), add: r0(add), bonus: r0(bonus), net: r0(net), month: r0(net / 13), taxRate: Math.round(((g - net) / g) * 1000) / 10 };
}

/** Netto in più al mese per un aumento lordo annuo, partendo da un lordo annuo. */
const deltaMonth = (g, plus, c) => r0((netFromGross(g + plus, c).net - netFromGross(g, c).net) / 13);

// rami di carriera nel comparto sanità (CCNL 2022-2024 / ipotesi 2025-2027). Requisiti generali: ogni azienda
// li precisa nel suo regolamento e nei bandi. "need": cosa serve; "ok": se il profilo di Cri ci arriva.
// Strade di carriera nel comparto sanità. Testi generici: i dati di Cri ({edu}, {exp}, {skills}) arrivano da D1 "me".
// can: "diploma" = si può fare con il diploma che ha · "laurea" = serve la laurea. detail: blocchi per la lettura in grande.
const PATHS = [
  { id: "dep", icon: "🪜", can: "diploma", title: "Restare nel tuo ruolo e salire di differenziale", area: "Area degli operatori (dove parti)", state: "Dopo i primi anni", col: "ok",
    how: "Resti nel tuo ruolo e ogni qualche anno prendi un aumento stabile (differenziale economico).",
    need: "Essere a tempo indeterminato, valutazioni positive, anni nel differenziale precedente.",
    detail: [["Cosa fai", "Lo stesso lavoro di magazziniere: ricevimento merci, scorte, consegne ai reparti, inventari."],
      ["Come si sale", "Differenziali economici di professionalità (DEP): una selezione interna periodica che guarda valutazioni, esperienza in azienda e formazione. Di solito ne prendi uno ogni circa 3 anni; restano per sempre in busta paga."],
      ["Quando", "Dopo il periodo di prova e i primi anni in azienda (lo fissa il contratto integrativo AOUI)."],
      ["Perché fa per te", "È la strada sicura: nessun concorso, lo stipendio cresce comunque. Si può fare insieme a tutte le altre."]] },
  { id: "funzione", icon: "🧑‍🔧", can: "diploma", title: "Incarico di funzione in magazzino (referente, capo squadra, inventari)", area: "Area degli operatori", state: "Con un avviso interno", col: "ok",
    how: "L'azienda ti affida un compito di organizzazione e ti dà un'indennità in più finché dura l'incarico.",
    need: "Un avviso interno dell'AOUI; contano esperienza e capacità di organizzare ({exp}).",
    detail: [["Cosa fai", "Organizzi il lavoro di un gruppo o di un settore del magazzino: turni della squadra, inventari, scorte minime, rapporti con i reparti e con l'ufficio acquisti."],
      ["Come si ottiene", "Incarico di funzione: l'azienda pubblica un avviso interno, valuta curriculum e colloquio. Dura qualche anno ed è rinnovabile. Paga un'indennità annua che si aggiunge allo stipendio."],
      ["Quando", "Dopo il periodo di prova, quando esce un avviso (te lo segnalo in rosso dall'albo AOUI)."],
      ["Perché fa per te", "Qui conta tantissimo quello che hai già fatto ({exp}). Competenze utili: {skills}."]] },
  { id: "rifiuti", icon: "♻️", can: "diploma", title: "Referente rifiuti e logistica (formulari, RENTRI, ritiri)", area: "Area degli operatori o degli assistenti", state: "Con un avviso interno", col: "ok",
    how: "Un ospedale produce tanti rifiuti speciali e sanitari: serve chi segue formulari, registri, ritiri e depositi.",
    need: "Esperienza con formulari e registri dei rifiuti; meglio con un corso RENTRI o sulla gestione rifiuti.",
    detail: [["Cosa fai", "Segui i rifiuti dell'ospedale: formulari (FIR), registro elettronico RENTRI, ritiri con le ditte, depositi temporanei, controllo dei contenitori nei reparti."],
      ["Come si ottiene", "Di solito come incarico di funzione (in magazzino o nell'ufficio ambiente / servizio tecnico) oppure come assistente tecnico."],
      ["Perché può fare per te", "Chi ha già esperienza con formulari e registri dei rifiuti parte avvantaggiato: in un magazzino d'ospedale sono in pochi ad averla. Le tue competenze: {skills}."],
      ["Cosa ti aiuta", "Un corso RENTRI / gestione rifiuti e, se ti piace il tema, il corso ADR per le merci pericolose."]] },
  { id: "asstec", icon: "🔧", can: "diploma", title: "Assistente tecnico – perito meccanico", area: "Area degli assistenti (un gradino sopra)", state: "Concorso: subito · interno: dopo qualche anno", col: "ok",
    how: "Lavoro tecnico di media complessità: manutenzioni, impianti, logistica, apparecchiature.",
    need: "Diploma di perito ({edu}). Per la selezione interna, anche alcuni anni nell'area degli operatori (di solito 5: lo dice il regolamento AOUI).",
    detail: [["Cosa fai", "Nel servizio tecnico o nella logistica: segui manutenzioni e ditte esterne, ricambi, impianti, controlli; nell'ingegneria clinica le apparecchiature. Più ufficio e organizzazione, meno fatica."],
      ["Due strade", "1) Concorso pubblico da assistente tecnico (perito meccanico/industriale): lo puoi fare subito, in AOUI o in un'altra azienda sanitaria (AULSS 9 Scaligera, Azienda Zero del Veneto, altre). 2) Progressione tra le aree: selezione interna riservata ai dipendenti, con il titolo di studio e gli anni nell'area degli operatori."],
      ["Quanto cambia", "Stipendio dell'area degli assistenti: circa 1.500 € lordi l'anno in più di tabellare, più differenziali più alti."],
      ["Perché può fare per te", "Il titolo richiesto è un diploma tecnico da perito: il tuo è {eduRaw}. Conta anche quello che sai già fare: {skills}."],
      ["Attenzione", "Per le selezioni interne di solito contano gli anni nel pubblico, non quelli nel privato; nei concorsi invece l'esperienza fatta prima conta nel curriculum."]] },
  { id: "assamm", icon: "🧾", can: "diploma", title: "Assistente amministrativo – acquisti, logistica, magazzino economale", area: "Area degli assistenti (un gradino sopra)", state: "Concorso: subito · interno: dopo qualche anno", col: "ok",
    how: "Lavoro d'ufficio negli acquisti (provveditorato), nella logistica o nella gestione del magazzino con il gestionale.",
    need: "Un diploma di scuola superiore qualsiasi ({edu}). Per la selezione interna, anche alcuni anni nell'area degli operatori.",
    detail: [["Cosa fai", "Ordini, richieste di offerta, rapporti con i fornitori, controllo consegne e fatture, anagrafiche articoli e scorte nel gestionale, statistiche dei consumi."],
      ["Due strade", "Come per l'assistente tecnico: concorso pubblico (subito) oppure progressione interna dopo qualche anno."],
      ["Perché può fare per te", "Conta quello che sai già fare: {skills}."],
      ["Cosa ti aiuta", "Conoscere bene Excel e il gestionale dell'ospedale; un corso sul codice degli appalti pubblici (acquisti nella pubblica amministrazione) fa la differenza."]] },
  { id: "funzass", icon: "📌", can: "diploma", title: "Incarico di funzione da assistente (referente di ufficio o di settore)", area: "Area degli assistenti", state: "Dopo il passaggio ad assistente", col: "ok",
    how: "Dopo essere diventato assistente, puoi avere un incarico di organizzazione con indennità più alta.",
    need: "Essere nell'area degli assistenti e un avviso interno.",
    detail: [["Cosa fai", "Coordini il lavoro di un piccolo ufficio o di un settore (es. magazzino economale, ricevimento merci, ufficio ordini)."],
      ["Quanto vale", "Indennità annua che si aggiunge allo stipendio, più alta di quella dell'area operatori."],
      ["Quando", "Dopo la strada assistente tecnico o amministrativo."]] },
  { id: "fuori", icon: "🚪", can: "diploma", title: "Concorsi in altre aziende e mobilità", area: "Tutte le aree", state: "Concorsi: sempre · mobilità: dopo 5 anni", col: "ok",
    how: "Puoi sempre vincere un concorso in un'altra azienda pubblica; il trasferimento in mobilità invece dopo 5 anni.",
    need: "Il titolo richiesto dal bando ({edu}).",
    detail: [["Cosa vuol dire", "Se esce un concorso da assistente (tecnico o amministrativo) in un'altra azienda sanitaria o ente vicino a Verona, lo puoi fare quando vuoi. Se lo vinci, passi lì con il nuovo ruolo."],
      ["Mobilità", "Lo spostamento nello stesso ruolo verso un altro ente pubblico (senza concorso) è possibile solo dopo 5 anni in AOUI."],
      ["Io ti avviso", "Ti segnalo i concorsi da assistente tecnico e amministrativo delle aziende sanitarie di Verona e dintorni."]] },
  { id: "funzionari", icon: "🎓", can: "laurea", title: "Collaboratore tecnico o amministrativo (funzionario)", area: "Area dei professionisti della salute e dei funzionari", state: "Serve la laurea", col: "warn",
    how: "Ruoli da funzionario: gestione di servizi tecnici, della logistica, degli acquisti.",
    need: "Laurea triennale adatta al profilo (es. ingegneria gestionale, economia, logistica).",
    detail: [["Cosa fai", "Responsabile di procedure di acquisto, programmazione della logistica, gestione di contratti e servizi."],
      ["Requisiti", "Serve la laurea. Le deroghe del contratto che permettevano il passaggio con la sola esperienza scadevano il 31/12/2026: per chi entra dal 2027 non valgono (controllo se il nuovo contratto ne prevede altre)."],
      ["Si può fare lavorando", "Lauree triennali online o serali, ad esempio ingegneria gestionale (L-9) o economia (L-18); con un diploma tecnico ({eduRaw}) parti avvantaggiato in ingegneria."],
      ["Quando", "Lungo periodo: dopo la laurea, con concorso o progressione interna."]] },
  { id: "eq", icon: "🏅", can: "laurea", title: "Coordinamento ed elevata qualificazione (responsabile di settore)", area: "Area di elevata qualificazione", state: "Lungo periodo", col: "bad",
    how: "Incarichi di alta responsabilità su un settore (es. logistica o magazzini aziendali).",
    need: "Laurea magistrale e diversi anni nell'area dei funzionari.",
    detail: [["Cosa fai", "Dirigi un intero settore (es. tutta la logistica dell'ospedale)."],
      ["Requisiti", "Laurea magistrale ed esperienza nell'area dei funzionari."],
      ["Quando", "Molto lungo periodo."]] },
];

function fill(t, me) {
  const sk = me && Array.isArray(me.skills) && me.skills.length ? me.skills.join(", ") : "gestione magazzino, ordini e fornitori";
  return String(t).replace("{exp}", me && me.experience ? me.experience : "l'esperienza che hai")
    .replace("{edu}", me && me.education ? "ce l'hai: " + me.education.toLowerCase() : "da verificare").replace("{skills}", sk)
    .replace("{eduRaw}", me && me.education ? me.education.toLowerCase() : "il tuo diploma");
}

// tappe del contratto 2025-2027 (pubbliche); lo stato si aggiorna da solo con le notizie
const MILESTONES = [
  { d: "2026-07-29", t: "Ipotesi di contratto firmata all'ARAN con i sindacati" },
  { d: "2026-12-03", t: "Via libera del Consiglio dei ministri (con le indicazioni del MEF)" },
  { d: "", t: "Certificazione della Corte dei conti" },
  { d: "", t: "Firma definitiva all'ARAN → aumenti e arretrati in busta paga" },
];

const KEEP = /(comparto sanit|ccnl sanit|contratto (della |del )?sanit|personale (del )?comparto|ccnl 2025.?2027|rinnovo .{0,30}sanit|aran.{0,40}sanit)/i;
const DROP = /dirigen|medic[oi]\b|veterinar|area sanit[aà]\b(?!.*comparto)|farmacist|scuol|istruzione|funzioni (locali|centrali)|universit|metalmeccan|commercio|privat[ao]|rsa\b|aiop|aris|sanit[aà] privata/i;

async function contractNews(env) {
  const c = await env.KV.get("contract_news", "json");
  if (c && Date.now() - c.at < 3 * 3600_000) return c;
  const qs = ["\"comparto sanità\" contratto 2025-2027", "\"ccnl sanità\" firma definitiva", "Aran comparto sanità contratto", "\"comparto sanità\" aumenti busta paga arretrati"];
  const seen = new Set(), items = [];
  for (const q of qs) {
    try {
      const x = await (await fetch("https://news.google.com/rss/search?q=" + encodeURIComponent(q + " when:60d") + "&hl=it&gl=IT&ceid=IT:it", { cf: { cacheTtl: 1800 } })).text();
      for (const m of x.matchAll(/<item>([\s\S]*?)<\/item>/g)) {
        const g = (t) => ((m[1].match(new RegExp("<" + t + "[^>]*>([\\s\\S]*?)</" + t + ">")) || [])[1] || "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#39;/g, "'").trim();
        let title = g("title"); const src = g("source");
        if (src && title.endsWith(" - " + src)) title = title.slice(0, -(src.length + 3));
        const key = title.toLowerCase().slice(0, 60);
        if (seen.has(key) || !KEEP.test(title) || DROP.test(title)) continue;
        seen.add(key);
        items.push({ title, link: g("link"), source: src, at: Date.parse(g("pubDate")) || 0 });
      }
    } catch (e) { /* prossima */ }
  }
  items.sort((a, b) => b.at - a.at);
  const out = { at: Date.now(), items: items.slice(0, 20) };
  await env.KV.put("contract_news", JSON.stringify(out), { expirationTtl: 86400 });
  return out;
}

/** Stato del contratto dedotto dalle notizie (e corretto a mano da D1 "contract_state" se serve). */
function contractStatus(news, manual) {
  const t = (news.items || []).map((x) => x.title.toLowerCase());
  const has = (re) => t.some((x) => re.test(x));
  let step = 2, text = "Il Governo ha dato il via libera: manca la certificazione della Corte dei conti, poi la firma definitiva all'ARAN.";
  if (has(/corte dei conti.{0,40}(ok|via libera|certifica|positiv)/)) { step = 3; text = "La Corte dei conti ha certificato: manca solo la firma definitiva all'ARAN (di solito pochi giorni)."; }
  if (has(/(firmat[oa]|sottoscritt[oa]).{0,40}(definitiv|all.aran)|definitivamente (firmat|sottoscritt)|(è|e') (stato )?(firmat|sottoscritt).{0,30}ccnl/)) { step = 4; text = "Contratto firmato in via definitiva: aumenti e arretrati arrivano nelle prossime buste paga."; }
  const conv = (news.items || []).find((x) => /convocat|convocazione|firma (fissata|prevista)|(il|giorno) \d{1,2} (gennaio|febbraio|marzo|dicembre)/i.test(x.title) && /firma/i.test(x.title));
  const convocation = step < 4 && conv ? conv.title : "";
  // quello scritto a mano vale finché le notizie non portano un passo avanti
  return manual && (manual.step || 0) >= step ? { ...manual, convocation: manual.convocation || (manual.step < 4 ? convocation : "") } : { step, text, convocation };
}

export async function salaryApi(env) {
  const [cfgDb, job, me, manual] = await Promise.all([env.KV.get("salary_cfg", "json"), env.KV.get("my_job", "json"), env.KV.get("me", "json"), env.KV.get("contract_state", "json")]);
  const c = { ...SAL_DEFAULT, ...(cfgDb || {}) };
  const gYear = (tab) => tab * 13 / 12 + c.extraYear; // 12 mensilità + tredicesima + voci fisse
  const news = await contractNews(env).catch(() => ({ items: [] }));
  const status = contractStatus(news, manual);
  const today = new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(new Date());
  // dal via libera della Corte dei conti (o dal 2027) il netto "di oggi" è quello col contratto nuovo:
  // chi entra dal 1/2/2027 parte già con il tabellare nuovo
  const newActive = status.step >= 3 || today >= "2027-01-01";
  const old = netFromGross(gYear(c.tab) + c.premio, c), oldNoPremio = netFromGross(gYear(c.tab), c);
  const after = netFromGross(gYear(c.tabNew) + c.premio, c), afterNoPremio = netFromGross(gYear(c.tabNew), c);
  const contractPlus = r0((after.net - old.net) / 13);
  const tabNow = newActive ? c.tabNew : c.tab;
  const now = newActive ? after : old, nowNoPremio = newActive ? afterNoPremio : oldNoPremio;

  // 📈 proiezione anno per anno fino alla pensione: restando nell'area degli operatori (DEP ogni ~3 anni),
  // passando ad assistente (ipotesi dopo 5 anni) e da assistente con un incarico di funzione (ipotesi dopo 8 anni).
  // Contratto 2028-2030: risorse già stanziate, cifre non note → stima nella media (come il 2025-27, +5,4% a regime: +1,8% 2028, +3,6% 2029, +5,4% dal 2030).
  // I contratti dopo il 2030 non sono contati (le cifre sarebbero inventate).
  const start = (job && job.start) || "2027-02-01";
  const y0 = +start.slice(0, 4);
  const tabAss = c.tabAss || 24401.79, depAss = c.depAss || 1000, incarico = c.incarico || 2000;
  const est = (y) => (y >= 2030 ? 1.054 : y === 2029 ? 1.036 : y === 2028 ? 1.018 : 1);
  const birthY0 = me && me.birth ? +me.birth.slice(0, 4) : null;
  const lastY = Math.min(y0 + 32, birthY0 ? birthY0 + 67 : y0 + 30);
  const years = [];
  for (let y = y0; y <= lastY; y++) {
    const i = y - y0, k = est(y);
    const nDep = Math.min(c.depMax, Math.floor(i / c.depEvery));
    const stay = netFromGross(gYear(c.tabNew * k) + nDep * c.depValue + c.premio, c);
    const assN = Math.min(c.depMax, Math.max(0, Math.floor((i - 5) / c.depEvery)));
    const ass = i >= 5 ? netFromGross(gYear(tabAss * k) + assN * depAss + c.premio, c) : null; // ipotesi: passaggio dopo 5 anni
    const inc = i >= 8 ? netFromGross(gYear(tabAss * k) + assN * depAss + incarico + c.premio, c) : null; // ipotesi: incarico dopo 8 anni
    years.push({ y, dep: nDep, assDep: i >= 5 ? assN : null, est: k > 1, stayYear: stay.net, stayMonth: stay.month, assYear: ass ? ass.net : null, assMonth: ass ? ass.month : null, incMonth: inc ? inc.month : null });
  }
  // 🔮 contratto 2028-2030 (stima nella media, a regime dal 2030), senza differenziali: quanto in più al mese
  const nx = netFromGross(gYear(c.tabNew * 1.054) + c.premio, c);
  const next = { name: "CCNL 2028-2030 (stima)", from: "a regime dal 2030", month: nx.month, plus: r0(nx.month - after.month), pct: 5.4,
    note: "Stima nella media: come il contratto 2025-27 (+5,4% a regime). I soldi sono già stanziati dalla legge di bilancio 2026, le cifre vere non sono ancora uscite: le aggiorno appena escono." };
  const top = (k) => years.reduce((m, x) => (x[k] != null && (!m || x[k] > m.v) ? { v: x[k], y: x.y } : m), null);
  const birthY = me && me.birth ? +me.birth.slice(0, 4) : null;
  return {
    at: Date.now(), cfg: c, fromPayslip: !!(cfgDb && cfgDb.fromPayslip), payslipAt: (cfgDb && cfgDb.payslipAt) || null,
    newActive, next, now: { ...now, monthLordo: r0(tabNow / 12), year: r0(gYear(tabNow)) }, nowNoPremio, after: { ...after, monthLordo: r0(c.tabNew / 12) }, old: { ...old, monthLordo: r0(c.tab / 12) },
    contract: {
      name: "CCNL Comparto Sanità 2025-2027", status, milestones: MILESTONES.map((m, i) => ({ ...m, done: i < status.step })),
      plusMonthNet: contractPlus, plusYearGross: r0((c.tabNew - c.tab) * 13 / 12),
      from: "1° gennaio 2027", arrears: "Gli arretrati 2025-2026 riguardano chi era già in servizio: tu entri il 1° febbraio 2027, quindi per te conta l'aumento del 2027.",
      benefits: [
        "Aumenti del tabellare per tutte le aree (circa +5,36% sul triennio)",
        "Premi e produttività: dipendono dal fondo e dal contratto integrativo dell'AOUI (si decide in azienda con la RSU)",
        "Buoni pasto, welfare, mensa e parcheggi: li decide l'azienda; li seguo dall'albo AOUI",
        "Nuove regole sull'intelligenza artificiale e tutele per chi subisce aggressioni sul lavoro",
      ],
      news: news.items.slice(0, 12),
    },
    growth: { years, top: { stay: top("stayMonth"), ass: top("assMonth"), inc: top("incMonth") }, incarico, depAss,
      note: "Stima a soldi di oggi: dentro ci sono i differenziali (DEP) e una stima nella media del contratto 2028-2030 (+5,4% a regime dal 2030, cifre non ancora uscite); non ci sono i contratti dopo il 2030, notti, festivi e straordinari. Nel pubblico non esistono scatti di anzianità automatici: si sale con i differenziali, i passaggi d'area e gli incarichi.",
      depValue: c.depValue, depEvery: c.depEvery, depMax: c.depMax, depMonthNet: deltaMonth(gYear(c.tabNew) + c.premio, c.depValue, c), assMonthNet: deltaMonth(gYear(c.tabNew) + c.premio, tabAss * 13 / 12 - c.tabNew * 13 / 12, c) },
    benefits: await benefitsData(env).catch(() => null),
    paths: PATHS.map((x) => ({ ...x, need: fill(x.need, me), how: fill(x.how, me), detail: (x.detail || []).map(([t, v]) => [t, fill(v, me)]) })), age: birthY ? new Date().getFullYear() - birthY : null,
    profile: me ? { role: [job && job.role, job && job.area ? job.area.split("·")[0].trim() : ""].filter(Boolean).join(", "), education: me.education || "", titles: me.titles || [], experience: me.experience || "", skills: me.skills || [] } : null,
    notes: [
      "Netto stimato con IRPEF 23% fino a 28.000 € (non cambia nel 2027), la riduzione del 2% per chi è in regime TFR, detrazioni da lavoro dipendente, cuneo fiscale e addizionali Veneto e Verona. Non contano detrazioni per familiari, notti, festivi, straordinari.",
      "Il primo anno lavori 11 mesi: la tredicesima 2027 sarà in proporzione. Le addizionali Veneto e Verona di solito si pagano dall'anno dopo: nei primi mesi il netto può essere un po' più alto.",
      "Con la prima busta paga vera correggo il calcolo e diventa preciso.",
      "I requisiti dei passaggi di area li fissa ogni azienda nel suo regolamento: quando l'AOUI pubblica un avviso interno ti avviso subito.",
    ],
  };
}

/** Telegram: quando cambia lo stato del contratto (certificazione, firma definitiva, convocazione per la firma). */
export async function contractTick(env, send) {
  const p = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  if (p.getMinutes() >= 10 || p.getHours() < 8 || p.getHours() > 21 || p.getHours() % 3) return;
  const news = await contractNews(env).catch(() => null);
  if (!news) return;
  const st = contractStatus(news, await env.KV.get("contract_state", "json"));
  const last = (await env.KV.get("contract_last", "json")) || { step: 2, convocation: "" };
  if (st.step === last.step && st.convocation === last.convocation) return;
  await env.KV.put("contract_last", JSON.stringify({ step: st.step, convocation: st.convocation, at: Date.now() }));
  const S = await salaryApi(env).catch(() => null);
  const plus = S ? S.contract.plusMonthNet : null;
  if (st.step > last.step) await send(env, `📑 <b>Il tuo contratto (CCNL Comparto Sanità 2025-2027)</b>\n${st.text}${plus ? `\n💶 Per te: circa <b>+${plus} € netti al mese</b> dal 2027.` : ""}\n\nDettagli: TV o PC → Lavoro AOUI → Notizie sul mio contratto.`);
  else if (st.convocation && st.convocation !== last.convocation) await send(env, `📅 <b>Contratto sanità: c'è una data per la firma</b>\n${st.convocation}${plus ? `\nSe firmano, il tuo netto sale di circa <b>${plus} € al mese</b>.` : ""}`);
}

/** Dal PC (o da me dopo la busta paga): correggere i valori del calcolo. */
export async function salaryEdit(env, b) {
  const cur = (await env.KV.get("salary_cfg", "json")) || {};
  for (const k of Object.keys(SAL_DEFAULT)) {
    if (b[k] === undefined || b[k] === "") continue;
    const v = parseFloat(String(b[k]).replace(",", "."));
    if (isFinite(v) && v >= 0 && v < 1e6) cur[k] = v;
  }
  if (b.reset) { await env.KV.delete("salary_cfg"); return { ok: true, msg: "Rimessi i valori di partenza" }; }
  await env.KV.put("salary_cfg", JSON.stringify(cur));
  return { ok: true, msg: "Calcolo aggiornato" };
}
