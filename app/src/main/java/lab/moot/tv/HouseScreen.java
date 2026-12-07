package lab.moot.tv;

import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Casa: termostato Netatmo stanza per stanza, caldaia, batterie; rete (Wi-Fi della chiavetta, internet);
 * scorciatoie a telecamere, servizi down e scadenze. Pensata per crescere con Home Assistant nella casa nuova.
 */
public class HouseScreen extends Screen {

    private LinearLayout rooms, net;
    private long loadedAt;
    private View first;

    public HouseScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Casa", "Telecamere · riscaldamento · luci · allarme · rete", 0xFFFF8A3D));
        // riquadri pronti per la casa (luci e allarme si accendono appena colleghiamo i dispositivi)
        LinearLayout tiles = Ui.row(a);
        tiles.addView(tile("📹", "Telecamere", "Tapo e webcam di casa", v -> a.open(new CamerasScreen(a))), tileLp(0));
        heatSub = Ui.oneLine(Ui.text(a, "Netatmo · carico…", 12, Ui.MUTED));
        tiles.addView(tile("🌡", "Riscaldamento", heatSub, v -> { if (first != null) first.requestFocus(); }), tileLp(1));
        tiles.addView(tile("💡", "Luci", "Da collegare · pronte per Home Assistant", v -> a.toast("Luci: le colleghiamo appena scegli le lampadine smart (Tapo, Hue, Shelly…)")), tileLp(1));
        tiles.addView(tile("🚨", "Allarme", "Da collegare", v -> a.toast("Allarme: lo colleghiamo quando lo installi (Ajax, Tapo, Ring…)")), tileLp(1));
        main.addView(tiles);
        main.addView(Ui.space(a, 1, 10));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        rooms = Ui.panel(a);
        net = Ui.panel(a);
        cols.addView(rooms, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.6f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(net, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        rooms.addView(empty("Carico il riscaldamento…"));
        return root;
    }

    private TextView heatSub;
    private View firstTile;

    @Override public View firstFocus() { return firstTile != null ? firstTile : first; }

    private LinearLayout.LayoutParams tileLp(int i) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(78), 1);
        if (i > 0) p.setMargins(dp(10), 0, 0, 0);
        return p;
    }

    private View tile(String icon, String title, Object sub, View.OnClickListener click) {
        LinearLayout t = Ui.row(a);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        Ui.focusable(t, 14, Ui.SURFACE);
        t.addView(Ui.text(a, icon, 28, Ui.TEXT));
        t.addView(Ui.space(a, 12, 1));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.bold(a, title, 16, Ui.TEXT));
        c.addView(sub instanceof TextView ? (TextView) sub : Ui.oneLine(Ui.text(a, String.valueOf(sub), 12, Ui.MUTED)));
        t.addView(c, Ui.weightW(1));
        t.setOnClickListener(click);
        if (firstTile == null) firstTile = t;
        return t;
    }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 60_000) return;
        loadedAt = System.currentTimeMillis();
        long t0 = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            setUpdated(saved, o != null);
            JSONObject nt = o != null ? o.optJSONObject("netatmo") : null;
            renderRooms(nt);
            JSONArray rr = nt != null ? nt.optJSONArray("rooms") : null;
            if (heatSub != null) heatSub.setText(rr == null || rr.length() == 0 ? "Netatmo da collegare" : (nt.optBoolean("boilerOn") ? "🔥 Caldaia accesa · " : "Caldaia spenta · ") + rr.length() + " stanze");
            renderNet(o != null, System.currentTimeMillis() - t0, o);
        });
    }

    private void renderRooms(JSONObject n) {
        rooms.removeAllViews();
        first = null;
        rooms.addView(SportViews.section(a, "🌡 Riscaldamento · Netatmo"));
        JSONArray rs = n != null ? n.optJSONArray("rooms") : null;
        if (rs == null || rs.length() == 0) {
            rooms.addView(Ui.text(a, n != null && n.has("error") && !n.optString("error").equals("non collegato")
                    ? "Netatmo: " + n.optString("error") : "Netatmo non ancora collegato.", 13, Ui.TEXT));
            TextView t = Ui.text(a, "Inquadra il QR col telefono, accedi con il tuo account Netatmo e premi \"Sì, accetto\". "
                    + "Prima vanno inseriti su GitHub i due codici NETATMO_CLIENT_ID e NETATMO_CLIENT_SECRET.", 11, Ui.MUTED);
            t.setPadding(0, dp(6), 0, dp(8));
            rooms.addView(t);
            ImageView qr = new ImageView(a);
            try { qr.setImageBitmap(Ui.qr(Config.WORKER_URL.replaceAll("/+$", "") + "/netatmo/connect?key=" + Config.WORKER_KEY, dp(150))); } catch (Exception ignored) { }
            rooms.addView(qr, new LinearLayout.LayoutParams(dp(150), dp(150)));
            return;
        }
        // stato generale
        LinearLayout head = Ui.row(a);
        boolean boiler = n.optBoolean("boilerOn");
        head.addView(Ui.bold(a, boiler ? "🔥 Caldaia accesa" : "○ Caldaia spenta", 15, boiler ? Ui.ORANGE : Ui.MUTED));
        head.addView(Ui.space(a, 14, 1));
        String mode = n.optString("mode");
        String m = mode.equals("schedule") ? "Programma" : mode.equals("away") ? "Fuori casa" : mode.equals("hg") ? "Antigelo" : mode;
        if (!m.isEmpty()) head.addView(Ui.badge(a, "Modalità: " + m, Ui.SURFACE_2, Ui.TEXT));
        JSONArray low = n.optJSONArray("lowBattery");
        if (low != null && low.length() > 0) { head.addView(Ui.space(a, 8, 1)); head.addView(Ui.badge(a, "🔋 Batteria scarica: " + low.optString(0), Ui.RED, 0xFFFFFFFF)); }
        rooms.addView(head);
        rooms.addView(Ui.space(a, 1, 8));
        LinearLayout row = null;
        for (int i = 0; i < rs.length(); i++) {
            if (i % 3 == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); rooms.addView(row); rooms.addView(Ui.space(a, 1, 8)); }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            p.setMargins(i % 3 == 0 ? 0 : dp(8), 0, 0, 0);
            row.addView(room(rs.optJSONObject(i)), p);
        }
        if (row != null) for (int k = rs.length() % 3; k != 0 && k < 3; k++) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
    }

    private View room(JSONObject r) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        boolean heat = r.optBoolean("heating");
        Ui.focusable(c, 14, heat ? 0xFF3A2A16 : Ui.SURFACE_2);
        if (first == null) first = c;
        c.addView(Ui.oneLine(Ui.bold(a, r.optString("name"), 13, Ui.MUTED)));
        double t = r.optDouble("temp"), s = r.optDouble("set");
        int col = t < 17 ? 0xFF7FD3FF : t > 23 ? Ui.ORANGE : Ui.TEXT;
        c.addView(Ui.light(a, String.format(Locale.ITALY, "%.1f°", t), 32, col));
        c.addView(Ui.oneLine(Ui.text(a, (heat ? "🔥 scalda verso " : "impostata ") + (Double.isNaN(s) ? "–" : String.format(Locale.ITALY, "%.1f°", s))
                + (r.optBoolean("openWindow") ? " · 🪟 finestra aperta" : "") + (r.optBoolean("reachable", true) ? "" : " · non raggiungibile"), 11, heat ? Ui.ORANGE : Ui.FAINT)));
        return c;
    }

    private void renderNet(boolean backendOk, long ms, JSONObject o) {
        net.removeAllViews();
        net.addView(SportViews.section(a, "📶 Rete"));
        net.addView(line(backendOk ? "● Internet: OK" : "● Internet: non raggiungibile", backendOk ? Ui.GREEN : Ui.RED));
        try {
            WifiManager wm = (WifiManager) a.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiInfo wi = wm != null ? wm.getConnectionInfo() : null;
            if (wi != null && wi.getRssi() > -127 && wi.getNetworkId() != -1) {
                int rssi = wi.getRssi();
                String q = rssi >= -55 ? "ottimo" : rssi >= -67 ? "buono" : rssi >= -75 ? "debole" : "scarso";
                int col = rssi >= -67 ? Ui.GREEN : rssi >= -75 ? Ui.ORANGE : Ui.RED;
                String band = wi.getFrequency() >= 4900 ? "5 GHz" : "2,4 GHz";
                net.addView(line("● Wi-Fi chiavetta: " + q + " (" + rssi + " dBm)", col));
                net.addView(line("   " + band + " · collegamento " + wi.getLinkSpeed() + " Mbit/s", Ui.MUTED));
            } else net.addView(line("● Chiavetta collegata via cavo o Wi-Fi non leggibile", Ui.MUTED));
        } catch (Exception e) { net.addView(line("● Wi-Fi: non leggibile", Ui.FAINT)); }
        JSONObject n = o != null ? o.optJSONObject("netatmo") : null;
        JSONArray mods = n != null ? n.optJSONArray("modules") : null;
        for (int i = 0; mods != null && i < mods.length(); i++) {
            JSONObject md = mods.optJSONObject(i);
            if (!md.has("wifi") || md.isNull("wifi")) continue;
            int w = md.optInt("wifi");
            net.addView(line("● " + md.optString("name") + ": Wi-Fi " + (w <= 56 ? "ottimo" : w <= 71 ? "buono" : w <= 86 ? "debole" : "scarso"), w <= 71 ? Ui.GREEN : Ui.ORANGE));
        }
        net.addView(SportViews.section(a, "🛡 Sicurezza e servizi"));
        net.addView(link("📹  Telecamere", () -> a.open(new CamerasScreen(a))));
        net.addView(link("⚠  È down? (servizi internet)", () -> a.open(new DownScreen(a))));
        net.addView(link("📅  Scadenze", () -> a.open(new DeadlinesScreen(a))));
        TextView soon = Ui.text(a, "In arrivo con la casa nuova (Home Assistant): allarme, sensori porte e finestre, robot lavapavimenti, router, luci, consumi.", 10, Ui.FAINT);
        soon.setPadding(0, dp(8), 0, 0);
        net.addView(soon);
    }

    private TextView line(String s, int color) {
        TextView t = Ui.oneLine(Ui.bold(a, s, 12, color));
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private View link(String label, Runnable r) {
        TextView t = Ui.oneLine(Ui.bold(a, label, 13, Ui.TEXT));
        t.setPadding(dp(10), dp(8), dp(10), dp(8));
        Ui.focusable(t, 10, Ui.SURFACE_2);
        t.setOnClickListener(v -> r.run());
        LinearLayout w = Ui.col(a);
        w.addView(t);
        w.addView(Ui.space(a, 1, 5));
        return w;
    }
}
