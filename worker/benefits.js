// 🎁 Benefit, premi e tutele di chi lavora nella sanità pubblica (comparto), e cosa c'è in AOUI Verona.
// Informazioni pubbliche (contratto nazionale, leggi, notizie): "ok" = sicuro dal contratto/legge,
// "check" = c'è ma le cifre/regole le decide l'azienda (da verificare), "no" = non c'è.
// D1 "benefits_extra" aggiunge o corregge voci (dal guardiano mensile o dalla prima busta paga) e ha la precedenza.
// Gli atti dell'albo AOUI con il tag Welfare finiscono sotto, come "novità dalle delibere".

export const BENEFITS = [
  { id: "mensilita", group: "💶 Soldi", icon: "🗓", title: "13 mensilità", state: "ok", short: "Tredicesima a dicembre; la quattordicesima nel pubblico non c'è.",
    detail: [["Cosa", "Ogni anno 12 stipendi più la tredicesima, pagata a dicembre (il primo anno in proporzione ai mesi lavorati)."], ["Quattordicesima", "Nel contratto della sanità pubblica non esiste."]] },
  { id: "premio", group: "💶 Soldi", icon: "🏆", title: "Premio di produttività / performance", state: "check", short: "Di solito una volta l'anno, dal fondo aziendale: cifra decisa in AOUI con la RSU.",
    detail: [["Cosa", "Una parte dello stipendio legata agli obiettivi dell'azienda e alla valutazione individuale. Si paga di solito l'anno dopo (es. il premio 2027 nel 2028)."], ["Quanto", "Dipende dal fondo del comparto dell'AOUI e dal contratto integrativo. Nella stima del netto ho messo 600 € lordi l'anno: la cifra vera la scopriamo con le buste paga o con l'accordo aziendale."], ["Dove si trova", "Sito AOUI → Amministrazione trasparente → Personale → Contrattazione integrativa."]] },
  { id: "indennita", group: "💶 Soldi", icon: "🌙", title: "Indennità per turni, notti, festivi e reperibilità", state: "ok", short: "Solo se le fai: notturno ~4 €/ora, festivo 2,55 €/ora, reperibilità 1,80 €/ora.",
    detail: [["Cosa", "Soldi in più quando lavori di notte, nei festivi, su turni o sei reperibile. Con un orario di giorno dal lunedì al venerdì di solito non ci sono."], ["Straordinari", "Le ore in più si pagano o si recuperano, secondo le regole dell'azienda."]] },
  { id: "dep", group: "💶 Soldi", icon: "🪜", title: "Differenziali economici (DEP)", state: "ok", short: "Aumenti stabili ogni circa 3 anni con selezione interna: area operatori ~800 € lordi l'anno.",
    detail: [["Cosa", "Nel pubblico non ci sono scatti di anzianità automatici: si sale con i differenziali, assegnati con una selezione (valutazioni, esperienza, formazione)."], ["Dove lo vedi", "Pagina \"Quanto posso crescere\"."]] },
  { id: "mensa", group: "🍽 Mangiare", icon: "🍽", title: "Mensa aziendale", state: "ok", short: "In AOUI c'è la mensa per i dipendenti, con il badge e a prezzo agevolato.",
    detail: [["Cosa", "Pasto in mensa con il badge aziendale; il prezzo per il dipendente lo fissa una delibera del Direttore Generale."], ["Novità per Verona", "La Uil Fpl Verona ha vinto in Cassazione: il diritto alla mensa vale anche per i dipendenti di AOUI e ULSS 9, e se la mensa o il servizio sostitutivo non ci sono spetta il buono pasto."]] },
  { id: "buoni", group: "🍽 Mangiare", icon: "🎫", title: "Buoni pasto", state: "check", short: "Di solito solo dove la mensa non c'è (sedi o turni senza mensa).",
    detail: [["Cosa", "Il buono pasto sostituisce la mensa quando non è disponibile: se lavori in una sede con la mensa aperta, normalmente usi la mensa."], ["Da verificare", "Le regole precise (orari, durata minima del turno, pausa) le fissa l'AOUI: le controlliamo con il regolamento o con la prima busta paga."]] },
  { id: "ferie", group: "🏖 Tempo libero", icon: "🏖", title: "Ferie e festività soppresse", state: "ok", short: "26 giorni i primi 3 anni, poi 28, più 4 giorni di festività soppresse; anche a ore.",
    detail: [["Quante", "Con la settimana di 5 giorni: 26 giorni di ferie nei primi tre anni, poi 28. In più 4 giornate di festività soppresse."], ["A ore", "Il contratto 2022-24 permette di usare una parte delle ferie anche a ore."], ["Vacanze pagate dall'azienda", "Non ci sono pacchetti vacanze; eventuali sconti arrivano da convenzioni o dal welfare aziendale."]] },
  { id: "permessi", group: "🏖 Tempo libero", icon: "🧾", title: "Permessi retribuiti", state: "ok", short: "Motivi personali a ore, visite e terapie, lutto, matrimonio, esami, 104.",
    detail: [["Cosa", "Il contratto prevede permessi pagati per motivi personali o familiari (a ore), per visite mediche, terapie ed esami, per lutto, matrimonio, concorsi ed esami, donazione del sangue, e quelli della legge 104 se servono."], ["Genitori", "Congedi parentali per i figli secondo le regole di legge e del contratto (una parte pagata al 100%)."]] },
  { id: "studio", group: "📚 Crescere", icon: "📚", title: "Diritto allo studio (150 ore)", state: "ok", short: "Fino a 150 ore l'anno pagate per studiare (es. una laurea mentre lavori).",
    detail: [["Cosa", "Permessi retribuiti fino a 150 ore all'anno per corsi di studio (scuola, università, corsi riconosciuti), con una graduatoria aziendale."], ["Perché ti interessa", "Se un giorno vuoi una laurea (es. ingegneria gestionale) per diventare funzionario, queste ore aiutano."]] },
  { id: "formazione", group: "📚 Crescere", icon: "🎓", title: "Formazione pagata", state: "ok", short: "Corsi obbligatori e di aggiornamento in orario di lavoro, a carico dell'azienda.",
    detail: [["Cosa", "Sicurezza, carrelli elevatori, gestionali, rifiuti: i corsi decisi dall'azienda sono in orario di lavoro e gratuiti. Contano anche per differenziali e selezioni."]] },
  { id: "welfare", group: "🎁 Welfare", icon: "🎁", title: "Welfare integrativo aziendale", state: "check", short: "Il contratto lo permette (sussidi, contributi per figli, trasporti…): lo decide l'AOUI.",
    detail: [["Cosa", "Il contratto della sanità prevede il welfare integrativo: l'azienda può usare una parte dei fondi per sussidi, contributi per figli e scuola, abbonamenti ai trasporti, prestiti, iniziative per i dipendenti."], ["In AOUI", "Da verificare con il contratto integrativo e l'\"Angolo del dipendente\" sul sito AOUI. Quando esce una delibera sul welfare te la metto qui sotto."]] },
  { id: "convenzioni", group: "🎁 Welfare", icon: "🤝", title: "Convenzioni e sconti per i dipendenti", state: "check", short: "Sconti con negozi, palestre, banche, trasporti: dipendono dall'azienda e dai sindacati.",
    detail: [["Cosa", "Molte aziende sanitarie hanno convenzioni per i dipendenti (palestre, assicurazioni, banche, mutui, negozi). Anche i sindacati e i circoli ricreativi ne offrono."], ["Visite mediche", "Per le visite valgono le regole di tutti (servizio sanitario); non ho trovato convenzioni speciali per i dipendenti AOUI: se escono, te le segnalo."]] },
  { id: "parcheggi", group: "🎁 Welfare", icon: "🅿️", title: "Parcheggi e asilo nido", state: "check", short: "Parcheggi per il personale e posti nido: regole e costi dall'AOUI.",
    detail: [["Cosa", "Gli ospedali di solito hanno parcheggi riservati o a tariffa agevolata per il personale e a volte posti al nido aziendale o convenzionato."], ["In AOUI", "Da verificare: le delibere su parcheggi e nido le metto qui appena escono."]] },
  { id: "fondo", group: "🏦 Pensione e tutele", icon: "🏦", title: "Fondo pensione Perseo Sirio", state: "ok", short: "1% tuo (minimo) + 1% dell'ospedale + TFR; per i neoassunti anche col silenzio-assenso.",
    detail: [["Cosa", "Il fondo pensione dei dipendenti pubblici e della sanità. Versi almeno l'1% della retribuzione e l'ospedale aggiunge l'1%; anche il TFR va al fondo."], ["Particolarità", "Nel pubblico il TFR resta all'INPS e viene rivalutato; sono investiti i contributi tuoi e dell'ospedale."], ["Tasse", "Quello che versi si scala dal reddito fino a 5.164,57 € l'anno (contributo dell'ospedale compreso)."], ["Fondo di prima", "La posizione di un fondo pensione di un lavoro precedente si può trasferire al fondo nuovo o lasciare ferma: lo valutiamo insieme (non sono un consulente finanziario)."]] },
  { id: "assicurazione", group: "🏦 Pensione e tutele", icon: "🛡", title: "Assicurazione e tutela legale", state: "ok", short: "L'azienda copre la responsabilità verso terzi; patrocinio legale per fatti di lavoro e aggressioni.",
    detail: [["Responsabilità civile", "L'ospedale è assicurato (o si assicura da solo) per i danni a terzi nel lavoro: per il tuo ruolo non serve una polizza personale. La polizza per colpa grave è obbligatoria per medici e professioni sanitarie, non per i magazzinieri."], ["Infortuni", "Gli infortuni sul lavoro e in itinere sono coperti dall'INAIL."], ["Patrocinio legale", "Se ti fanno causa per fatti di lavoro (senza tua colpa grave), l'azienda paga l'avvocato. Il contratto 2025-27 aggiunge il patrocinio legale in caso di aggressioni."]] },
  { id: "malattia", group: "🏦 Pensione e tutele", icon: "🤒", title: "Malattia", state: "ok", short: "Posto conservato e stipendio pieno nei primi mesi, poi ridotto, secondo il contratto.",
    detail: [["Cosa", "In malattia lo stipendio è pieno per i primi 9 mesi (salvo le trattenute dei primi 10 giorni previste per legge su alcune voci), poi ridotto; il posto è conservato per 18 mesi nel triennio (più altri 18 nei casi gravi)."], ["Nella prova", "Durante il periodo di prova la malattia sospende la prova (la fine si sposta in avanti)."]] },
  { id: "aggressioni", group: "🏦 Pensione e tutele", icon: "🧯", title: "Novità del contratto 2025-27", state: "ok", short: "Pausa per recuperare le energie, tutele contro le aggressioni, regole sull'intelligenza artificiale.",
    detail: [["Cosa", "Il nuovo contratto aggiunge una pausa per il recupero delle energie psico-fisiche, il patrocinio legale in caso di aggressioni e un capitolo sull'uso dell'intelligenza artificiale nel lavoro."]] },
];

const GROUPS = ["💶 Soldi", "🍽 Mangiare", "🏖 Tempo libero", "📚 Crescere", "🎁 Welfare", "🏦 Pensione e tutele"];

export async function benefitsData(env) {
  const extra = (await env.KV.get("benefits_extra", "json")) || {};
  const list = BENEFITS.map((b) => ({ ...b, ...(extra[b.id] || {}) })).concat(Object.values(extra).filter((x) => x && x.id && !BENEFITS.some((b) => b.id === x.id)));
  const albo = (await env.KV.get("aovr", "json")) || {};
  const acts = (albo.items || []).filter((x) => (x.tags || []).some((t) => /Welfare|Contratto/.test(t))).slice(0, 12)
    .map((x) => ({ id: x.id, kind: x.kind, n: x.n, date: x.date, title: x.title, pdf: x.pdf, tags: x.tags }));
  return { groups: GROUPS.map((g) => ({ name: g, items: list.filter((x) => x.group === g) })).filter((g) => g.items.length), acts, updated: extra._at || null,
    legend: "✅ sicuro (contratto o legge) · 🔎 c'è, ma cifre e regole le decide l'AOUI (da verificare) · ❌ non c'è" };
}
