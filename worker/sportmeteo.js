// 🌦 Meteo per correre e pedalare (Verona est): oggi e i prossimi 7 giorni con l'ora migliore per uscire,
// "dopo il lavoro", vento per la bici (da dove partire), ore di luce, caldo/freddo, aria e pollini.
// Dati Open-Meteo (previsioni e qualità dell'aria), cache 30 minuti.

const LAT = 45.43, LON = 11.04;
const DIRS = ["nord", "nord-est", "est", "sud-est", "sud", "sud-ovest", "ovest", "nord-ovest"];
const WINDN = { nord: "tramontana", "nord-est": "grecale", est: "levante", "sud-est": "scirocco", sud: "ostro", "sud-ovest": "libeccio", ovest: "ponente", "nord-ovest": "maestrale" };
const dir = (deg) => DIRS[Math.round(((deg % 360) + 360) % 360 / 45) % 8];
const WD = ["domenica", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato"];
const hhmm = (iso) => String(iso || "").slice(11, 16);

function score(t, app, rain, mm, wind, uv) {
  let s = 100;
  s -= Math.max(0, rain - 20) * 0.8 + mm * 25;
  s -= app < 5 ? (5 - app) * 3 : app > 20 ? (app - 20) * 4 : 0;
  s -= Math.max(0, wind - 20) * 1.2;
  s -= uv >= 7 ? 10 : 0;
  return Math.round(Math.max(0, Math.min(100, s)));
}

export async function sportMeteoApi(env) {
  const c = await env.KV.get("sportmeteo", "json");
  if (c && Date.now() - c.at < 30 * 60000) return c;
  const u = `https://api.open-meteo.com/v1/forecast?latitude=${LAT}&longitude=${LON}&hourly=temperature_2m,apparent_temperature,precipitation_probability,precipitation,wind_speed_10m,wind_gusts_10m,wind_direction_10m,uv_index,is_day,weather_code&daily=sunrise,sunset,daylight_duration,temperature_2m_max,temperature_2m_min,apparent_temperature_max,apparent_temperature_min,precipitation_probability_max,precipitation_sum,wind_speed_10m_max,wind_direction_10m_dominant,uv_index_max,weather_code&timezone=Europe%2FRome&forecast_days=8&past_days=1`;
  const aq = `https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${LAT}&longitude=${LON}&hourly=pm10,european_aqi,grass_pollen,birch_pollen,alder_pollen,olive_pollen,ragweed_pollen&timezone=Europe%2FRome&forecast_days=5`;
  let W, A;
  try { W = await (await fetch(u, { cf: { cacheTtl: 900 } })).json(); } catch (e) { return c || { at: Date.now(), days: [], error: "meteo non raggiungibile" }; }
  try { A = await (await fetch(aq, { cf: { cacheTtl: 1800 } })).json(); } catch (e) { A = null; }
  const H = W.hourly || {}, D = W.daily || {};
  const air = {};
  if (A && A.hourly) for (let i = 0; i < A.hourly.time.length; i++) {
    const d = A.hourly.time[i].slice(0, 10), x = (air[d] = air[d] || { pm10: 0, aqi: 0, pollen: 0, which: "", grass: 0, olive: 0 });
    x.pm10 = Math.max(x.pm10, A.hourly.pm10[i] || 0); x.aqi = Math.max(x.aqi, A.hourly.european_aqi[i] || 0);
    x.grass = Math.max(x.grass, (A.hourly.grass_pollen || [])[i] || 0); x.olive = Math.max(x.olive, (A.hourly.olive_pollen || [])[i] || 0);
    for (const [k, n] of [["grass_pollen", "graminacee"], ["birch_pollen", "betulla"], ["alder_pollen", "ontano"], ["olive_pollen", "olivo"], ["ragweed_pollen", "ambrosia"]]) { const v = (A.hourly[k] || [])[i] || 0; if (v > x.pollen) { x.pollen = v; x.which = n; } }
  }
  const days = [];
  for (let di = 1; di < (D.time || []).length; di++) {
    const day = D.time[di];
    const hrs = [];
    for (let i = 0; i < H.time.length; i++) {
      if (!H.time[i].startsWith(day)) continue;
      const h = +H.time[i].slice(11, 13);
      if (h < 6 || h > 21) continue;
      hrs.push({ h, t: H.temperature_2m[i], app: H.apparent_temperature[i], rain: H.precipitation_probability[i] || 0, mm: H.precipitation[i] || 0, wind: H.wind_speed_10m[i], gust: H.wind_gusts_10m[i], wdir: H.wind_direction_10m[i], uv: H.uv_index[i] || 0, light: H.is_day[i] === 1, code: H.weather_code[i] });
    }
    for (const x of hrs) x.score = score(x.t, x.app, x.rain, x.mm, x.wind, x.uv) - (x.light ? 0 : 15);
    const best = (from, to) => hrs.filter((x) => x.h >= from && x.h <= to).sort((a, b) => b.score - a.score)[0] || null;
    const b = best(6, 21), after = best(16, 20);
    const wdeg = b ? b.wdir : D.wind_direction_10m_dominant[di];
    const wfrom = dir(wdeg), wkm = b ? Math.round(b.wind) : Math.round(D.wind_speed_10m_max[di]);
    const opposite = DIRS[(DIRS.indexOf(wfrom) + 4) % 8];
    const tips = [];
    if (wkm >= 12) tips.push(`🚴 Vento da ${wfrom} (${WINDN[wfrom]}) ~${wkm} km/h: parti verso ${wfrom}, controvento quando sei fresco, e torni a casa col vento a favore.`);
    else tips.push(`🚴 Vento debole (~${wkm} km/h): giornata buona per la bici in qualsiasi direzione.`);
    const tmax = D.apparent_temperature_max[di], tmin = D.apparent_temperature_min[di];
    if (tmax >= 30) tips.push("🥵 Caldo: esci presto la mattina o dopo le 19, porta da bere (circa 500 ml all'ora) e sali minerali.");
    else if (tmax >= 25) tips.push("☀️ Caldo moderato: borraccia anche per uscite brevi.");
    if (tmin <= 0) tips.push("🧊 Sotto zero al mattino: attenzione al ghiaccio su ciclabili e ponti, guanti e scaldacollo.");
    else if (tmin <= 5) tips.push("🧤 Fresco: a strati, guanti leggeri, i primi 10 minuti piano.");
    const uvx = D.uv_index_max[di] || 0;
    if (uvx >= 6) tips.push(`🧴 UV ${Math.round(uvx)}: crema solare e cappellino.`);
    const a = air[day];
    if (a && a.pm10 > 50) tips.push(`🌫 Aria pesante (PM10 fino a ${Math.round(a.pm10)} µg/m³): meglio parchi e colline, lontano dal traffico, o al chiuso.`);
    if (a && a.pollen >= 50) tips.push(`🌾 Pollini alti (${a.which}): se ne soffri, meglio la sera dopo la pioggia.`);
    if ((D.precipitation_probability_max[di] || 0) >= 60) tips.push("🌧 Pioggia probabile: scarpe con più grip sul trail, giacca antivento.");
    const dl = D.daylight_duration[di], dlPrev = D.daylight_duration[di - 1];
    days.push({
      day, wd: WD[new Date(day + "T12:00:00Z").getUTCDay()], code: D.weather_code[di], tmin: Math.round(D.temperature_2m_min[di]), tmax: Math.round(D.temperature_2m_max[di]),
      rain: D.precipitation_probability_max[di] || 0, mm: Math.round((D.precipitation_sum[di] || 0) * 10) / 10, wind: Math.round(D.wind_speed_10m_max[di]), windFrom: wfrom, windName: WINDN[wfrom], windTo: opposite,
      sunrise: hhmm(D.sunrise[di]), sunset: hhmm(D.sunset[di]), light: Math.round(dl / 60), lightDelta: dlPrev ? Math.round((dl - dlPrev) / 60 * 10) / 10 : null,
      best: b ? { h: b.h, t: Math.round(b.t), rain: b.rain, score: b.score } : null, after: after ? { h: after.h, t: Math.round(after.t), rain: after.rain, score: after.score, dark: !after.light } : null,
      score: b ? b.score : 0, aqi: a ? Math.round(a.aqi) : null, pm10: a ? Math.round(a.pm10) : null, pollen: a ? Math.round(a.pollen) : null, pollenWhich: a ? a.which : "", tips,
      hours: hrs.map((x) => [x.h, Math.round(x.t), x.rain, Math.round(x.wind), x.score, x.light ? 1 : 0]),
    });
  }
  const out = { pollen: Object.fromEntries(Object.entries(air).map(([d, x]) => [d, [Math.round(x.grass), Math.round(x.olive)]])), at: Date.now(), place: "Verona est (37132)", days: days.slice(0, 7) };
  await env.KV.put("sportmeteo", JSON.stringify(out), { expirationTtl: 3 * 3600 });
  return out;
}
