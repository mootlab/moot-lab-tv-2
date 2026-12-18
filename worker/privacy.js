// 🔒 PIN per le sezioni private e 👥 modalità ospiti (TV, PC, Telegram).
// Il PIN non sta mai nel codice: in D1 c'è solo la sua impronta ("pin_hash" = SHA-256 di "mootlab-pin:" + PIN).
// La modalità ospiti è uno stato in D1 ("guest_mode"): la accende chiunque, la spegne solo chi ha il PIN o Cri da Telegram.

const sha = async (s) => [...new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)))].map((b) => b.toString(16).padStart(2, "0")).join("");

// Blocco a scalini dopo 3 errori di fila: 30 minuti, poi 2 ore, 4 ore, 8 ore (e poi sempre 8 ore).
// Stato in D1 "pin_lock" {fails, level, until}. Un PIN giusto azzera tutto; da Telegram "🔓 Sblocca PIN" lo azzera subito.
const STEPS = [30, 120, 240, 480]; // minuti
const durTxt = (m) => m < 60 ? m + " minuti" : (m / 60) + " ore";

export async function pinLockGet(env) { return (await env.KV.get("pin_lock", "json")) || { fails: 0, level: 0, until: 0 }; }
export async function pinUnlock(env) { await env.KV.delete("pin_lock"); await env.KV.delete("pin_tries"); }

/** Controlla il PIN. where: "tv" o "pc" (per l'avviso su Telegram). */
export async function pinCheck(env, pin, where) {
  const L = await pinLockGet(env);
  if (L.until > Date.now()) {
    const left = Math.ceil((L.until - Date.now()) / 60000);
    return { ok: false, locked: true, until: L.until, msg: `🔒 Troppi PIN sbagliati: riprova tra ${left < 60 ? left + " minuti" : Math.ceil(left / 60) + " ore"}` };
  }
  const want = await env.KV.get("pin_hash");
  if (!want) return { ok: true, msg: "PIN non impostato" };
  const ok = /^\d{4}$/.test(String(pin || "")) && (await sha("mootlab-pin:" + pin)) === want;
  if (ok) { if (L.fails || L.level) await env.KV.delete("pin_lock"); return { ok: true, msg: "Sbloccato per 10 minuti" }; }
  L.fails = (L.fails || 0) + 1;
  if (L.fails < 3) { await env.KV.put("pin_lock", JSON.stringify(L)); return { ok: false, msg: `PIN sbagliato (ancora ${3 - L.fails} ${3 - L.fails === 1 ? "tentativo" : "tentativi"})` }; }
  const m = STEPS[Math.min(L.level || 0, STEPS.length - 1)];
  const nl = { fails: 0, level: (L.level || 0) + 1, until: Date.now() + m * 60000 };
  await env.KV.put("pin_lock", JSON.stringify(nl));
  try {
    const { tgButtons } = await import("./mobile.js");
    await tgButtons(env, `🔒 <b>PIN sbagliato 3 volte</b> ${where === "pc" ? "sul PC" : "sulla TV"}: le sezioni private sono bloccate per <b>${durTxt(m)}</b>.\nSe eri tu (o Giulia), sbloccale subito qui sotto.`, { inline_keyboard: [[{ text: "🔓 Sblocca PIN", callback_data: "pin:reset" }]] });
  } catch (e) { /* l'avviso non è indispensabile */ }
  return { ok: false, locked: true, until: nl.until, msg: `🔒 PIN sbagliato 3 volte: riprova tra ${durTxt(m)}` };
}

export async function guestGet(env) {
  const g = (await env.KV.get("guest_mode", "json")) || { on: false };
  return { on: !!g.on, at: g.at || null, by: g.by || "" };
}

/** on=true: sempre permesso. on=false: serve il PIN, oppure fromTelegram (solo la chat di Cri arriva qui). */
export async function guestSet(env, on, pin, by, fromTelegram) {
  if (!on && !fromTelegram) {
    const c = await pinCheck(env, pin, by);
    if (!c.ok) return { ok: false, on: true, msg: c.msg };
  }
  await env.KV.put("guest_mode", JSON.stringify({ on: !!on, at: Date.now(), by: by || "" }));
  return { ok: true, on: !!on, msg: on ? "👥 Modalità ospiti attiva" : "✅ Modalità ospiti tolta" };
}
