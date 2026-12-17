// 🔒 PIN per le sezioni private e 👥 modalità ospiti (TV, PC, Telegram).
// Il PIN non sta mai nel codice: in D1 c'è solo la sua impronta ("pin_hash" = SHA-256 di "mootlab-pin:" + PIN).
// La modalità ospiti è uno stato in D1 ("guest_mode"): la accende chiunque, la spegne solo chi ha il PIN o Cri da Telegram.

const sha = async (s) => [...new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)))].map((b) => b.toString(16).padStart(2, "0")).join("");

/** Controlla il PIN, con un limite: 6 errori ogni 15 minuti. */
export async function pinCheck(env, pin) {
  const tries = +(await env.KV.get("pin_tries")) || 0;
  if (tries >= 6) return { ok: false, msg: "Troppi tentativi: riprova tra qualche minuto" };
  const want = await env.KV.get("pin_hash");
  if (!want) return { ok: true, msg: "PIN non impostato" };
  const ok = /^\d{4}$/.test(String(pin || "")) && (await sha("mootlab-pin:" + pin)) === want;
  if (!ok) await env.KV.put("pin_tries", String(tries + 1), { expirationTtl: 900 });
  else await env.KV.delete("pin_tries");
  return { ok, msg: ok ? "Sbloccato per 10 minuti" : "PIN sbagliato" };
}

export async function guestGet(env) {
  const g = (await env.KV.get("guest_mode", "json")) || { on: false };
  return { on: !!g.on, at: g.at || null, by: g.by || "" };
}

/** on=true: sempre permesso. on=false: serve il PIN, oppure fromTelegram (solo la chat di Cri arriva qui). */
export async function guestSet(env, on, pin, by, fromTelegram) {
  if (!on && !fromTelegram) {
    const c = await pinCheck(env, pin);
    if (!c.ok) return { ok: false, on: true, msg: c.msg };
  }
  await env.KV.put("guest_mode", JSON.stringify({ on: !!on, at: Date.now(), by: by || "" }));
  return { ok: true, on: !!on, msg: on ? "👥 Modalità ospiti attiva" : "✅ Modalità ospiti tolta" };
}
