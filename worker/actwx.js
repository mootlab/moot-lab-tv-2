// 🌦 Il meteo di un'attività dalle ore di Open-Meteo: media tra partenza e arrivo, nel punto di partenza.
const r1 = (x) => Math.round(x * 10) / 10;
const avg = (v) => (v.length ? v.reduce((a, b) => a + b, 0) / v.length : null);
const WMO = [[0, "sereno"], [1, "quasi sereno"], [2, "poco nuvoloso"], [3, "coperto"], [48, "nebbia"], [57, "pioviggine"], [59, "pioggia"], [61, "pioggia debole"], [63, "pioggia"], [65, "pioggia forte"], [67, "pioggia che gela"], [71, "neve debole"], [73, "neve"], [77, "neve forte"], [80, "rovesci deboli"], [82, "rovesci"], [86, "rovesci di neve"], [99, "temporale"]];
const DIR = ["nord", "nord-est", "est", "sud-est", "sud", "sud-ovest", "ovest", "nord-ovest"];
export function wxPick(H, start, min) {
  if (!H || !Array.isArray(H.time) || !H.time.length) return null;
  const at = (s) => Date.parse(s.replace(" ", "T").slice(0, 16) + ":00Z"), s = at(start), e = s + (min || 30) * 60000, I = [];
  H.time.forEach((t, i) => { const q = at(t); if (q > s - 30 * 60000 && q <= e + 30 * 60000) I.push(i); });
  if (!I.length) return null;
  const v = (k) => I.map((i) => (H[k] || [])[i]).filter((x) => x != null), m = (k) => avg(v(k)), T = v("temperature_2m"); if (!T.length) return null;
  const code = Math.max(...v("weather_code"), 0), cloud = m("cloud_cover"), day = (m("is_day") || 0) >= 0.5, rain = v("precipitation").reduce((a, b) => a + b, 0), snow = v("snowfall").reduce((a, b) => a + b, 0);
  let desc = (WMO.find(([c]) => code <= c) || WMO[3])[1]; if (code <= 1 && day && cloud < 30) desc = "sole";
  return { t: r1(avg(T)), t0: r1(T[0]), t1: r1(T[T.length - 1]), feel: m("apparent_temperature") == null ? null : r1(m("apparent_temperature")), hum: Math.round(m("relative_humidity_2m") || 0) || null, wind: m("wind_speed_10m") == null ? null : Math.round(m("wind_speed_10m")), gust: m("wind_gusts_10m") == null ? null : Math.round(Math.max(...v("wind_gusts_10m"))), dir: m("wind_direction_10m") == null ? null : DIR[Math.round(v("wind_direction_10m")[0] / 45) % 8], cloud: cloud == null ? null : Math.round(cloud), rain: r1(rain), snow: r1(snow), day, desc };
}
const n = (x) => String(x).replace(".", ",");
export const wxLine = (w) => (w && w.t != null ? [w.desc + (w.day ? "" : " (buio)"), n(w.t) + " °C", w.feel != null ? "percepiti " + n(w.feel) : "", w.hum ? "umidità " + w.hum + "%" : "", w.wind != null ? "vento " + w.wind + " km/h" + (w.dir ? " da " + w.dir : "") : "", w.rain ? "pioggia " + n(w.rain) + " mm" : "", w.snow ? "neve " + n(w.snow) + " cm" : ""].filter(Boolean).join(" · ") : "");
