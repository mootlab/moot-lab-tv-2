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

import java.util.Calendar;

/** Pizze a domicilio: le nostre pizzerie con numeri, orari, "aperta adesso" e chi fa la mozzarella senza lattosio. OK = QR per chiamare. */
public class PizzaScreen extends Screen {

    private static final int RED = 0xFFE74C3C;
    private LinearLayout list, detail;
    private View first;

    public PizzaScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🍽 Cibo e negozi", "Pizzerie, cinese, locali, macellerie e supermercati · 🟢 aperto adesso · OK per il menù e il numero", RED));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        list = Ui.col(a);
        sv.addView(list);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.5f));
        cols.addView(Ui.space(a, 12, 1));
        detail = Ui.panel(a);
        cols.addView(detail, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.8f));
        list.addView(empty("Carico le pizzerie…"));
        Backend.api("/api/pizze", 60 * 60_000, (o, s) -> render(o));
        return root;
    }

    @Override public View firstFocus() { return first; }

    /** Aperta adesso? days = [[giorno 1=lun..7=dom, da HHMM, a HHMM], …]; null se non sappiamo. */
    static Boolean openNow(JSONObject p) {
        JSONArray d = p.optJSONArray("days");
        if (d == null || d.length() == 0) return null;
        Calendar c = Calendar.getInstance();
        int wd = c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY ? 7 : c.get(Calendar.DAY_OF_WEEK) - 1;
        int hm = c.get(Calendar.HOUR_OF_DAY) * 100 + c.get(Calendar.MINUTE);
        for (int i = 0; i < d.length(); i++) {
            JSONArray x = d.optJSONArray(i);
            if (x.optInt(0) == wd && hm >= x.optInt(1) && hm < x.optInt(2)) return true;
        }
        return false;
    }

    private void render(JSONObject o) {
        list.removeAllViews();
        first = null;
        JSONArray ps = o != null ? o.optJSONArray("list") : null;
        if (ps == null || ps.length() == 0) { list.addView(empty("Elenco non disponibile ora")); return; }
        String lastCat = "";
        for (int i = 0; i < ps.length(); i++) {
            JSONObject p = ps.optJSONObject(i);
            String cat = p.optString("cat", "🍕 Pizzerie");
            if (cat.isEmpty()) cat = "🍕 Pizzerie";
            if (!cat.equals(lastCat)) {
                // titolo della categoria ben visibile da lontano: grande, in grassetto, con una riga colorata sotto
                TextView h = Ui.bold(a, cat, 20, Ui.TEXT);
                h.setPadding(dp(4), dp(lastCat.isEmpty() ? 4 : 16), 0, dp(4));
                list.addView(h);
                View bar = new View(a);
                bar.setBackgroundColor(RED);
                list.addView(bar, new LinearLayout.LayoutParams(dp(90), dp(3)));
                list.addView(Ui.space(a, 1, 6));
                lastCat = cat;
            }
            Boolean on = openNow(p);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(r, 12, p.optString("tag").contains("nostra") ? 0xFF2A1A16 : Ui.SURFACE);
            if (first == null) first = r;
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, p.optString("name") + "  " + p.optString("tag"), 15, Ui.TEXT)));
            t.addView(Ui.oneLine(Ui.text(a, p.optString("address") + " · " + p.optString("hours"), 11, Ui.MUTED)));
            if (!p.optString("lf").isEmpty()) t.addView(Ui.oneLine(Ui.text(a, "🥛 " + p.optString("lf"), 11, 0xFF7DD3FC)));
            r.addView(t, Ui.weightW(1));
            LinearLayout rt = Ui.col(a);
            rt.setGravity(Gravity.END);
            JSONArray ph = p.optJSONArray("phones");
            rt.addView(Ui.bold(a, ph != null && ph.length() > 0 ? ph.optString(0) : "numero sul sito", 17, Ui.ACCENT));
            rt.addView(Ui.bold(a, on == null ? "" : on ? "● aperta adesso" : "○ chiusa adesso", 11, on != null && on ? Ui.GREEN : Ui.FAINT));
            r.addView(rt);
            r.setOnFocusChangeListener((v, has) -> { if (has) show(p); });
            r.setOnClickListener(v -> { if (p.optJSONArray("menu") != null) a.open(new PizzaMenuScreen(a, p)); else show(p); });
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            list.addView(r, lp);
        }
        list.addView(Ui.text(a, "Senza lattosio: chiedilo sempre al telefono quando ordini. Orari e numeri presi dai loro siti e dalle guide: se cambiano, dimmelo e li aggiorno.", 10, Ui.FAINT));
        show(ps.optJSONObject(0));
    }

    private void show(JSONObject p) {
        detail.removeAllViews();
        detail.addView(Ui.bold(a, "🍕 " + p.optString("name"), 17, Ui.TEXT));
        detail.addView(Ui.text(a, p.optString("address"), 12, Ui.MUTED));
        JSONArray ph = p.optJSONArray("phones");
        for (int i = 0; ph != null && i < ph.length(); i++) detail.addView(Ui.light(a, ph.optString(i), i == 0 ? 30 : 18, RED));
        detail.addView(Ui.text(a, "🕘 " + p.optString("hours"), 12, Ui.TEXT));
        if (!p.optString("delivery").isEmpty()) detail.addView(Ui.text(a, "🛵 " + p.optString("delivery"), 12, Ui.TEXT));
        if (!p.optString("lf").isEmpty()) detail.addView(Ui.text(a, "🥛 " + p.optString("lf"), 12, 0xFF7DD3FC));
        if (p.optJSONArray("menu") != null) {
            android.widget.TextView mb = Ui.chip(a, "📋 Apri il menù", v -> a.open(new PizzaMenuScreen(a, p)));
            LinearLayout.LayoutParams ml = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ml.topMargin = dp(8);
            detail.addView(mb, ml);
        }
        String target = ph != null && ph.length() > 0 ? "tel:" + ph.optString(0).replaceAll("[^0-9+]", "") : p.optString("web");
        if (!target.isEmpty()) {
            ImageView qr = new ImageView(a);
            try { qr.setImageBitmap(Ui.qr(target, dp(150))); } catch (Exception ignored) { }
            qr.setBackgroundColor(0xFFFFFFFF);
            qr.setPadding(dp(6), dp(6), dp(6), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(160), dp(160));
            lp.setMargins(0, dp(8), 0, 0);
            detail.addView(qr, lp);
            detail.addView(Ui.text(a, target.startsWith("tel:") ? "📱 Inquadra col telefono per chiamare" : "📱 Inquadra per il sito con il numero", 11, Ui.FAINT));
        }
    }
}
