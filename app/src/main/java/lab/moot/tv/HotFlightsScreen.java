package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Voli più seguiti su Flightradar24 e aerei militari o di Stato in volo vicino all'Italia:
 * per ognuno spiego perché è interessante (emergenza, volo di Stato, militare, jet privato, aereo raro) e un QR per seguirlo.
 */
public class HotFlightsScreen extends Screen {

    private LinearLayout list, detail;
    private View first;

    public HotFlightsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🔥 Voli più seguiti", "I più guardati su Flightradar24 adesso · militari e voli di Stato vicino all'Italia · OK per capire perché", 0xFFFF7043));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        list = Ui.col(a);
        sv.addView(list);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.25f));
        cols.addView(Ui.space(a, 12, 1));
        detail = Ui.panel(a);
        cols.addView(detail, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Carico i voli…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); if (!list.hasFocus()) refresh(); }

    @Override
    public void refresh() {
        Backend.api("/api/hotflights", 80_000, (o, saved) -> {
            if (o == null) return;
            setUpdated(o.optLong("at", saved), true);
            if (!list.hasFocus()) render(o);
        });
    }

    private void render(JSONObject o) {
        list.removeAllViews();
        first = null;
        JSONArray top = o.optJSONArray("top");
        list.addView(SportViews.section(a, "🔥 I più seguiti su Flightradar24"));
        if (top == null || top.length() == 0) list.addView(Ui.text(a, "Flightradar24 non risponde ora: sotto trovi comunque militari e voli di Stato.", 11, Ui.FAINT));
        for (int i = 0; top != null && i < top.length(); i++) {
            JSONObject x = top.optJSONObject(i);
            String route = x.optString("from").isEmpty() && x.optString("to").isEmpty() ? "" : Ui.or(x.optString("from"), "?") + " → " + Ui.or(x.optString("to"), "?");
            add(x, (i + 1) + ". " + flag(x) + Ui.or(x.optString("flight"), x.optString("cs")) + (x.optString("cs").isEmpty() || x.optString("cs").equals(x.optString("flight")) ? "" : " · " + x.optString("cs")),
                    model(x) + (route.isEmpty() ? "" : " · " + route),
                    x.optInt("clicks") > 0 ? String.format(Locale.ITALY, "%,d 👀", x.optInt("clicks")) : "");
        }
        JSONArray mil = o.optJSONArray("mil");
        list.addView(SportViews.section(a, "🎖 Militari e voli di Stato vicino all'Italia"));
        if (mil == null || mil.length() == 0) list.addView(Ui.text(a, "Nessuno visibile adesso (molti volano col transponder spento).", 11, Ui.FAINT));
        for (int i = 0; mil != null && i < mil.length(); i++) {
            JSONObject x = mil.optJSONObject(i);
            add(x, flag(x) + x.optString("cs") + (x.optString("reg").isEmpty() || x.optString("reg").equals(x.optString("cs")) ? "" : " · " + x.optString("reg")),
                    model(x), x.optInt("km") + " km");
        }
    }

    /** Nome leggibile del modello: "B738" → nome completo; se c'è già una descrizione lunga la uso. */
    private static String model(JSONObject x) {
        String m = x.optString("model"), d = x.optString("desc"), t = x.optString("type");
        if (m.length() > 5) return m;
        if (d.length() > 5) return d;
        String code = !m.isEmpty() ? m : t;
        String n = FlightsScreen.typeName(code);
        return n.isEmpty() || n.equals(code) ? code : n + " (" + code + ")";
    }

    private static String flag(JSONObject x) { return x.optString("flag").isEmpty() ? "" : x.optString("flag") + " "; }

    private void add(JSONObject x, String title, String sub, String right) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(10), dp(6), dp(10), dp(6));
        String sq = x.optString("sq");
        boolean em = sq.equals("7700") || sq.equals("7600") || sq.equals("7500");
        Ui.focusable(r, 10, em ? 0xFF3A1414 : Ui.SURFACE);
        if (first == null) { first = r; show(x, title, sub); }
        LinearLayout t = Ui.col(a);
        t.addView(Ui.oneLine(Ui.bold(a, title, 13, em ? Ui.RED : Ui.TEXT)));
        t.addView(Ui.oneLine(Ui.text(a, sub, 11, Ui.MUTED)));
        JSONArray why = x.optJSONArray("why");
        if (why != null && why.length() > 0) t.addView(Ui.oneLine(Ui.text(a, why.optString(0), 11, Ui.ACCENT)));
        r.addView(t, Ui.weightW(1));
        if (!right.isEmpty()) r.addView(Ui.bold(a, right, 12, Ui.ACCENT));
        r.setOnFocusChangeListener((v, has) -> { if (has) show(x, title, sub); });
        r.setOnClickListener(v -> show(x, title, sub));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(5));
        list.addView(r, lp);
    }

    private void show(JSONObject x, String title, String sub) {
        detail.removeAllViews();
        detail.addView(Ui.lines(Ui.bold(a, "✈️ " + title, 17, Ui.TEXT), 2));
        detail.addView(Ui.lines(Ui.text(a, sub, 12, Ui.MUTED), 2));
        detail.addView(Ui.space(a, 1, 6));
        String model = model(x);
        if (!model.isEmpty()) detail.addView(Ui.text(a, "✈️ Modello: " + model + (x.optString("year").isEmpty() ? "" : " · costruito nel " + x.optString("year")), 13, Ui.TEXT));
        if (!x.optString("country").isEmpty()) detail.addView(Ui.text(a, x.optString("flag") + " Registrato in: " + x.optString("country"), 13, Ui.TEXT));
        if (!x.optString("reg").isEmpty()) detail.addView(Ui.text(a, "🔖 Immatricolazione: " + x.optString("reg"), 13, Ui.TEXT));
        String air = FlightsScreen.airline(x.optString("cs"));
        if (!air.isEmpty()) detail.addView(Ui.text(a, "🏢 Compagnia: " + air, 13, Ui.TEXT));
        detail.addView(Ui.text(a, "👤 Proprietario/operatore: " + Ui.or(x.optString("owner"), air.isEmpty() ? "non pubblico" : air), 13, x.optString("owner").isEmpty() && air.isEmpty() ? Ui.MUTED : Ui.TEXT));
        detail.addView(Ui.space(a, 1, 8));
        detail.addView(Ui.bold(a, "Perché è seguito", 14, Ui.ACCENT));
        JSONArray why = x.optJSONArray("why");
        for (int i = 0; why != null && i < why.length(); i++) detail.addView(Ui.text(a, "• " + why.optString(i), 13, Ui.TEXT));
        String sq = x.optString("sq");
        if (!sq.isEmpty()) detail.addView(Ui.text(a, "Squawk " + sq + " · " + FlightsScreen.squawkMeaning(sq), 12, Ui.MUTED));
        if (x.has("alt")) detail.addView(Ui.text(a, "Quota: " + ("ground".equals(x.optString("alt")) ? "a terra" : String.format(Locale.ITALY, "%,d m", Math.round(x.optInt("alt") * 0.3048))), 12, Ui.MUTED));
        String url = x.optString("url");
        if (!url.isEmpty()) {
            ImageView q = new ImageView(a);
            try { q.setImageBitmap(Ui.qr(url, dp(150))); } catch (Exception ignored) { }
            q.setBackgroundColor(0xFFFFFFFF);
            q.setPadding(dp(6), dp(6), dp(6), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(160), dp(160));
            lp.setMargins(0, dp(10), 0, dp(4));
            detail.addView(q, lp);
            detail.addView(Ui.text(a, "📱 Inquadra per seguirlo sul telefono", 11, Ui.FAINT));
        }
    }
}
