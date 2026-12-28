// 🌱 Ripartenza dopo uno stop: il via può arrivare per una cosa alla volta (D1 "recupero": cleared, clearedAt, hold: ["gym"]).
// Finché la ripartenza è attiva niente ripetute, salite o lunghi: si sale un gradino alla volta contando le corse fatte davvero.
const isRun = (a) => /running|trail|treadmill|track/i.test(a.type || "");
const DAY = 864e5, gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / DAY);
export const LADDER = [
  [30, "10' di cammino, poi 8 volte 1' di corsa lentissima e 1' di cammino, 4' di cammino."],
  [30, "Come la prima: 10' di cammino, 8 volte 1' di corsa e 1' di cammino, 4' di cammino."],
  [32, "5' di cammino, 7 volte 2' di corsa lenta e 1' di cammino, 6' di cammino."],
  [34, "5' di cammino, 6 volte 3' di corsa lenta e 1' di cammino, 5' di cammino."],
  [35, "5' di cammino, 5 volte 4' di corsa lenta e 1' di cammino, 5' di cammino."],
  [35, "5' di cammino, 3 volte 7' di corsa lenta e 1' di cammino, 6' di cammino."],
  [30, "5' di cammino, 20' di corsa lenta di fila, 5' di cammino."],
  [30, "30' di corsa lenta: devi riuscire a parlare."], [30, "30' di corsa lenta: devi riuscire a parlare."],
  [35, "35' di corsa lenta."], [35, "35' di corsa lenta."], [40, "40' di corsa lenta."],
];
export const STOP = " Fermati se senti dolore all'addome o alle ferite, e in quel caso senti il chirurgo.";
/** hold = cosa resta fermo; active = siamo in ripartenza; runs = corse fatte dal via libera. */
export function restart(rec, acts, today) {
  if (!rec || !rec.cleared) return { hold: [], active: false, runs: 0 };
  const at = rec.clearedAt || today, runs = (acts || []).filter((a) => isRun(a) && a.start && a.start.slice(0, 10) >= at).length, d = gap(at, today);
  return { hold: Array.isArray(rec.hold) ? rec.hold : [], active: d < 120 && (runs < LADDER.length || d < 35), runs, at };
}
export const step = (n) => LADDER[Math.min(LADDER.length - 1, Math.max(0, n))];
