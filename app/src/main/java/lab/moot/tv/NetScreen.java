package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 🚀 Speed test di casa (salvato con il nome del dispositivo) e 📶 Wi-Fi ospiti con QR. */
public class NetScreen extends Screen {
    private static final String[] DEVS = {"📺 Xiaomi salotto (3ª gen)", "📺 Xiaomi camera"};
    private LinearLayout left, right;
    private TextView status, devChip;
    private View first;
    private boolean running;

    public NetScreen(MainActivity a) { super(a); }

    private String dev() { return Prefs.str("speedDev", DEVS[0]); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🚀 Rete di casa", "Speed test (ultimi 20, anche dal PC) · Wi-Fi per gli ospiti", 0xFF8E7CFF));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.col(a); right = Ui.col(a);
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 16, 1));
        cols.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2));
        main.addView(cols, Ui.weightV(1));
        LinearLayout bar = Ui.row(a);
        TextView run = Ui.chip(a, "▶ Misura adesso", v -> runTest());
        first = run;
        bar.addView(run);
        bar.addView(Ui.space(a, 10, 1));
        devChip = Ui.chip(a, "Questa TV: " + dev(), v -> { String d = dev().equals(DEVS[0]) ? DEVS[1] : DEVS[0]; Prefs.put("speedDev", d); devChip.setText("Questa TV: " + d); });
        bar.addView(devChip);
        left.addView(bar);
        status = Ui.text(a, "", 14, Ui.ACCENT);
        left.addView(status);
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/speedtest", 0, (o, s) -> renderList(o));
        Backend.api("/api/wifi", 3600_000, (o, s) -> renderWifi(o));
    }

    private void renderList(JSONObject o) {
        while (left.getChildCount() > 2) left.removeViewAt(2);
        JSONArray l = o != null ? o.optJSONArray("list") : null;
        left.addView(SportViews.section(a, "Ultime misure"));
        if (l == null || l.length() == 0) { left.addView(empty("Ancora nessuna misura")); return; }
        for (int i = 0; i < Math.min(12, l.length()); i++) {
            JSONObject x = l.optJSONObject(i);
            String when = new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.ITALY).format(new java.util.Date(x.optLong("at")));
            left.addView(Ui.oneLine(Ui.text(a, when + "   " + x.optString("dev") + "   ⬇ " + Math.round(x.optDouble("down")) + " Mb/s   ⬆ " + Math.round(x.optDouble("up")) + "   ping " + Math.round(x.optDouble("ping")) + " ms", 13, Ui.TEXT)));
        }
    }

    private void renderWifi(JSONObject w) {
        right.removeAllViews();
        if (w == null) return;
        right.addView(Ui.bold(a, "📶 Wi-Fi ospiti", 18, Ui.ACCENT));
        if (w.optBoolean("demo")) right.addView(Ui.lines(Ui.text(a, "⚠️ Esempio: la rete vera la decidiamo insieme", 12, Ui.ORANGE), 2));
        ImageView qr = new ImageView(a);
        try { qr.setImageBitmap(Ui.qr(w.optString("qr"), dp(220))); } catch (Exception ignored) { }
        qr.setBackgroundColor(0xFFFFFFFF);
        qr.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(230), dp(230));
        lp.setMargins(0, dp(10), 0, dp(10));
        right.addView(qr, lp);
        right.addView(Ui.text(a, "Rete: " + w.optString("ssid"), 15, Ui.TEXT));
        right.addView(Ui.text(a, "Password: " + w.optString("pass"), 15, Ui.TEXT));
        right.addView(Ui.text(a, "Inquadra col telefono per collegarti", 12, Ui.FAINT));
    }

    private void runTest() {
        if (running) return;
        running = true;
        status.setText("⏳ Misuro… (circa 15 secondi)");
        Net.POOL.execute(() -> {
            double ping = 0, down = 0, up = 0;
            try {
                long t0 = System.nanoTime();
                read("https://speed.cloudflare.com/__down?bytes=0");
                ping = (System.nanoTime() - t0) / 1e6;
                long t1 = System.nanoTime();
                long n = read("https://speed.cloudflare.com/__down?bytes=25000000");
                down = n * 8 / ((System.nanoTime() - t1) / 1e9) / 1e6;
                long t2 = System.nanoTime();
                write("https://speed.cloudflare.com/__up", 5_000_000);
                up = 5_000_000 * 8 / ((System.nanoTime() - t2) / 1e9) / 1e6;
            } catch (Exception e) { down = -1; }
            final double D = down, U = up, P = ping;
            Net.MAIN.post(() -> {
                running = false;
                if (D < 0) { status.setText("😕 Misura non riuscita"); return; }
                status.setText("⬇ " + Math.round(D) + " Mb/s   ⬆ " + Math.round(U) + " Mb/s   ping " + Math.round(P) + " ms");
                try {
                    JSONObject b = new JSONObject().put("dev", dev()).put("down", D).put("up", U).put("ping", P);
                    Backend.post("/api/speedtest", b, (o, s) -> renderList(o));
                } catch (Exception ignored) { }
            });
        });
    }

    private static long read(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(20000);
        long n = 0; byte[] buf = new byte[65536];
        try (InputStream in = c.getInputStream()) { int r; while ((r = in.read(buf)) > 0) n += r; }
        c.disconnect();
        return n;
    }

    private static void write(String u, int bytes) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(20000);
        c.setDoOutput(true); c.setRequestMethod("POST"); c.setFixedLengthStreamingMode(bytes);
        byte[] buf = new byte[65536];
        try (OutputStream out = c.getOutputStream()) { int left = bytes; while (left > 0) { int k = Math.min(left, buf.length); out.write(buf, 0, k); left -= k; } }
        c.getResponseCode();
        c.disconnect();
    }
}
