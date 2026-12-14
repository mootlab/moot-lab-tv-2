package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🔧 Il mio garage: auto e moto. Una scheda per mezzo (stato a colpo d'occhio), OK apre gomme, tagliando, scadenze e lavori. */
public class VehicleScreen extends Screen implements MainActivity.Overlay {

    private static final int COL = 0xFF4FA3FF;
    private LinearLayout body;
    private JSONArray data;
    private int open = -1;
    private long loadedAt;
    private View first;

    public VehicleScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🔧 Il mio garage", "Auto e moto: gomme, tagliando, scadenze e lavori fatti · si aggiorna dal PC", COL));
        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Apro il garage…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/veicoli", 10 * 60_000, (o, saved) -> {
            setUpdated(saved, o != null);
            data = o != null ? o.optJSONArray("list") : null;
            paint();
        });
    }

    private static int lvl(String l) {
        return "bad".equals(l) ? Ui.RED : "warn".equals(l) ? Ui.ORANGE : "ok".equals(l) ? Ui.GREEN : Ui.FAINT;
    }

    private static String icon(JSONObject v) {
        String i = v.optString("icon");
        if (!i.isEmpty()) return i;
        JSONObject st = v.optJSONObject("status");
        return st != null && st.optBoolean("moto") ? "🛵" : "🚗";
    }

    private static String it(String d) {
        return d != null && d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : "";
    }

    private void paint() {
        body.removeAllViews();
        first = null;
        if (data == null || data.length() == 0) { body.addView(empty("Il garage è vuoto: aggiungi i mezzi dal PC (Casa › Il mio garage)")); return; }
        if (open >= 0 && open < data.length()) { detail(data.optJSONObject(open)); return; }
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        for (int i = 0; i < data.length(); i++) {
            JSONObject v = data.optJSONObject(i);
            JSONObject st = v.optJSONObject("status");
            LinearLayout c = Ui.panel(a);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.addView(Ui.text(a, icon(v), 64, Ui.TEXT));
            c.addView(Ui.bold(a, v.optString("name"), 20, Ui.TEXT));
            String sub = (v.optString("model") + " " + (v.optInt("year") > 0 ? v.optInt("year") : "")).trim();
            if (!sub.isEmpty()) c.addView(Ui.oneLine(Ui.text(a, sub, 12, Ui.MUTED)));
            if (v.optInt("km") > 0) c.addView(Ui.text(a, String.format(java.util.Locale.ITALY, "%,d km", v.optInt("km")), 14, Ui.TEXT));
            c.addView(Ui.space(a, 1, 8));
            JSONArray ch = st != null ? st.optJSONArray("checks") : null;
            for (int j = 0; ch != null && j < ch.length() && j < 3; j++) {
                JSONObject x = ch.optJSONObject(j);
                c.addView(Ui.lines(Ui.text(a, x.optString("icon") + " " + x.optString("text"), 12, lvl(x.optString("lvl"))), 2));
            }
            JSONArray dl = v.optJSONArray("deadlines");
            if (dl != null && dl.length() > 0) {
                JSONObject d = dl.optJSONObject(0);
                c.addView(Ui.lines(Ui.text(a, "⏰ " + d.optString("title") + " tra " + d.optInt("days") + " giorni", 12, d.optInt("days") < 15 ? Ui.ORANGE : Ui.MUTED), 2));
            }
            c.addView(Ui.space(a, 1, 6));
            c.addView(Ui.text(a, "OK per i dettagli ›", 11, Ui.FAINT));
            final int idx = i;
            Ui.focusable(c, 14, Ui.SURFACE);
            c.setOnClickListener(x -> { open = idx; paint(); });
            View dot = Ui.dot(a, lvl(st != null ? st.optString("level") : ""), 12);
            LinearLayout wrap = Ui.col(a);
            wrap.setGravity(Gravity.CENTER_HORIZONTAL);
            wrap.addView(dot);
            wrap.addView(Ui.space(a, 1, 4));
            wrap.addView(c, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams p = Ui.weightW(1);
            p.setMargins(dp(8), dp(8), dp(8), dp(8));
            row.addView(wrap, p);
            if (first == null) first = c;
        }
        body.addView(row);
        body.addView(Ui.text(a, "Le bici hanno il loro garage in Allenamento › Bici.", 11, Ui.FAINT));
        if (first != null) first.post(() -> first.requestFocus());
    }

    private void detail(JSONObject v) {
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.text(a, icon(v), 54, Ui.TEXT));
        LinearLayout t = Ui.col(a);
        t.setPadding(dp(14), 0, 0, 0);
        t.addView(Ui.bold(a, v.optString("name") + "  " + v.optString("model"), 24, Ui.TEXT));
        String km = v.optInt("km") > 0 ? String.format(java.util.Locale.ITALY, "%,d km", v.optInt("km")) + (v.optString("kmAt").isEmpty() ? "" : " (al " + it(v.optString("kmAt")) + ")") : "km da inserire";
        t.addView(Ui.text(a, km + (v.optInt("year") > 0 ? " · anno " + v.optInt("year") : ""), 13, Ui.MUTED));
        top.addView(t, Ui.weightW(1));
        View back = Ui.chip(a, "‹ Tutti i mezzi", x -> { open = -1; paint(); });
        top.addView(back);
        first = back;
        body.addView(top);
        body.addView(Ui.space(a, 1, 10));

        LinearLayout cols = Ui.row(a);
        LinearLayout l = Ui.col(a), r = Ui.col(a);
        // gomme
        JSONObject ty = v.optJSONObject("tyres");
        LinearLayout g = Ui.panel(a);
        g.addView(Ui.bold(a, "🛞 Gomme", 16, COL));
        if (ty == null || (ty.optString("type").isEmpty() && ty.optString("date").isEmpty())) g.addView(Ui.text(a, "Da inserire: tipo (estive, invernali, 4 stagioni) e data di montaggio", 13, Ui.MUTED));
        else {
            g.addView(Ui.text(a, Ui.or(ty.optString("type"), "tipo ?") + (ty.optString("brand").isEmpty() ? "" : " · " + ty.optString("brand")) + (ty.optString("size").isEmpty() ? "" : " · " + ty.optString("size")), 14, Ui.TEXT));
            if (!ty.optString("date").isEmpty()) g.addView(Ui.text(a, "Montate il " + it(ty.optString("date")), 13, Ui.MUTED));
            if (!ty.optString("note").isEmpty()) g.addView(Ui.lines(Ui.text(a, ty.optString("note"), 12, Ui.MUTED), 2));
        }
        l.addView(g);
        l.addView(Ui.space(a, 1, 10));
        // tagliando
        JSONObject sv = v.optJSONObject("service");
        LinearLayout s = Ui.panel(a);
        s.addView(Ui.bold(a, "🧰 Tagliando", 16, COL));
        if (sv == null || sv.optString("date").isEmpty()) s.addView(Ui.text(a, "Da inserire: data e km dell'ultimo tagliando", 13, Ui.MUTED));
        else s.addView(Ui.text(a, "Ultimo il " + it(sv.optString("date")) + (sv.optInt("km") > 0 ? String.format(java.util.Locale.ITALY, " a %,d km", sv.optInt("km")) : ""), 14, Ui.TEXT));
        l.addView(s);
        l.addView(Ui.space(a, 1, 10));
        // controlli e scadenze
        LinearLayout c = Ui.panel(a);
        c.addView(Ui.bold(a, "✅ Controlli e scadenze", 16, COL));
        JSONObject st = v.optJSONObject("status");
        JSONArray ch = st != null ? st.optJSONArray("checks") : null;
        for (int j = 0; ch != null && j < ch.length(); j++) {
            JSONObject x = ch.optJSONObject(j);
            c.addView(Ui.lines(Ui.text(a, x.optString("icon") + " " + x.optString("text"), 13, lvl(x.optString("lvl"))), 2));
        }
        JSONArray dl = v.optJSONArray("deadlines");
        for (int j = 0; dl != null && j < dl.length(); j++) {
            JSONObject d = dl.optJSONObject(j);
            c.addView(Ui.text(a, "⏰ " + d.optString("title") + " · " + it(d.optString("date")) + " (" + d.optInt("days") + " gg)", 13, d.optInt("days") < 15 ? Ui.ORANGE : Ui.TEXT));
        }
        if (dl == null || dl.length() == 0) c.addView(Ui.text(a, "Bollo, revisione e assicurazione compaiono qui se nelle Scadenze c'è il nome del mezzo", 12, Ui.FAINT));
        l.addView(c);
        // lavori fatti
        LinearLayout w = Ui.panel(a);
        w.addView(Ui.bold(a, "🔩 Lavori fatti", 16, COL));
        JSONArray works = v.optJSONArray("works");
        if (works == null || works.length() == 0) w.addView(Ui.text(a, "Nessun lavoro segnato. Dal PC: Casa › Il mio garage › aggiungi lavoro.", 13, Ui.MUTED));
        for (int j = 0; works != null && j < works.length() && j < 14; j++) {
            JSONObject x = works.optJSONObject(j);
            LinearLayout rr = Ui.row(a);
            rr.addView(Ui.text(a, it(x.optString("date")), 12, Ui.MUTED), new LinearLayout.LayoutParams(dp(92), -2));
            rr.addView(Ui.lines(Ui.text(a, x.optString("what") + (x.optInt("km") > 0 ? String.format(java.util.Locale.ITALY, " · %,d km", x.optInt("km")) : ""), 13, Ui.TEXT), 2), Ui.weightW(1));
            w.addView(rr);
        }
        r.addView(w);
        LinearLayout.LayoutParams pl = Ui.weightW(1), pr = Ui.weightW(1);
        pl.setMargins(0, 0, dp(10), 0);
        cols.addView(l, pl);
        cols.addView(r, pr);
        body.addView(cols);
        back.post(back::requestFocus);
    }

    @Override
    public boolean consumeBack() {
        if (open >= 0) { open = -1; paint(); return true; }
        return false;
    }
}
