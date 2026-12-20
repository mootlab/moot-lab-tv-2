// 📲 Studio per il lavoro (TV e PC): guide spiegate semplici, glossario, tasti, piano di studio e quiz.
// Il contenuto è privato: sta solo nel database (`work_study`), mai nel codice. I progressi in `work_study_prog`.
// Non esiste nell'app dei miei e sparisce in modalità ospiti.

export async function workStudyApi(env) {
  const [d, p] = await Promise.all([env.KV.get("work_study", "json"), env.KV.get("work_study_prog", "json")]);
  if (!d) return { empty: true };
  return { ...d, prog: p || { seen: {}, quiz: {} } };
}

/** { op: "seen", id } · { op: "quiz", id, ok, tot } · { op: "reset" } */
export async function workStudyEdit(env, b) {
  const p = (await env.KV.get("work_study_prog", "json")) || { seen: {}, quiz: {} };
  const id = String(b.id || "").replace(/[^a-z0-9_-]/gi, "").slice(0, 30);
  if (b.op === "seen" && id) p.seen[id] = Date.now();
  else if (b.op === "quiz" && id) {
    const ok = Math.max(0, +b.ok || 0), tot = Math.max(1, +b.tot || 1);
    const old = p.quiz[id];
    p.quiz[id] = { ok, tot, at: Date.now(), best: Math.max(ok, (old && old.best) || 0) };
  } else if (b.op === "reset") { p.seen = {}; p.quiz = {}; }
  else return { ok: false, msg: "Operazione non valida" };
  await env.KV.put("work_study_prog", JSON.stringify(p));
  return { ok: true, prog: p };
}
