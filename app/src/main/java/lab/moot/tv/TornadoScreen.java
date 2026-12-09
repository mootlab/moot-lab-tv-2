package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Tornado: allerte attive negli USA (NWS), tornado segnalati oggi e ieri (NOAA SPC) sulla mappa,
 * trombe d'aria in Italia, in Europa e nel mondo dalle notizie.
 */
public class TornadoScreen extends Screen {

    private static final int COLOR = 0xFF9B59B6;
    private LinearLayout left, mid, right;
    private WorldMapView map;
    private View first;

    public TornadoScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🌪 Tornado e trombe d'aria", "Allerte USA in corso (NWS) · tornado segnalati oggi e ieri (NOAA) · Italia ed Europa dalle notizie · ogni 15 minuti", COLOR));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.col(a);
        mid = Ui.col(a);
        right = Ui.col(a);
        cols.addView(scroll(left), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        cols.addView(Ui.space(a, 10, 1));
        LinearLayout centre = Ui.col(a);
        map = new WorldMapView(a);
        centre.addView(map, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170)));
        centre.addView(scroll(mid), Ui.weightV(1));
        cols.addView(centre, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.15f));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(scroll(right), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico i dati…"));
        return root;
    }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setFocusable(false);
        s.setVerticalScrollBarEnabled(false);
        s.addView(l);
        return s;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        Backend.api("/api/tornado", 10 * 60_000, (o, saved) -> {
            if (o == null) return;
            setUpdated(o.optLong("at", saved), true);
            render(o);
        });
    }

    private LinearLayout card(int bg) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(6), dp(10), dp(6));
        Ui.focusable(c, 10, bg);
        if (first == null) first = c;
        return c;
    }

    private void add(LinearLayout box, View v) {
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(5));
        box.addView(v, lp);
    }

    private void render(JSONObject o) {
        if (left.hasFocus() || mid.hasFocus() || right.hasFocus()) return;
        first = null;
        left.removeAllViews();
        mid.removeAllViews();
        right.removeAllViews();
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM · HH:mm", Locale.ITALY);

        // ---- notizie: Italia, Europa, mondo
        news(left, "🇮🇹 Trombe d'aria in Italia", o.optJSONArray("italy"), f);
        news(left, "🇪🇺 Europa", o.optJSONArray("europe"), f);

        // ---- USA: segnalazioni SPC sulla mappa
        JSONArray td = o.optJSONArray("today"), yd = o.optJSONArray("yesterday");
        List<WorldMapView.Dot> dots = new ArrayList<>();
        int nt = td == null ? 0 : td.length(), ny = yd == null ? 0 : yd.length();
        mid.addView(SportViews.section(a, "🇺🇸 Tornado segnalati negli USA · oggi " + nt + " · ieri " + ny));
        for (JSONArray arr : new JSONArray[]{td, yd}) {
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject x = arr.optJSONObject(i);
                boolean today = "today".equals(x.optString("day"));
                dots.add(new WorldMapView.Dot(x.optDouble("lat"), x.optDouble("lon"), 4.5, today ? 0xFFE74C3C : 0xFFF39C12));
                if (i >= 25) continue;
                LinearLayout c = card(Ui.SURFACE);
                String sc = x.optString("scale");
                String t = x.optString("time");
                if (t.length() == 4) t = t.substring(0, 2) + ":" + t.substring(2) + " UTC";
                c.addView(Ui.oneLine(Ui.bold(a, (today ? "🔴 oggi " : "🟠 ieri ") + t + " · " + x.optString("place") + ", " + x.optString("state") + (sc.isEmpty() || "UNK".equals(sc) ? "" : " · " + sc), 12, Ui.TEXT)));
                if (!x.optString("note").isEmpty()) c.addView(Ui.lines(Ui.text(a, x.optString("note"), 10, Ui.MUTED), 2));
                add(mid, c);
            }
        }
        if (nt + ny == 0) mid.addView(Ui.text(a, "Nessun tornado segnalato negli USA tra ieri e oggi.", 12, Ui.FAINT));
        map.setDots(dots);

        // ---- allerte NWS
        JSONArray al = o.optJSONArray("alerts");
        right.addView(SportViews.section(a, "⚠️ Allerte attive USA · " + (al == null ? 0 : al.length())));
        if (al == null || al.length() == 0) right.addView(Ui.text(a, "Nessuna allerta tornado attiva adesso negli Stati Uniti.", 12, Ui.GREEN));
        for (int i = 0; al != null && i < al.length(); i++) {
            JSONObject x = al.optJSONObject(i);
            boolean w = x.optBoolean("warning");
            LinearLayout c = card(w ? 0xFF3A1414 : Ui.SURFACE);
            c.addView(Ui.bold(a, x.optString("event"), 12, w ? Ui.RED : Ui.ORANGE));
            c.addView(Ui.lines(Ui.text(a, x.optString("area"), 11, Ui.MUTED), 2));
            add(right, c);
        }
        news(right, "🌍 Nel mondo", o.optJSONArray("world"), f);
        right.addView(Ui.text(a, "Watch = condizioni favorevoli; Warning = tornado avvistato o al radar. Fonti: NOAA SPC, National Weather Service, notizie.", 10, Ui.FAINT));
    }

    private void news(LinearLayout box, String title, JSONArray l, SimpleDateFormat f) {
        box.addView(SportViews.section(a, title));
        if (l == null || l.length() == 0) { box.addView(Ui.text(a, "Nessuna notizia negli ultimi giorni.", 11, Ui.FAINT)); return; }
        for (int i = 0; i < Math.min(8, l.length()); i++) {
            JSONObject x = l.optJSONObject(i);
            LinearLayout c = card(Ui.SURFACE);
            c.addView(Ui.lines(Ui.bold(a, x.optString("title"), 12, Ui.TEXT), 3));
            c.addView(Ui.oneLine(Ui.text(a, x.optString("src") + " · " + f.format(new Date(x.optLong("at"))), 10, Ui.MUTED)));
            add(box, c);
        }
    }
}
