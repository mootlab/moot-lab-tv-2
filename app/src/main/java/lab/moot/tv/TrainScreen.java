package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🎯 Obiettivi e piano: seduta di oggi, recupero, obiettivi con frecce, ritmi e settimana. */
public class TrainScreen extends Screen {
    private LinearLayout left, right;
    private View first;
    private long loadedAt;
    private static final String[] WD = {"dom", "lun", "mar", "mer", "gio", "ven", "sab"};

    public TrainScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🎯 Obiettivi e piano", "Ritmi calcolati dai tuoi dati · si ricalcola ogni domenica", 0xFFFF5A5A));
        LinearLayout bar = Ui.row(a);
        bar.addView(Ui.chip(a, "🌦 Meteo di oggi e della settimana", v -> a.open(new SportMeteoScreen(a))));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "📁 Documenti", v -> a.open(new DocsScreen(a))));
        main.addView(bar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView s1 = new ScrollView(a); s1.setFocusable(false);
        left = Ui.col(a); s1.addView(left);
        ScrollView s2 = new ScrollView(a); s2.setFocusable(false);
        right = Ui.col(a); s2.addView(right);
        cols.addView(s1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 14, 1));
        cols.addView(s2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/train", 10 * 60_000, (o, saved) -> { setUpdated(saved, o != null); render(o); });
    }

    private LinearLayout box() { LinearLayout p = Ui.panel(a); Ui.focusable(p, 14, Ui.SURFACE); if (first == null) first = p; return p; }

    private void render(JSONObject t) {
        left.removeAllViews(); right.removeAllViews(); first = null;
        if (t == null || t.optBoolean("empty") || t.optJSONArray("goals") == null) { left.addView(empty("Servono i dati Garmin: arrivano al prossimo aggiornamento")); return; }
        JSONObject s = t.optJSONObject("session"), r = t.optJSONObject("ready"), ph = t.optJSONObject("phase"), pc = t.optJSONObject("paces");
        LinearLayout today = box();
        today.addView(Ui.text(a, "OGGI", 11, Ui.MUTED));
        JSONObject wx = t.optJSONObject("wx");
        today.addView(Ui.bold(a, s.optString("title") + (wx != null ? "   " + wx.optString("icon") + " " + wx.optInt("t") + "°" : ""), 24, Ui.TEXT));
        today.addView(Ui.lines(Ui.text(a, s.optString("detail"), 14, Ui.MUTED), 3));
        if (wx != null) {
            JSONObject am = wx.optJSONObject("am"), pm = wx.optJSONObject("pm");
            if (am != null && pm != null) today.addView(Ui.oneLine(Ui.text(a, "🕗 Mattina " + am.optString("icon") + " " + am.optInt("t") + "°" + (am.optInt("rain") >= 30 ? " pioggia " + am.optInt("rain") + "%" : "") + "   🕑 Pomeriggio " + pm.optString("icon") + " " + pm.optInt("t") + "°" + (pm.optInt("rain") >= 30 ? " pioggia " + pm.optInt("rain") + "%" : "") + "   → meglio il " + (wx.optString("best").equals("am") ? "mattino" : "pomeriggio"), 13, Ui.TEXT)));
            if (!wx.optString("wear").isEmpty()) today.addView(Ui.lines(Ui.text(a, "👕 " + wx.optString("wear"), 13, Ui.ACCENT), 2));
        }
        today.addView(Ui.space(a, 1, 6));
        boolean low = r != null && r.optBoolean("low");
        today.addView(Ui.bold(a, "Recupero " + (r != null ? r.optString("level") : "–") + (low ? " · " + r.optString("why") : ""), 14, low ? 0xFFFF6B6B : Ui.GREEN));
        today.addView(Ui.text(a, ph.optString("name") + (ph.optInt("left", -1) >= 0 ? " · gara tra " + ph.optInt("left") + " giorni" : ""), 13, Ui.ACCENT));
        left.addView(today);
        left.addView(Ui.space(a, 1, 10));
        JSONObject fe = t.optJSONObject("feas");
        if (fe != null) {
            LinearLayout fb = box();
            fb.addView(Ui.bold(a, "🚦 Mezza di febbraio: " + fe.optString("label"), 16, fe.optString("level").equals("green") ? Ui.GREEN : fe.optString("level").equals("red") ? 0xFFFF6B6B : Ui.YELLOW));
            fb.addView(Ui.lines(Ui.text(a, fe.optString("why"), 12, Ui.MUTED), 3));
            fb.addView(Ui.lines(Ui.text(a, fe.optString("tip"), 13, Ui.TEXT), 2));
            left.addView(fb);
            left.addView(Ui.space(a, 1, 10));
        }
        JSONObject cn = t.optJSONObject("coachNotes");
        JSONObject cnc = cn != null ? cn.optJSONObject("cri") : null;
        if (cnc != null) {
            LinearLayout cb = box();
            cb.addView(Ui.bold(a, "🗓 Il punto del mese", 16, Ui.ACCENT));
            if (!cnc.optString("trend").isEmpty()) cb.addView(Ui.lines(Ui.text(a, cnc.optString("trend"), 13, Ui.TEXT), 3));
            JSONArray cs = cnc.optJSONArray("consigli");
            for (int i = 0; cs != null && i < cs.length() && i < 4; i++) cb.addView(Ui.lines(Ui.text(a, "👉 " + cs.optString(i), 12, Ui.MUTED), 2));
            left.addView(cb);
            left.addView(Ui.space(a, 1, 10));
        }
        JSONObject bd = t.optJSONObject("board");
        if (bd != null) {
            LinearLayout bb = box();
            bb.addView(Ui.bold(a, "🧭 Il quadro dell'atleta", 16, Ui.ACCENT));
            JSONArray it = bd.optJSONArray("items");
            for (int i = 0; it != null && i < it.length(); i++) {
                JSONObject x = it.optJSONObject(i);
                bb.addView(Ui.oneLine(Ui.text(a, x.optString("icon") + " " + x.optString("name") + "  " + x.optString("trend") + "   " + x.optString("value"), 14, Ui.TEXT)));
            }
            bb.addView(Ui.lines(Ui.text(a, "🗣 " + bd.optString("coach"), 13, Ui.ACCENT), 3));
            left.addView(bb);
            left.addView(Ui.space(a, 1, 10));
        }
        LinearLayout gb = box();
        gb.addView(Ui.bold(a, "🏁 Obiettivi", 16, Ui.ACCENT));
        JSONArray g = t.optJSONArray("goals");
        for (int i = 0; i < g.length(); i++) {
            JSONObject x = g.optJSONObject(i);
            gb.addView(Ui.space(a, 1, 6));
            gb.addView(Ui.lines(Ui.bold(a, x.optString("trend") + "  " + x.optString("label"), 14, Ui.TEXT), 2));
            gb.addView(Ui.text(a, "oggi " + x.optString("nowTxt") + " (" + x.optString("pace") + "/km) · " + x.optString("gapTxt"), 13, Ui.MUTED));
            // barra di avanzamento semplice
            FrameLayout track = new FrameLayout(a);
            track.setBackgroundColor(Ui.LINE);
            View fill = new View(a);
            fill.setBackgroundColor(x.optInt("pct") >= 100 ? Ui.GREEN : Ui.ACCENT);
            track.addView(fill, new FrameLayout.LayoutParams(0, dp(6)));
            final int pct = Math.max(2, x.optInt("pct"));
            track.post(() -> { ViewGroup.LayoutParams lp = fill.getLayoutParams(); lp.width = track.getWidth() * pct / 100; fill.setLayoutParams(lp); });
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
            tl.setMargins(0, dp(4), 0, 0);
            gb.addView(track, tl);
        }
        gb.addView(Ui.space(a, 1, 6));
        gb.addView(Ui.text(a, "Livello " + t.optDouble("vdot") + " · VO2max " + t.optString("vo2", "–"), 12, Ui.FAINT));
        left.addView(gb);
        LinearLayout wk = box();
        wk.addView(Ui.bold(a, "📆 La settimana", 16, Ui.ACCENT));
        JSONArray w = t.optJSONArray("week");
        for (int i = 0; w != null && i < w.length(); i++) {
            JSONObject x = w.optJSONObject(i);
            String d = x.optString("date");
            int day = new java.util.GregorianCalendar(Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(5, 7)) - 1, Integer.parseInt(d.substring(8))).get(java.util.Calendar.DAY_OF_WEEK) - 1;
            wk.addView(Ui.space(a, 1, 4));
            wk.addView(Ui.oneLine(Ui.bold(a, WD[day] + " " + d.substring(8) + " · " + x.optString("title"), 14, i == 0 ? Ui.ACCENT : Ui.TEXT)));
            if (!x.optString("detail").isEmpty()) wk.addView(Ui.lines(Ui.text(a, x.optString("detail"), 12, Ui.MUTED), 2));
        }
        right.addView(wk);
        right.addView(Ui.space(a, 1, 10));
        LinearLayout pb = box();
        pb.addView(Ui.bold(a, "⏱ I tuoi ritmi", 16, Ui.ACCENT));
        String[][] P = {{"🟢 Facile", "easy"}, {"🛣 Lungo", "long"}, {"🟠 Soglia", "threshold"}, {"🔥 Ripetute", "interval"}, {"⚡ Velocità", "rep"}};
        for (String[] p : P) pb.addView(Ui.text(a, p[0] + "   " + pc.optString(p[1]) + "/km", 14, Ui.TEXT));
        right.addView(pb);
        // 📇 tessere e certificati: scadenze in vista
        JSONArray docs = t.optJSONArray("docs");
        if (docs != null && docs.length() > 0) {
            right.addView(Ui.space(a, 1, 10));
            LinearLayout db = box();
            db.addView(Ui.bold(a, "📇 Tessere e certificati", 16, Ui.ACCENT));
            String[] ic = {"🏋️", "🏊", "🩺", "🏃"};
            for (int i = 0; i < docs.length(); i++) {
                JSONObject d = docs.optJSONObject(i);
                String st = d.optString("state");
                int col = st.equals("scaduto") ? 0xFFFF6B6B : st.startsWith("scade") ? Ui.ORANGE : st.equals("da inserire") ? Ui.MUTED : Ui.GREEN;
                db.addView(Ui.space(a, 1, 4));
                db.addView(Ui.oneLine(Ui.bold(a, ic[Math.min(i, 3)] + " " + d.optString("name") + (d.optString("card").isEmpty() ? "" : " · n. " + d.optString("card")), 14, Ui.TEXT)));
                String to = d.optString("to");
                db.addView(Ui.text(a, (to.isEmpty() ? "" : "fino al " + to.substring(8) + "/" + to.substring(5, 7) + "/" + to.substring(0, 4) + " · ") + st, 12, col));
            }
            right.addView(db);
        }
    }
}
