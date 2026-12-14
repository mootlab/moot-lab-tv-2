// 🩺 Il guardiano: ogni ora controlla che ogni fonte di dati sia fresca.
// Un solo messaggio quando qualcosa si blocca (dopo la soglia) e uno quando torna a posto.
// Lo storico delle ore "ferme" serve alla pagina Stato del sistema sul PC.

const H = 3600e3;
// [nome, come leggerlo, ore massime senza aggiornamenti, ore in cui ha senso controllare, consiglio]
const CHECKS = [
  ["⌚ Garmin di Cri", (e) => kvAt(e, "garmin_ext"), 3, [8, 23], "di solito si sblocca da solo; se dura, Garmin potrebbe chiedere un codice di verifica"],
  ["💜 Garmin di Giulia", (e) => kvAt(e, "garmin2_ext"), 3, [8, 23], "se dura, Garmin potrebbe chiederle un codice di verifica via mail"],
  ["🏃 Strava", async (e) => ((await e.KV.get("state", "json")) || {}).strava?.at, 2, [0, 24], "potrebbe essere scaduto il collegamento: va ricollegato dal pannello"],
  ["⚽ Sport e classifiche", (e) => kvAt(e, "sports_ext"), 8, [0, 24], "il giro automatico su GitHub non è partito"],
  ["📺 Guida TV, prezzi, film", (e) => kvAt(e, "epg_ext"), 30, [0, 24], "il giro automatico su GitHub non è partito"],
  ["📰 Notizie di Verona", (e) => kvAt(e, "news:Verona"), 4, [7, 23], "le fonti delle notizie non rispondono"],
  ["💛 Hellas", (e) => kvAt(e, "pc_hellas"), 6, [0, 24], "la fonte dei risultati non risponde"],
  ["🌲 Sito (WordPress)", (e) => kvAt(e, "wp_ext"), 4, [0, 24], "il giro automatico su GitHub non è partito"],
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
    return { name, at, age, ageTxt: age == null ? "mai" : ago(age), maxH, bad, hint };
  }));
}

/** Dal cron, una volta all'ora. */
export async function guardTick(env, send) {
  const hourKey = new Date().toISOString().slice(0, 13);
  if ((await env.KV.get("guard_hour")) === hourKey) return;
  await env.KV.put("guard_hour", hourKey, { expirationTtl: 7200 });
  const res = await readAll(env);
  const st = (await env.KV.get("guard_state", "json")) || {};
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
  return { at: Date.now(), checks: res.map(({ name, ageTxt, bad, maxH, hint }) => ({ name, ageTxt, bad, maxH, hint, weekBadH: week[name] || 0 })), days: last7.length, audit: proposals || null };
}
