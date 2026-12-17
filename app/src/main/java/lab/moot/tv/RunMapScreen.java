package lab.moot.tv;

import android.graphics.drawable.GradientDrawable;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 🗺 Dove ho corso: mappa (Mondo, Europa, Italia, Verona) con i puntini delle uscite, raggruppati come nelle Foto. */
public class RunMapScreen extends Screen {
    private static final String[] VIEWS = {"🌍 Mondo", "🇪🇺 Europa", "🇮🇹 Italia", "📍 Verona"};
    private static final double[][] CENTER = {{20, 10, 2}, {48, 10, 4}, {42.3, 12.5, 6}, {45.44, 11.0, 11}};
    private FrameLayout map;
    private LinearLayout side;
    private JSONArray pts;
    private int view = 3, zoom = 11;
    private double panX, panY; // spostamento con le frecce, in pixel allo zoom attuale
    private View first;

    public RunMapScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🗺 Dove ho corso", "Ogni puntino è un'uscita · il numero dice quante nello stesso posto · OK per vederle", 0xFFFF5A5A));
        LinearLayout bar = Ui.row(a);
        for (int i = 0; i < VIEWS.length; i++) {
            final int k = i;
            TextView c = Ui.chip(a, VIEWS[i], v -> { view = k; zoom = (int) CENTER[k][2]; panX = panY = 0; draw(); });
            if (first == null) first = c;
            bar.addView(c);
            bar.addView(Ui.space(a, 8, 1));
        }
        bar.addView(Ui.chip(a, "  ＋  ", v -> { if (zoom < 15) { zoom++; panX *= 2; panY *= 2; } draw(); }));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "  －  ", v -> { if (zoom > 2) { zoom--; panX /= 2; panY /= 2; } draw(); }));
        bar.addView(Ui.space(a, 14, 1));
        // frecce per spostare la mappa (il telecomando non ha il trascinamento)
        String[][] ar = {{"  ◀  ", "-1", "0"}, {"  ▲  ", "0", "-1"}, {"  ▼  ", "0", "1"}, {"  ▶  ", "1", "0"}};
        for (String[] x : ar) {
            final int dx = Integer.parseInt(x[1]), dy = Integer.parseInt(x[2]);
            bar.addView(Ui.chip(a, x[0], v -> { panX += dx * map.getWidth() / 3.0; panY += dy * map.getHeight() / 3.0; draw(); }));
            bar.addView(Ui.space(a, 4, 1));
        }
        main.addView(bar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        map = new FrameLayout(a);
        map.setBackgroundColor(0xFF0B1A2A);
        map.setClipChildren(true);
        cols.addView(map, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 12, 1));
        ScrollView sv = new ScrollView(a); sv.setFocusable(false);
        side = Ui.col(a); sv.addView(side);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        side.addView(Ui.text(a, "Scegli un puntino", 13, Ui.MUTED));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (pts != null) return;
        Backend.api("/api/runmap", 30 * 60_000, (o, s) -> { setUpdated(s, o != null); pts = o != null ? o.optJSONArray("map") : null; map.post(this::draw); });
    }

    private static double[] px(double lat, double lon, int z) {
        double n = Math.pow(2, z) * 256, s = Math.sin(Math.toRadians(lat));
        return new double[]{(lon + 180) / 360 * n, (0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI)) * n};
    }

    private void draw() {
        if (map.getWidth() == 0) { map.post(this::draw); return; }
        map.removeAllViews();
        int W = map.getWidth(), H = map.getHeight(), n = 1 << zoom;
        double[] c = px(CENTER[view][0], CENTER[view][1], zoom);
        double ox = c[0] + panX - W / 2.0, oy = c[1] + panY - H / 2.0;
        int tile = 256;
        for (int tx = (int) Math.floor(ox / tile); tx <= (int) Math.floor((ox + W) / tile); tx++)
            for (int ty = Math.max(0, (int) Math.floor(oy / tile)); ty <= Math.min(n - 1, (int) Math.floor((oy + H) / tile)); ty++) {
                ImageView iv = new ImageView(a);
                iv.setAlpha(0.8f);
                int wx = ((tx % n) + n) % n;
                Img.load(iv, "https://tile.openstreetmap.org/" + zoom + "/" + wx + "/" + ty + ".png", 256);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(tile, tile);
                lp.leftMargin = (int) (tx * tile - ox); lp.topMargin = (int) (ty * tile - oy);
                map.addView(iv, lp);
            }
        if (pts == null) return;
        // raggruppo i punti vicini sullo schermo
        Map<String, List<JSONArray>> groups = new LinkedHashMap<>();
        Map<String, double[]> pos = new LinkedHashMap<>();
        int cell = dp(26);
        for (int i = 0; i < pts.length(); i++) {
            JSONArray p = pts.optJSONArray(i);
            double[] q = px(p.optDouble(0), p.optDouble(1), zoom);
            double x = q[0] - ox, y = q[1] - oy;
            if (x < -20 || y < -20 || x > W + 20 || y > H + 20) continue;
            String k = Math.round(x / cell) + ":" + Math.round(y / cell);
            if (!groups.containsKey(k)) { groups.put(k, new ArrayList<>()); pos.put(k, new double[]{x, y}); }
            groups.get(k).add(p);
        }
        // zoomando i gruppi si aprono: dallo zoom 14 in su i punti ancora uno sopra l'altro (stessa partenza)
        // si dispongono a raggiera intorno al punto, così ognuno si può scegliere col telecomando
        if (zoom >= 14) {
            Map<String, List<JSONArray>> split = new LinkedHashMap<>();
            Map<String, double[]> spos = new LinkedHashMap<>();
            for (Map.Entry<String, List<JSONArray>> e : groups.entrySet()) {
                List<JSONArray> g = e.getValue();
                double[] xy = pos.get(e.getKey());
                if (g.size() == 1) { split.put(e.getKey(), g); spos.put(e.getKey(), xy); continue; }
                double rad = dp(22 + Math.min(30, g.size() * 2));
                for (int i = 0; i < g.size() && i < 40; i++) {
                    double ang = 2 * Math.PI * i / Math.min(g.size(), 40) - Math.PI / 2;
                    String k = e.getKey() + "#" + i;
                    List<JSONArray> one = new ArrayList<>();
                    one.add(g.get(i));
                    split.put(k, one);
                    spos.put(k, new double[]{xy[0] + Math.cos(ang) * rad, xy[1] + Math.sin(ang) * rad});
                }
            }
            groups = split; pos = spos;
        }
        int count = 0;
        for (Map.Entry<String, List<JSONArray>> e : groups.entrySet()) {
            List<JSONArray> g = e.getValue();
            double[] xy = pos.get(e.getKey());
            int sz = g.size() > 1 ? dp(Math.min(40, 20 + (int) (Math.log(g.size()) / Math.log(2) * 4))) : dp(16);
            TextView dot = new TextView(a);
            dot.setText(g.size() > 1 ? String.valueOf(g.size()) : "");
            dot.setTextSize(11);
            dot.setTextColor(0xFF000000);
            dot.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(color(g.get(g.size() - 1).optString(4)));
            bg.setStroke(dp(2), 0xFFFFFFFF);
            dot.setBackground(bg);
            dot.setFocusable(true);
            dot.setOnFocusChangeListener((v, has) -> { v.setScaleX(has ? 1.5f : 1f); v.setScaleY(has ? 1.5f : 1f); if (has) showList(g); });
            // OK su un gruppo: avvicino la mappa lì (due livelli), finché i punti non si separano
            dot.setOnClickListener(v -> {
                if (g.size() > 1 && zoom < 15) {
                    panX += xy[0] - W / 2.0; panY += xy[1] - H / 2.0;
                    int step = Math.min(2, 15 - zoom);
                    zoom += step; panX *= 1 << step; panY *= 1 << step;
                    draw();
                } else showList(g);
            });
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(sz, sz);
            lp.leftMargin = (int) xy[0] - sz / 2; lp.topMargin = (int) xy[1] - sz / 2;
            map.addView(dot, lp);
            if (++count > 300) break;
        }
        TextView credit = Ui.text(a, "© OpenStreetMap · " + pts.length() + " uscite", 10, Ui.MUTED);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        map.addView(credit, cl);
    }

    private static int color(String t) {
        switch (t) {
            case "Corsa": return 0xFFFF5A5A;
            case "Trail": return 0xFFFF9F1C;
            case "Camminata": return 0xFF4FD1C5;
            case "Escursione": return 0xFFA3E635;
            case "Bici": return 0xFF60A5FA;
            case "MTB": return 0xFF818CF8;
            default: return 0xFFFFD23F;
        }
    }

    private void showList(List<JSONArray> g) {
        side.removeAllViews();
        side.addView(Ui.bold(a, "📍 " + g.size() + (g.size() == 1 ? " uscita" : " uscite") + " qui", 16, Ui.ACCENT));
        List<JSONArray> s = new ArrayList<>(g);
        s.sort((x, y) -> y.optString(3).compareTo(x.optString(3)));
        for (int i = 0; i < Math.min(25, s.size()); i++) {
            JSONArray p = s.get(i);
            String d = p.optString(3);
            side.addView(Ui.space(a, 1, 4));
            side.addView(Ui.lines(Ui.bold(a, p.optString(6).isEmpty() ? p.optString(4) : p.optString(6), 13, Ui.TEXT), 2));
            side.addView(Ui.text(a, (d.length() == 10 ? d.substring(8) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : d) + " · " + p.optString(4) + " · " + String.valueOf(p.optDouble(5)).replace(".", ",") + " km" + (p.optInt(7) > 0 ? " · " + p.optInt(7) + " m D+" : ""), 12, Ui.MUTED));
        }
    }
}
