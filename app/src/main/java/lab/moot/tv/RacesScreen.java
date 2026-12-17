package lab.moot.tv;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🏁 Prossime gare: ognuna col suo circuito, semafori per certificato medico e tessera, stima del tempo e meteo. */
public class RacesScreen extends Screen implements MainActivity.Overlay {
    private JSONObject last;
    private String sel = null;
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
    public void refresh() { if (sel == null) Backend.api("/api/races", 30 * 60_000, (o, s) -> { setUpdated(s, o != null); last = o; render(o); }); }

    @Override public boolean consumeBack() { if (sel != null) { sel = null; render(last); return true; } return false; }

    /** Pagina della singola gara: previsioni o clima storico con i vestiti, mappa, storia, notizie fino al giorno dopo. */
    private void open(String id) {
        sel = id;
        list.removeAllViews();
        list.addView(empty("Apro la gara…"));
        Backend.api("/api/races?id=" + android.net.Uri.encode(id), 30 * 60_000, (o, s) -> {
            if (!id.equals(sel)) return;
            list.removeAllViews();
            View back = Ui.chip(a, "‹ Tutte le gare", v -> { sel = null; render(last); });
            list.addView(back);
            first = back;
            if (o == null || o.has("error")) { list.addView(empty("Gara non trovata")); back.post(back::requestFocus); return; }
            JSONObject r = o.optJSONObject("race");
            LinearLayout h = Ui.panel(a);
            h.addView(Ui.bold(a, (r.optBoolean("trail") ? "⛰ " : "🛣 ") + r.optString("name"), 24, Ui.TEXT));
            int left = r.optInt("left");
            h.addView(Ui.bold(a, "📅 " + it(r.optString("date")) + (r.optString("time").isEmpty() ? "" : " ore " + r.optString("time")) + "  ·  " + (left > 0 ? "tra " + left + " giorni" : left == 0 ? "OGGI!" : "fatta " + (-left) + " giorni fa")
                + (r.isNull("km") ? "" : "  ·  " + String.valueOf(r.optDouble("km")).replace(".0", "").replace(".", ",") + " km") + "  ·  " + r.optInt("dplus") + " m D+", 15, Ui.ACCENT));
            h.addView(Ui.text(a, "📍 " + r.optString("city"), 13, Ui.MUTED));
            list.addView(h);
            list.addView(Ui.space(a, 1, 8));
            LinearLayout row = Ui.row(a);
            LinearLayout L = Ui.col(a), R = Ui.col(a);
            JSONObject f = o.optJSONObject("fc"), c = o.optJSONObject("clim");
            LinearLayout w = Ui.panel(a);
            if (f != null) {
                w.addView(Ui.bold(a, "🌦 Previsioni per la gara", 16, Ui.ACCENT));
                w.addView(Ui.bold(a, f.optString("icon") + " alle " + f.optInt("hour") + ":00  " + f.optInt("t") + "°  · pioggia " + f.optInt("rain") + "% · vento " + f.optInt("wind") + " km/h", 15, Ui.TEXT));
                w.addView(Ui.lines(Ui.text(a, "👕 " + f.optString("wear"), 13, Ui.TEXT), 4));
            } else if (c != null) {
                w.addView(Ui.bold(a, c.optString("icon") + " Di solito quel giorno (ultimi " + c.optJSONArray("years").length() + " anni)", 16, Ui.ACCENT));
                w.addView(Ui.bold(a, "alle " + c.optInt("hour") + ":00 in media " + c.optInt("t") + "° (da " + c.optInt("min") + "° a " + c.optInt("max") + "°) · pioggia " + c.optInt("wet") + "% degli anni · vento " + c.optInt("wind") + " km/h", 14, Ui.TEXT));
                w.addView(Ui.lines(Ui.text(a, "👕 " + c.optString("wear"), 13, Ui.TEXT), 4));
                w.addView(Ui.text(a, left > 14 ? "Le previsioni vere arrivano 14 giorni prima" : "", 11, Ui.FAINT));
            } else w.addView(Ui.text(a, "🌦 Meteo: sto calcolando il clima di quel giorno", 13, Ui.MUTED));
            L.addView(w);
            JSONObject rt = r.optJSONObject("route");
            if (rt != null) { L.addView(Ui.space(a, 1, 8)); LinearLayout rp = Ui.panel(a); Ui.focusable(rp, 14, Ui.SURFACE); rp.addView(Ui.bold(a, "🗺 Il percorso · " + rt.optInt("km") + " km · ↗ " + rt.optInt("up") + " m · ↘ " + rt.optInt("down") + " m · quota max ~" + rt.optInt("maxAlt") + " m", 15, Ui.ACCENT)); rp.addView(Ui.lines(Ui.text(a, rt.optString("note"), 13, Ui.TEXT), 8)); L.addView(rp); }
            if (!o.optString("history").isEmpty()) { L.addView(Ui.space(a, 1, 8)); LinearLayout st = Ui.panel(a); st.addView(Ui.bold(a, "📜 La storia", 16, Ui.ACCENT)); st.addView(Ui.lines(Ui.text(a, o.optString("history"), 13, Ui.TEXT), 10)); L.addView(st); }
            JSONObject map = o.optJSONObject("map");
            if (map != null) {
                L.addView(Ui.space(a, 1, 8));
                LinearLayout mp = Ui.panel(a);
                mp.addView(Ui.bold(a, "🗺 Dove si corre: inquadra per la mappa", 14, Ui.ACCENT));
                android.widget.ImageView q = new android.widget.ImageView(a);
                try { q.setImageBitmap(Ui.qr(map.optString("gmaps"), dp(120))); } catch (Exception ignored) { }
                mp.addView(q, new LinearLayout.LayoutParams(dp(120), dp(120)));
                L.addView(mp);
            }
            JSONArray ph = o.optJSONArray("photos");
            if (ph != null && ph.length() > 0) {
                LinearLayout pp = Ui.panel(a);
                Ui.focusable(pp, 14, Ui.SURFACE);
                pp.addView(Ui.bold(a, "📸 Mappa e profilo", 15, Ui.ACCENT));
                android.widget.ImageView im = new android.widget.ImageView(a);
                im.setAdjustViewBounds(true);
                pp.addView(im, new LinearLayout.LayoutParams(-1, dp(420)));
                Img.load(im, ph.optString(0), 900);
                R.addView(pp);
                R.addView(Ui.space(a, 1, 8));
            }
            LinearLayout nw = Ui.panel(a);
            nw.addView(Ui.bold(a, "📰 Notizie", 16, Ui.ACCENT));
            JSONArray ns = o.optJSONArray("news");
            if (ns == null || ns.length() == 0) nw.addView(Ui.text(a, left < -1 ? "Le notizie si fermano il giorno dopo la gara" : "Ancora nessuna notizia", 13, Ui.MUTED));
            for (int i = 0; ns != null && i < ns.length() && i < 8; i++) nw.addView(Ui.lines(Ui.text(a, "• " + ns.optJSONObject(i).optString("title") + "  (" + ns.optJSONObject(i).optString("src") + ")", 13, Ui.TEXT), 2));
            R.addView(nw);
            LinearLayout.LayoutParams pl = Ui.weightW(1);
            pl.setMargins(0, 0, dp(10), 0);
            row.addView(L, pl);
            row.addView(R, Ui.weightW(1));
            list.addView(row);
            back.post(back::requestFocus);
        });
    }

    private static String it(String iso) { return iso.length() == 10 ? iso.substring(8) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4) : iso; }
    private static String hm(int s) { int h = s / 3600, m = Math.round((s % 3600) / 60f); return h > 0 ? h + "h" + String.format(java.util.Locale.ITALY, "%02d", m) : m + "'"; }

    private void render(JSONObject o) {
        list.removeAllViews(); first = null;
        JSONArray r = o != null ? o.optJSONArray("races") : null;
        if (r == null || r.length() == 0) list.addView(empty("Nessuna gara in programma"));
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject x = r.optJSONObject(i);
            LinearLayout p = Ui.panel(a);
            Ui.focusable(p, 14, Ui.SURFACE);
            if (first == null) first = p;
            final String rid = x.optString("id");
            p.setOnClickListener(v -> open(rid));
            p.addView(Ui.bold(a, (x.optBoolean("trail") ? "⛰ " : "🛣 ") + x.optString("name"), 20, Ui.TEXT));
            p.addView(Ui.text(a, x.optString("circuit") + " · " + x.optString("city"), 12, Ui.MUTED));
            int left = x.optInt("left");
            p.addView(Ui.bold(a, "📅 " + it(x.optString("date")) + (x.optString("time").isEmpty() ? "" : " ore " + x.optString("time")) + "  ·  " + (left == 0 ? "OGGI!" : left < 0 ? "✅ fatta" : "tra " + left + " giorni")
                + "  ·  " + (x.isNull("km") ? "" : String.valueOf(x.optDouble("km")).replace(".0", "").replace(".", ",") + " km") + (x.optInt("dplus") > 0 ? " · " + x.optInt("dplus") + " m D+" : ""), 15, Ui.ACCENT));
            JSONObject est = x.optJSONObject("est");
            if (est != null) p.addView(Ui.text(a, "⏱ Stima dal tuo livello di oggi: " + hm(est.optInt("lo")) + " – " + hm(est.optInt("hi")), 14, Ui.TEXT));
            JSONObject wx = x.optJSONObject("wx");
            p.addView(Ui.text(a, wx != null ? "🌤 Meteo previsto: " + wx.optInt("min") + "° / " + wx.optInt("max") + "° · pioggia " + wx.optInt("rain") + "%" : "🌤 Il meteo compare 14 giorni prima", 13, Ui.MUTED));
            JSONObject c = x.optJSONObject("cert"), cl = x.optJSONObject("club");
            p.addView(light("🩺 Certificato medico", c, "valido per la gara", "scade prima: rinnovalo", "da inserire"));
            p.addView(light("📇 Tessera " + (cl != null ? cl.optString("name") : ""), cl, "valida per la gara", "non copre la data: rinnovala", "da inserire quando la fai"));
            p.addView(Ui.text(a, (x.optBoolean("insurance") ? "🟢 Assicurazione infortuni attiva" : "⚪ Senza assicurazione") + "   ·   " + (x.optBoolean("registered", true) ? "🟢 Iscritto" : "🟡 Iscrizione da fare"), 13, Ui.TEXT));
            p.addView(Ui.text(a, "OK per la pagina della gara: meteo di quel giorno, vestiti, mappa e notizie ›", 11, Ui.FAINT));
            list.addView(p);
            list.addView(Ui.space(a, 1, 10));
        }
        JSONArray past = o != null ? o.optJSONArray("past") : null;
        if (past != null && past.length() > 0) {
            LinearLayout ar = Ui.panel(a);
            Ui.focusable(ar, 14, Ui.SURFACE);
            ar.addView(Ui.bold(a, "🗄 Archivio gare", 18, Ui.ACCENT));
            for (int i = 0; i < past.length() && i < 12; i++) {
                JSONObject x = past.optJSONObject(i);
                ar.addView(Ui.oneLine(Ui.text(a, it(x.optString("date")) + "   " + x.optString("name") + "   " + (x.optBoolean("dnf") ? "DNF" : x.optString("time")) + (x.optString("pos").isEmpty() ? "" : "   pos. " + x.optString("pos")) + (x.optString("cat").isEmpty() ? "" : "   · " + x.optString("cat")), 13, Ui.TEXT)));
            }
            list.addView(ar);
        }
    }

    private View light(String label, JSONObject o, String yes, String no, String unk) {
        boolean has = o != null && !o.isNull("ok") && o.has("ok");
        boolean ok = has && o.optBoolean("ok");
        String t = !has ? "🟡 " + label + ": " + unk : ok ? "🟢 " + label + ": " + yes : "🔴 " + label + ": " + no;
        return Ui.bold(a, t, 14, !has ? Ui.YELLOW : ok ? Ui.GREEN : 0xFFFF6B6B);
    }
}
