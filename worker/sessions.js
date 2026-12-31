// 📚 Le nostre sedute: ogni allenamento ha fasi chiare (riscaldamento, lavoro, recuperi, defaticamento), a cosa serve e come comportarsi.
// Le usano il calendario (PC, telefono, TV), il foglio del Coach e l'orologio. Testi e strutture nostri, metodi di uso comune nell'allenamento.
// Fase: { k: warmup|interval|recovery|cooldown, sec, e: sforzo 1-10, cap: true = sotto il limite di battiti della corsa facile, t }
const W = (min, t) => ({ k: "warmup", sec: min * 60, e: 3, cap: true, t: t || "Parti pianissimo" }), D = (min, t) => ({ k: "cooldown", sec: min * 60, e: 2, cap: true, t: t || "Rallenta fino a camminare" });
const I = (sec, e, t, cap) => ({ k: "interval", sec, e, t, ...(cap ? { cap: true } : {}) }), P = (sec, t) => ({ k: "recovery", sec, e: 2, t: t || "Recupero lento, fai scendere il fiato" });
// in pista si misura in metri: sec è la stima, la calcola phases() dal tuo ritmo di adesso
const M = (m, e, t) => ({ k: "interval", m, sec: Math.round(m * { 7: 0.34, 8: 0.31, 9: 0.29 }[e]), e, t }), G = (m, t) => ({ k: "recovery", m, sec: Math.round(m * 0.5), e: 2, t: t || "Recupero camminando o corricchiando" });
export const isTrack = (s) => /^p_/.test(s || "");
/** La versione in pista di ogni seduta svelta. */
export const TOTRACK = { fartlek: "p_400", soglia1: "p_1600", soglia2: "p_1600", vo2: "p_800", t_5k: "p_5k", t_1k: "p_1k" };
const X = (n, ...items) => ({ n, items });
const easy = (m) => (m >= 20 ? [W(5), I((m - 10) * 60, 3, "Lenta, devi riuscire a parlare", true), D(5)] : [I(m * 60, 3, "Lenta, devi riuscire a parlare", true)]);
/** id: [tipo, nome, minuti fissi o null, fasi(min), a cosa serve, come comportarsi] · nell'ordine in cui si sbloccano dentro ogni tipo */
export const SES = {
  base: ["easy", "Corsa facile", null, easy, "Costruisce la base: è il motore di tutto il resto.", "Deve sembrarti quasi troppo lenta. Se il cuore sale oltre il limite, cammina un minuto e riparti. Il passo non conta."],
  allunghi: ["easy", "Facile con allunghi", null, (m) => [W(5), I(Math.max(10, m - 17) * 60, 3, "Lenta, devi riuscire a parlare", true), X(5, I(20, 7, "Allungo sciolto: veloce ma rilassato, mai al massimo"), P(70, "Cammina e respira")), D(5)], "Insegna alle gambe a correre bene, senza stancarti.", "Gli allunghi non sono scatti: accelera piano, resta alto e sciolto. Se tira qualcosa, saltali."],
  lungo: ["long", "Lungo facile", null, (m) => [W(10), I(Math.max(10, m - 15) * 60, 3, "Sempre facile, anche alla fine", true), D(5)], "Allena resistenza, tendini e testa. È la seduta chiave per il trail.", "Parti più piano di quanto vorresti. Sopra i 75 minuti porta acqua e qualcosa da mangiare. Finisci con la sensazione di poter continuare."],
  lungoprog: ["long", "Lungo in crescendo", null, (m) => [W(10), I(Math.max(10, m - 30) * 60, 3, "Facile", true), I(15 * 60, 5, "Un filo più svelto, ancora controllato"), D(5)], "Insegna a correre bene quando sei già stanco.", "Il finale è svelto, non forte: frasi corte sì, fiatone no. Se le gambe non rispondono, resta facile."],
  fartlek: ["quality", "Fartlek 8 × 1'", 41, () => [W(12, "Lenta, poi 3 allunghi brevi"), X(8, I(60, 7, "Svelto ma controllato: 3-4 parole alla volta"), P(60)), I(5 * 60, 3, "Lenta", true), D(8)], "Il primo passo verso i ritmi veloci, senza ossessione per il passo.", "Le ultime devono uscire come le prime. Se rallenti, chiudi prima: è un buon allenamento lo stesso."],
  soglia1: ["quality", "Soglia 3 × 6'", 45, () => [W(12), X(3, I(6 * 60, 7, "Duro ma controllato: 3-4 parole alla volta"), P(120)), D(9)], "Alza il ritmo che riesci a tenere a lungo.", "Trova un ritmo che potresti tenere per un'ora in gara. Regolare dall'inizio alla fine, niente volata."],
  soglia2: ["quality", "Soglia 3 × 8'", 52, () => [W(12), X(3, I(8 * 60, 7, "Duro ma controllato: 3-4 parole alla volta"), P(120)), D(10)], "Alza il ritmo che riesci a tenere a lungo.", "Come la 3 × 6', solo più lunga. Conta la regolarità, non il passo."],
  vo2: ["quality", "Ripetute 5 × 3'", 47, () => [W(14, "Lenta, poi 3 allunghi brevi"), X(5, I(180, 8, "Forte: riesci a dire una o due parole"), P(120, "Corsa lentissima o cammino")), D(8)], "Lavora sul VO2max, la cilindrata del motore.", "Forte ma ripetibile: la quinta come la prima. Una sola seduta così a settimana."],
  salite30: ["hills", "Salite corte 6 × 30\"", 37, () => [W(15), X(6, I(30, 7, "Salita: passi corti, busto alto, spingi"), P(90, "Torna giù camminando")), D(10)], "Forza e tecnica con poco impatto.", "Cerca una salita regolare. Il ritorno è sempre lento: è lì che recuperi."],
  salite1: ["hills", "Salite 6 × 1'", 43, () => [W(15), X(6, I(60, 7, "Salita: passi corti, sforzo costante"), P(120, "Torna giù piano")), D(10)], "Potenza in salita e corsa più economica.", "Sforzo costante, non velocità costante: se la salita diventa più dura, rallenta."],
  salite4: ["hills", "Salite lunghe 4 × 4'", 53, () => [W(15), X(4, I(240, 7, "Salita lunga: corri o cammina forte"), P(180, "Discesa facile e sciolta")), D(10)], "La salita vera del trail: motore e gambe insieme.", "Camminare forte con le mani sulle cosce vale come correre. La discesa di recupero è tecnica: passi corti e leggeri."],
  discese: ["hills", "Tecnica di discesa 6 × 45\"", 40, () => [W(15), X(6, I(45, 5, "Discesa sciolta: passi corti, sguardo avanti"), P(105, "Risali camminando")), D(10)], "Abitua le cosce alle discese, che in gara fanno più danni delle salite.", "Leggero, non veloce. Terreno facile e asciutto. Nei due giorni dopo è normale sentire le cosce."],
  trail: ["trail", "Trail facile", null, (m) => [W(10), I(Math.max(10, m - 15) * 60, 4, "A sensazione: in salita cammina quando serve", true), D(5)], "Tempo sulle gambe e piede sicuro.", "Guarda il tempo, non i chilometri. Acqua, telefono carico e qualcuno che sa dove vai."],
  // 🧪 test: si ripetono uguali ogni 6-8 settimane e il risultato va in archivio da solo (lab.js). Il programma automatico non li propone mai.
  p_200: ["quality", "Pista 8 × 200", 38, () => [W(15, "Fuori dalla pista, poi 3 allunghi sul rettilineo"), X(8, M(200, 9, "Mezzo giro sciolto e svelto"), G(200, "Mezzo giro camminando")), D(8)], "Tecnica e velocità senza accumulare fatica.", "Parti dalla riga dei 200. Corri rilassato: spalle basse, passo rapido. L'ultima deve uscire come la prima."],
  p_400: ["quality", "Pista 8 × 400", 47, () => [W(15, "Fuori dalla pista, poi 3 allunghi sul rettilineo"), X(8, M(400, 8, "Un giro, sempre lo stesso tempo"), G(200, "Mezzo giro lento")), D(8)], "Ritmo e regolarità: il primo passo per alzare il VO2max.", "Premi il tasto Lap sulla stessa riga ogni volta. Se un giro esce 3 secondi più veloce, il prossimo rallenta."],
  p_800: ["quality", "Pista 5 × 800", 52, () => [W(15, "Fuori dalla pista, poi 3 allunghi sul rettilineo"), X(5, M(800, 8, "Due giri, il secondo come il primo"), G(400, "Un giro lentissimo")), D(8)], "La seduta che spinge di più il VO2max.", "Il primo giro deve sembrarti facile. Guarda il tempo a ogni passaggio sulla riga."],
  p_1600: ["quality", "Pista 3 × 1600", 55, () => [W(15, "Fuori dalla pista, poi 2 allunghi"), X(3, M(1600, 7, "Quattro giri tutti uguali, 3-4 parole alla volta"), G(400, "Un giro camminando")), D(8)], "Alza il ritmo che riesci a tenere a lungo.", "Quattro giri identici valgono più di uno veloce."],
  p_1k: ["quality", "Test in pista 1 km", 40, () => [W(18, "Fuori dalla pista, poi 4 allunghi brevi"), M(1000, 9, "Due giri e mezzo, forte ma regolare"), D(12)], "La misura più pulita della tua velocità.", "Parti dalla riga dei 200 prima dell'arrivo: finisci sul traguardo. Solo riposato e senza dolori."],
  p_5k: ["quality", "Test in pista 5 km", 55, () => [W(17, "Fuori dalla pista, poi 3 allunghi brevi"), M(5000, 8, "Dodici giri e mezzo regolari"), D(10)], "Misura il motore senza errori del GPS.", "Il primo km è il più lento. Due giorni prima e due dopo, solo corsa facile."],
  t_aer: ["easy", "Test aerobico", 33, () => [W(8), { k: "interval", sec: 1200, e: 3, lo: 135, hi: 145, t: "Cuore fermo tra 135 e 145: il passo venga da solo" }, D(5)], "Dice se la base cresce: stesso cuore, passo diverso. È il test più sicuro, va bene anche in ripartenza.", "Percorso piatto, sempre lo stesso, stesse scarpe e orario simile. Se i battiti salgono, rallenta."],
  t_1k: ["quality", "Test 1 km", 38, () => [W(18, "Lenta, poi 4 allunghi brevi"), I(300, 9, "1 km forte ma regolare: parti trattenuto"), D(15)], "Misura la velocità.", "Solo riposato e senza dolori. Se le gambe non girano, trasformalo in corsa facile."],
  t_5k: ["quality", "Test 5 km", 55, () => [W(17, "Lenta, poi 3 allunghi brevi"), I(1680, 9, "5 km regolari: il primo è il più lento"), D(10)], "Misura il motore e aggiorna i ritmi di allenamento.", "Solo riposato. Due giorni prima e due dopo, solo corsa facile."],
  t_soglia: ["quality", "Test soglia 30'", 52, () => [W(14, "Lenta, poi 3 allunghi brevi"), I(1800, 8, "Il ritmo più alto che riesci a tenere regolare"), D(8)], "Trova il ritmo e i battiti di soglia.", "Regolare dal primo minuto: se parti forte il test non vale. Si guardano gli ultimi 20 minuti."],
  t_salita: ["hills", "Test salita 10'", 40, () => [W(20), I(600, 8, "Salita regolare: corri o cammina forte, senza fermarti"), D(10, "Torna giù molto piano")], "Misura quanta salita fai in un'ora e la potenza per chilo.", "Sempre la stessa salita, abbastanza lunga e regolare."],
};
export const isTest = (s) => /^t_/.test(s || "");
const DEF = { easy: "base", long: "lungo", quality: "fartlek", hills: "salite30", trail: "trail" };
export const sesOf = (x) => (SES[x.ses] && SES[x.ses][0] === x.kind ? x.ses : DEF[x.kind] || null);
/** La prossima seduta di quel tipo: si va avanti nella lista contando quante ne sono state fatte davvero. */
export function pick(kind, done, hill) {
  const L = Object.keys(SES).filter((k) => SES[k][0] === kind && !isTest(k) && !isTrack(k)); if (!L.length) return null;
  if (kind === "easy") return done >= 3 && done % 3 === 0 ? "allunghi" : "base";
  if (kind === "long") return done >= 4 && done % 3 === 2 ? "lungoprog" : "lungo";
  if (kind === "hills") return ["salite30", "salite1", "discese", "salite1", hill ? "salite4" : "salite1", "discese"][done % 6 + 0] || "salite30";
  if (kind === "quality") { const Q = ["fartlek", "soglia1", "vo2", "soglia2", "vo2"]; return done < Q.length ? Q[done] : Q[1 + ((done - 1) % (Q.length - 1))]; } // una su due spinge il VO2max
  return L[Math.min(done, L.length - 1)] && (done < L.length ? L[done] : L[1 + (done % (L.length - 1))]);
}
/** Le fasi di un allenamento del programma. Se il Coach ha scritto le sue, valgono quelle. */
export function phases(x, paceMin = 7.2, P = null) {
  if (Array.isArray(x.steps) && x.steps.length) return x.steps.map((s) => ({ ...s, e: s.e || { warmup: 3, interval: 6, recovery: 2, cooldown: 2 }[s.k] || 3 }));
  const id = sesOf(x); if (!id) return [];
  const min = SES[id][2] || Math.round(x.min || (x.km ? x.km * paceMin : 0)); if (!min) return []; const L = SES[id][3](min); if (!isTrack(id)) return L;
  // tempo al giro dal livello di oggi: si parte dal lato prudente
  const f = (s) => `${Math.floor(s / 60)}:${String(Math.round(s % 60)).padStart(2, "0")}`, go = (q) => { if (q.n) return { ...q, items: q.items.map(go) }; if (!q.m || q.k !== "interval" || !P || !P[q.e]) return q; const s = P[q.e] * (q.m >= 5000 ? 1.06 : 1.01), lap = Math.round(s * 0.4); return { ...q, sec: Math.round((q.m / 1000) * s), t: `${q.t}. Obiettivo ${f(lap)} al giro${q.m < 400 ? `, cioè ${f(lap * q.m / 400)}` : q.m > 400 ? `, in tutto ${f((q.m / 1000) * s)}` : ""}` }; };
  return L.map(go);
}
export const flat = (ph) => ph.flatMap((p) => (p.n ? Array(p.n).fill(p.items).flat() : [p]));
/** Scheda completa per gli schermi e per il Coach. cap = limite di battiti della corsa facile. */
export function sheet(x, cap, P) {
  const id = sesOf(x), S = id && SES[id], ph = phases(x, 7.2, P); if (!ph.length) return null;
  const one = (p) => ({ k: p.k, sec: p.sec, ...(p.m ? { m: p.m } : {}), e: p.e, t: p.t || "", hr: p.lo && p.hi ? `${p.lo}-${p.hi}` : p.cap && cap ? `sotto ${cap}` : null });
  const F = flat(ph);
  return { id: x.steps ? "coach" : id, name: S ? S[1] : null, why: S ? S[4] : "", how: S ? S[5] : "", total: F.reduce((s, p) => s + p.sec, 0), ph: ph.map((p) => (p.n ? { n: p.n, items: p.items.map(one) } : one(p))), bar: F.map((p) => [p.sec, p.e]) };
}
