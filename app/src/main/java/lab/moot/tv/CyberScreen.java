package lab.moot.tv;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Cyber sicurezza. A sinistra casa nostra: fibra Sky, router, latenza, Wi-Fi e speed test con lo storico.
 * Al centro i nostri siti (certificati, header, esposizioni di WordPress). A destra il mondo: attacchi visti da
 * Cloudflare, vulnerabilità sfruttate davvero, notizie in italiano e guasti Sky.
 */
public class CyberScreen extends Screen {

    private static final int RED = 0xFFEF4444;
    private LinearLayout home, sites, world;
    private TextView speedBtn;
    private boolean testing;
    private long loadedAt;
    private String netInfo = "", whoami = "", latency = "";

    public CyberScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🛡 Cyber sicurezza", "Rete di casa (disegno, segnale, firewall, ping, speed test) · i nostri siti · attacchi e notizie nel mondo", RED));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        home = Ui.col(a);
        sites = Ui.col(a);
        world = Ui.col(a);
        cols.addView(scroll(home), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(sites), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(world), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.15f));
        main.addView(cols, Ui.weightV(1));
        speedBtn = Ui.chip(a, "⚡ Fai lo speed test", v -> speedTest());
        renderHome();
        return root;
    }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.addView(l);
        return s;
    }

    @Override public View firstFocus() { return speedBtn; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Net.POOL.execute(() -> {
            String info = localNetwork(), lat = measureLatency();
            Net.MAIN.post(() -> { netInfo = info; latency = lat; renderHome(); });
        });
        Backend.api("/api/whoami", 10 * 60_000, (o, s) -> {
            if (o != null) whoIp = Ui.or(o.optString("isp"), o.optString("ip"));
            if (o != null) whoami = "🌐 IP pubblico " + o.optString("ip") + "\n🏢 Operatore: " + Ui.or(o.optString("isp"), "?") + (o.optString("city").isEmpty() ? "" : " · uscita da " + o.optString("city"))
                    + "\n🔐 Connessione al nostro server: " + o.optString("tls") + " · " + o.optString("http");
            renderHome();
        });
        Backend.api("/api/portscan", 30 * 60_000, (o, s2) -> { if (o != null && o.has("ports")) { scan = o; renderHome(); } });
        Backend.api("/api/data?name=cyber", 30 * 60_000, (o, s) -> { setUpdated(o != null ? o.optLong("at", s) : s, o != null); renderSites(o); renderWorld(o); });
        Backend.api("/api/news?topic=" + Net.enc("Sky Wifi: guasti"), 15 * 60_000, (o, s) -> { sky = NewsScreen.fromJson(o); renderHome(); });
        Backend.api("/api/news?topic=" + Net.enc("Cyber: Italia"), 15 * 60_000, (o, s) -> { itNews = NewsScreen.fromJson(o); renderWorld(lastCyber); });
        Backend.api("/api/news?topic=" + Net.enc("Cyber: mondo"), 15 * 60_000, (o, s) -> { worldNews = NewsScreen.fromJson(o); renderWorld(lastCyber); });
    }

    private List<Rss.Item> sky, itNews, worldNews;
    private JSONObject lastCyber;

    // ------------------------------------------------------------------ casa: rete locale

    /** Rete locale: cavo o Wi-Fi, segnale, velocità di collegamento, indirizzo del router. */
    private String localNetwork() {
        StringBuilder sb = new StringBuilder();
        try {
            ConnectivityManager cm = (ConnectivityManager) a.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            NetworkCapabilities nc = n != null ? cm.getNetworkCapabilities(n) : null;
            LinkProperties lp = n != null ? cm.getLinkProperties(n) : null;
            boolean wifi = nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI), eth = nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
            sb.append(eth ? "🔌 Collegata via cavo" : wifi ? "📶 Collegata in Wi-Fi" : "Rete: sconosciuta");
            nIsWifi = wifi; nIsEth = eth;
            if (wifi) {
                WifiManager wm = (WifiManager) a.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi = wm.getConnectionInfo();
                int rssi = wi.getRssi();
                nRssi = rssi; nFreq = wi.getFrequency(); nLink = wi.getLinkSpeed();
                String q = rssi >= -55 ? "ottimo" : rssi >= -67 ? "buono" : rssi >= -75 ? "discreto" : "debole";
                sb.append(String.format(Locale.ITALY, "\nSegnale %d dBm (%s) · %s · collegamento %d Mbit/s", rssi, q, wi.getFrequency() > 4900 ? "5 GHz" : "2,4 GHz", wi.getLinkSpeed()));
            }
            if (lp != null) {
                for (RouteInfo r : lp.getRoutes()) if (r.isDefaultRoute() && r.getGateway() != null) { gateway = r.getGateway().getHostAddress(); break; }
                if (!gateway.isEmpty()) sb.append("\n📡 Router: ").append(gateway).append("  (pannello: http://").append(gateway).append(")");
                StringBuilder dns = new StringBuilder();
                for (InetAddress d : lp.getDnsServers()) { if (dns.length() > 0) dns.append(", "); dns.append(d.getHostAddress()); }
                if (dns.length() > 0) sb.append("\n🧭 DNS: ").append(dns);
                nV6 = false; nLocal = "";
                for (android.net.LinkAddress la : lp.getLinkAddresses()) {
                    InetAddress ad = la.getAddress();
                    if (ad instanceof java.net.Inet4Address) nLocal = ad.getHostAddress();
                    else if (!ad.isLinkLocalAddress()) nV6 = true;
                }
                if (android.os.Build.VERSION.SDK_INT >= 28) { nPrivDns = lp.isPrivateDnsActive() ? 1 : 0; }
            }
        } catch (Exception e) { sb.append("Rete: non leggibile"); }
        return sb.toString();
    }

    private String gateway = "";
    // dati per il disegno della rete
    private boolean nIsWifi, nIsEth, nV6;
    private int nRssi = 0, nFreq = 0, nLink = 0, nPrivDns = -1;
    private String nLocal = "";
    private double latRouter = -1, latNet = -1;
    private JSONObject scan;

    /** Latenza media (connessione TCP) verso router, Cloudflare e Google, 4 tentativi ciascuno. */
    private String measureLatency() {
        StringBuilder sb = new StringBuilder();
        latNet = -1; latRouter = -1;
        Object[][] t = {{"Router", gateway, 80}, {"Cloudflare 1.1.1.1", "1.1.1.1", 443}, {"Google DNS", "8.8.8.8", 443}};
        for (Object[] x : t) {
            if (((String) x[1]).isEmpty()) continue;
            long sum = 0; int ok = 0;
            for (int i = 0; i < 4; i++) {
                long t0 = System.nanoTime();
                try (Socket s = new Socket()) { s.connect(new InetSocketAddress((String) x[1], (Integer) x[2]), 1500); sum += System.nanoTime() - t0; ok++; } catch (Exception ignored) { }
            }
            if (sb.length() > 0) sb.append("\n");
            double avg = ok == 0 ? -2 : sum / 1e6 / ok;
            if ("Router".equals(x[0])) latRouter = avg; else if (latNet < 0 || (avg > 0 && avg < latNet)) latNet = avg;
            sb.append(ok == 0 ? "🔴 " + x[0] + ": non risponde" : String.format(Locale.ITALY, "%s %s: %.0f ms%s", ok < 4 ? "🟠" : "🟢", x[0], sum / 1e6 / ok, ok < 4 ? " (" + (4 - ok) + " persi su 4)" : ""));
        }
        long t0 = System.nanoTime();
        try { InetAddress.getByName("www.wikipedia.org"); sb.append(String.format(Locale.ITALY, "\n🟢 Risoluzione nomi (DNS): %.0f ms", (System.nanoTime() - t0) / 1e6)); }
        catch (Exception e) { sb.append("\n🔴 DNS non risponde"); }
        return sb.toString();
    }

    // ------------------------------------------------------------------ speed test (Cloudflare) con storico locale

    private void speedTest() {
        if (testing) return;
        testing = true;
        speedBtn.setText("⏳ Test in corso… (circa 15 secondi)");
        Net.POOL.execute(() -> {
            double down = 0, up = 0, ping = 0;
            try {
                long t0 = System.nanoTime();
                HttpURLConnection c = (HttpURLConnection) new URL("https://speed.cloudflare.com/__down?bytes=0").openConnection();
                c.getInputStream().close();
                ping = (System.nanoTime() - t0) / 1e6;
                // download: 3 pezzi da 25 MB, prendo il migliore
                for (int k = 0; k < 3; k++) {
                    HttpURLConnection d = (HttpURLConnection) new URL("https://speed.cloudflare.com/__down?bytes=25000000").openConnection();
                    d.setConnectTimeout(8000);
                    d.setReadTimeout(15000);
                    long s0 = System.nanoTime(), n = 0;
                    try (InputStream in = d.getInputStream()) { byte[] buf = new byte[64 * 1024]; int r; while ((r = in.read(buf)) > 0) n += r; }
                    down = Math.max(down, n * 8 / ((System.nanoTime() - s0) / 1e9) / 1e6);
                }
                // upload: 10 MB
                byte[] data = new byte[10_000_000];
                HttpURLConnection u = (HttpURLConnection) new URL("https://speed.cloudflare.com/__up").openConnection();
                u.setDoOutput(true);
                u.setFixedLengthStreamingMode(data.length);
                u.setConnectTimeout(8000);
                u.setReadTimeout(20000);
                long s0 = System.nanoTime();
                try (OutputStream o = u.getOutputStream()) { for (int i = 0; i < data.length; i += 256 * 1024) o.write(data, i, Math.min(256 * 1024, data.length - i)); }
                u.getResponseCode();
                up = data.length * 8 / ((System.nanoTime() - s0) / 1e9) / 1e6;
            } catch (Exception ignored) { }
            final double fd = down, fu = up, fp = ping;
            Net.MAIN.post(() -> {
                testing = false;
                speedBtn.setText("⚡ Rifai lo speed test");
                if (fd > 0) {
                    try {
                        JSONArray h = new JSONArray(Prefs.str("speedHistory", "[]"));
                        h.put(new JSONObject().put("t", System.currentTimeMillis()).put("d", Math.round(fd)).put("u", Math.round(fu)).put("p", Math.round(fp)));
                        while (h.length() > 30) h.remove(0);
                        Prefs.put("speedHistory", h.toString());
                    } catch (Exception ignored) { }
                }
                renderHome();
            });
        });
    }

    private void renderHome() {
        home.removeAllViews();
        home.addView(SportViews.section(a, "🏠 Casa nostra · fibra Sky"));
        NetMap map = new NetMap(a);
        map.set(this);
        home.addView(map, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));
        home.addView(Ui.space(a, 1, 8));
        home.addView(speedBtn);
        home.addView(Ui.space(a, 1, 8));
        JSONArray h;
        try { h = new JSONArray(Prefs.str("speedHistory", "[]")); } catch (Exception e) { h = new JSONArray(); }
        if (h.length() > 0) {
            JSONObject last = h.optJSONObject(h.length() - 1);
            LinearLayout kp = Ui.row(a);
            for (Object[] k : new Object[][]{{"⬇ Download", last.optInt("d"), "Mbit/s"}, {"⬆ Upload", last.optInt("u"), "Mbit/s"}, {"⏱ Ping", last.optInt("p"), "ms"}}) {
                LinearLayout c = Ui.col(a);
                c.setGravity(Gravity.CENTER_HORIZONTAL);
                c.setPadding(dp(6), dp(6), dp(6), dp(6));
                Ui.focusable(c, 10, Ui.SURFACE);
                c.addView(Ui.bold(a, String.valueOf(k[1]), 24, Ui.ACCENT));
                c.addView(Ui.text(a, k[0] + " " + k[2], 10, Ui.MUTED));
                LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                kl.setMargins(0, 0, dp(6), 0);
                kp.addView(c, kl);
            }
            home.addView(kp);
            home.addView(Ui.text(a, "Ultimo test: " + new SimpleDateFormat("EEE d MMM HH:mm", Locale.ITALY).format(new Date(last.optLong("t"))), 10, Ui.FAINT));
            // storico: barre del download degli ultimi test
            int max = 1;
            for (int i = 0; i < h.length(); i++) max = Math.max(max, h.optJSONObject(i).optInt("d"));
            home.addView(Ui.space(a, 1, 6));
            home.addView(Ui.bold(a, "Storico download (ultimi " + h.length() + " test)", 11, Ui.MUTED));
            LinearLayout bars = Ui.row(a);
            bars.setGravity(Gravity.BOTTOM);
            for (int i = 0; i < h.length(); i++) {
                View b = new View(a);
                b.setBackground(Ui.round(Ui.ACCENT, dp(2)));
                LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, Math.max(dp(3), dp(60) * h.optJSONObject(i).optInt("d") / max), 1);
                bl.setMargins(dp(1), 0, dp(1), 0);
                bars.addView(b, bl);
            }
            home.addView(bars, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        } else home.addView(Ui.text(a, "Premi il pulsante per misurare la velocità della fibra: lo storico resta salvato qui.", 11, Ui.FAINT));
        home.addView(Ui.space(a, 1, 8));
        if (!latency.isEmpty()) { home.addView(Ui.bold(a, "Latenza adesso", 12, Ui.TEXT)); home.addView(Ui.text(a, latency, 12, Ui.TEXT)); home.addView(Ui.space(a, 1, 6)); }
        if (!netInfo.isEmpty()) { home.addView(Ui.text(a, netInfo, 11, Ui.MUTED)); home.addView(Ui.space(a, 1, 6)); }
        if (!whoami.isEmpty()) { home.addView(Ui.text(a, whoami, 11, Ui.MUTED)); home.addView(Ui.space(a, 1, 6)); }
        firewall();
        home.addView(Ui.text(a, "Il firewall del router Sky non manda i suoi registri all'esterno: gli attacchi bloccati si vedono solo nel pannello del router.", 10, Ui.FAINT));
        home.addView(SportViews.section(a, "📡 Guasti Sky e fibra"));
        if (sky == null) home.addView(Ui.text(a, "Carico…", 11, Ui.FAINT));
        else if (sky.isEmpty()) home.addView(Ui.bold(a, "✅ Nessuna segnalazione recente", 12, Ui.GREEN));
        else for (int i = 0; i < Math.min(5, sky.size()); i++) home.addView(news(sky.get(i), 0xFF0EA5E9));
    }

    /** Le porte di casa provate da internet (dal nostro server): aperta = qualcuno da fuori può collegarsi. */
    private void firewall() {
        home.addView(SportViews.section(a, "🧱 Firewall visto da internet"));
        if (scan == null) { home.addView(Ui.text(a, "Provo le porte più a rischio dall'esterno…", 11, Ui.FAINT)); return; }
        int open = scan.optInt("open");
        home.addView(Ui.bold(a, open == 0 ? "✅ Nessuna porta aperta verso internet: il firewall fa il suo lavoro" : "⚠️ " + open + (open == 1 ? " porta aperta" : " porte aperte") + " verso internet", 13, open == 0 ? Ui.GREEN : Ui.ORANGE));
        if (scan.optBoolean("v6")) home.addView(Ui.text(a, "(controllo fatto in IPv6, sull'indirizzo di questa TV)", 10, Ui.FAINT));
        JSONArray ps = scan.optJSONArray("ports");
        LinearLayout grid = Ui.col(a);
        LinearLayout row = null;
        for (int i = 0; ps != null && i < ps.length(); i++) {
            JSONObject p = ps.optJSONObject(i);
            if (i % 2 == 0) { row = Ui.row(a); grid.addView(row); }
            String st = p.optString("state");
            boolean op = "aperta".equals(st);
            TextView t = Ui.oneLine(Ui.text(a, (op ? "🔴 " : "🟢 ") + p.optInt("port") + " " + p.optString("name") + (op ? " · APERTA" : ""), 11, op ? Ui.ORANGE : Ui.MUTED));
            t.setPadding(dp(4), dp(2), dp(4), dp(2));
            row.addView(t, Ui.weightW(1));
        }
        home.addView(grid);
        for (int i = 0; ps != null && i < ps.length(); i++) {
            JSONObject p = ps.optJSONObject(i);
            if ("aperta".equals(p.optString("state"))) home.addView(Ui.text(a, "• " + p.optInt("port") + " (" + p.optString("what") + "): se non la usi, chiudila dal pannello del router (port forwarding / UPnP).", 10, Ui.YELLOW));
        }
        home.addView(Ui.text(a, "🟢 = chiusa o bloccata dal firewall. Controllo ripetuto ogni 30 minuti.", 10, Ui.FAINT));
        home.addView(Ui.space(a, 1, 6));
    }

    /** Disegno della rete di casa: internet → router Sky → questa TV, con ping, segnale e sicurezza. */
    static final class NetMap extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private CyberScreen s;
        NetMap(Context c) { super(c); }
        void set(CyberScreen s) { this.s = s; invalidate(); }

        private int latColor(double ms) { return ms == -1 ? 0xFF5A6478 : ms < 0 ? 0xFFEF4444 : ms < 20 ? 0xFF2ECC71 : ms < 60 ? 0xFFF5C542 : 0xFFF39C12; }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            if (s == null) return;
            float d = getResources().getDisplayMetrics().density, W = getWidth(), H = getHeight();
            float y = H * 0.40f, r = 26 * d;
            float[] x = {W * 0.14f, W * 0.5f, W * 0.86f};
            // collegamenti
            p.setStrokeWidth(4 * d);
            p.setColor(latColor(s.latNet));
            c.drawLine(x[0] + r, y, x[1] - r, y, p);
            p.setColor(s.nIsEth ? 0xFF2ECC71 : latColor(s.latRouter));
            if (s.nIsWifi) p.setPathEffect(new android.graphics.DashPathEffect(new float[]{8 * d, 6 * d}, 0));
            c.drawLine(x[1] + r, y, x[2] - r, y, p);
            p.setPathEffect(null);
            // etichette sui collegamenti
            p.setTextAlign(android.graphics.Paint.Align.CENTER);
            p.setTextSize(11 * d);
            p.setColor(0xFFB8BEC8);
            c.drawText(s.latNet > 0 ? String.format(Locale.ITALY, "ping %.0f ms", s.latNet) : s.latNet == -2 ? "internet giù!" : "…", (x[0] + x[1]) / 2, y - 8 * d, p);
            String l2 = s.nIsEth ? "cavo" : s.nIsWifi ? (s.nFreq > 4900 ? "Wi-Fi 5 GHz" : "Wi-Fi 2,4 GHz") : "";
            c.drawText(l2 + (s.latRouter > 0 ? String.format(Locale.ITALY, " · %.0f ms", s.latRouter) : ""), (x[1] + x[2]) / 2, y - 8 * d, p);
            if (s.nIsWifi && s.nLink > 0) c.drawText(s.nLink + " Mbit/s", (x[1] + x[2]) / 2, y + 16 * d, p);
            // nodi
            node(c, x[0], y, r, "☁", "Internet", s.whoIsp(), d);
            node(c, x[1], y, r, "📡", "Router Sky", s.gateway, d);
            node(c, x[2], y, r, "📺", "Questa TV", s.nLocal, d);
            // segnale Wi-Fi a barre sotto la TV
            if (s.nIsWifi && s.nRssi != 0) {
                int bars = s.nRssi >= -55 ? 4 : s.nRssi >= -67 ? 3 : s.nRssi >= -75 ? 2 : 1;
                float bx = x[2] + r + 8 * d, by = y + r * 0.8f;
                for (int i = 0; i < 4; i++) {
                    p.setColor(i < bars ? (bars >= 3 ? 0xFF2ECC71 : bars == 2 ? 0xFFF5C542 : 0xFFEF4444) : 0xFF3A404A);
                    c.drawRect(bx + i * 6 * d, by - (i + 1) * 5 * d, bx + i * 6 * d + 4 * d, by, p);
                }
                p.setColor(0xFFB8BEC8);
                p.setTextAlign(android.graphics.Paint.Align.CENTER);
                c.drawText(s.nRssi + " dBm" + (s.nFreq > 0 ? " · canale " + channel(s.nFreq) : ""), x[2], y + r + 44 * d, p);
            }
            // riga sicurezza
            p.setTextAlign(android.graphics.Paint.Align.LEFT);
            p.setTextSize(11 * d);
            String sec = (s.scan != null ? (s.scan.optInt("open") == 0 ? "🧱 Firewall ok" : "🧱 " + s.scan.optInt("open") + " porte aperte") : "🧱 firewall: controllo…")
                    + "   " + (s.nPrivDns == 1 ? "🔒 DNS cifrato" : s.nPrivDns == 0 ? "🔓 DNS non cifrato" : "")
                    + "   " + (s.nV6 ? "IPv6 attivo" : "solo IPv4");
            p.setColor(0xFFB8BEC8);
            c.drawText(sec, 8 * d, H - 8 * d, p);
        }

        private void node(android.graphics.Canvas c, float x, float y, float r, String icon, String name, String sub, float d) {
            p.setColor(0xFF1B2330);
            c.drawCircle(x, y, r, p);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(2 * d);
            p.setColor(0xFF66E0FF);
            c.drawCircle(x, y, r, p);
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setTextAlign(android.graphics.Paint.Align.CENTER);
            p.setTextSize(r * 0.9f);
            c.drawText(icon, x, y + r * 0.32f, p);
            p.setTextSize(12 * d);
            p.setColor(0xFFFFFFFF);
            p.setFakeBoldText(true);
            c.drawText(name, x, y + r + 16 * d, p);
            p.setFakeBoldText(false);
            p.setTextSize(10 * d);
            p.setColor(0xFF8A94A6);
            if (sub != null && !sub.isEmpty()) c.drawText(sub, x, y + r + 30 * d, p);
        }

        private static int channel(int f) { return f >= 5000 ? (f - 5000) / 5 : f == 2484 ? 14 : (f - 2407) / 5; }
    }

    String whoIsp() { return whoIp; }
    private String whoIp = "";

    // ------------------------------------------------------------------ i nostri siti

    private void renderSites(JSONObject o) {
        lastCyber = o;
        sites.removeAllViews();
        sites.addView(SportViews.section(a, "🌐 I nostri siti e il nostro server"));
        JSONArray ss = o != null ? o.optJSONArray("sites") : null;
        if (ss == null) { sites.addView(Ui.text(a, "I controlli arrivano da GitHub ogni 3 ore.", 11, Ui.FAINT)); return; }
        for (int i = 0; i < ss.length(); i++) {
            JSONObject s = ss.optJSONObject(i);
            JSONArray ch = s.optJSONArray("checks");
            int ok = s.optInt("ok"), n = ch != null ? ch.length() : 0;
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(10), dp(8), dp(10), dp(8));
            Ui.focusable(c, 12, Ui.SURFACE);
            c.addView(Ui.bold(a, (ok == n ? "🟢 " : ok >= n - 1 ? "🟠 " : "🔴 ") + s.optString("host") + "  " + ok + "/" + n, 13, Ui.TEXT));
            if (s.has("cloudflare")) c.addView(Ui.text(a, s.optBoolean("cloudflare") ? "☁️ protetto da Cloudflare" : "☁️ non passa da Cloudflare (server: " + Ui.or(s.optString("server"), "?") + ")", 10, Ui.MUTED));
            for (int k = 0; k < n; k++) {
                JSONObject x = ch.optJSONObject(k);
                c.addView(Ui.text(a, (x.optBoolean("ok") ? "✅ " : "⚠️ ") + x.optString("what") + " · " + x.optString("info"), 11, x.optBoolean("ok") ? Ui.MUTED : Ui.ORANGE));
            }
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(8));
            sites.addView(c, lp);
        }
        sites.addView(SportViews.section(a, "🔒 L'app"));
        sites.addView(Ui.text(a, "• Ogni indirizzo del server chiede la chiave dell'app; dopo 20 tentativi sbagliati l'indirizzo viene bloccato.\n"
                + "• Le app si scaricano solo da link con chiave o da link temporanei (48 ore).\n"
                + "• I dati personali (calendario, scadenze, garage, cantina) stanno nel database privato, non nel codice.\n"
                + "• Le password (WordPress, Strava, Cloudflare) sono solo nei secret di GitHub.", 11, Ui.MUTED));
        // vulnerabilità sfruttate davvero
        JSONArray kev = o.optJSONArray("kev");
        if (kev != null && kev.length() > 0) {
            sites.addView(SportViews.section(a, "🐞 Vulnerabilità sfruttate in questi giorni"));
            sites.addView(Ui.text(a, "Dall'elenco ufficiale CISA: se usi uno di questi prodotti, aggiornalo.", 10, Ui.FAINT));
            for (int i = 0; i < Math.min(10, kev.length()); i++) {
                JSONObject v = kev.optJSONObject(i);
                LinearLayout c = Ui.col(a);
                c.setPadding(dp(8), dp(5), dp(8), dp(5));
                Ui.focusable(c, 8, v.optBoolean("ransomware") ? 0xFF3A1414 : Ui.SURFACE);
                c.addView(Ui.oneLine(Ui.bold(a, v.optString("vendor") + " " + v.optString("product"), 12, Ui.TEXT)));
                c.addView(Ui.oneLine(Ui.text(a, v.optString("cve") + " · " + v.optString("date") + (v.optBoolean("ransomware") ? " · usata dai ransomware" : ""), 10, v.optBoolean("ransomware") ? RED : Ui.MUTED)));
                LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, dp(4));
                sites.addView(c, lp);
            }
        }
    }

    // ------------------------------------------------------------------ il mondo

    private void renderWorld(JSONObject o) {
        world.removeAllViews();
        world.addView(SportViews.section(a, "🌍 Attacchi nel mondo (ultime 24 ore)"));
        JSONObject r = o != null ? o.optJSONObject("radar") : null;
        boolean any = false;
        if (r != null) {
            any |= bars("Da dove partono", r.optJSONArray("origin"), RED);
            any |= bars("Chi viene attaccato", r.optJSONArray("target"), Ui.ORANGE);
        }
        if (!any) world.addView(Ui.text(a, "Dati Cloudflare Radar non disponibili (serve il permesso Radar sul token Cloudflare).", 10, Ui.FAINT));
        world.addView(SportViews.section(a, "🇮🇹 Notizie in Italia"));
        if (itNews != null) for (int i = 0; i < Math.min(6, itNews.size()); i++) world.addView(news(itNews.get(i), RED));
        world.addView(SportViews.section(a, "🌐 Dal mondo (tradotte)"));
        if (worldNews != null) for (int i = 0; i < Math.min(6, worldNews.size()); i++) world.addView(news(worldNews.get(i), 0xFFA855F7));
    }

    private boolean bars(String title, JSONArray arr, int color) {
        if (arr == null || arr.length() == 0) return false;
        world.addView(Ui.bold(a, title, 12, Ui.TEXT));
        double max = 0.1;
        for (int i = 0; i < arr.length(); i++) max = Math.max(max, arr.optJSONObject(i).optDouble("pct"));
        for (int i = 0; i < Math.min(7, arr.length()); i++) {
            JSONObject x = arr.optJSONObject(i);
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(Ui.oneLine(Ui.text(a, x.optString("name"), 11, Ui.TEXT)), new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout bar = Ui.row(a);
            View f = new View(a);
            f.setBackground(Ui.round(color, dp(3)));
            int w = (int) Math.round(100 * x.optDouble("pct") / max);
            bar.addView(f, new LinearLayout.LayoutParams(0, dp(8), Math.max(1, w)));
            if (w < 100) bar.addView(new View(a), new LinearLayout.LayoutParams(0, dp(8), 100 - w));
            row.addView(bar, Ui.weightW(1));
            row.addView(Ui.text(a, String.format(Locale.ITALY, " %.1f%%", x.optDouble("pct")), 10, Ui.MUTED));
            world.addView(row);
        }
        world.addView(Ui.space(a, 1, 6));
        return true;
    }

    private View news(Rss.Item it, int color) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(8), dp(5), dp(8), dp(5));
        Ui.focusable(c, 8, Ui.SURFACE);
        c.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
        c.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 10, color)));
        c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(4));
        c.setLayoutParams(lp);
        return c;
    }
}
