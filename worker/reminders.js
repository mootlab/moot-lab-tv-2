// Promemoria Telegram: programmi TV da non perdere (es. MasterChef), eventi del calendario
// (sera prima alle 20 e mattina alle 7:30) e controllo del nome utente Instagram desiderato.
// Le preferenze stanno nel database (tv_watch, ig_watch), mai nel codice.

const h = (t) => String(t || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
const rome = () => new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
const hm = (ms) => new Date(ms).toLocaleTimeString("it-IT", { timeZone: "Europe/Rome", hour: "2-digit", minute: "2-digit" });
const DAYS = ["domenica", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato"];

export async function watchTick(env, send) {
  if (new Date().getUTCMinutes() % 5) return; // ogni 5 minuti basta (la guida TV è pesante)
  await tvWatch(env, send).catch((e) => console.log("promemoria tv", e));
  await eventReminders(env, send).catch((e) => console.log("promemoria eventi", e));
  await igWatch(env, send).catch((e) => console.log("instagram", e));
}

// ---------- programmi TV ----------
// tv_watch: [{ q: "masterchef", label: "MasterChef" }]  (default MasterChef)
async function tvWatch(env, send) {
  const watch = (await env.KV.get("tv_watch", "json")) || [{ q: "masterchef", label: "MasterChef" }];
  const epg = (await env.KV.get("epg_ext", "json")) || {};
  const now = Date.now();
  const sent = (await env.KV.get("tv_watch_sent", "json")) || {};
  let changed = false;
  for (const w of watch) {
    const re = new RegExp(w.q, "i");
    for (const ch of epg.channels || []) {
      for (const p of ch.p || []) {
        const start = p[0] < 1e12 ? p[0] * 1000 : p[0];
        if (!re.test(p[2] || "")) continue;
        const key = ch.n + ":" + start;
        const mins = Math.round((start - now) / 60000);
        // nuova puntata/stagione: avviso la mattina del giorno (dalle 9), poi 15 minuti prima
        const today = iso(rome()) === iso(new Date(new Date(start).toLocaleString("en-US", { timeZone: "Europe/Rome" })));
        if (today && mins > 20 && rome().getHours() >= 9 && !sent[key + ":d"]) {
          sent[key + ":d"] = now; changed = true;
          await send(env, `📺 <b>Stasera ${h(w.label || p[2])}</b>\n🕘 ore <b>${hm(start)}</b> su <b>${h(ch.name)}</b>${p[4] ? "\n" + h(String(p[4]).slice(0, 160)) : ""}`);
        }
        if (mins <= 15 && mins >= 0 && !sent[key + ":s"]) {
          sent[key + ":s"] = now; changed = true;
          await send(env, `🔴 <b>Tra ${mins} minuti ${h(w.label || p[2])}</b> su <b>${h(ch.name)}</b> (ore ${hm(start)})`);
        }
      }
    }
  }
  if (changed) {
    for (const k of Object.keys(sent)) if (now - sent[k] > 3 * 86400000) delete sent[k];
    await env.KV.put("tv_watch_sent", JSON.stringify(sent));
  }
}

// ---------- eventi del calendario ----------
async function eventReminders(env, send) {
  const n = rome(), hr = n.getHours(), today = iso(n);
  const tom = new Date(n); tom.setDate(tom.getDate() + 1);
  const cal = (await env.KV.get("calendar", "json")) || {};
  const evs = (cal.events || []).filter((e) => !e.by);
  // sera prima alle 20
  if (hr >= 20 && (await env.KV.get("rem_eve")) !== today) {
    await env.KV.put("rem_eve", today);
    const list = evs.filter((e) => e.date === iso(tom));
    if (list.length) await send(env, `🔔 <b>Domani, ${DAYS[tom.getDay()]} ${tom.getDate()}/${tom.getMonth() + 1}</b>\n` + list.map((e) => "• " + h(e.title) + (e.place ? " — " + h(e.place) : "")).join("\n") + "\n\n🟢 Preparati stasera quello che serve.");
  }
  // stessa mattina alle 7:30 (se non è già nel buongiorno delle 7)
  if ((hr > 7 || (hr === 7 && n.getMinutes() >= 30)) && hr < 12 && (await env.KV.get("rem_morn")) !== today) {
    await env.KV.put("rem_morn", today);
    const list = evs.filter((e) => e.date === today);
    if (list.length) await send(env, `📌 <b>Oggi</b>\n` + list.map((e) => "• <b>" + h(e.title) + "</b>" + (e.place ? " — " + h(e.place) : "")).join("\n"));
  }
}

// ---------- nome utente Instagram ----------
// ig_watch: { user: "moot" }. Instagram non dice pubblicamente se un nome è "libero":
// guardo se il profilo esiste/è attivo e avviso a ogni cambio di stato.
async function igWatch(env, send) {
  const cfg = (await env.KV.get("ig_watch", "json")) || { user: "moot" };
  if (!cfg.user) return;
  const last = (await env.KV.get("ig_watch_state", "json")) || {};
  if (Date.now() - (last.at || 0) < 3 * 3600000) return;
  let state = "?";
  try {
    const r = await fetch(`https://www.instagram.com/api/v1/users/web_profile_info/?username=${encodeURIComponent(cfg.user)}`, {
      headers: { "x-ig-app-id": "936619743392459", "user-agent": "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Version/17.0 Mobile/15E148 Safari/604.1", accept: "application/json" },
      redirect: "manual",
    });
    if (r.status === 404) state = "assente";
    else if (r.status === 200) { const j = await r.json().catch(() => null); state = j && j.data && j.data.user ? "attivo" : "assente"; }
    else state = "?"; // bloccato o login richiesto: non so dire
  } catch { state = "?"; }
  const out = { at: Date.now(), state: state === "?" ? last.state || "?" : state, checked: state };
  await env.KV.put("ig_watch_state", JSON.stringify(out));
  if (state === "?" || !last.state || last.state === state) return;
  const u = "@" + cfg.user;
  await send(env, state === "assente"
    ? `📸 <b>${h(u)} su Instagram non risulta più attivo</b>\n🟢 Prova subito: app Instagram → Modifica profilo → Nome utente → <b>${h(cfg.user)}</b>. Se lo accetta è tuo.`
    : `📸 <b>${h(u)} su Instagram è di nuovo attivo</b>\n🔴 Per ora non è libero, continuo a controllare.`);
}

export async function igStatus(env) {
  const cfg = (await env.KV.get("ig_watch", "json")) || { user: "moot" };
  return { user: cfg.user, ...((await env.KV.get("ig_watch_state", "json")) || {}) };
}
