// 🍿 Prossimamente in uscita: film e serie in arrivo, divisi per piattaforma (Sky/NOW, Netflix, Prime Video, Disney+, Apple TV, cinema).
// I titoli di partenza sono informazioni pubbliche (annunci delle piattaforme); D1 "tv_upcoming" aggiunge o corregge
// (dal PC o dal guardiano mensile) e ha sempre la precedenza. "hot" = tra i più attesi (in oro, in cima).
// 🔔 Campanelle: D1 "tv_bells" (nostra TV) / "tv_bells_fam" (TV dei genitori). Il giorno dell'uscita: striscia in Home
// e, solo per noi, una riga su Telegram al mattino.

export const PLATFORMS = [
  { id: "sky", name: "Sky e NOW", emoji: "📡", color: "#4FA3FF" },
  { id: "netflix", name: "Netflix", emoji: "🟥", color: "#E50914" },
  { id: "prime", name: "Prime Video", emoji: "🔷", color: "#1FA8E0" },
  { id: "disney", name: "Disney+", emoji: "✨", color: "#6C8CFF" },
  { id: "apple", name: "Apple TV", emoji: "🍎", color: "#C9CED6" },
  { id: "cinema", name: "Al cinema", emoji: "🎬", color: "#FFC857" },
];

export const UPCOMING = [
  { id: "sky-michael", plat: "sky", title: "Michael", date: "2026-12-25", kind: "Film · prima TV su Sky Cinema, 21:15", desc: "Il film sulla vita di Michael Jackson, dagli inizi con i Jackson 5 al successo mondiale.", hot: true },
  { id: "sky-mario", plat: "sky", title: "Super Mario Galaxy – Il film", date: "2026-12-26", kind: "Film · prima TV su Sky Cinema", desc: "Il nuovo film d'animazione di Mario, in prima visione per Santo Stefano." },
  { id: "sky-bennet", plat: "sky", title: "The Other Bennet Sister – speciale di Natale", date: "2026-12-26", kind: "Serie · episodi 11–13 su Sky Serie", desc: "Gli episodi speciali di Natale della serie ispirata a Orgoglio e pregiudizio." },
  { id: "dis-spider", plat: "disney", title: "Il vostro amichevole Spider-Man di quartiere", date: "2027-01-13", kind: "Serie animata · stagione 2", desc: "Torna la serie animata Marvel con il giovane Peter Parker." },
  { id: "dis-ahsoka", plat: "disney", title: "Ahsoka", date: "2027-01-20", kind: "Serie · stagione 2", desc: "L'ex Cavaliere Jedi Ahsoka Tano indaga su una nuova minaccia alla galassia.", hot: true },
  { id: "dis-omitb", plat: "disney", title: "Only Murders in the Building – finale", date: "2027-01-26", kind: "Serie · stagione 6, ultimo episodio", desc: "Steve Martin, Martin Short e Selena Gomez indagano a Londra: ultimo episodio della stagione." },
  { id: "dis-land", plat: "disney", title: "The Land", date: "2027-02-15", kind: "Serie", desc: "Nuova serie in arrivo a metà febbraio." },
  { id: "nf-countess", plat: "netflix", title: "The Countess of Monte Cristo", date: "2027-01-04", kind: "Miniserie", desc: "Una nuova versione al femminile del classico di Dumas." },
  { id: "nf-3body", plat: "netflix", title: "Il problema dei 3 corpi", date: "2027-01-14", kind: "Serie · stagione 2", desc: "Torna la serie di fantascienza tratta dai romanzi di Liu Cixin: l'umanità si prepara all'arrivo dei San-Ti.", hot: true },
  { id: "nf-take", plat: "netflix", title: "The Take", date: "2027-01-15", kind: "Film", desc: "Thriller su una rapina, tra i film Netflix più grossi dell'anno.", hot: true },
  { id: "nf-coben", plat: "netflix", title: "What's Your Plot Twist? con Harlan Coben", date: "2027-01-15", kind: "Serie", desc: "Il re del thriller Harlan Coben in una nuova serie." },
  { id: "nf-sakamoto", plat: "netflix", title: "Sakamoto Days", date: "2027-01-18", kind: "Anime · stagione 2", desc: "L'ex sicario più forte del mondo, ora padre di famiglia e negoziante, torna in azione." },
  { id: "nf-blueeye", plat: "netflix", title: "Blue Eye Samurai", date: "2027-01-19", kind: "Serie animata · stagione 2", desc: "Torna la serie animata premiata sulla spadaccina Mizu nel Giappone dell'epoca Edo.", hot: true },
  { id: "nf-ginny", plat: "netflix", title: "Ginny & Georgia", date: "2027-01-21", kind: "Serie · stagione 4", desc: "Nuova stagione per madre e figlia più complicate di Wellsbury." },
  { id: "nf-squidvip", plat: "netflix", title: "Squid Game: The VIP Challenge", date: "2027-01-27", kind: "Reality", desc: "Una nuova sfida ispirata a Squid Game." },
  { id: "nf-picture", plat: "netflix", title: "Just Picture It", date: "2027-01-29", kind: "Film", desc: "Commedia romantica con Millie Bobby Brown." },
  { id: "pv-criminal", plat: "prime", title: "Criminal", date: "2027-01-13", kind: "Serie", desc: "Due amici d'infanzia alle prese con il mondo criminale in cui sono cresciuti." },
  { id: "pv-fallout", plat: "prime", title: "Fallout Shelter: The Experiment", date: "2027-01-13", kind: "Reality", desc: "Concorrenti comuni nei bunker Vault-Tec per un premio da un milione di dollari." },
  { id: "pv-tempesta", plat: "prime", title: "Tempesta", date: "2027-01-15", kind: "Film", desc: "Un'adolescente cieca scappa a una festa nella notte della grande tempesta del 1999 in Francia." },
  { id: "pv-bloodaxe", plat: "prime", title: "Bloodaxe", date: "2027-01-20", kind: "Serie · stagione 1", desc: "L'ascesa del vichingo Erik Ascia Insanguinata e di sua moglie Gunnhild per il trono di Norvegia.", hot: true },
  { id: "pv-ourfault", plat: "prime", title: "Our Fault: London", date: "2027-01-22", kind: "Film", desc: "Due ex innamorati si ritrovano a un matrimonio." },
  { id: "ap-wanted", plat: "apple", title: "The Wanted Man", date: "2027-01-06", kind: "Serie", desc: "Tradito e mandato in un carcere famigerato, il boss Felix Carmichael deve sopravvivere ed evadere." },
  { id: "ap-neuro", plat: "apple", title: "Neuromante", date: "2027-01-22", kind: "Serie", desc: "Dal romanzo cult di William Gibson: un hacker in un complotto di spionaggio digitale.", hot: true },
  { id: "ap-shesfine", plat: "apple", title: "She's Fine", date: "2027-01-27", kind: "Serie", desc: "Dopo il divorzio, Heidi si ritrova a seguire le avventure sentimentali del padre in una casa di riposo." },
  { id: "ap-fleetwood", plat: "apple", title: "Fleetwood Mac: The Chain", date: "2027-01-29", kind: "Documentario", desc: "Oltre 50 anni della band con filmati inediti, regia di Frank Marshall." },
  { id: "cin-bianco", plat: "cinema", title: "Bianco", date: "2027-01-21", kind: "Film · al cinema (01 Distribution)", desc: "Alessandro Borghi è Walter Bonatti nella tragedia del Pilone Centrale del Frêney sul Monte Bianco (1961). Regia di Daniele Vicari. Poi in streaming dopo l'uscita in sala.", hot: true },
];

const romeISO = (d = new Date()) => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(d);
const days = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / 864e5);
const bellKey = (env) => (env.FAMILY ? "tv_bells_fam" : "tv_bells");

async function merged(env) {
  const over = (await env.KV.get("tv_upcoming", "json")) || {};
  const del = new Set(over._del || []);
  const items = UPCOMING.map((x) => ({ ...x, ...(over[x.id] || {}) })).concat(Object.entries(over).filter(([k, v]) => k !== "_del" && v && v.id && !UPCOMING.some((u) => u.id === v.id)).map(([, v]) => v));
  return items.filter((x) => x && !del.has(x.id) && x.title && /^\d{4}-\d{2}-\d{2}$/.test(x.date || ""));
}

export async function upcomingApi(env) {
  const today = romeISO();
  const bells = new Set(((await env.KV.get(bellKey(env), "json")) || {}).ids || []);
  const all = (await merged(env)).filter((x) => x.date >= today).map((x) => ({ ...x, inDays: days(today, x.date), bell: bells.has(x.id) }));
  all.sort((a, b) => (a.date === b.date ? (b.hot ? 1 : 0) - (a.hot ? 1 : 0) : a.date.localeCompare(b.date)));
  const groups = PLATFORMS.map((p) => ({ ...p, items: all.filter((x) => x.plat === p.id).sort((a, b) => (b.hot ? 1 : 0) - (a.hot ? 1 : 0) || a.date.localeCompare(b.date)) })).filter((g) => g.items.length);
  const hot = all.filter((x) => x.hot).slice(0, 8);
  const todayBells = all.filter((x) => x.bell && x.inDays === 0);
  return { at: Date.now(), today, platforms: PLATFORMS, groups, hot, all, todayBells, bells: [...bells] };
}

/** b.op: "bell" {id} (accende/spegne) · "add" {plat,title,date,kind,desc,hot} · "del" {id} */
export async function upcomingEdit(env, b) {
  if (b.op === "bell") {
    const cur = (await env.KV.get(bellKey(env), "json")) || { ids: [] };
    const s = new Set(cur.ids || []);
    if (s.has(b.id)) s.delete(b.id); else if (b.id) s.add(String(b.id).slice(0, 60));
    await env.KV.put(bellKey(env), JSON.stringify({ ids: [...s].slice(-200) }));
    return { ok: true, bell: s.has(b.id), msg: s.has(b.id) ? "🔔 Ti avviso il giorno dell'uscita" : "🔕 Campanella tolta" };
  }
  if (env.FAMILY) return { ok: false, msg: "Non disponibile" };
  const over = (await env.KV.get("tv_upcoming", "json")) || {};
  if (b.op === "add") {
    const str = (s, n) => String(s || "").trim().slice(0, n);
    if (!str(b.title, 120) || !/^\d{4}-\d{2}-\d{2}$/.test(b.date || "") || !PLATFORMS.some((p) => p.id === b.plat)) return { ok: false, msg: "Servono titolo, data e piattaforma" };
    const id = b.id || "u-" + Date.now().toString(36);
    over[id] = { id, plat: b.plat, title: str(b.title, 120), date: b.date, kind: str(b.kind, 80), desc: str(b.desc, 400), hot: !!b.hot };
    await env.KV.put("tv_upcoming", JSON.stringify(over));
    return { ok: true, msg: "Aggiunto" };
  }
  if (b.op === "del" && b.id) {
    if (over[b.id] && !UPCOMING.some((u) => u.id === b.id)) delete over[b.id];
    else over._del = [...new Set([...(over._del || []), b.id])];
    await env.KV.put("tv_upcoming", JSON.stringify(over));
    return { ok: true, msg: "Tolto" };
  }
  return { ok: false, msg: "Operazione sconosciuta" };
}

/** Al mattino (8:00–8:10), una volta al giorno: "🔔 Oggi esce…" per i titoli con la campanella. Solo la nostra versione. */
export async function bellsTick(env, send) {
  if (env.FAMILY) return;
  const p = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  if (p.getHours() !== 8 || p.getMinutes() >= 10) return;
  const today = romeISO();
  if ((await env.KV.get("bells_sent")) === today) return;
  await env.KV.put("bells_sent", today, { expirationTtl: 3 * 86400 });
  const U = await upcomingApi(env);
  if (!U.todayBells.length) return;
  const pl = Object.fromEntries(PLATFORMS.map((x) => [x.id, x]));
  const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
  await send(env, "🔔 <b>Oggi esce</b>\n" + U.todayBells.map((x) => `${pl[x.plat] ? pl[x.plat].emoji + " " : ""}<b>${h(x.title)}</b> · ${h(pl[x.plat] ? pl[x.plat].name : "")}${x.kind ? " · " + h(x.kind) : ""}`).join("\n"));
}
