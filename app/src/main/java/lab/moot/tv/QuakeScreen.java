package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Terremoti INGV in diretta (ogni 5 minuti): prima Verona e Villa Basilica (LU), poi gli ultimi in Italia e i più forti della settimana.
 */
public class QuakeScreen extends Screen {

    private static final class Place {
        final String name; final double lat, lon; final int radiusKm;
        Place(String name, double lat, double lon, int radiusKm) { this.name = name; this.lat = lat; this.lon = lon; this.radiusKm = radiusKm; }
    }

    private static final Place[] HOME = {
            new Place("Verona", 45.4384, 10.9916, 80),
            new Place("Villa Basilica (LU)", 43.9279, 10.6464, 60),
    };

    private static final class Q {
        String id, place, magType;
        double mag, lat, lon, depth;
        long time;
    }

    private LinearLayout near, latest, strong;
    private long loadedAt;
    private View first;
    private View worldChip;

    public QuakeScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Terremoti · INGV", "Dati ufficiali INGV in diretta · aggiornati ogni 5 minuti · OK per la scheda dell'evento", 0xFFFF8A3D));
        LinearLayout qbar = Ui.row(a);
        worldChip = Ui.chip(a, "🌍 Nel mondo · mappa e danni", v -> a.open(new WorldQuakeScreen(a)));
        qbar.addView(worldChip);
        qbar.addView(Ui.space(a, 8, 1));
        qbar.addView(Ui.chip(a, "🌊 Tsunami, alluvioni e fiumi", v -> a.open(new WaterHazardScreen(a))));
        qbar.addView(Ui.space(a, 8, 1));
        qbar.addView(Ui.chip(a, "🌪 Tornado", v -> a.open(new TornadoScreen(a))));
        qbar.addView(Ui.space(a, 8, 1));
        qbar.addView(Ui.chip(a, "🗺 Nazioni e capitali", v -> a.open(new AtlasScreen(a))));
        Ui.equal(qbar);
        main.addView(qbar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        near = Ui.panel(a);
        latest = Ui.panel(a);
        strong = Ui.panel(a);
        cols.addView(near, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.05f));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(latest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(strong, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.95f));
        main.addView(cols, Ui.weightV(1));
        near.addView(empty("Carico i dati INGV…"));
        return root;
    }

    @Override public View firstFocus() { return first != null ? first : worldChip; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        String start = f.format(new java.util.Date(System.currentTimeMillis() - 7L * 86_400_000L)) + "T00:00:00";
        String url = "https://webservices.ingv.it/fdsnws/event/1/query?starttime=" + start
                + "&minlat=35&maxlat=48&minlon=5&maxlon=20&minmag=0.5&orderby=time&format=geojson&limit=800";
        Net.cached("ingv", url, null, 4 * 60_000, (body, fresh, saved) -> {
            List<Q> qs = parse(body);
            setUpdated(saved, !qs.isEmpty());
            render(qs);
        });
    }

    private static List<Q> parse(String body) {
        List<Q> out = new ArrayList<>();
        if (body == null || body.isEmpty()) return out;
        try {
            JSONArray fs = new JSONObject(body).optJSONArray("features");
            SimpleDateFormat p = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
            p.setTimeZone(TimeZone.getTimeZone("UTC"));
            for (int i = 0; fs != null && i < fs.length(); i++) {
                JSONObject f = fs.optJSONObject(i);
                JSONObject pr = f.optJSONObject("properties");
                JSONArray c = f.optJSONObject("geometry") != null ? f.optJSONObject("geometry").optJSONArray("coordinates") : null;
                if (pr == null || c == null) continue;
                Q q = new Q();
                q.id = pr.optString("eventId");
                q.place = pr.optString("place");
                q.magType = pr.optString("magType", "ML");
                q.mag = pr.optDouble("mag", 0);
                q.lon = c.optDouble(0); q.lat = c.optDouble(1); q.depth = c.optDouble(2);
                String t = pr.optString("time");
                try { q.time = p.parse(t.length() > 19 ? t.substring(0, 19) : t).getTime(); } catch (Exception e) { continue; }
                out.add(q);
            }
        } catch (Exception ignored) { }
        return out;
    }

    static double km(double la1, double lo1, double la2, double lo2) {
        double r = 6371, dLa = Math.toRadians(la2 - la1), dLo = Math.toRadians(lo2 - lo1);
        double h = Math.sin(dLa / 2) * Math.sin(dLa / 2) + Math.cos(Math.toRadians(la1)) * Math.cos(Math.toRadians(la2)) * Math.sin(dLo / 2) * Math.sin(dLo / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }

    private static int magColor(double m) {
        return m >= 5 ? Ui.RED : m >= 4 ? Ui.ORANGE : m >= 3 ? Ui.ACCENT : m >= 2 ? Ui.GREEN : Ui.FAINT;
    }

    private static String when(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Weather.dayName(c, true) + " " + String.format(Locale.ITALY, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    private void render(List<Q> qs) {
        near.removeAllViews(); latest.removeAllViews(); strong.removeAllViews();
        first = null;
        if (qs.isEmpty()) { near.addView(empty("Dati INGV non disponibili ora")); return; }

        // ---- vicino a casa
        near.addView(SportViews.section(a, "📍 Vicino a casa · 7 giorni"));
        for (Place pl : HOME) {
            List<Q> mine = new ArrayList<>();
            for (Q q : qs) if (km(pl.lat, pl.lon, q.lat, q.lon) <= pl.radiusKm) mine.add(q);
            LinearLayout card = Ui.col(a);
            card.setPadding(dp(10), dp(8), dp(10), dp(8));
            Ui.focusable(card, 12, Ui.SURFACE_2);
            if (first == null) first = card;
            LinearLayout h = Ui.row(a);
            h.addView(Ui.oneLine(Ui.bold(a, pl.name, 14, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            h.addView(Ui.text(a, "entro " + pl.radiusKm + " km", 10, Ui.FAINT));
            card.addView(h);
            if (mine.isEmpty()) {
                card.addView(Ui.bold(a, "✓ Nessuna scossa", 13, Ui.GREEN));
            } else {
                double max = 0;
                for (Q q : mine) max = Math.max(max, q.mag);
                card.addView(Ui.oneLine(Ui.text(a, mine.size() + (mine.size() == 1 ? " scossa" : " scosse") + " · massima M " + String.format(Locale.ITALY, "%.1f", max), 11, magColor(max))));
                for (int i = 0; i < Math.min(3, mine.size()); i++) {
                    Q q = mine.get(i);
                    int d = (int) Math.round(km(pl.lat, pl.lon, q.lat, q.lon));
                    card.addView(Ui.oneLine(Ui.text(a, "M " + String.format(Locale.ITALY, "%.1f", q.mag) + " · " + when(q.time) + " · " + d + " km · " + short_(q.place), 10, Ui.MUTED)));
                }
                final Q top = mine.get(0);
                card.setOnClickListener(v -> openEvent(top));
            }
            near.addView(card);
            near.addView(Ui.space(a, 1, 8));
        }
        // riepilogo
        long dayAgo = System.currentTimeMillis() - 86_400_000L;
        int today = 0, over3 = 0;
        for (Q q : qs) { if (q.time >= dayAgo) today++; if (q.mag >= 3) over3++; }
        near.addView(SportViews.section(a, "Italia"));
        near.addView(Ui.text(a, today + " scosse nelle ultime 24 ore", 12, Ui.TEXT));
        near.addView(Ui.text(a, qs.size() + " in 7 giorni · " + over3 + " di magnitudo 3 o più", 11, Ui.MUTED));
        TextView n = Ui.text(a, "Indicativamente: sotto M 2.5 quasi mai avvertite, da M 3.5 avvertite vicino all'epicentro, da M 5 possibili danni.", 10, Ui.FAINT);
        n.setPadding(0, dp(6), 0, 0);
        near.addView(n);

        // ---- ultimi in Italia (M ≥ 2)
        latest.addView(SportViews.section(a, "🕒 Ultimi in Italia · M 2 o più"));
        int c = 0;
        for (Q q : qs) {
            if (q.mag < 2) continue;
            latest.addView(row(q, true));
            if (++c >= 11) break;
        }
        if (c == 0) latest.addView(Ui.text(a, "Nessuna scossa sopra M 2 negli ultimi giorni", 12, Ui.MUTED));

        // ---- più forti della settimana
        strong.addView(SportViews.section(a, "💥 Più forti · 7 giorni"));
        List<Q> sorted = new ArrayList<>(qs);
        Collections.sort(sorted, (x, y) -> Double.compare(y.mag, x.mag));
        for (int i = 0; i < Math.min(8, sorted.size()); i++) strong.addView(row(sorted.get(i), false));
    }

    private View row(Q q, boolean showDist) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(6), dp(4), dp(6), dp(4));
        Ui.focusable(r, 8, Ui.SURFACE);
        TextView m = Ui.bold(a, String.format(Locale.ITALY, "%.1f", q.mag), 14, 0xFF000000);
        m.setGravity(Gravity.CENTER);
        m.setBackground(Ui.round(magColor(q.mag), dp(8)));
        r.addView(m, new LinearLayout.LayoutParams(dp(40), dp(28)));
        r.addView(Ui.space(a, 8, 1));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.oneLine(Ui.bold(a, q.place, 12, Ui.TEXT)));
        int dv = (int) Math.round(km(HOME[0].lat, HOME[0].lon, q.lat, q.lon));
        int dl = (int) Math.round(km(HOME[1].lat, HOME[1].lon, q.lat, q.lon));
        String sub = when(q.time) + " · prof. " + Math.round(q.depth) + " km" + (showDist ? " · " + dv + " km da VR · " + dl + " da Lucca" : "");
        t.addView(Ui.oneLine(Ui.text(a, sub, 10, Ui.MUTED)));
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.setOnClickListener(v -> openEvent(q));
        LinearLayout wrap = Ui.col(a);
        wrap.addView(r);
        wrap.addView(Ui.space(a, 1, 3));
        return wrap;
    }

    private void openEvent(Q q) {
        Rss.Item it = new Rss.Item();
        it.title = "Terremoto M " + String.format(Locale.ITALY, "%.1f", q.mag) + " · " + q.place;
        it.summary = "Magnitudo " + String.format(Locale.ITALY, "%.1f", q.mag) + " (" + q.magType + "), " + when(q.time)
                + ", profondità " + Math.round(q.depth) + " km.\n"
                + "Distanza da Verona: " + Math.round(km(HOME[0].lat, HOME[0].lon, q.lat, q.lon)) + " km · da Villa Basilica: "
                + Math.round(km(HOME[1].lat, HOME[1].lon, q.lat, q.lon)) + " km.\n"
                + "Coordinate: " + String.format(Locale.ROOT, "%.3f, %.3f", q.lat, q.lon) + ". Scheda completa INGV con mappa e risentimenti: inquadra il QR.";
        it.link = "https://terremoti.ingv.it/event/" + q.id;
        it.source = "INGV";
        it.time = q.time;
        a.open(new ArticleScreen(a, it));
    }

    private static String short_(String place) {
        return place.length() > 28 ? place.substring(0, 27) + "…" : place;
    }
}
