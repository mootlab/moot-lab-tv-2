package lab.moot.tv;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🏁 Prossime gare: ognuna col suo circuito, semafori per certificato medico e tessera, stima del tempo e meteo. */
public class RacesScreen extends Screen {
    private LinearLayout list;
    private View first;

    public RacesScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🏁 Prossime gare", "Certificato e tessera: 🟢 coprono la gara · 🔴 da rinnovare prima · le gare si aggiungono dal PC", 0xFFFF9F1C));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        list = Ui.col(a);
        sv.addView(list);
        main.addView(sv, Ui.weightV(1));
        list.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() { Backend.api("/api/races", 30 * 60_000, (o, s) -> { setUpdated(s, o != null); render(o); }); }

    private static String it(String iso) { return iso.length() == 10 ? iso.substring(8) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4) : iso; }
    private static String hm(int s) { int h = s / 3600, m = Math.round((s % 3600) / 60f); return h > 0 ? h + "h" + String.format(java.util.Locale.ITALY, "%02d", m) : m + "'"; }

    private void render(JSONObject o) {
        list.removeAllViews(); first = null;
        JSONArray r = o != null ? o.optJSONArray("races") : null;
        if (r == null || r.length() == 0) { list.addView(empty("Nessuna gara in programma")); return; }
        for (int i = 0; i < r.length(); i++) {
            JSONObject x = r.optJSONObject(i);
            LinearLayout p = Ui.panel(a);
            Ui.focusable(p, 14, Ui.SURFACE);
            if (first == null) first = p;
            p.addView(Ui.bold(a, (x.optBoolean("trail") ? "⛰ " : "🛣 ") + x.optString("name"), 20, Ui.TEXT));
            p.addView(Ui.text(a, x.optString("circuit") + " · " + x.optString("city"), 12, Ui.MUTED));
            int left = x.optInt("left");
            p.addView(Ui.bold(a, "📅 " + it(x.optString("date")) + (x.optString("time").isEmpty() ? "" : " ore " + x.optString("time")) + "  ·  " + (left == 0 ? "OGGI!" : "tra " + left + " giorni")
                + "  ·  " + (x.isNull("km") ? "" : String.valueOf(x.optDouble("km")).replace(".0", "").replace(".", ",") + " km") + (x.optInt("dplus") > 0 ? " · " + x.optInt("dplus") + " m D+" : ""), 15, Ui.ACCENT));
            JSONObject est = x.optJSONObject("est");
            if (est != null) p.addView(Ui.text(a, "⏱ Stima dal tuo livello di oggi: " + hm(est.optInt("lo")) + " – " + hm(est.optInt("hi")), 14, Ui.TEXT));
            JSONObject wx = x.optJSONObject("wx");
            p.addView(Ui.text(a, wx != null ? "🌤 Meteo previsto: " + wx.optInt("min") + "° / " + wx.optInt("max") + "° · pioggia " + wx.optInt("rain") + "%" : "🌤 Il meteo compare 14 giorni prima", 13, Ui.MUTED));
            JSONObject c = x.optJSONObject("cert"), cl = x.optJSONObject("club");
            p.addView(light("🩺 Certificato medico", c, "valido per la gara", "scade prima: rinnovalo", "da inserire"));
            p.addView(light("🪪 Tessera " + (cl != null ? cl.optString("name") : ""), cl, "valida per la gara", "non copre la data: rinnovala", "da inserire quando la fai"));
            p.addView(Ui.text(a, (x.optBoolean("insurance") ? "🟢 Assicurazione infortuni attiva" : "⚪ Senza assicurazione") + "   ·   " + (x.optBoolean("registered", true) ? "🟢 Iscritto" : "🟡 Iscrizione da fare"), 13, Ui.TEXT));
            list.addView(p);
            list.addView(Ui.space(a, 1, 10));
        }
    }

    private View light(String label, JSONObject o, String yes, String no, String unk) {
        boolean has = o != null && !o.isNull("ok") && o.has("ok");
        boolean ok = has && o.optBoolean("ok");
        String t = !has ? "🟡 " + label + ": " + unk : ok ? "🟢 " + label + ": " + yes : "🔴 " + label + ": " + no;
        return Ui.bold(a, t, 14, !has ? Ui.YELLOW : ok ? Ui.GREEN : 0xFFFF6B6B);
    }
}
