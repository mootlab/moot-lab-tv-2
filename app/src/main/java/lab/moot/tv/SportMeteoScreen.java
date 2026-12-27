package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * 🌦 Meteo per correre e pedalare: oggi con l'ora migliore e "dopo il lavoro", luce, vento per la bici
 * (da che parte partire), caldo/freddo, aria e pollini; poi la settimana giorno per giorno.
 */
public class SportMeteoScreen extends Screen {

    private static final int C = 0xFF4FC3F7;
    private LinearLayout body;
    private View first;

    public SportMeteoScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🌦 Meteo per allenarsi", "Oggi e la settimana · ora migliore per uscire, vento per la bici, luce, aria · Verona est", C));
        LinearLayout bar = Ui.row(a);
        bar.addView(Ui.chip(a, "🌤 Meteo completo", v -> a.open(new WeatherScreen(a))));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "🏅 Profilo atleta", v -> a.open(new CoachScreen(a))));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "🎯 Obiettivi e piano", v -> a.open(new TrainScreen(a))));
        main.addView(bar);
        main.addView(Ui.space(a, 1, 8));
        ScrollView sc = new ScrollView(a);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico le previsioni…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/sportmeteo", 30 * 60_000, (o, saved) -> {
            if (o == null || o.optJSONArray("days") == null || o.optJSONArray("days").length() == 0) return;
            setUpdated(o.optLong("at", saved), true);
            render(o.optJSONArray("days"));
        });
    }

    private static String icon(int c) { return c == 0 ? "☀️" : c <= 2 ? "🌤" : c == 3 ? "☁️" : c <= 48 ? "🌫" : c <= 67 ? "🌧" : c <= 77 ? "🌨" : c <= 82 ? "🌦" : c <= 86 ? "🌨" : "⛈"; }
    private static int scoreCol(int s) { return s >= 70 ? Ui.GREEN : s >= 45 ? Ui.ORANGE : 0xFFFF5A5A; }

    private void render(JSONArray days) {
        body.removeAllViews();
        first = null;
        JSONObject d = days.optJSONObject(0);
        LinearLayout row = Ui.row(a);
        JSONObject b = d.optJSONObject("best"), af = d.optJSONObject("after");
        row.addView(box("Ora migliore oggi", b != null ? b.optInt("h") + ":00" : "–", b != null ? b.optInt("t") + "° · pioggia " + b.optInt("rain") + "%" : "", b != null ? scoreCol(b.optInt("score")) : Ui.MUTED), Ui.weightW(1));
        row.addView(Ui.space(a, 8, 1));
        row.addView(box("Dopo il lavoro", af != null ? af.optInt("h") + ":00" : "–", af != null ? af.optInt("t") + "°" + (af.optBoolean("dark") ? " · 🔦 al buio" : "") : "", af != null ? scoreCol(af.optInt("score")) : Ui.MUTED), Ui.weightW(1));
        row.addView(Ui.space(a, 8, 1));
        double dl = d.optDouble("lightDelta", 0);
        row.addView(box("Luce", d.optString("sunrise") + " → " + d.optString("sunset"), d.optInt("light") / 60 + " h " + d.optInt("light") % 60 + " min" + (d.isNull("lightDelta") ? "" : String.format(Locale.ITALY, " · %+.1f min", dl)), 0xFFFFE08A), Ui.weightW(1));
        row.addView(Ui.space(a, 8, 1));
        row.addView(box("Vento", d.optInt("wind") + " km/h", "da " + d.optString("windFrom") + " (" + d.optString("windName") + ")", C), Ui.weightW(1));
        add(row);

        LinearLayout t = Ui.panel(a);
        Ui.focusable(t, 14, Ui.SURFACE);
        t.addView(Ui.bold(a, "💡 Consigli per oggi", 18, Ui.TEXT));
        JSONArray tips = d.optJSONArray("tips");
        for (int i = 0; tips != null && i < tips.length(); i++) t.addView(Ui.lines(Ui.text(a, tips.optString(i), 16, Ui.TEXT), 3));
        if (!d.isNull("pm10") || !d.isNull("pollen")) t.addView(Ui.text(a, "Aria: PM10 fino a " + d.optInt("pm10") + " µg/m³" + (d.optInt("pollen") > 0 ? " · pollini " + d.optInt("pollen") + " (" + d.optString("pollenWhich") + ")" : ""), 14, Ui.MUTED));
        // le ore di oggi: barre colorate (0-100)
        JSONArray hrs = d.optJSONArray("hours");
        if (hrs != null && hrs.length() > 0) {
            LinearLayout bars = Ui.row(a);
            bars.setGravity(Gravity.BOTTOM);
            for (int i = 0; i < hrs.length(); i++) {
                JSONArray hh = hrs.optJSONArray(i);
                LinearLayout col = Ui.col(a);
                col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
                View v = new View(a);
                v.setBackground(Ui.round(scoreCol(hh.optInt(4)), dp(3)));
                col.addView(v, new LinearLayout.LayoutParams(dp(18), dp(8 + hh.optInt(4) * 0.6f)));
                col.addView(Ui.text(a, hh.optInt(0) + "", 11, hh.optInt(5) == 1 ? Ui.MUTED : Ui.FAINT));
                bars.addView(col, Ui.weightW(1));
            }
            t.addView(Ui.space(a, 1, 6));
            t.addView(bars, new LinearLayout.LayoutParams(-1, dp(90)));
            t.addView(Ui.text(a, "Barre: quanto è adatta ogni ora (pioggia, freddo o caldo percepito, vento, buio). Ore grigie = buio.", 12, Ui.FAINT));
        }
        add(t);

        body.addView(SportViews.section(a, "📅 La settimana"));
        for (int i = 0; i < days.length(); i++) {
            JSONObject x = days.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(14), dp(8), dp(14), dp(8));
            Ui.focusable(r, 12, Ui.SURFACE);
            r.addView(Ui.bold(a, (i == 0 ? "Oggi" : x.optString("wd")), 18, Ui.TEXT), new LinearLayout.LayoutParams(dp(130), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.text(a, Ui.emo(icon(x.optInt("code"))), 24, Ui.TEXT), new LinearLayout.LayoutParams(dp(50), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.bold(a, x.optInt("tmin") + "° / " + x.optInt("tmax") + "°", 18, Ui.TEXT), new LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.text(a, "💧 " + x.optInt("rain") + "%", 16, x.optInt("rain") >= 60 ? Ui.ORANGE : Ui.MUTED), new LinearLayout.LayoutParams(dp(90), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.text(a, "💨 " + x.optInt("wind") + " km/h da " + x.optString("windFrom"), 16, Ui.MUTED), Ui.weightW(1));
            JSONObject bb = x.optJSONObject("best");
            r.addView(Ui.bold(a, bb != null ? "meglio alle " + bb.optInt("h") + ":00" : "", 17, bb != null ? scoreCol(bb.optInt("score")) : Ui.MUTED));
            add(r);
        }
    }

    private View box(String label, String v, String sub, int color) {
        LinearLayout b = Ui.col(a);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(8), dp(10), dp(8), dp(10));
        Ui.focusable(b, 14, Ui.SURFACE);
        if (first == null) first = b;
        b.addView(Ui.text(a, label, 14, Ui.MUTED));
        b.addView(Ui.bold(a, v, 26, color));
        TextView s = Ui.lines(Ui.text(a, sub, 13, Ui.FAINT), 2);
        s.setGravity(Gravity.CENTER_HORIZONTAL);
        b.addView(s);
        return b;
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, 0);
        body.addView(v, lp);
    }
}
