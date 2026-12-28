package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/** Bici (gravel, strada, rulli): km e ore, fuori vs rulli, velocità, manutenzione per km e consigli da principiante. */
public class BikeScreen extends Screen {

    private static final int BLUE = 0xFF4FA3FF;
    private LinearLayout body;
    private long loadedAt;
    private View first;

    private static final String[] TIPS = {
            "Gonfia le gomme prima di ogni uscita: sul gravel 2,2–2,8 bar a seconda del peso e del fondo. Meno pressione = più grip sullo sterrato.",
            "Pedala agile: 80–90 pedalate al minuto stancano meno le gambe di rapporti duri a bassa cadenza.",
            "In salita cambia prima che diventi dura, non sotto sforzo: la catena e il cambio ringraziano.",
            "Uscite lunghe facili (puoi parlare mentre pedali) costruiscono la base più di quelle brevi a tutta.",
            "Sui rulli 45–60 minuti bastano: ventilatore davanti, borraccia, e varia l'intensità ogni 5–10 minuti.",
            "Mangia qualcosa ogni 45 minuti nelle uscite sopra le 2 ore, prima di avere fame.",
            "Dopo il fango: acqua sulla bici, asciuga la catena e rilubrifica. Mai idropulitrice sui cuscinetti.",
            "Porta sempre camera d'aria o kit tubeless, leve, pompetta o CO₂ e un multitool.",
    };

    public BikeScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Bici · " + Config.OWNER_NAME, "Gravel · strada · rulli — da Strava", BLUE));
        // il garage sta qui dentro: riguarda le bici
        LinearLayout bar = Ui.row(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        garageChip = Ui.chip(a, "⚙️  Garage · bici, km e manutenzione", v -> a.open(new GarageScreen(a)));
        bar.addView(garageChip);
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "📰 Mondo gravel, Canyon e Zwift", v -> a.open(new TopicTabsScreen(a, "🚴 Mondo bici", "Gravel · percorsi ed eventi · Canyon · Zwift e rulli — tutto in italiano", 0xFF84CC16, new String[][]{
                {"🪨 Gravel", "Bici: gravel", "Novità, prove e consigli sul mondo gravel, da siti italiani e stranieri, tradotti in automatico."},
                {"🗺 Percorsi ed eventi", "Bici: percorsi ed eventi", "Itinerari, anelli e granfondo gravel in Italia, con occhio a Veneto, Lessinia, Garda e Valpolicella."},
                {"📣 Canyon", "Bici: Canyon", "Novità Canyon (Grizl, Grail…) e soprattutto eventuali richiami di sicurezza, tradotti.\n\nI richiami ufficiali sono anche su canyon.com, nella pagina Sicurezza / Richiami."},
                {"🖥 Zwift e rulli", "Bici: Zwift e rulli", "Zwift non permette ad altre app di collegarsi direttamente. Però funziona così: in Zwift vai su Impostazioni → Connessioni → Strava. Da lì ogni sessione sui rulli arriva su Strava e quindi qui, nella pagina Bici, contata come “Zwift” (ore, km, fuori contro rulli).\n\nQui intanto le novità di Zwift e dei rulli smart, tradotte."},
        }))));
        LinearLayout bar2 = Ui.row(a);
        bar2.setPadding(0, dp(8), 0, 0);
        bar2.addView(Ui.chip(a, "🚴 Tutte le uscite con i grafici", v -> a.open(new RunListScreen(a, "", "bike"))));
        bar2.addView(Ui.space(a, 8, 1));
        bar2.addView(Ui.chip(a, "🗺 Percorsi vicini, dal più facile", v -> routes()));
        main.addView(bar);
        main.addView(bar2);
        main.addView(Ui.space(a, 1, 8));
        body = Ui.col(a);
        main.addView(body, Ui.weightV(1));
        body.addView(empty("Carico la bici…"));
        return root;
    }

    private void routes() {
        Backend.api("/api/bikeroutes", 60 * 60_000, (o, s) -> {
            JSONArray I = o == null ? null : o.optJSONArray("items");
            if (I == null || I.length() == 0) { a.toast("Percorsi non disponibili ora"); return; }
            String[] lv = {"", "🟢 per iniziare", "🟡 medio", "🟠 impegnativo", "🔴 molto duro"};
            java.util.List<String[]> l = new java.util.ArrayList<>();
            l.add(new String[]{"Da dove partire", o.optString("intro")});
            for (int i = 0; i < I.length(); i++) {
                JSONObject x = I.optJSONObject(i);
                l.add(new String[]{x.optString("name"), x.optString("area") + " · " + lv[Math.max(0, Math.min(4, x.optInt("lv")))] + "\n" + fmt(x.optDouble("km")) + " km" + (x.isNull("up") ? "" : " · " + x.optInt("up") + " m di salita") + "\n" + x.optString("note") + "\nTraccia: " + x.optString("src") + " (link dal PC o dal telefono, Bici → Percorsi vicini)"});
            }
            a.open(new BigTextScreen(a, "🗺 Percorsi vicini", "Prima di partire controlla traccia, meteo, neve e divieti", l.toArray(new String[0][]), null));
        });
    }

    private TextView garageChip;

    @Override public View firstFocus() { return first != null ? first : garageChip; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            JSONObject s = o != null ? o.optJSONObject("strava") : null;
            setUpdated(saved, o != null);
            render(s != null ? s.optJSONObject("bike") : null);
        });
    }

    private void render(JSONObject b) {
        body.removeAllViews();
        first = null;
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.panel(a), right = Ui.panel(a);
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        body.addView(cols, Ui.weightV(1));

        if (b == null) {
            left.addView(Ui.bold(a, "🚴 In attesa della prima uscita", 18, Ui.TEXT));
            TextView t = Ui.text(a, "Appena registri su Strava un'uscita in bici (gravel, strada, MTB) o sui rulli (Zwift, MyWhoosh…), qui compaiono km, ore, dislivello, fuori contro rulli e velocità.\n\n"
                    + "Aggiungi la bici su Strava (Impostazioni → La mia attrezzatura → Aggiungi bici): così calcolo la manutenzione sui km veri.\n\n"
                    + "Zwift, MyWhoosh, Rouvy, TrainerRoad: collegali a Strava dalle loro impostazioni (\"Collega Strava\") e le uscite sui rulli arrivano qui da sole.", 12, Ui.MUTED);
            t.setPadding(0, dp(8), 0, 0);
            left.addView(t);
            tips(right);
            first = left;
            return;
        }
        JSONObject l30 = b.optJSONObject("last30"), p30 = b.optJSONObject("prev30"), wk = b.optJSONObject("week");
        LinearLayout k = Ui.row(a);
        k.addView(kpi("Questa settimana", fmt(wk.optDouble("km")) + " km", wk.optInt("rides") + " uscite · " + fmt(wk.optDouble("hours")) + " h"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        k.addView(Ui.space(a, 8, 1));
        double d = l30.optDouble("km") - p30.optDouble("km");
        k.addView(kpi("Ultimi 30 giorni", fmt(l30.optDouble("km")) + " km", (d >= 0 ? "▲ +" : "▼ ") + fmt(Math.abs(d)) + " km vs mese prima · " + l30.optInt("elev") + " m D+"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        k.addView(Ui.space(a, 8, 1));
        JSONObject in = b.optJSONObject("indoor30"), out = b.optJSONObject("outdoor30");
        k.addView(kpi("Fuori / rulli · 30 gg", fmt(out.optDouble("hours")) + " h / " + fmt(in.optDouble("hours")) + " h", "velocità media fuori " + fmt(b.optDouble("speed30")) + " km/h"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        left.addView(k);
        JSONObject types = b.optJSONObject("types");
        if (types != null && types.length() > 0) {
            StringBuilder tb = new StringBuilder("30 giorni per tipo:  ");
            for (java.util.Iterator<String> it = types.keys(); it.hasNext(); ) {
                String tk = it.next();
                JSONObject t = types.optJSONObject(tk);
                String ic = tk.equals("Zwift") || tk.equals("Rulli") ? "🏠 " : tk.equals("Gravel") ? "🪨 " : tk.equals("MTB") ? "⛰ " : "🚴 ";
                tb.append(ic).append(tk).append(" ").append(t.optInt("km")).append(" km (").append(t.optInt("n")).append(")   ");
            }
            TextView tt = Ui.oneLine(Ui.text(a, tb.toString(), 11, Ui.MUTED));
            tt.setPadding(0, dp(6), 0, 0);
            left.addView(tt);
        }
        JSONObject form = b.optJSONObject("form");
        if (form != null) {
            TextView f = Ui.oneLine(Ui.bold(a, "📈 Forma (corsa + bici): " + form.optString("status") + " · " + form.optInt("acute") + " min questa settimana, media " + form.optInt("chronic") + " min", 11, Ui.TEXT));
            f.setPadding(0, dp(6), 0, 0);
            left.addView(f);
        }
        left.addView(SportViews.section(a, "Km a settimana (8 settimane)"));
        JSONArray w = b.optJSONArray("weeks");
        double[] v = new double[w != null ? w.length() : 0];
        String[] lab = new String[v.length];
        for (int i = 0; i < v.length; i++) { v[i] = w.optJSONObject(i).optDouble("km"); lab[i] = i == v.length - 1 ? "ora" : "-" + (v.length - 1 - i); }
        Bars bars = new Bars(a).set(v, lab, BLUE);
        left.addView(bars, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(90)));
        left.addView(SportViews.section(a, "Ultime uscite"));
        JSONArray last = b.optJSONArray("last");
        for (int i = 0; last != null && i < Math.min(4, last.length()); i++) {
            JSONObject x = last.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(8), dp(4), dp(8), dp(4));
            Ui.focusable(r, 8, Ui.SURFACE_2);
            if (first == null) first = r;
            r.addView(Ui.text(a, x.optBoolean("indoor") ? "🏠" : x.optString("type").contains("Gravel") ? "🪨" : "🚴", 14, Ui.TEXT));
            r.addView(Ui.space(a, 8, 1));
            r.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 12, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            r.addView(Ui.text(a, fmt(x.optDouble("km")) + " km · " + x.optInt("min") + " min · " + x.optInt("elev") + " m" + (x.optDouble("watts") > 0 ? " · " + Math.round(x.optDouble("watts")) + " W" : "")
                    + " · 🔥 " + (x.optBoolean("kcalEst") ? "~" : "") + x.optInt("kcal") + " kcal · 💧 ~" + fmt(x.optDouble("fluids")) + " L", 11, Ui.MUTED));
            left.addView(r);
            left.addView(Ui.space(a, 1, 3));
        }
        // traccia dell'ultima uscita all'aperto
        for (int i = 0; last != null && i < last.length(); i++) {
            JSONObject x = last.optJSONObject(i);
            if (x.optString("poly").isEmpty()) continue;
            right.addView(SportViews.section(a, "🗺 Ultimo giro: " + x.optString("name")));
            RouteView rv = new RouteView(a).set(x.optString("poly"), BLUE);
            rv.setBackground(Ui.round(Ui.SURFACE_2, dp(10)));
            right.addView(rv, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(110)));
            right.addView(Ui.oneLine(Ui.text(a, fmt(x.optDouble("km")) + " km · " + x.optInt("elev") + " m D+ · 🔥 " + (x.optBoolean("kcalEst") ? "~" : "") + x.optInt("kcal") + " kcal · 💧 bevi ~" + fmt(x.optDouble("fluids")) + " L", 10, Ui.MUTED)));
            break;
        }
        // manutenzione
        right.addView(SportViews.section(a, "🔧 Manutenzione"));
        TextView gar = Ui.oneLine(Ui.bold(a, "🚲 Apri il mio garage: bici, km e lavori ›", 12, Ui.ACCENT));
        gar.setPadding(dp(8), dp(6), dp(8), dp(6));
        Ui.focusable(gar, 8, Ui.SURFACE_2);
        gar.setOnClickListener(gv -> a.open(new GarageScreen(a)));
        right.addView(gar);
        if (first == null) first = gar;
        JSONArray bikes = b.optJSONArray("bikes");
        if (bikes == null || bikes.length() == 0) right.addView(Ui.text(a, "Aggiungi la bici su Strava per i promemoria di manutenzione.", 11, Ui.MUTED));
        for (int i = 0; bikes != null && i < bikes.length(); i++) {
            JSONObject bk = bikes.optJSONObject(i);
            int km = bk.optInt("km");
            right.addView(Ui.bold(a, bk.optString("name") + " · " + String.format(Locale.ITALY, "%,d km", km), 13, Ui.TEXT));
            JSONArray sv = bk.optJSONArray("service");
            for (int j = 0; sv != null && j < sv.length(); j++) {
                JSONObject x = sv.optJSONObject(j);
                int left_ = x.optInt("next") - km;
                int col = left_ <= x.optInt("every") * 0.1 ? Ui.ORANGE : Ui.MUTED;
                TextView t = Ui.oneLine(Ui.text(a, (col == Ui.ORANGE ? "⚠ " : "• ") + x.optString("what") + " · tra " + left_ + " km", 11, col));
                t.setPadding(0, dp(2), 0, dp(2));
                right.addView(t);
            }
        }
        tips(right);
    }

    private void tips(LinearLayout p) {
        p.addView(SportViews.section(a, "💡 Consiglio della settimana"));
        int w = Calendar.getInstance().get(Calendar.WEEK_OF_YEAR);
        TextView t = Ui.text(a, TIPS[w % TIPS.length], 12, Ui.TEXT);
        t.setLineSpacing(0, 1.2f);
        p.addView(t);
        TextView t2 = Ui.text(a, TIPS[(w + 3) % TIPS.length], 11, Ui.MUTED);
        t2.setPadding(0, dp(6), 0, 0);
        t2.setLineSpacing(0, 1.2f);
        p.addView(t2);
    }

    private View kpi(String label, String value, String sub) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(6), dp(10), dp(6));
        c.setBackground(Ui.round(Ui.SURFACE_2, dp(12)));
        c.addView(Ui.oneLine(Ui.bold(a, label, 10, Ui.MUTED)));
        c.addView(Ui.oneLine(Ui.bold(a, value, 18, BLUE)));
        c.addView(Ui.oneLine(Ui.text(a, sub, 9, Ui.FAINT)));
        return c;
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.ITALY, "%.1f", v);
    }
}
