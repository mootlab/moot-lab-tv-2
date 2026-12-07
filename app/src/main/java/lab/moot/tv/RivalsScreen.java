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
 * 🚀 The Singletracks e la concorrenza: posizione nella classifica mondiale dei siti più visitati (Tranco, ogni giorno)
 * dei siti di trail e corsa, in Italia e nel mondo, con chi ci sta davanti, chi superiamo e quanto manca.
 */
public class RivalsScreen extends Screen {

    private LinearLayout it, world;
    private TextView summary;
    private View first;
    private long loadedAt;

    public RivalsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🚀 The Singletracks e la concorrenza", "Classifica dei siti più visitati al mondo (Tranco), aggiornata ogni giorno · più basso il numero, più visite", Ui.GREEN));
        summary = Ui.bold(a, "", 14, Ui.ACCENT);
        summary.setPadding(dp(4), 0, 0, dp(8));
        main.addView(summary);
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        it = Ui.col(a);
        world = Ui.col(a);
        cols.addView(scroll(it), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(world), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        it.addView(empty("Carico la classifica…"));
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
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 60 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/data?name=topsites", 3 * 3600_000L, (o, saved) -> {
            JSONObject t = o != null ? o.optJSONObject("trail") : null;
            if (t == null) { it.removeAllViews(); it.addView(empty("Classifica in arrivo: si aggiorna da GitHub ogni 3 ore")); return; }
            setUpdated(o.optLong("at", saved), true);
            first = null;
            fill(it, "🇮🇹 Trail e corsa in Italia", t.optJSONArray("it"));
            fill(world, "🌍 Trail e corsa nel mondo", t.optJSONArray("world"));
            int us = 0, ahead = 0, behind = 0;
            JSONArray a1 = t.optJSONArray("it");
            for (int i = 0; a1 != null && i < a1.length(); i++) if (a1.optJSONObject(i).optBoolean("us")) us = a1.optJSONObject(i).optInt("rank", 0);
            for (int i = 0; a1 != null && i < a1.length(); i++) {
                JSONObject x = a1.optJSONObject(i);
                if (x.optBoolean("us") || x.isNull("rank")) continue;
                if (us > 0 && x.optInt("rank") < us) ahead++; else behind++;
            }
            summary.setText(us > 0 ? String.format(Locale.ITALY, "The Singletracks è al posto %,d nel mondo · davanti a noi %d siti italiani della lista, dietro %d", us, ahead, behind)
                    : "The Singletracks non è ancora tra il primo milione di siti al mondo: l'obiettivo è entrarci e poi superare i concorrenti uno a uno 💪");
        });
    }

    private void fill(LinearLayout box, String title, JSONArray arr) {
        box.removeAllViews();
        box.addView(SportViews.section(a, title));
        int usRank = 0;
        for (int i = 0; arr != null && i < arr.length(); i++) if (arr.optJSONObject(i).optBoolean("us")) usRank = arr.optJSONObject(i).optInt("rank", 0);
        int pos = 0;
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject x = arr.optJSONObject(i);
            boolean us = x.optBoolean("us");
            boolean ranked = !x.isNull("rank");
            pos++;
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(10), dp(6), dp(10), dp(6));
            Ui.focusable(r, 8, us ? 0xFF15281C : Ui.SURFACE);
            if (first == null) first = r;
            r.addView(Ui.bold(a, String.valueOf(pos), 13, us ? Ui.GREEN : Ui.MUTED), new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout c = Ui.col(a);
            c.addView(Ui.oneLine(Ui.bold(a, (us ? "⭐ " : "") + x.optString("domain"), 13, us ? Ui.GREEN : Ui.TEXT)));
            String gap = "";
            if (ranked && usRank > 0 && !us) {
                int d = x.optInt("rank") - usRank;
                gap = d < 0 ? String.format(Locale.ITALY, "ci sta davanti di %,d posizioni", -d) : String.format(Locale.ITALY, "lo superiamo di %,d posizioni", d);
            }
            c.addView(Ui.oneLine(Ui.text(a, ranked ? String.format(Locale.ITALY, "posto %,d nel mondo", x.optInt("rank")) + (gap.isEmpty() ? "" : " · " + gap) : "oltre il milionesimo posto", 11, Ui.MUTED)));
            r.addView(c, Ui.weightW(1));
            if (!x.isNull("change")) {
                int ch = x.optInt("change");
                r.addView(Ui.bold(a, ch > 0 ? "▲ " + String.format(Locale.ITALY, "%,d", ch) : ch < 0 ? "▼ " + String.format(Locale.ITALY, "%,d", -ch) : "=", 12, ch > 0 ? Ui.GREEN : ch < 0 ? Ui.RED : Ui.FAINT));
            }
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(4));
            box.addView(r, lp);
        }
        TextView n = Ui.text(a, "▲▼ = posizioni guadagnate o perse in 7 giorni. Le visite esatte dei concorrenti non sono pubbliche: la classifica Tranco è la stima gratuita più affidabile.", 10, Ui.FAINT);
        n.setPadding(dp(4), dp(4), 0, 0);
        box.addView(n);
    }
}
