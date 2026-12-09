package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** Farmacie di turno (Federfarma Verona) dalla più vicina a casa, e quelle aperte adesso. OK su una farmacia = QR per chiamarla. */
public class PharmacyScreen extends Screen {

    private static final int GREEN = 0xFF22C55E;
    private LinearLayout duty, open, detail;
    private View first;
    private long loadedAt;

    public PharmacyScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("💊 Farmacie di turno", "Dalla più vicina a casa · turni Federfarma Verona (dalle 9 alle 9) · OK per chiamare col telefono", GREEN));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        duty = col(cols, 1.25f);
        cols.addView(Ui.space(a, 12, 1));
        open = col(cols, 1f);
        cols.addView(Ui.space(a, 12, 1));
        detail = Ui.panel(a);
        cols.addView(detail, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.8f));
        duty.addView(empty("Cerco le farmacie di turno…"));
        detail.addView(Ui.bold(a, "Scegli una farmacia", 15, Ui.TEXT));
        detail.addView(Ui.text(a, "Qui compare il QR: inquadralo col telefono e parte la chiamata.\n\nDi notte la farmacia di turno può servire dallo sportello: suona il campanello.\n\nPer un'emergenza chiama il 112.", 12, Ui.MUTED));
        return root;
    }

    private LinearLayout col(LinearLayout cols, float w) {
        ScrollView s = new ScrollView(a);
        s.setFocusable(false);
        LinearLayout c = Ui.col(a);
        s.addView(c);
        cols.addView(s, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w));
        return c;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/pharmacies?lat=" + Config.LAT + "&lon=" + Config.LON, 10 * 60_000, (o, s) -> render(o));
    }

    private void render(JSONObject o) {
        duty.removeAllViews();
        open.removeAllViews();
        first = null;
        if (o == null || o.has("error")) { duty.addView(empty("Turni non disponibili ora. Riprovo tra poco.")); return; }
        setUpdated(o.optLong("at"), true);
        duty.addView(SportViews.section(a, "🟢 Di turno adesso · aperte giorno e notte"));
        JSONArray d = o.optJSONArray("duty");
        for (int i = 0; d != null && i < Math.min(14, d.length()); i++) duty.addView(row(d.optJSONObject(i), true));
        if (d == null || d.length() == 0) duty.addView(Ui.text(a, "Nessuna farmacia di turno trovata ora", 12, Ui.FAINT));
        open.addView(SportViews.section(a, "🕘 Aperte adesso (orario normale) · " + o.optString("now")));
        JSONArray op = o.optJSONArray("open");
        for (int i = 0; op != null && i < op.length(); i++) open.addView(row(op.optJSONObject(i), false));
        if (op == null || op.length() == 0) open.addView(Ui.text(a, "Adesso sono aperte solo quelle di turno", 12, Ui.FAINT));
        if (d != null && d.length() > 0) show(d.optJSONObject(0));
    }

    private View row(JSONObject x, boolean onDuty) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(10), dp(7), dp(10), dp(7));
        Ui.focusable(r, 10, onDuty ? 0xFF14261A : Ui.SURFACE);
        if (first == null) first = r;
        LinearLayout t = Ui.col(a);
        t.addView(Ui.oneLine(Ui.bold(a, title(x.optString("name")), 13, Ui.TEXT)));
        String where = x.optString("address") + (x.optString("place").isEmpty() ? "" : " · " + title(x.optString("place"))) + (x.optString("city").equalsIgnoreCase("VERONA") ? "" : " · " + title(x.optString("city")));
        t.addView(Ui.oneLine(Ui.text(a, title(where), 11, Ui.MUTED)));
        t.addView(Ui.oneLine(Ui.text(a, "☎ " + x.optString("phone") + (x.optString("hours").isEmpty() ? "" : "  ·  " + x.optString("hours")), 11, onDuty ? GREEN : Ui.FAINT)));
        r.addView(t, Ui.weightW(1));
        r.addView(Ui.bold(a, String.format(Locale.ITALY, "%.1f km", x.optDouble("km")), 14, onDuty ? GREEN : Ui.ACCENT));
        r.setOnFocusChangeListener((v, has) -> { if (has) show(x); });
        r.setOnClickListener(v -> show(x));
        LinearLayout w = Ui.col(a);
        w.addView(r);
        w.addView(Ui.space(a, 1, 5));
        return w;
    }

    private void show(JSONObject x) {
        detail.removeAllViews();
        detail.addView(Ui.bold(a, title(x.optString("name")), 16, Ui.TEXT));
        detail.addView(Ui.text(a, title(x.optString("address") + ", " + x.optString("city")) + String.format(Locale.ITALY, "\n%.1f km da casa", x.optDouble("km")), 12, Ui.MUTED));
        detail.addView(Ui.light(a, x.optString("phone"), 30, GREEN));
        String tel = x.optString("phone").replaceAll("[^0-9+]", "");
        if (!tel.isEmpty()) {
            ImageView qr = new ImageView(a);
            try { qr.setImageBitmap(Ui.qr("tel:" + tel, dp(150))); } catch (Exception ignored) { }
            qr.setBackgroundColor(0xFFFFFFFF);
            qr.setPadding(dp(6), dp(6), dp(6), dp(6));
            detail.addView(qr, new LinearLayout.LayoutParams(dp(160), dp(160)));
            detail.addView(Ui.text(a, "📱 Inquadra per chiamare", 11, Ui.FAINT));
        }
        ImageView map = new ImageView(a);
        String q = x.optDouble("lat") + "," + x.optDouble("lng");
        try { map.setImageBitmap(Ui.qr("https://maps.google.com/?q=" + q, dp(110))); } catch (Exception ignored) { }
        map.setBackgroundColor(0xFFFFFFFF);
        map.setPadding(dp(5), dp(5), dp(5), dp(5));
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(110), dp(110));
        mp.setMargins(0, dp(8), 0, 0);
        detail.addView(map, mp);
        detail.addView(Ui.text(a, "🗺 Inquadra per la strada", 11, Ui.FAINT));
    }

    /** "FARMACIA SAN FERMO" → "Farmacia San Fermo". */
    static String title(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase(Locale.ITALY).split(" ")) {
            if (b.length() > 0) b.append(' ');
            if (w.matches("(snc|sas|srl|s\\.n\\.c\\.|s\\.a\\.s\\.|s\\.r\\.l\\.)")) b.append(w.toUpperCase(Locale.ITALY));
            else if (!w.isEmpty()) b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }
}
