package lab.moot.tv;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** 🗺 Percorsi in bici vicini, dal più facile: OK su una riga apre la scheda con il QR della mappa. */
public class BikeRoutesScreen extends Screen {
    private static final String[] LV = {"", "🟢 per iniziare", "🟡 medio", "🟠 impegnativo", "🔴 molto duro"};
    private LinearLayout body;
    private View first;
    private boolean loaded;

    public BikeRoutesScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🗺 Percorsi in bici", "Premi OK per la mappa sul telefono. Prima di partire controlla meteo, neve e divieti", 0xFF3DDC97));
        ScrollView sc = new ScrollView(a);
        sc.setFocusable(false);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico i percorsi…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (loaded) return;
        Backend.api("/api/bikeroutes", 60 * 60_000, (o, saved) -> {
            setUpdated(saved, o != null);
            JSONArray I = o == null ? null : o.optJSONArray("items");
            body.removeAllViews();
            if (I == null || I.length() == 0) { body.addView(empty("Percorsi non disponibili ora")); return; }
            loaded = true;
            first = null;
            if (!o.optString("intro").isEmpty()) body.addView(Ui.lines(Ui.text(a, o.optString("intro"), 16, 0xFFC8D6F3), 4));
            String area = "";
            for (int i = 0; i < I.length(); i++) {
                JSONObject x = I.optJSONObject(i);
                if (!x.optString("area").equals(area)) {
                    area = x.optString("area");
                    android.widget.TextView h = Ui.bold(a, "📍 " + area, 19, 0xFF3DDC97);
                    h.setPadding(0, dp(12), 0, dp(6));
                    body.addView(h);
                }
                double km = x.optDouble("km");
                String d = (km == Math.floor(km) ? String.valueOf((long) km) : String.format(Locale.ITALY, "%.1f", km)) + " km" + (x.isNull("up") ? "" : " · " + x.optInt("up") + " m di salita") + " · " + LV[Math.max(0, Math.min(4, x.optInt("lv")))];
                LinearLayout p = Ui.col(a);
                p.setPadding(dp(16), dp(10), dp(16), dp(10));
                Ui.focusable(p, 14, Ui.SURFACE);
                p.addView(Ui.lines(Ui.bold(a, x.optString("name"), 18, Ui.TEXT), 2));
                p.addView(Ui.text(a, d, 15, 0xFFFFE08A));
                p.addView(Ui.lines(Ui.text(a, x.optString("note"), 14, Ui.MUTED), 3));
                p.setOnClickListener(v -> a.open(new BigTextScreen(a, "🗺 " + x.optString("name"), "Mappa e traccia: " + x.optString("src"), new String[][]{{d, x.optString("note")}, {"Prima di partire", "Controlla la traccia, il meteo, la neve e i divieti. Sui sentieri comanda la segnaletica."}}, x.optString("url"))));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, 0, 0, dp(8));
                body.addView(p, lp);
                if (first == null) first = p;
            }
            if (first != null) first.post(first::requestFocus);
        });
    }
}
