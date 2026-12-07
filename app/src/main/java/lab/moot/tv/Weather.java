package lab.moot.tv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Meteo Open-Meteo + valutazione del rischio per i tragitti in scooter. */
public final class Weather {

    public static String url() {
        return "https://api.open-meteo.com/v1/forecast?latitude=" + Config.LAT + "&longitude=" + Config.LON
                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_gusts_10m,is_day"
                + "&hourly=temperature_2m,dew_point_2m,relative_humidity_2m,precipitation_probability,precipitation,snowfall,weather_code,wind_gusts_10m,soil_temperature_0cm,visibility"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,wind_gusts_10m_max,snowfall_sum,sunrise,sunset"
                + "&timezone=Europe%2FRome&forecast_days=10&past_days=1";
    }

    public double curTemp, curFeels, curWind, curGust; public int curCode, curRh; public boolean isDay = true;
    public final List<Hour> hours = new ArrayList<>();
    public final List<Day> days = new ArrayList<>();

    public static final class Hour {
        public String time; // yyyy-MM-ddTHH:mm
        public double t, dew, rh, prob, rain, snow, gust, soil, vis; public int code;
    }

    public static final class Day {
        public String date; public int code; public double max, min, prob, rain, gust, snow; public String sunrise, sunset;
    }

    public static Weather parse(String json) {
        if (json == null) return null;
        try {
            JSONObject o = new JSONObject(json);
            Weather w = new Weather();
            JSONObject c = o.getJSONObject("current");
            w.curTemp = c.optDouble("temperature_2m");
            w.curFeels = c.optDouble("apparent_temperature");
            w.curRh = c.optInt("relative_humidity_2m");
            w.curCode = c.optInt("weather_code");
            w.curWind = c.optDouble("wind_speed_10m");
            w.curGust = c.optDouble("wind_gusts_10m");
            w.isDay = c.optInt("is_day", 1) == 1;
            JSONObject h = o.getJSONObject("hourly");
            JSONArray time = h.getJSONArray("time");
            for (int i = 0; i < time.length(); i++) {
                Hour x = new Hour();
                x.time = time.getString(i);
                x.t = num(h, "temperature_2m", i);
                x.dew = num(h, "dew_point_2m", i);
                x.rh = num(h, "relative_humidity_2m", i);
                x.prob = num(h, "precipitation_probability", i);
                x.rain = num(h, "precipitation", i);
                x.snow = num(h, "snowfall", i);
                x.gust = num(h, "wind_gusts_10m", i);
                x.soil = num(h, "soil_temperature_0cm", i);
                x.vis = num(h, "visibility", i);
                x.code = (int) num(h, "weather_code", i);
                w.hours.add(x);
            }
            JSONObject d = o.getJSONObject("daily");
            JSONArray dt = d.getJSONArray("time");
            for (int i = 0; i < dt.length(); i++) {
                Day x = new Day();
                x.date = dt.getString(i);
                x.code = (int) num(d, "weather_code", i);
                x.max = num(d, "temperature_2m_max", i);
                x.min = num(d, "temperature_2m_min", i);
                x.prob = num(d, "precipitation_probability_max", i);
                x.rain = num(d, "precipitation_sum", i);
                x.gust = num(d, "wind_gusts_10m_max", i);
                x.snow = num(d, "snowfall_sum", i);
                JSONArray sr = d.optJSONArray("sunrise"), ss = d.optJSONArray("sunset");
                x.sunrise = sr != null ? sr.optString(i, "") : "";
                x.sunset = ss != null ? ss.optString(i, "") : "";
                w.days.add(x);
            }
            return w;
        } catch (Exception e) {
            return null;
        }
    }

    private static double num(JSONObject o, String k, int i) {
        JSONArray a = o.optJSONArray(k);
        if (a == null || a.isNull(i)) return Double.NaN;
        return a.optDouble(i, Double.NaN);
    }

    // ------------------------------------------------------------------ Scooter

    public static final int GREEN = 0, YELLOW = 1, RED = 2;

    public static final class Ride {
        public String label;        // "Andata · lun 8"
        public String window;       // "07:00–08:00"
        public int level = GREEN;
        public double tMin = 99, tMax = -99, gustMax, rainSum, probMax, snowSum;
        public final List<String> reasons = new ArrayList<>();
        public boolean valid;
    }

    /** Prossimi due tragitti utili (andata/ritorno), saltando il weekend se non si lavora. */
    public List<Ride> nextRides(int count) {
        List<Ride> out = new ArrayList<>();
        Calendar now = Calendar.getInstance();
        Calendar day = (Calendar) now.clone();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        for (int d = 0; d < 7 && out.size() < count; d++) {
            int dow = day.get(Calendar.DAY_OF_WEEK);
            boolean weekend = dow == Calendar.SATURDAY || dow == Calendar.SUNDAY;
            if (!weekend || Config.WORK_ON_WEEKEND) {
                if (d > 0 || nowMin < Config.GO_TO) out.add(ride(day, Config.GO_FROM, Config.GO_TO, "Andata"));
                if (out.size() < count && (d > 0 || nowMin < Config.BACK_TO)) out.add(ride(day, Config.BACK_FROM, Config.BACK_TO, "Ritorno"));
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        return out;
    }

    private Ride ride(Calendar day, int from, int to, String what) {
        Ride r = new Ride();
        String date = String.format(Locale.ROOT, "%04d-%02d-%02d", day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH));
        r.label = what + " · " + dayName(day, true);
        r.window = hm(from) + "–" + hm(to);
        int idxFirst = -1;
        for (int i = 0; i < hours.size(); i++) {
            Hour h = hours.get(i);
            if (!h.time.startsWith(date)) continue;
            int hh = Integer.parseInt(h.time.substring(11, 13)) * 60;
            if (hh + 59 < from || hh > to) continue;
            if (idxFirst < 0) idxFirst = i;
            r.valid = true;
            if (!Double.isNaN(h.t)) { r.tMin = Math.min(r.tMin, h.t); r.tMax = Math.max(r.tMax, h.t); }
            if (!Double.isNaN(h.gust)) r.gustMax = Math.max(r.gustMax, h.gust);
            if (!Double.isNaN(h.rain)) r.rainSum += h.rain;
            if (!Double.isNaN(h.prob)) r.probMax = Math.max(r.probMax, h.prob);
            if (!Double.isNaN(h.snow)) r.snowSum += h.snow;
            evaluate(h, i, r);
        }
        if (!r.valid) r.reasons.add("Previsione non ancora disponibile");
        if (r.reasons.isEmpty()) r.reasons.add("Strada asciutta, niente vento forte");
        return r;
    }

    private void evaluate(Hour h, int idx, Ride r) {
        double wetPrev = 0;
        for (int k = Math.max(0, idx - 12); k <= idx; k++) {
            double v = hours.get(k).rain; if (!Double.isNaN(v)) wetPrev += v;
            double s = hours.get(k).snow; if (!Double.isNaN(s)) wetPrev += s;
        }
        boolean humid = (!Double.isNaN(h.rh) && h.rh >= 92) || (!Double.isNaN(h.dew) && h.t - h.dew <= 1.0);
        boolean wet = wetPrev >= 0.2 || humid;
        boolean groundFrozen = !Double.isNaN(h.soil) && h.soil <= 0.5;

        if (h.code == 56 || h.code == 57 || h.code == 66 || h.code == 67) raise(r, RED, "Pioggia che gela: ghiaccio sulla strada");
        if ((h.t <= 1 || groundFrozen) && wet) raise(r, RED, "Ghiaccio probabile (" + fmt(h.t) + "°, suolo umido)");
        else if (h.t <= 3 && wet) raise(r, YELLOW, "Possibile brina o ghiaccio isolato");
        else if (h.t <= 1) raise(r, YELLOW, "Molto freddo (" + fmt(h.t) + "°)");
        if (!Double.isNaN(h.snow) && h.snow > 0) raise(r, RED, "Neve");
        if (h.code >= 95) raise(r, RED, "Temporale");
        if (!Double.isNaN(h.gust) && h.gust >= 55) raise(r, RED, "Raffiche forti (" + Math.round(h.gust) + " km/h)");
        else if (!Double.isNaN(h.gust) && h.gust >= 35) raise(r, YELLOW, "Vento (" + Math.round(h.gust) + " km/h)");
        if (!Double.isNaN(h.rain) && h.rain >= 4) raise(r, RED, "Pioggia forte");
        else if ((!Double.isNaN(h.rain) && h.rain >= 0.3) || (!Double.isNaN(h.prob) && h.prob >= 50)) raise(r, YELLOW, "Pioggia (" + Math.round(h.prob) + "%)");
        if (h.code == 45 || h.code == 48 || (!Double.isNaN(h.vis) && h.vis < 300)) raise(r, YELLOW, "Nebbia");
    }

    private static void raise(Ride r, int level, String why) {
        if (level > r.level) r.level = level;
        if (!r.reasons.contains(why)) r.reasons.add(why);
    }

    // ------------------------------------------------------------------ Pericoli prossimi 3 giorni

    public static final class Hazard {
        public final int level; public final String icon, text;
        public String day = ""; // es. "Oggi · lun 7 dic"
        Hazard(int level, String icon, String text) { this.level = level; this.icon = icon; this.text = text; }
    }

    /** Pericoli calcolati dalle previsioni ora per ora (non sono allerte ufficiali). */
    public List<Hazard> hazards() { return hazards(3); }

    /** Titoli per il nastro di oggi e domani: eventi estremi prima, poi il riassunto della giornata. */
    public String ticker() {
        StringBuilder sb = new StringBuilder();
        List<Hazard> hz = hazards(2);
        for (Hazard h : hz) if (h.level == RED) sb.append(h.icon).append(" ").append(h.text.toUpperCase(Locale.ITALY)).append("     •     ");
        for (Hazard h : hz) if (h.level == YELLOW) sb.append(h.icon).append(" ").append(h.text).append("     •     ");
        for (int i = 0; i < Math.min(2, days.size()); i++) {
            Day d = days.get(i);
            sb.append(i == 0 ? "Oggi " : "Domani ").append(dayName(d.date)).append(": ").append(desc(d.code).toLowerCase(Locale.ITALY))
              .append(", ").append(fmt(d.min)).append("° / ").append(fmt(d.max)).append("°");
            if (!Double.isNaN(d.gust)) sb.append(", raffiche ").append(Math.round(d.gust)).append(" km/h");
            if (!Double.isNaN(d.prob) && d.prob >= 30) sb.append(", pioggia ").append(Math.round(d.prob)).append("%");
            if (!Double.isNaN(d.max) && d.max >= 33) sb.append(" — 🥵 CALDO INTENSO");
            if (!Double.isNaN(d.min) && d.min <= -3) sb.append(" — 🥶 GELO");
            sb.append("     •     ");
        }
        return sb.toString().replaceAll("(\\s*•\\s*)$", "");
    }

    public boolean severe() {
        for (Hazard h : hazards(2)) if (h.level == RED) return true;
        return false;
    }

    public List<Hazard> hazards(int nDays) {
        List<Hazard> out = new ArrayList<>();
        Calendar day = Calendar.getInstance();
        for (int d = 0; d < nDays; d++) {
            String date = String.format(Locale.ROOT, "%04d-%02d-%02d", day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH));
            String name = dayName(day, true);
            int startIdx = out.size();
            double minT = 99, maxGust = 0, rain = 0, snow = 0;
            boolean ice = false, frost = false, storm = false, fog = false;
            for (int i = 0; i < hours.size(); i++) {
                Hour h = hours.get(i);
                if (!h.time.startsWith(date)) continue;
                int hh = Integer.parseInt(h.time.substring(11, 13));
                if (!Double.isNaN(h.gust)) maxGust = Math.max(maxGust, h.gust);
                if (!Double.isNaN(h.rain)) rain += h.rain;
                if (!Double.isNaN(h.snow)) snow += h.snow;
                if (h.code >= 95) storm = true;
                if ((h.code == 45 || h.code == 48) && hh <= 11) fog = true;
                if (hh <= 10 && !Double.isNaN(h.t)) {
                    minT = Math.min(minT, h.t);
                    double wetPrev = 0;
                    for (int k = Math.max(0, i - 12); k <= i; k++) { double v = hours.get(k).rain; if (!Double.isNaN(v)) wetPrev += v; }
                    boolean humid = (!Double.isNaN(h.rh) && h.rh >= 92) || (!Double.isNaN(h.dew) && h.t - h.dew <= 1.0);
                    boolean wet = wetPrev >= 0.2 || humid;
                    boolean groundFrozen = !Double.isNaN(h.soil) && h.soil <= 0.5;
                    if ((h.t <= 1 || groundFrozen) && wet) ice = true;
                    else if (h.t <= 3 && wet) frost = true;
                }
                if (h.code == 56 || h.code == 57 || h.code == 66 || h.code == 67) ice = true;
            }
            if (ice) out.add(new Hazard(RED, "🧊", "Ghiaccio probabile " + name + " mattina (" + fmt(minT) + "°)"));
            else if (frost) out.add(new Hazard(YELLOW, "❄️", "Possibile brina " + name + " mattina (" + fmt(minT) + "°)"));
            if (snow > 0) out.add(new Hazard(RED, "🌨️", "Neve " + name + " (" + fmt(snow) + " cm)"));
            if (storm) out.add(new Hazard(RED, "⛈️", "Temporali " + name));
            if (maxGust >= 55) out.add(new Hazard(RED, "💨", "Vento forte " + name + ": raffiche " + Math.round(maxGust) + " km/h"));
            else if (maxGust >= 35) out.add(new Hazard(YELLOW, "💨", "Vento " + name + ": raffiche " + Math.round(maxGust) + " km/h"));
            if (rain >= 20) out.add(new Hazard(RED, "🌧️", "Pioggia forte " + name + " (" + Math.round(rain) + " mm)"));
            else if (rain >= 5) out.add(new Hazard(YELLOW, "🌧️", "Pioggia " + name + " (" + Math.round(rain) + " mm)"));
            if (fog) out.add(new Hazard(YELLOW, "🌫️", "Nebbia " + name + " mattina"));
            String lbl = (d == 0 ? "Oggi" : d == 1 ? "Domani" : "Dopodomani") + " · " + new java.text.SimpleDateFormat("EEE d MMM", Locale.ITALY).format(day.getTime());
            for (int k = startIdx; k < out.size(); k++) out.get(k).day = lbl;
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        if (out.isEmpty()) out.add(new Hazard(GREEN, "✅", nDays == 2 ? "Nessun evento estremo oggi e domani" : "Nessun pericolo nei prossimi 3 giorni"));
        return out;
    }

    // ------------------------------------------------------------------ Testi

    public static String desc(int code) {
        switch (code) {
            case 0: return "Sereno";
            case 1: return "Poco nuvoloso";
            case 2: return "Parz. nuvoloso";
            case 3: return "Coperto";
            case 45: case 48: return "Nebbia";
            case 51: case 53: case 55: return "Pioviggine";
            case 56: case 57: return "Pioviggine gelata";
            case 61: return "Pioggia debole";
            case 63: return "Pioggia";
            case 65: return "Pioggia forte";
            case 66: case 67: return "Pioggia gelata";
            case 71: return "Neve debole";
            case 73: return "Neve";
            case 75: return "Neve forte";
            case 77: return "Granelli di neve";
            case 80: case 81: return "Rovesci";
            case 82: return "Rovesci forti";
            case 85: case 86: return "Rovesci di neve";
            case 95: return "Temporale";
            case 96: case 99: return "Temporale con grandine";
            default: return "—";
        }
    }

    public static String icon(int code, boolean day) {
        if (code == 0) return day ? "☀️" : "🌙";
        if (code == 1 || code == 2) return day ? "🌤️" : "☁️";
        if (code == 3) return "☁️";
        if (code == 45 || code == 48) return "🌫️";
        if (code >= 51 && code <= 67) return "🌧️";
        if (code >= 71 && code <= 77) return "❄️";
        if (code >= 80 && code <= 82) return "🌦️";
        if (code == 85 || code == 86) return "🌨️";
        if (code >= 95) return "⛈️";
        return "·";
    }

    public static int color(int level) {
        return level == RED ? Ui.RED : level == YELLOW ? Ui.YELLOW : Ui.GREEN;
    }

    public static String verdict(int level) {
        return level == RED ? (Config.GENITORI ? "Meglio evitare la bici" : "Meglio evitare lo scooter") : level == YELLOW ? "Attenzione" : "Via libera";
    }

    public static String fmt(double v) {
        if (Double.isNaN(v)) return "–";
        return String.valueOf(Math.round(v));
    }

    public static String hm(int min) {
        return String.format(Locale.ROOT, "%02d:%02d", min / 60, min % 60);
    }

    private static final String[] DOW = {"", "dom", "lun", "mar", "mer", "gio", "ven", "sab"};

    public static String dayName(Calendar c, boolean relative) {
        if (relative) {
            Calendar t = Calendar.getInstance();
            if (same(c, t)) return "oggi";
            t.add(Calendar.DAY_OF_MONTH, 1);
            if (same(c, t)) return "domani";
        }
        return DOW[c.get(Calendar.DAY_OF_WEEK)] + " " + c.get(Calendar.DAY_OF_MONTH);
    }

    public static String dayName(String isoDate) {
        try {
            Calendar c = Calendar.getInstance();
            c.set(Integer.parseInt(isoDate.substring(0, 4)), Integer.parseInt(isoDate.substring(5, 7)) - 1, Integer.parseInt(isoDate.substring(8, 10)));
            return dayName(c, true);
        } catch (Exception e) {
            return isoDate;
        }
    }

    private static boolean same(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
