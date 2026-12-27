package lab.moot.tv;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Locale;

/**
 * Scheda giocatore: avatar al centro dentro l'esagono delle statistiche (Velocità, Resistenza, Salita,
 * Costanza, Recupero, Forma), RUNNER SCORE, verdetto "stai migliorando / stabile / in calo" con i motivi,
 * e intorno le card con i numeri veri. "Dettagli" apre previsioni, scarpe, Garmin e ultime uscite.
 */
public class RunScreen extends Screen {

    private static final int ORANGE = 0xFFFC4C02;
    private static final String[] NAMES = {"VELOCITÀ", "RESISTENZA", "SALITA", "COSTANZA", "RECUPERO", "FORMA"};
    private LinearLayout body;
    private long loadedAt;
    private View first;

    public RunScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Scheda atleta · " + Config.OWNER_NAME, "Strava + Garmin · ultime 6 settimane contro le 6 precedenti", ORANGE));
        // piccole icone: prossime gare (fuori da UTMB), mappa, piano
        LinearLayout rbar = Ui.row(a);
        rbar.addView(Ui.chip(a, "📋 Attività da copiare", v -> a.open(new ActsScreen(a))));
        rbar.addView(Ui.space(a, 8, 1));
        rbar.addView(Ui.chip(a, "🏁 Prossime gare", v -> a.open(new RacesScreen(a))));
        rbar.addView(Ui.space(a, 8, 1));
        rbar.addView(Ui.chip(a, "🗺 Dove ho corso", v -> a.open(new RunMapScreen(a))));
        rbar.addView(Ui.space(a, 8, 1));
        rbar.addView(Ui.chip(a, "🧍 Il mio corpo", v -> a.open(new BodyScreen(a))));
        rbar.addView(Ui.space(a, 8, 1));
        rbar.addView(Ui.chip(a, "🏅 Profilo atleta", v -> a.open(new CoachScreen(a))));
        rbar.addView(Ui.space(a, 8, 1));
        rbar.addView(Ui.chip(a, "🎯 Obiettivi e piano", v -> a.open(new TrainScreen(a))));
        main.addView(rbar);
        main.addView(Ui.space(a, 1, 6));
        body = Ui.col(a);
        main.addView(body, Ui.weightV(1));
        body.addView(empty("Carico la tua scheda…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            JSONObject s = o != null ? o.optJSONObject("strava") : null;
            if (s == null || s.optJSONObject("athlete") == null) {
                body.removeAllViews();
                body.addView(empty(Backend.configured()
                        ? "Strava non ancora collegato.\nDal telefono o dal PC apri il link \"strava/connect\" del tuo backend e premi Autorizza."
                        : "Per la scheda corsa serve il backend."), Ui.weightV(1));
                setUpdated(0, true);
                return;
            }
            setUpdated(saved, true);
            render(s, o.optJSONObject("garmin"));
        });
    }

    // ------------------------------------------------------------------ attributi calcolati in app

    /** Recupero 0-100 da Garmin: stato HRV, punteggio sonno, Body Battery massima, battito a riposo vs media 7 gg. */
    private static int recovery(JSONObject g) {
        if (g == null) return -1;
        double sum = 0; int n = 0;
        String st = g.optString("hrvStatus", "").toUpperCase(Locale.ROOT);
        if (!st.isEmpty() && !st.equals("NULL")) { sum += st.equals("BALANCED") ? 85 : st.equals("UNBALANCED") ? 55 : st.equals("LOW") ? 35 : 25; n++; }
        if (g.optInt("sleepScore") > 0) { sum += g.optInt("sleepScore"); n++; }
        if (g.optInt("bodyBatteryHigh") > 0) { sum += g.optInt("bodyBatteryHigh"); n++; }
        int rhr = g.optInt("restingHr"), rhr7 = g.optInt("restingHr7");
        if (rhr > 0 && rhr7 > 0) { sum += Math.max(0, Math.min(100, 75 - (rhr - rhr7) * 8)); n++; }
        return n == 0 ? -1 : (int) Math.round(sum / n);
    }

    /** Forma 0-100 dal rapporto carico acuto/cronico: il massimo nella zona 0.9–1.3. */
    private static int form(JSONObject load) {
        if (load == null) return 50;
        int idle = load.optInt("idleDays");
        if (idle >= 21) return 20;
        if (idle >= 10) return 35;
        if (load.optDouble("chronic") <= 0) return 50;
        double r = load.optDouble("ratio");
        if (r > 1.5) return 40;
        if (r > 1.3) return 70;
        if (r >= 0.9) return 90;
        if (r >= 0.8) return 75;
        return 55;
    }

    private void render(JSONObject s, JSONObject g) {
        body.removeAllViews();
        JSONObject attrs = s.optJSONObject("attributes");
        JSONObject now = attrs != null ? attrs.optJSONObject("now") : null;
        JSONObject prev = attrs != null ? attrs.optJSONObject("prev") : null;
        if (now == null) now = new JSONObject();
        if (prev == null) prev = new JSONObject();
        JSONObject raw = now.optJSONObject("raw");
        if (raw == null) raw = new JSONObject();
        JSONObject load = s.optJSONObject("load");
        int rec = recovery(g);
        float[] vNow = {now.optInt("speed"), now.optInt("endurance"), now.optInt("hill"), now.optInt("consistency"), rec >= 0 ? rec : 50, form(load)};
        float[] vPrev = {prev.optInt("speed"), prev.optInt("endurance"), prev.optInt("hill"), prev.optInt("consistency"), rec >= 0 ? rec : 50, form(load)};
        float total = 0;
        for (float v : vNow) total += v;
        int score = Math.round(total / vNow.length);

        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);

        // ---- sinistra
        LinearLayout left = Ui.col(a);
        left.addView(stat("⚡ VELOCITÀ", vNow[0], vPrev[0], "VDOT " + fmt(raw.optDouble("vdot", Double.NaN)) + predict10k(s)));
        left.addView(Ui.space(a, 1, 8));
        left.addView(stat("🫀 RESISTENZA", vNow[1], vPrev[1], "Lungo " + fmt(raw.optDouble("longest", Double.NaN)) + " km · " + fmt(raw.optDouble("kmWeek", Double.NaN)) + " km/sett"));
        left.addView(Ui.space(a, 1, 8));
        left.addView(stat("⛰ SALITA", vNow[2], vPrev[2], fmt(raw.optDouble("elevPerKm", Double.NaN)) + " m D+/km · " + raw.optInt("elevWeek") + " m/sett"));
        row.addView(left, new LinearLayout.LayoutParams(dp(240), ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- centro: esagono + avatar
        FrameLayout center = new FrameLayout(a);
        RadarView radar = new RadarView(a);
        radar.set(NAMES, vNow, vPrev, dp(52));
        center.addView(radar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout mid = Ui.col(a);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView photo = new ImageView(a);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Ui.SURFACE_2);
        circle.setStroke(dp(3), ORANGE);
        photo.setBackground(circle);
        photo.setClipToOutline(true);
        photo.setPadding(dp(3), dp(3), dp(3), dp(3));
        JSONObject ath = s.optJSONObject("athlete");
        Img.load(photo, ath.optString("photo"), 300);
        mid.addView(photo, new LinearLayout.LayoutParams(dp(80), dp(80)));
        TextView lvl = Ui.bold(a, "LV " + s.optInt("level", 1) + "  ·  SCORE " + score, 11, 0xFF000000);
        lvl.setPadding(dp(8), dp(2), dp(8), dp(2));
        lvl.setBackground(Ui.round(Ui.ACCENT, dp(8)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = -dp(8);
        mid.addView(lvl, lp);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.gravity = Gravity.CENTER;
        center.addView(mid, mp);
        row.addView(center, new LinearLayout.LayoutParams(0, dp(270), 1));

        // ---- destra
        LinearLayout right = Ui.col(a);
        right.addView(stat("📅 COSTANZA", vNow[3], vPrev[3], fmt(raw.optDouble("runsWeek", Double.NaN)) + " uscite/sett · anno " + String.format(Locale.ITALY, "%,.0f km", s.optDouble("yearKm", 0))));
        right.addView(Ui.space(a, 1, 8));
        String recTxt;
        if (g == null) recTxt = "Garmin non collegato";
        else {
            StringBuilder r = new StringBuilder();
            if (g.optInt("restingHr") > 0) r.append("Riposo ").append(g.optInt("restingHr")).append(" bpm");
            if (g.optInt("hrvLast") > 0) r.append(r.length() > 0 ? " · " : "").append("HRV ").append(g.optInt("hrvLast"));
            if (g.optInt("sleepScore") > 0) r.append(r.length() > 0 ? " · " : "").append("sonno ").append(g.optInt("sleepScore"));
            recTxt = r.length() > 0 ? r.toString() : "dati Garmin in arrivo";
        }
        right.addView(stat("🔋 RECUPERO", vNow[4], vPrev[4], recTxt));
        right.addView(Ui.space(a, 1, 8));
        right.addView(stat("📈 FORMA", vNow[5], vPrev[5], load != null ? Ui.or(load.optString("status"), "carico n/d") : "carico n/d"));
        row.addView(right, new LinearLayout.LayoutParams(dp(240), ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(row);

        // ---- striscia: VO2max, anno, mese, scarpe
        LinearLayout strip = Ui.row(a);
        strip.setPadding(0, dp(6), 0, 0);
        double vd = s.optDouble("vdot", 0);
        String vt = s.optString("vdotTrend");
        strip.addView(vo2Tile(g, vd, vt), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        strip.addView(Ui.space(a, 8, 1));
        int year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        double yk = s.optDouble("yearKm", 0), pk = s.optDouble("prevYearToDateKm", 0);
        String ycmp = pk > 0 ? (yk >= pk ? "▲ " : "▼ ") + Math.round(Math.abs(yk - pk) / pk * 100) + "% vs " + (year - 1) + " a oggi" : s.optInt("yearRuns") + " uscite";
        strip.addView(mini("📆 Km " + year, String.format(Locale.ITALY, "%,.0f", yk), ycmp, yk >= pk ? Ui.GREEN : Ui.ORANGE),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        strip.addView(Ui.space(a, 8, 1));
        String mese = new java.text.SimpleDateFormat("MMMM", Locale.ITALY).format(new java.util.Date());
        strip.addView(mini("🗓 Km " + mese, String.format(Locale.ITALY, "%,.1f", s.optDouble("monthKm", 0)), s.optInt("monthRuns") + " uscite questo mese", Ui.TEXT),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        strip.addView(Ui.space(a, 8, 1));
        JSONArray shoes = s.optJSONArray("shoes");
        JSONObject shoe = null;
        // le scarpe arrivano già ordinate: prima quelle usate di recente
        if (shoes != null && shoes.length() > 0) shoe = shoes.optJSONObject(0);
        int sk = shoe != null ? shoe.optInt("km") : 0;
        strip.addView(mini("👟 Attrezzatura", shoe != null ? sk + " km" : "–",
                shoe != null ? shoe.optString("name") + (sk >= 700 ? " · da cambiare" : sk >= 550 ? " · quasi a fine vita" : "") + (shoes.length() > 1 ? " · +" + (shoes.length() - 1) : "") : "aggiungi le scarpe su Strava",
                sk >= 700 ? Ui.RED : sk >= 550 ? Ui.ORANGE : Ui.TEXT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        JSONObject gym = s.optJSONObject("gym");
        if (gym != null && (gym.optInt("month") > 0 || gym.optInt("prevMonth") > 0)) {
            strip.addView(Ui.space(a, 8, 1));
            int gm = gym.optInt("month"), gp = gym.optInt("prevMonth");
            strip.addView(mini("🏋 Palestra · 30 gg", gm + " sedute",
                    gym.optInt("week") + " questa sett. · " + gym.optInt("minutesMonth") + " min" + (gm != gp ? (gm > gp ? " · ▲" : " · ▼") + Math.abs(gm - gp) : ""),
                    gm >= gp ? Ui.GREEN : Ui.ORANGE), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        body.addView(strip);

        // ---- verdetto
        JSONObject v = s.optJSONObject("verdict");
        String status = v != null ? Ui.or(v.optString("status"), "Stabile") : "Stabile";
        boolean up = status.startsWith("Stai"), down = status.startsWith("In calo");
        int col = up ? Ui.GREEN : down ? Ui.RED : Ui.ACCENT;
        LinearLayout vb = Ui.row(a);
        vb.setGravity(Gravity.CENTER_VERTICAL);
        vb.setPadding(dp(14), dp(8), dp(14), dp(8));
        Ui.focusable(vb, 12, Ui.SURFACE);
        first = vb;
        vb.addView(Ui.bold(a, (up ? "▲ " : down ? "▼ " : "● ") + status.toUpperCase(Locale.ROOT), 16, col));
        vb.addView(Ui.space(a, 14, 1));
        StringBuilder sb = new StringBuilder();
        JSONArray rs = v != null ? v.optJSONArray("reasons") : null;
        for (int i = 0; rs != null && i < Math.min(3, rs.length()); i++) {
            JSONObject r = rs.optJSONObject(i);
            if (r == null) continue;
            if (sb.length() > 0) sb.append("   ·   ");
            sb.append(r.optBoolean("good") ? "✓ " : "✗ ").append(r.optString("text"));
        }
        if (sb.length() == 0) sb.append("Nessuna variazione importante rispetto alle 6 settimane precedenti");
        vb.addView(Ui.lines(Ui.text(a, sb.toString(), 11, Ui.TEXT), 2), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        vb.addView(Ui.text(a, "  Dettagli ›", 12, Ui.ACCENT));
        vb.setOnClickListener(x -> a.open(new RunDetailScreen(a)));
        LinearLayout.LayoutParams vlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(6);
        body.addView(vb, vlp);
        // salute da Garmin: HRV, battiti, sonno, recupero
        LinearLayout hb = Ui.row(a);
        hb.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.focusable(hb, 12, 0xFF3A1E26);
        hb.addView(Ui.bold(a, "❤️  Salute", 14, Ui.TEXT));
        hb.addView(Ui.text(a, "   HRV, battiti, sonno, stress, peso, recupero e consigli", 11, Ui.MUTED), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        hb.addView(Ui.text(a, "  Apri ›", 12, Ui.ACCENT));
        hb.setOnClickListener(x -> a.open(new HealthScreen(a)));
        LinearLayout.LayoutParams hlp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(6);
        body.addView(hb, hlp);

        // equilibrio degli allenamenti nelle ultime 4 settimane
        JSONObject mix = s.optJSONObject("runMix");
        if (mix != null && mix.length() > 0) {
            int tot = 0, q = 0, easy = 0;
            StringBuilder sb2 = new StringBuilder("🧩 Ultime 4 settimane: ");
            for (String k : new String[]{"Scarico", "Lento", "Lungo", "Qualità", "Gara"}) {
                int n = mix.optInt(k);
                if (n == 0) continue;
                tot += n;
                if (k.equals("Qualità") || k.equals("Gara")) q += n; else easy += n;
                sb2.append(n).append(" ").append(k.toLowerCase(Locale.ROOT)).append(" · ");
            }
            String advice = tot == 0 ? "" : q * 100 / tot > 35 ? "troppa intensità: aggiungi uscite lente e scarico"
                    : q == 0 && tot >= 4 ? "tutto lento: inserisci un lavoro di qualità a settimana"
                    : "buon equilibrio (circa 80% facile, 20% qualità)";
            TextView mt = Ui.oneLine(Ui.bold(a, sb2.toString() + advice, 10, Ui.TEXT));
            mt.setPadding(0, dp(4), 0, 0);
            body.addView(mt);
        }
        TextView note = Ui.text(a, "Valori 0-100 calcolati dalle tue corse · linea tratteggiata = 6 settimane precedenti · VO₂max da Garmin Connect", 9, Ui.FAINT);
        note.setPadding(0, dp(4), 0, 0);
        body.addView(note);
    }

    /** VO2max ufficiale Garmin (se c'è), altrimenti la stima VDOT dalle corse. */
    static String[] vo2(JSONObject g, double vd, String vt) {
        double gv = g != null ? g.optDouble("vo2max", 0) : 0;
        if (gv > 0) {
            String d = g.optString("vo2maxDate", "");
            String when = d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : "";
            String trend = "";
            JSONArray t = g.optJSONArray("vo2maxTrend");
            if (t != null && t.length() >= 2) {
                double a0 = t.optJSONObject(0).optDouble("v"), a1 = t.optJSONObject(t.length() - 1).optDouble("v");
                trend = a1 > a0 ? " · ▲ in crescita" : a1 < a0 ? " · ▼ in calo" : " · stabile";
            }
            String cat = gv >= 49 ? "eccellente" : gv >= 43 ? "buono" : gv >= 37 ? "nella media" : "da migliorare";
            return new String[]{"🫁 VO₂max Garmin", String.format(Locale.ITALY, gv == Math.floor(gv) ? "%.0f" : "%.1f", gv),
                    cat + (when.isEmpty() ? "" : " · " + when) + (g.optBoolean("vo2maxManual") ? " (a mano)" : "") + trend, "G"};
        }
        return new String[]{"🫁 VO₂max (stima)", vd > 0 ? String.format(Locale.ITALY, "%.1f", vd) : "–",
                vt.isEmpty() ? "da corse con battito" : (vt.equals("in crescita") ? "▲ " : vt.equals("in calo") ? "▼ " : "● ") + vt, vt.equals("in calo") ? "O" : "G"};
    }

    private View vo2Tile(JSONObject g, double vd, String vt) {
        String[] v = vo2(g, vd, vt);
        return mini(v[0], v[1], v[2], v[3].equals("O") ? Ui.ORANGE : Ui.GREEN);
    }

    private View mini(String label, String value, String sub, int color) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(5), dp(10), dp(5));
        c.setBackground(Ui.round(Ui.SURFACE, dp(12)));
        c.addView(Ui.oneLine(Ui.bold(a, label, 10, Ui.MUTED)));
        c.addView(Ui.oneLine(Ui.bold(a, value, 17, color)));
        c.addView(Ui.oneLine(Ui.text(a, sub, 9, Ui.FAINT)));
        return c;
    }

    private View stat(String label, float val, float prevVal, String sub) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        c.setBackground(Ui.roundStroke(Ui.SURFACE, dp(14), dp(1), Ui.LINE));
        LinearLayout top = Ui.row(a);
        top.addView(Ui.bold(a, label, 11, Ui.MUTED), Ui.weight(1));
        int d = Math.round(val - prevVal);
        top.addView(Ui.bold(a, d > 0 ? "▲ " + d : d < 0 ? "▼ " + (-d) : "=", 11, d > 0 ? Ui.GREEN : d < 0 ? Ui.RED : Ui.FAINT));
        c.addView(top);
        LinearLayout mid = Ui.row(a);
        mid.setGravity(Gravity.CENTER_VERTICAL);
        mid.addView(Ui.bold(a, String.valueOf(Math.round(val)), 24, val >= 70 ? Ui.GREEN : val >= 45 ? Ui.ACCENT : Ui.ORANGE));
        mid.addView(Ui.space(a, 8, 1));
        LinearLayout bar = Ui.row(a);
        View f = new View(a);
        f.setBackground(Ui.round(ORANGE, dp(3)));
        View e = new View(a);
        e.setBackground(Ui.round(Ui.SURFACE_2, dp(3)));
        bar.addView(f, new LinearLayout.LayoutParams(0, dp(6), Math.max(1, val)));
        bar.addView(e, new LinearLayout.LayoutParams(0, dp(6), Math.max(1, 100 - val)));
        mid.addView(bar, Ui.weight(1));
        c.addView(mid);
        c.addView(Ui.oneLine(Ui.text(a, sub, 10, Ui.FAINT)));
        return c;
    }

    private static String predict10k(JSONObject s) {
        JSONObject p = s.optJSONObject("predictions");
        if (p == null) return "";
        for (Iterator<String> it = p.keys(); it.hasNext(); ) {
            String k = it.next();
            if (k.startsWith("10")) return " · 10 km in " + RunDetailScreen.time(p.optLong(k));
        }
        return "";
    }

    private static String fmt(double v) {
        if (Double.isNaN(v)) return "–";
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.ITALY, "%.1f", v);
    }
}
