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

import java.util.List;

/** 🏥 Lavoro AOUI: albo (delibere e determine) diviso "ci riguarda" / "utile da dipendente", notizie AOUI e contratto. */
public class AouiScreen extends Screen {
    private LinearLayout left, mid, right;
    private View first;
    private long loadedAt;
    private String kind = "Tutti";

    public AouiScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🏥 Lavoro AOUI", "Albo dell'azienda: quello che riguarda il magazzino e i dipendenti · notizie e contratto", 0xFF4FD1C5));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView s1 = new ScrollView(a); s1.setFocusable(false);
        left = Ui.col(a); s1.addView(left);
        cols.addView(s1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5));
        cols.addView(Ui.space(a, 12, 1));
        mid = Ui.panel(a);
        cols.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 12, 1));
        ScrollView s3 = new ScrollView(a); s3.setFocusable(false);
        right = Ui.col(a); s3.addView(right);
        cols.addView(s3, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico l'albo…"));
        mid.addView(Ui.text(a, "Scegli un atto a sinistra", 12, Ui.FAINT));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/albo", 30 * 60_000, (o, saved) -> { setUpdated(saved, o != null); last = o; render(); });
        right.removeAllViews();
        news("AOUI Verona", "🏥 Notizie AOUI e Borgo Trento");
        news("Contratto sanità", "📑 Contratto sanità, aumenti e scioperi");
    }
    private JSONObject last;

    private void news(String topic, String title) {
        Backend.api("/api/news?topic=" + Net.enc(topic), 30 * 60_000, (o, s) -> {
            List<Rss.Item> its = NewsScreen.fromJson(o);
            right.addView(SportViews.section(a, title));
            for (int i = 0; its != null && i < Math.min(5, its.size()); i++) {
                Rss.Item it = its.get(i);
                LinearLayout r = Ui.col(a);
                r.setPadding(dp(10), dp(5), dp(10), dp(5));
                Ui.focusable(r, 10, Ui.SURFACE);
                r.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
                r.addView(Ui.oneLine(Ui.text(a, it.source, 10, Ui.MUTED)));
                r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
                right.addView(r);
                right.addView(Ui.space(a, 1, 4));
            }
            if (its == null || its.isEmpty()) right.addView(Ui.text(a, "Niente di nuovo", 11, Ui.FAINT));
        });
    }

    private void render() {
        left.removeAllViews();
        first = null;
        LinearLayout tabs = Ui.row(a);
        for (String k : new String[]{"Tutti", "Delibere", "Determine"}) {
            tabs.addView(Ui.chip(a, (k.equals(kind) ? "● " : "") + k, v -> { kind = k; render(); }));
            tabs.addView(Ui.space(a, 8, 1));
        }
        tabs.addView(Ui.chip(a, "🪪 Il mio lavoro", v -> job()));
        left.addView(tabs);
        job();
        JSONArray it = last != null ? last.optJSONArray("items") : null;
        if (it == null || it.length() == 0) { left.addView(empty("Nessun atto che ci riguarda in pubblicazione ora")); return; }
        int lv = 0;
        for (int i = 0; i < it.length(); i++) {
            JSONObject x = it.optJSONObject(i);
            String k = x.optString("kind");
            if (kind.equals("Delibere") && !k.toLowerCase().startsWith("delib")) continue;
            if (kind.equals("Determine") && !k.toLowerCase().startsWith("determ")) continue;
            if (x.optInt("lv", 2) != lv) { lv = x.optInt("lv", 2); left.addView(SportViews.section(a, lv == 1 ? "🟢 Il mio profilo: OTS, magazzino, scorrimenti, mobilità" : "🔵 Contratto, welfare e formazione")); }
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(10), dp(6), dp(10), dp(6));
            Ui.focusable(r, 10, lv == 1 ? 0xFF16302C : 0xFF16243A);
            if (first == null) first = r;
            JSONArray tags = x.optJSONArray("tags");
            StringBuilder tg = new StringBuilder();
            for (int j = 0; tags != null && j < tags.length(); j++) tg.append(j > 0 ? "  " : "").append(tags.optString(j));
            r.addView(Ui.oneLine(Ui.bold(a, k + " n. " + x.optString("n") + " · " + x.optString("date"), 12, Ui.ACCENT)));
            r.addView(Ui.lines(Ui.text(a, x.optString("title"), 12, Ui.TEXT), 2));
            if (tg.length() > 0) r.addView(Ui.oneLine(Ui.text(a, tg.toString(), 10, Ui.MUTED)));
            r.setOnFocusChangeListener((v, has) -> { if (has) show(x); });
            r.setOnClickListener(v -> show(x));
            left.addView(r);
            left.addView(Ui.space(a, 1, 4));
        }
    }

    /** 🪪 Il mio lavoro: profilo, conto alla rovescia, contratto (dati dal Worker, non nel codice). */
    private void job() {
        JSONObject j = last != null ? last.optJSONObject("job") : null;
        mid.removeAllViews();
        if (j == null) { mid.addView(Ui.text(a, "Scegli un atto a sinistra", 12, Ui.FAINT)); return; }
        mid.addView(Ui.bold(a, "🪪 Il mio lavoro", 17, Ui.ACCENT));
        mid.addView(Ui.bold(a, j.optString("role"), 14, Ui.TEXT));
        mid.addView(Ui.text(a, j.optString("area") + " · " + j.optString("where"), 11, Ui.MUTED));
        int in = j.optInt("startIn");
        mid.addView(Ui.bold(a, in > 0 ? "⏳ Si comincia tra " + in + " giorni (1/2/2027)" : "✅ In servizio da " + (-in) + " giorni", 15, in > 0 && in <= 14 ? Ui.ORANGE : Ui.GREEN));
        mid.addView(Ui.text(a, "🕗 " + j.optString("hours"), 12, Ui.TEXT));
        mid.addView(Ui.lines(Ui.text(a, "📄 " + j.optString("act"), 11, Ui.MUTED), 3));
        if (!j.optString("stayUntil").isEmpty()) mid.addView(Ui.text(a, "📌 Permanenza minima fino al " + it(j.optString("stayUntil")), 11, Ui.TEXT));
        if (!j.optString("gradUntil").isEmpty()) mid.addView(Ui.text(a, "📋 Graduatoria valida fino al " + it(j.optString("gradUntil")), 11, Ui.TEXT));
        mid.addView(Ui.space(a, 1, 6));
        mid.addView(Ui.lines(Ui.text(a, "📑 " + j.optString("ccnl"), 11, Ui.TEXT), 4));
        JSONArray f = j.optJSONArray("facts");
        for (int i = 0; f != null && i < f.length(); i++) mid.addView(Ui.lines(Ui.text(a, "• " + f.optString(i), 11, Ui.MUTED), 3));
        // 🪪 la mia carriera: anni di lavoro e linea del tempo
        LinearLayout car = Ui.col(a);
        mid.addView(Ui.space(a, 1, 8));
        mid.addView(car);
        Backend.api("/api/career", 60 * 60_000, (o, s2) -> {
            if (o == null || o.optJSONArray("periods") == null) return;
            car.removeAllViews();
            car.addView(Ui.bold(a, "🪪 La mia carriera: " + o.optString("totYearsTxt") + " di lavoro", 15, Ui.ACCENT));
            car.addView(Ui.text(a, o.optInt("totWeeks") + " settimane di contributi", 11, Ui.MUTED));
            JSONArray P = o.optJSONArray("periods");
            for (int i = P.length() - 1; i >= 0; i--) {
                JSONObject p = P.optJSONObject(i);
                String span = p.optString("span");
                car.addView(Ui.lines(Ui.text(a, p.optString("icon") + " " + p.optString("employer") + " · " + it(p.optString("from")) + " → " + (p.isNull("to") ? (p.optBoolean("started") ? "oggi" : "…") : it(p.optString("to"))) + (span.isEmpty() || "null".equals(span) ? "" : " · " + span), 12, p.optBoolean("current") ? Ui.TEXT : Ui.MUTED), 2));
            }
            JSONArray M = o.optJSONArray("miles");
            if (M != null && M.length() > 0) car.addView(Ui.lines(Ui.text(a, "🏁 Prossimo traguardo: " + M.optJSONObject(0).optString("text") + " (" + it(M.optJSONObject(0).optString("date")) + ")", 11, Ui.MUTED), 2));
        });
    }

    private static String it(String d) { return d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : d; }

    private void show(JSONObject x) {
        mid.removeAllViews();
        mid.addView(Ui.bold(a, x.optString("kind") + " n. " + x.optString("n"), 15, Ui.TEXT));
        mid.addView(Ui.text(a, "del " + x.optString("date") + " · in pubblicazione dal " + x.optString("from") + " al " + x.optString("to"), 11, Ui.MUTED));
        mid.addView(Ui.text(a, x.optString("office"), 11, Ui.MUTED));
        mid.addView(Ui.space(a, 1, 6));
        mid.addView(Ui.text(a, x.optString("title"), 13, Ui.TEXT));
        String pdf = x.optString("pdf");
        if (!pdf.isEmpty()) {
            ImageView qr = new ImageView(a);
            try { qr.setImageBitmap(Ui.qr(pdf, dp(150))); } catch (Exception ignored) { }
            qr.setBackgroundColor(0xFFFFFFFF);
            qr.setPadding(dp(6), dp(6), dp(6), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(160), dp(160));
            lp.setMargins(0, dp(10), 0, 0);
            mid.addView(qr, lp);
            mid.addView(Ui.text(a, "📱 Inquadra col telefono per aprire il PDF", 11, Ui.FAINT));
        }
    }
}
