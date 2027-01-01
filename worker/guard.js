// 🩺 Il guardiano: ogni ora controlla che ogni fonte di dati sia fresca.
// Un solo messaggio quando qualcosa si blocca (dopo la soglia) e uno quando torna a posto.
// Lo storico delle ore "ferme" serve alla pagina Stato del sistema sul PC.

const H = 3600e3;
// [nome, come leggerlo, ore massime senza aggiornamenti, ore in cui ha senso controllare, consiglio]
// Nota: GitHub fa partire i giri programmati solo 2-3 volte al giorno, anche se sono impostati ogni ora:
// le soglie per i dati che arrivano da GitHub tengono conto di questo, per non dare falsi allarmi.
const CHECKS = [
  ["⌚ Garmin di Cri", (e) => kvAt(e, "garmin_ext"), 4, [8, 23], "di solito si sblocca da solo; se dura, Garmin potrebbe chiedere un codice di verifica"],
  ["💜 Garmin di Giulia", (e) => kvAt(e, "garmin2_ext"), 4, [8, 23], "se dura, Garmin potrebbe chiederle un codice di verifica via mail"],
  ["🏃 Strava", async (e) => ((await e.KV.get("state", "json")) || {}).strava?.at, 2, [0, 24], "potrebbe essere scaduto il collegamento: va ricollegato dal pannello"],
  ["⚽ Sport e classifiche", (e) => kvAt(e, "sports_ext"), 26, [0, 24], "il giro automatico su GitHub non è partito"],
  ["📺 Guida TV, prezzi, film", (e) => kvAt(e, "epg_ext"), 36, [0, 24], "il giro automatico su GitHub non è partito"],
  ["📰 Notizie di Verona", (e) => kvAt(e, "news:Verona"), 4, [7, 23], "le fonti delle notizie non rispondono"],
  ["💛 Hellas", (e) => kvAt(e, "pc_hellas"), 6, [0, 24], "la fonte dei risultati non risponde"],
  ["🌲 Statistiche del sito (WordPress)", (e) => kvAt(e, "wp_ext"), 26, [0, 24], "il giro automatico su GitHub non è partito (il sito invece lo controllo a parte)"],
];

async function kvAt(env, k) {
  // legge solo l'inizio del valore: i JSON qui iniziano sempre con "at"
  const v = await env.KV.get(k);
  if (!v) return null;
  const m = v.slice(0, 60).match(/"at":\s*(\d{12,})/);
  return m ? +m[1] : null;
}
const romeHour = () => +new Date().toLocaleString("en-GB", { timeZone: "Europe/Rome", hour: "2-digit", hour12: false }) % 24;
const romeISO = () => new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10);
const plur = (n, a, b) => n + " " + (n === 1 ? a : b);
const ago = (ms) => ms < H ? plur(Math.max(1, Math.round(ms / 60000)), "minuto", "minuti") : ms < 48 * H ? plur(Math.round(ms / H), "ora", "ore") : plur(Math.round(ms / 24 / H), "giorno", "giorni");

async function readAll(env) {
  const now = Date.now(), hr = romeHour();
  return Promise.all(CHECKS.map(async ([name, fn, maxH, [from, to], hint]) => {
    const at = await fn(env).catch(() => null);
    const age = at ? now - at : null;
    const active = hr >= from && hr < to;
    const bad = active && age != null && age > maxH * H; // "mai visto" non è un guasto: lo segnalo solo sulla pagina
    const warn = !bad && active && age != null && age > Math.min(maxH / 2, 2) * H; // 🟡 in ritardo (Garmin: dopo 2 ore)
    return { name, at, age, ageTxt: age == null ? "mai" : ago(age), maxH, bad, warn, hint };
  }));
}

/** Dal cron, una volta all'ora. */
export async function guardTick(env, send) {
  const hourKey = new Date().toISOString().slice(0, 13);
  if ((await env.KV.get("guard_hour")) === hourKey) return;
  await env.KV.put("guard_hour", hourKey, { expirationTtl: 7200 });
  const res = await readAll(env);
  const st = (await env.KV.get("guard_state", "json")) || {};
  for (const k of Object.keys(st)) if (!CHECKS.some((c) => c[0] === k)) delete st[k]; // nomi vecchi: li tolgo senza avvisi
  const hist = (await env.KV.get("guard_hist", "json")) || {};
  const day = romeISO();
  hist[day] = hist[day] || {};
  for (const r of res) {
    const was = st[r.name];
    if (r.bad) {
      hist[day][r.name] = (hist[day][r.name] || 0) + 1;
      if (!was) { st[r.name] = { since: Date.now() }; await send(env, `🔴 <b>${r.name} fermo</b> da ${r.ageTxt}\n<i>${r.hint}</i>\nTi riscrivo quando torna a posto.`); }
    } else if (was) {
      delete st[r.name];
      await send(env, `🟢 <b>${r.name} di nuovo a posto</b> (era fermo da ${ago(Date.now() - was.since)})`);
    }
  }
  const keep = Object.keys(hist).sort().slice(-28), h2 = {};
  for (const k of keep) h2[k] = hist[k];
  await env.KV.put("guard_state", JSON.stringify(st));
  await env.KV.put("guard_hist", JSON.stringify(h2));
}

/** Per la pagina 🩺 Stato del sistema. */
export async function statusApi(env) {
  const [res, hist, proposals] = await Promise.all([readAll(env), env.KV.get("guard_hist", "json"), env.KV.get("audit_last", "json")]);
  const H2 = hist || {}, last7 = Object.keys(H2).sort().slice(-7);
  const week = {};
  for (const d of last7) for (const [k, v] of Object.entries(H2[d] || {})) week[k] = (week[k] || 0) + v;
  return { at: Date.now(), checks: res.map(({ name, ageTxt, bad, warn, maxH, hint }) => ({ name, ageTxt, bad, warn, maxH, hint, weekBadH: week[name] || 0 })), days: last7.length, audit: proposals || null };
}

/** Il Worker fa partire lui i giri di GitHub (GitHub da solo li salta): serve il secret GH_DISPATCH_TOKEN.
 *  Garmin ogni ora dalle 6 alle 23, sport e statistiche del sito ogni 3 ore. */
const DISPATCH = [["garmin.yml", 1, [6, 23]], ["sports.yml", 3, [0, 24]], ["wordpress.yml", 3, [0, 24]]];
/** 🔄 "Aggiorna Garmin adesso" dal PC o dalla TV: un giro subito (al massimo uno ogni 10 minuti). */
export async function dispatchNow(env, wf = "garmin.yml") {
  if (!env.GH_DISPATCH_TOKEN) return { ok: false, msg: "Manca il permesso GH_DISPATCH_TOKEN" };
  const k = "gh_now:" + wf;
  const last = await env.KV.get(k);
  if (last && Date.now() - +last < 10 * 60000) return { ok: true, msg: "Già partito da poco: tra qualche minuto i dati sono aggiornati", wait: true };
  const r = await fetch(`https://api.github.com/repos/mootlab/moot-lab-tv-2/actions/workflows/${wf}/dispatches`, {
    method: "POST", body: JSON.stringify({ ref: "main" }),
    headers: { authorization: "Bearer " + env.GH_DISPATCH_TOKEN, accept: "application/vnd.github+json", "user-agent": "MootLab-TV", "content-type": "application/json" },
  }).catch(() => null);
  if (!r || r.status !== 204) return { ok: false, msg: "GitHub non ha accettato la richiesta (" + (r ? r.status : "rete") + ")" };
  await env.KV.put(k, String(Date.now()), { expirationTtl: 3600 });
  return { ok: true, msg: "Aggiornamento partito: i dati nuovi arrivano in 3-5 minuti" };
}

/** ☀️ Al risveglio: finché la notte di oggi non è arrivata, chiedo i dati all'orologio ogni quarto d'ora circa (dalle 5:45 alle 10). */
export async function wakeSync(env) {
  const now = new Date().toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit", timeZone: "Europe/Rome" }); if (now < "05:45" || now > "10:00") return; const day = new Date().toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" }); if ((await env.KV.get("night_ok")) === day) return;
  const G = await env.KV.get("garmin_ext", "json"), x = G && (G.days || []).find((d) => d.date === day); if (x && x.sleepSec && x.hrv) { await env.KV.put("night_ok", day); return; } const last = +(await env.KV.get("gh_now:garmin.yml")) || 0; if (Date.now() - last > 13 * 60000) await dispatchNow(env);
}

export async function dispatchTick(env) {
  if (!env.GH_DISPATCH_TOKEN) return;
  const hr = romeHour(), slot = new Date().toISOString().slice(0, 13);
  if (new Date().getUTCMinutes() < 5) return; // ai :05 di ogni ora
  for (const [wf, every, [from, to]] of DISPATCH) {
    if (hr < from || hr >= to || hr % every) continue;
    const k = "gh_dispatch:" + wf;
    if ((await env.KV.get(k)) === slot) continue;
    await env.KV.put(k, slot, { expirationTtl: 7200 });
    const r = await fetch(`https://api.github.com/repos/mootlab/moot-lab-tv-2/actions/workflows/${wf}/dispatches`, {
      method: "POST", body: JSON.stringify({ ref: "main" }),
      headers: { authorization: "Bearer " + env.GH_DISPATCH_TOKEN, accept: "application/vnd.github+json", "user-agent": "MootLab-TV", "content-type": "application/json" },
    }).catch(() => null);
    if (!r || r.status !== 204) await env.KV.put("gh_dispatch_err", JSON.stringify({ at: Date.now(), wf, status: r ? r.status : 0, msg: r ? (await r.text().catch(() => "")).slice(0, 300) : "" }), { expirationTtl: 86400 });
  }
}
