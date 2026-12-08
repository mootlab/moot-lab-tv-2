package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** Scheda di una bottiglia della cantina: storia, uve, gusto, abbinamenti, punteggi, quando berla e valore. */
public class WineDetailScreen extends Screen {

    private final JSONObject w;
    private View first;

    public WineDetailScreen(MainActivity a, JSONObject w) { super(a); this.w = w; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        int y = w.optInt("year");
        main.addView(header((y > 0 ? y + " · " : "") + w.optString("name"), w.optString("producer") + " · " + w.optString("region"), 0xFFC0392B));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout l = Ui.col(a), r = Ui.col(a);
        l.addView(block("📜 La storia", w.optString("story", w.optString("desc"))));
        l.addView(block("🍇 Uve", w.optString("grapes")));
        l.addView(block("👃 Al naso e in bocca", w.optString("taste")));
        r.addView(block("🍽 Con cosa berlo", w.optString("pairing", w.optString("food"))));
        r.addView(block("⭐ Punteggi", w.optString("score")));
        View when = block("⏳ Quando berlo", w.optString("drink") + (w.optString("peak").isEmpty() ? "" : "\nAl meglio: " + w.optString("peak"))
                + (w.optString("drinkTip").isEmpty() ? "" : "\n\n" + w.optString("drinkTip")));
        if (w.optInt("drinkTo") > 0 && when instanceof LinearLayout) ((LinearLayout) when).addView(timeline(), 1);
        r.addView(when);
        r.addView(block("🌡 Come servirlo", w.optString("serve")));
        r.addView(prices());
        cols.addView(scroll(l), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(r), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        return root;
    }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.addView(l);
        return s;
    }

    @Override public View firstFocus() { return first; }

    /** Valore: stima più i prezzi trovati su più fonti (enoteche, Vivino, mercato), con il link per controllare su Vivino. */
    private View prices() {
        StringBuilder sb = new StringBuilder();
        if (!w.optString("value").isEmpty()) sb.append("Stima: ").append(w.optString("value"));
        if (!w.optString("valueNote").isEmpty()) sb.append("\n").append(w.optString("valueNote"));
        org.json.JSONArray ps = w.optJSONArray("prices");
        for (int i = 0; ps != null && i < ps.length(); i++) {
            JSONObject p = ps.optJSONObject(i);
            sb.append("\n\n• ").append(p.optString("src")).append(": ").append(p.optString("price"));
            if (!p.optString("note").isEmpty()) sb.append("\n  ").append(p.optString("note"));
        }
        View b = block("💶 Valore e prezzi", sb.toString());
        String q = w.optString("vivino", w.optString("producer") + " " + w.optString("name"));
        if (b instanceof LinearLayout && b.getVisibility() == View.VISIBLE) {
            LinearLayout row = Ui.row(a);
            row.setPadding(0, dp(8), 0, 0);
            row.addView(Ui.chip(a, "🍷 Vivino", v -> link("Vivino", "Prezzi, voti degli utenti e annate su Vivino.", "https://www.vivino.com/search/wines?q=" + Net.enc(q))));
            row.addView(Ui.space(a, 6, 1));
            row.addView(Ui.chip(a, "🔎 Wine-Searcher", v -> link("Wine-Searcher", "Il prezzo medio nei negozi di tutto il mondo e lo storico dei prezzi.", "https://www.wine-searcher.com/find/" + Net.enc(q))));
            ((LinearLayout) b).addView(row);
        }
        return b;
    }

    private void link(String title, String text, String url) {
        Rss.Item it = new Rss.Item();
        it.title = title + " · " + w.optString("name"); it.summary = text; it.link = url; it.source = title;
        a.open(new ArticleScreen(a, it));
    }

    /** Barra degli anni: finestra in cui berla, picco e dove siamo oggi. */
    private View timeline() {
        final int from = w.optInt("drinkFrom"), to = w.optInt("drinkTo"), pf = w.optInt("peakFrom"), pt = w.optInt("peakTo");
        final int now = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        final int lo = Math.min(from, now) - 1, hi = Math.max(to, now) + 1;
        View v = new View(a) {
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c) {
                float W = getWidth(), H = getHeight(), y = H * 0.45f, h = dp(8);
                float span = hi - lo;
                p.setColor(0xFF3A2A2C);
                c.drawRoundRect(0, y - h / 2, W, y + h / 2, h, h, p);
                p.setColor(0xFF7A3B3F);
                c.drawRoundRect(W * (from - lo) / span, y - h / 2, W * (to - lo + 1) / span, y + h / 2, h, h, p);
                if (pt > 0) { p.setColor(0xFFE0565E); c.drawRoundRect(W * (pf - lo) / span, y - h / 2, W * (pt - lo + 1) / span, y + h / 2, h, h, p); }
                float x = W * (now - lo + 0.5f) / span;
                p.setColor(0xFFFFFFFF);
                c.drawCircle(x, y, dp(6), p);
                p.setTextSize(dp(10));
                p.setColor(0xFFB8BEC8);
                p.setTextAlign(android.graphics.Paint.Align.LEFT);
                c.drawText(String.valueOf(from), Math.max(0, W * (from - lo) / span), H - dp(2), p);
                p.setTextAlign(android.graphics.Paint.Align.RIGHT);
                c.drawText(String.valueOf(to), Math.min(W, W * (to - lo + 1) / span), H - dp(2), p);
                p.setTextAlign(android.graphics.Paint.Align.CENTER);
                p.setColor(0xFFFFFFFF);
                c.drawText("oggi", x, y - dp(10), p);
            }
        };
        String state = now < from ? "Troppo giovane: aspetta ancora " + (from - now) + (from - now == 1 ? " anno" : " anni")
                : pt > 0 && now >= pf && now <= pt ? "🍷 È nel suo momento migliore"
                : pt > 0 && now < pf ? "Si può bere, ma il meglio arriva dal " + pf
                : now <= to ? "Ultimi anni buoni: meglio aprirla presto" : "Oltre la finestra consigliata: aprila presto";
        LinearLayout box = Ui.col(a);
        box.setPadding(0, dp(6), 0, dp(4));
        box.addView(v, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        box.addView(Ui.bold(a, state, 12, now >= pf && now <= pt ? 0xFFE0565E : Ui.TEXT));
        return box;
    }

    private View block(String title, String body) {
        LinearLayout c = Ui.col(a);
        if (body == null || body.trim().isEmpty() || body.equals("—")) { c.setVisibility(View.GONE); return c; }
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        Ui.focusable(c, 12, 0xFF2A1518);
        c.addView(Ui.bold(a, title, 14, Ui.ACCENT));
        TextView t = Ui.text(a, body, 14, Ui.TEXT);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(4), 0, 0);
        c.addView(t);
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        c.setLayoutParams(lp);
        if (first == null) first = c;
        return c;
    }
}
