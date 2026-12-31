// 🎉 La vita vera: giorni rossi, vigilie, weekend e serate fuori. I consigli sul sonno sono per i giorni normali, non per Capodanno.
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10);
function easter(y) { const a = y % 19, b = Math.floor(y / 100), c = y % 100, d = Math.floor(b / 4), e = b % 4, f = Math.floor((b + 8) / 25), g = Math.floor((b - f + 1) / 3), h = (19 * a + b - d - g + 15) % 30, i = Math.floor(c / 4), k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, m = Math.floor((a + 11 * h + 22 * l) / 451); return `${y}-${String(Math.floor((h + l - 7 * m + 114) / 31)).padStart(2, "0")}-${String(((h + l - 7 * m + 114) % 31) + 1).padStart(2, "0")}`; }
const RED = { "01-01": "Capodanno", "01-06": "Epifania", "04-25": "Liberazione", "05-01": "Festa dei lavoratori", "05-21": "San Zeno", "06-02": "Festa della Repubblica", "08-15": "Ferragosto", "11-01": "Ognissanti", "12-08": "Immacolata", "12-25": "Natale", "12-26": "Santo Stefano" };
/** Nome della festa, o null. Le domeniche contano a parte. */
export const redDay = (d) => { if (RED[d.slice(5)]) return RED[d.slice(5)]; const e = easter(+d.slice(0, 4)); return d === e ? "Pasqua" : d === add(e, 1) ? "Pasquetta" : null; };
/** Quel mattino si può dormire? sh = turno del giorno, se si conosce. Chi lavora il sabato non ha il mattino libero. */
export const freeMorning = (d, sh) => (sh && sh.v ? false : !!(sh && sh.off) || !!redDay(d) || [0, 6].includes(new Date(d + "T12:00:00Z").getUTCDay()));
const EVE = { "12-31": ["l'ultimo dell'anno", "01:30"], "12-24": ["la vigilia di Natale", "00:30"], "12-25": ["Natale", "00:30"], "08-14": ["la vigilia di Ferragosto", "00:30"], "08-15": ["Ferragosto", "00:00"] };
export const eveOf = (d) => EVE[d.slice(5)] || null;
/** La notte finita quel mattino era di festa: non entra nei conti. */
export const partyNight = (d) => !!eveOf(add(d, -1)) || redDay(d) === "Pasqua";
/** Una serata fuori scritta in calendario. */
export const nightOut = (events, d) => ((events || []).find((e) => e.date === d && /cena|festa|complean|matrimoni|concerto|pizzata|aperitivo|teatro|stadio/i.test(e.title || "")) || {}).title || null;
