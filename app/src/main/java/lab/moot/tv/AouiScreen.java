package lab.moot.tv;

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

import java.util.List;

/** 🏥 Lavoro AOUI: albo (delibere e determine) diviso "ci riguarda" / "utile da dipendente", notizie AOUI e contratto. */
public class AouiScreen extends Screen {
    private LinearLayout left, mid, right;
    private View first;
    private long loadedAt;
    private String kind = "Tutti";

    public AouiScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🏥 Lavoro AOUI", "Albo dell'azienda: quello che riguarda il magazzino e i dipendenti · notizie e contratto", 0xFF4FD1C5));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView s1 = new ScrollView(a); s1.setFocusable(false);
        left = Ui.col(a); s1.addView(left);
        cols.addView(s1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 5));
        cols.addView(Ui.space(a, 12, 1));
        mid = Ui.panel(a);
        cols.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 12, 1));
        ScrollView s3 = new ScrollView(a); s3.setFocusable(false);
        right = Ui.col(a); s3.addView(right);
        cols.addView(s3, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico l'albo…"));
        mid.addView(Ui.text(a, "Scegli un atto a sinistra", 12, Ui.FAINT));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/albo", 30 * 60_000, (o, saved) -> { setUpdated(saved, o != null); last = o; render(); });
        right.removeAllViews();
        news("AOUI Verona", "🏥 Notizie AOUI e Borgo Trento");
        news("Contratto sanità", "📑 Contratto sanità, aumenti e scioperi");
    }
    private JSONObject last;

    private void news(String topic, String title) {
        Backend.api("/api/news?topic=" + Net.enc(topic), 30 * 60_000, (o, s) -> {
            List<Rss.Item> its = NewsScreen.fromJson(o);
            right.addView(SportViews.section(a, title));
            for (int i = 0; its != null && i < Math.min(5, its.size()); i++) {
                Rss.Item it = its.get(i);
                LinearLayout r = Ui.col(a);
                r.setPadding(dp(10), dp(5), dp(10), dp(5));
                Ui.focusable(r, 10, Ui.SURFACE);
                r.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
                r.addView(Ui.oneLine(Ui.text(a, it.source, 10, Ui.MUTED)));
                r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
                right.addView(r);
                right.addView(Ui.space(a, 1, 4));
            }
            if (its == null || its.isEmpty()) right.addView(Ui.text(a, "Niente di nuovo", 11, Ui.FAINT));
        });
    }

    private void render() {
        left.removeAllViews();
        first = null;
        LinearLayout tabs = Ui.row(a);
        for (String k : new String[]{"Tutti", "Delibere", "Determine"}) {
            tabs.addView(Ui.chip(a, (k.equals(kind) ? "● " : "") + k, v -> { kind = k; render(); }));
            tabs.addView(Ui.space(a, 8, 1));
        }
        tabs.addView(Ui.chip(a, "📇 Il mio lavoro", v -> job()));
        tabs.addView(Ui.space(a, 8, 1));
        tabs.addView(Ui.chip(a, "💶 Stipendio e netto", v -> a.open(new SalaryScreen(a, "netto"))));
        tabs.addView(Ui.space(a, 8, 1));
        tabs.addView(Ui.chip(a, "📑 Il mio contratto", v -> a.open(new SalaryScreen(a, "contratto"))));
        tabs.addView(Ui.space(a, 8, 1));
        tabs.addView(Ui.chip(a, "🧭 Carriera", v -> a.open(new SalaryScreen(a, "carriera"))));
        tabs.addView(Ui.space(a, 8, 1));
        tabs.addView(Ui.chip(a, "⏱ Periodo di prova", v -> probation()));
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(tabs);
        left.addView(hs);
        // 🎯 occasioni di carriera (selezioni interne, progressioni, concorsi da assistente): in alto, in rosso, impossibile non vederle
        int nCareer = last != null ? last.optInt("career") : 0;
        if (nCareer > 0) {
            TextView ban = Ui.lines(Ui.bold(a, "🔴 " + (nCareer == 1 ? "C'È UN'OCCASIONE DI CARRIERA PER TE" : "CI SONO " + nCareer + " OCCASIONI DI CARRIERA PER TE") + ": selezione interna, progressione o concorso che puoi fare. Sono qui sotto, in rosso.", 15, 0xFFFFFFFF), 3);
            ban.setPadding(dp(12), dp(8), dp(12), dp(8));
            ban.setBackground(Ui.round(0xFFB3261E, dp(10)));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
            bl.setMargins(0, dp(6), 0, dp(4));
            left.addView(ban, bl);
        }
        job();
        JSONArray it = last != null ? last.optJSONArray("items") : null;
        if (it == null || it.length() == 0) { left.addView(empty("Nessun atto che ci riguarda in pubblicazione ora")); return; }
        int lv = 0;
        for (int i = 0; i < it.length(); i++) {
            JSONObject x = it.optJSONObject(i);
            String k = x.optString("kind");
            if (kind.equals("Delibere") && !k.toLowerCase().startsWith("delib")) continue;
            if (kind.equals("Determine") && !k.toLowerCase().startsWith("determ")) continue;
            if (x.optInt("lv", 2) != lv) { lv = x.optInt("lv", 2); left.addView(SportViews.section(a, lv == 1 ? "🟢 Il mio profilo: OTS, magazzino, scorrimenti, mobilità" : "🔵 Contratto, welfare e formazione")); }
            boolean car = x.optBoolean("career");
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(10), dp(6), dp(10), dp(6));
            Ui.focusable(r, 10, car ? 0xFF4A1414 : lv == 1 ? 0xFF16302C : 0xFF16243A);
            if (first == null) first = r;
            if (car) r.addView(Ui.bold(a, "🎯 PUOI PARTECIPARE ANCHE TU · controlla requisiti e scadenza", 14, 0xFFFF6B6B));
            JSONArray tags = x.optJSONArray("tags");
            StringBuilder tg = new StringBuilder();
            for (int j = 0; tags != null && j < tags.length(); j++) tg.append(j > 0 ? "  " : "").append(tags.optString(j));
            r.addView(Ui.oneLine(Ui.bold(a, k + " n. " + x.optString("n") + " · " + x.optString("date"), 12, Ui.ACCENT)));
            r.addView(Ui.lines(Ui.text(a, x.optString("title"), 12, Ui.TEXT), 2));
            if (tg.length() > 0) r.addView(Ui.oneLine(Ui.text(a, tg.toString(), 10, Ui.MUTED)));
            r.setOnFocusChangeListener((v, has) -> { if (has) show(x); });
            final String tgs = tg.toString();
            r.setOnClickListener(v -> a.open(new BigTextScreen(a, "🏥 " + k + " n. " + x.optString("n"), "del " + x.optString("date") + " · " + x.optString("office"),
                    new String[][]{{x.optBoolean("career") ? "🎯 PUOI PARTECIPARE ANCHE TU" : null, x.optString("title")}, {"Perché te lo segnalo", tgs}, {"Ufficio", x.optString("office")}}, x.optString("pdf"))));
            left.addView(r);
            left.addView(Ui.space(a, 1, 4));
        }
    }

    /** 📇 Il mio lavoro: profilo, conto alla rovescia, contratto (dati dal Worker, non nel codice). */
    private void job() {
        JSONObject j = last != null ? last.optJSONObject("job") : null;
        mid.removeAllViews();
        if (j == null) { mid.addView(Ui.text(a, "Scegli un atto a sinistra", 12, Ui.FAINT)); return; }
        mid.addView(Ui.bold(a, "📇 Il mio lavoro", 17, Ui.ACCENT));
        mid.addView(Ui.bold(a, j.optString("role"), 14, Ui.TEXT));
        mid.addView(Ui.text(a, j.optString("area") + " · " + j.optString("where"), 11, Ui.MUTED));
        int in = j.optInt("startIn");
        mid.addView(Ui.bold(a, in > 0 ? "⏳ Si comincia tra " + in + " giorni (1/2/2027)" : "✅ In servizio da " + (-in) + " giorni", 15, in > 0 && in <= 14 ? Ui.ORANGE : Ui.GREEN));
        mid.addView(Ui.text(a, "🕗 " + j.optString("hours"), 12, Ui.TEXT));
        mid.addView(Ui.lines(Ui.text(a, "📄 " + j.optString("act"), 11, Ui.MUTED), 3));
        JSONObject pb = j.optJSONObject("probation");
        if (pb != null) mid.addView(Ui.lines(Ui.bold(a, probLine(pb), 13, "done".equals(pb.optString("state")) ? Ui.GREEN : 0xFFFFE08A), 2));
        if (!j.optString("stayUntil").isEmpty()) mid.addView(Ui.lines(Ui.text(a, "🔒 Trasferimento ad altri enti pubblici: non prima del " + it(j.optString("stayUntil")) + ". Licenziarti puoi sempre, col preavviso.", 11, Ui.TEXT), 2));
        if (!j.optString("gradUntil").isEmpty()) mid.addView(Ui.lines(Ui.text(a, "📋 Graduatoria del concorso valida fino al " + it(j.optString("gradUntil")) + ": serve all'ospedale per chiamare altri idonei, per te non cambia nulla.", 11, Ui.TEXT), 2));
        mid.addView(Ui.space(a, 1, 6));
        mid.addView(Ui.lines(Ui.text(a, "📑 " + j.optString("ccnl"), 11, Ui.TEXT), 4));
        JSONArray f = j.optJSONArray("facts");
        for (int i = 0; f != null && i < f.length(); i++) mid.addView(Ui.lines(Ui.text(a, "• " + f.optString(i), 11, Ui.MUTED), 3));
        // tutto il riquadro è selezionabile: OK apre il contratto a tutto schermo, scritto grande
        mid.addView(Ui.space(a, 1, 6));
        mid.addView(Ui.bold(a, "OK per leggere tutto in grande ›", 12, Ui.ACCENT));
        Ui.focusable(mid, 14, Ui.SURFACE);
        mid.setFocusable(true);
        final JSONObject jj = j;
        mid.setOnClickListener(v -> a.open(new ContractScreen(a, jj)));
    }

    private static String probLine(JSONObject pb) {
        String st = pb.optString("state");
        if ("done".equals(st)) return "✅ Periodo di prova superato: fisso dal " + it(pb.optString("fixed"));
        if ("during".equals(st)) return "⏱ In prova: tra " + pb.optInt("left") + " giorni sei confermato a tempo indeterminato (" + it(pb.optString("fixed")) + ")";
        return "⏱ Periodo di prova: " + pb.optInt("months", 2) + " mesi, dal " + it(pb.optString("from")) + " al " + it(pb.optString("to")) + " · fisso dal " + it(pb.optString("fixed"));
    }

    /** ⏱ Periodo di prova in grande: conto alla rovescia, barra e regole. */
    private void probation() {
        JSONObject j = last != null ? last.optJSONObject("job") : null;
        JSONObject pb = j != null ? j.optJSONObject("probation") : null;
        if (pb == null) { a.toast("Periodo di prova non ancora impostato"); return; }
        String st = pb.optString("state");
        int pct = pb.optInt("pct");
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < 20; i++) bar.append(i < pct / 5 ? "█" : "░");
        String head = "before".equals(st) ? "Comincia il " + it(pb.optString("from")) + " (tra " + pb.optInt("toStart") + " giorni) e finisce il " + it(pb.optString("to")) + "."
                : "during".equals(st) ? "Mancano " + pb.optInt("left") + " giorni su " + pb.optInt("total") + "\n" + bar + "  " + pct + "%"
                : "Superato! Sei a tempo indeterminato dal " + it(pb.optString("fixed")) + ".";
        java.util.List<String[]> bl = new java.util.ArrayList<>();
        bl.add(new String[]{"⏳ Conto alla rovescia", head + "\n\n🎉 Fisso, senza prova, dal " + it(pb.optString("fixed")) + " (se non ci sono assenze che la allungano)."});
        JSONArray d = pb.optJSONArray("detail");
        for (int i = 0; d != null && i < d.length(); i++) bl.add(new String[]{d.optJSONArray(i).optString(0), d.optJSONArray(i).optString(1)});
        a.open(new BigTextScreen(a, "⏱ Periodo di prova", probLine(pb), bl.toArray(new String[0][]), null));
    }

    private static String it(String d) { return d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : d; }

    private void show(JSONObject x) {
        mid.removeAllViews();
        mid.setOnClickListener(null);
        mid.setFocusable(false);
        mid.addView(Ui.bold(a, x.optString("kind") + " n. " + x.optString("n"), 15, Ui.TEXT));
        mid.addView(Ui.text(a, "del " + x.optString("date") + " · in pubblicazione dal " + x.optString("from") + " al " + x.optString("to"), 11, Ui.MUTED));
        mid.addView(Ui.text(a, x.optString("office"), 11, Ui.MUTED));
        mid.addView(Ui.space(a, 1, 6));
        mid.addView(Ui.text(a, x.optString("title"), 13, Ui.TEXT));
        String pdf = x.optString("pdf");
        if (!pdf.isEmpty()) {
            ImageView qr = new ImageView(a);
            try { qr.setImageBitmap(Ui.qr(pdf, dp(150))); } catch (Exception ignored) { }
            qr.setBackgroundColor(0xFFFFFFFF);
            qr.setPadding(dp(6), dp(6), dp(6), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(160), dp(160));
            lp.setMargins(0, dp(10), 0, 0);
            mid.addView(qr, lp);
            mid.addView(Ui.text(a, "📱 Inquadra col telefono per aprire il PDF", 11, Ui.FAINT));
        }
    }
}
