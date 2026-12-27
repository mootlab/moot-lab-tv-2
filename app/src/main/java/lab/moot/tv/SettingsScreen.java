package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** ⚙️ Impostazioni: aggiornamento, salvaschermo, stato dei dati, telefono, sfondo, avvio e informazioni. */
public class SettingsScreen extends Screen {

    private LinearLayout grid;
    private TextView bootChip, homeChip;
    private View first;

    public SettingsScreen(MainActivity a) { super(a); }

    private LinearLayout nav, content;
    private String section = "update";
    private static final String[][] SECTIONS = {
            {"update", "⬆ Aggiornamento"}, {"saver", "🌙 Salvaschermo"}, {"status", "📡 Stato dei dati"}, {"phone", "📱 Dal telefono"},
            {"wall", "🖼 Sfondo"}, {"start", "▶ Avvio e app"}, {"info", "ℹ Informazioni"},
    };

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("⚙️ Impostazioni", "Aggiornamento · salvaschermo · stato dei dati · telefono · sfondo · avvio", Ui.MUTED));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        nav = Ui.col(a);
        cols.addView(nav, new LinearLayout.LayoutParams(dp(230), ViewGroup.LayoutParams.WRAP_CONTENT));
        cols.addView(Ui.space(a, 14, 1));
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.setFocusable(false);
        content = Ui.col(a);
        sv.addView(content);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        if (Updater.available(a)) section = "update";
        for (String[] sct : SECTIONS) {
            TextView t = Ui.bold(a, sct[1] + (sct[0].equals("update") && Updater.available(a) ? "  ●" : ""), 15, Ui.TEXT);
            t.setPadding(dp(14), dp(11), dp(14), dp(11));
            Ui.focusable(t, 12, Ui.SURFACE);
            t.setOnFocusChangeListener((v, has) -> { if (has && !section.equals(sct[0])) { section = sct[0]; show(); } });
            t.setOnClickListener(v -> { section = sct[0]; show(); });
            if (first == null) first = t;
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            nav.addView(t, lp);
        }
        show();
        return root;
    }

    private void show() {
        content.removeAllViews();
        bootChip = null;
        switch (section) {
            case "update": update(); break;
            case "saver": saver(); break;
            case "status": status(); break;
            case "phone": phone(content); break;
            case "wall":
                content.addView(SportViews.section(a, "🖼 Sfondo della Home"));
                grid = Ui.col(a);
                content.addView(grid);
                buildGrid();
                buildFx(content);
                break;
            case "start": boot(content); break;
            default: info(); break;
        }
    }

    private TextView title(String t, String sub) {
        content.addView(Ui.bold(a, t, 18, Ui.TEXT));
        TextView s2 = Ui.text(a, sub, 12, Ui.MUTED);
        s2.setPadding(0, dp(2), 0, dp(10));
        content.addView(s2);
        return s2;
    }

    private LinearLayout chipRow() { LinearLayout r = Ui.row(a); r.setPadding(0, dp(4), 0, dp(8)); content.addView(r); return r; }

    private TextView toggle(LinearLayout parent, String label, String key, boolean def, Runnable after) {
        TextView t = Ui.chip(a, (Prefs.bool(key, def) ? "✓ " : "✗ ") + label, null);
        t.setOnClickListener(v -> { boolean on = !Prefs.bool(key, def); Prefs.putBool(key, on); ((TextView) v).setText((on ? "✓ " : "✗ ") + label); if (after != null) after.run(); });
        parent.addView(t);
        parent.addView(Ui.space(a, 8, 1));
        return t;
    }

    // ------------------------------------------------------------------ aggiornamento

    private TextView updMsg;

    private void update() {
        title("⬆ Aggiornamento dell'app", "Scarica e installa l'ultima versione senza Downloader: Android chiede solo una conferma.");
        int inst = Updater.installed(a);
        content.addView(Ui.bold(a, "Installata: versione " + BuildInfo.version(a), 14, Ui.TEXT));
        TextView srv = Ui.text(a, "Controllo sul server…", 13, Ui.MUTED);
        content.addView(srv);
        updMsg = Ui.bold(a, "", 13, Ui.ACCENT);
        updMsg.setPadding(0, dp(8), 0, dp(4));
        content.addView(updMsg);
        LinearLayout btns = chipRow();
        Runnable draw = () -> {
            int lat = Updater.latestKnown();
            String when = Prefs.str("upd_at", "0").equals("0") ? "" : " · pubblicata " + Rss.ago(Long.parseLong(Prefs.str("upd_at", "0")));
            String notes = Prefs.str("upd_notes", "");
            srv.setText(lat <= 0 ? "Versione sul server: non disponibile ora" : lat > inst ? "🆕 Nuova versione disponibile: " + (lat - 100) + " (codice " + lat + ")" + when + (notes.isEmpty() ? "" : "\nNovità: " + notes) : "✅ Hai già l'ultima versione" + when);
            srv.setTextColor(lat > inst ? Ui.GREEN : Ui.MUTED);
            btns.removeAllViews();
            if (lat > inst) {
                if (!Updater.canInstall(a)) {
                    TextView perm = Ui.chip(a, "1️⃣ Dai il permesso di installare (una volta sola)", v -> Updater.askPermission(a));
                    btns.addView(perm);
                    btns.addView(Ui.space(a, 8, 1));
                    updMsg.setText("Nella pagina che si apre attiva MOOT LAB, poi torna qui con Indietro.");
                }
                TextView go = Ui.chip(a, "⬆ Aggiorna ora", v -> {
                    if (!Updater.canInstall(a)) { Updater.askPermission(a); return; }
                    updMsg.setText("Scarico…");
                    Updater.downloadAndInstall(a, (msg, pct, done, ok) -> { updMsg.setText(msg); updMsg.setTextColor(ok ? Ui.ACCENT : Ui.RED); });
                });
                btns.addView(go);
                if (Updater.canInstall(a)) go.post(go::requestFocus);
            } else btns.addView(Ui.chip(a, "🔄 Controlla di nuovo", v -> { srv.setText("Controllo…"); Updater.check((o, s2) -> show()); }));
        };
        draw.run();
        Updater.check((o, s2) -> { if ("update".equals(section) && srv.getParent() != null) draw.run(); });
        String err = Prefs.str("upd_error", "");
        if (!err.isEmpty() && !"null".equals(err)) content.addView(Ui.text(a, "Ultimo errore dell'installatore: " + err, 11, Ui.YELLOW));
        LinearLayout r = chipRow();
        toggle(r, "Avvisami nella Home quando c'è una versione nuova", "updBanner", true, null);
        content.addView(Ui.text(a, "Le tue impostazioni, i record dei giochi e tutto il resto restano: cambia solo l'app.", 11, Ui.FAINT));
    }

    // ------------------------------------------------------------------ salvaschermo

    private void saver() {
        title("🌙 Salvaschermo", "Spento all'inizio: scegli tu dopo quanti minuti parte. Ora grande, meteo di oggi, aria, pollini (graminacee e ulivo), allerte e impegni. Qualsiasi tasto lo chiude.");
        // ▶ avvio immediato: lo vedi subito con le scelte attuali (qualsiasi tasto lo chiude)
        LinearLayout go = chipRow();
        TextView now = Ui.chip(a, "▶ Avvia adesso il salvaschermo", x -> a.startScreensaver());
        now.setTextColor(0xFF000000);
        Ui.focusable(now, 18, Ui.YELLOW);
        go.addView(now);
        go.addView(Ui.space(a, 10, 1));
        TextView solo = Ui.chip(a, "🖼 Solo foto (senza ora, a tutto schermo)", x -> a.startPhotoShow());
        go.addView(solo);
        content.addView(Ui.bold(a, "Parte dopo", 13, Ui.TEXT));
        LinearLayout m = chipRow();
        for (int v : ScreensaverScreen.MINUTES) {
            boolean on = ScreensaverScreen.minutes() == v;
            TextView t = Ui.chip(a, (on ? "✓ " : "") + (v == 0 ? "Spento" : v + " min"), x -> { Prefs.put("saverMin", String.valueOf(v)); show(); refocusChip(v == 0 ? "Spento" : v + " min"); });
            if (on) { t.setTextColor(0xFF000000); Ui.focusable(t, 18, Ui.ACCENT); }
            m.addView(t);
            m.addView(Ui.space(a, 6, 1));
        }
        content.addView(Ui.bold(a, "Stile", 13, Ui.TEXT));
        LinearLayout st = chipRow();
        for (String[] g : new String[][]{{"classic", "🌙 Classico (foto, meteo, impegni)"}, {"clock", "🌌 Orologio (nuvole colorate, meteo, crypto)"}, {"photos", "🖼 Solo foto"}}) {
            boolean on = ScreensaverScreen.style().equals(g[0]);
            TextView t = Ui.chip(a, (on ? "✓ " : "") + g[1], x -> { Prefs.put("saverStyle", g[0]); show(); refocusChip(g[1]); });
            if (on) { t.setTextColor(0xFF000000); Ui.focusable(t, 18, Ui.ACCENT); }
            st.addView(t);
            st.addView(Ui.space(a, 6, 1));
        }
        content.addView(Ui.bold(a, "Sfondo (stile classico)", 13, Ui.TEXT));
        LinearLayout b = chipRow();
        String[][] bgs = Config.GENITORI ? new String[][]{{"album", "📷 Le nostre foto"}, {"home", "Come la Home"}, {"black", "Nero (risparmio)"}} : new String[][]{{"album", "📷 Le nostre foto"}, {"home", "Come la Home"}, {"photo", "La mia foto"}, {"black", "Nero (risparmio)"}};
        for (String[] g : bgs) {
            boolean on = ScreensaverScreen.bg().equals(g[0]);
            TextView t = Ui.chip(a, (on ? "✓ " : "") + g[1], x -> { Prefs.put("saverBg", g[0]); show(); refocusChip(g[1]); });
            if (on) { t.setTextColor(0xFF000000); Ui.focusable(t, 18, Ui.ACCENT); }
            b.addView(t);
            b.addView(Ui.space(a, 6, 1));
        }
        if ("album".equals(ScreensaverScreen.bg())) album();
        content.addView(Ui.bold(a, "Cosa mostra", 13, Ui.TEXT));
        LinearLayout t1 = chipRow();
        toggle(t1, "Meteo e allerte", "saverWeather", true, null);
        toggle(t1, "Aria e pollini", "saverAir", true, null);
        LinearLayout t2 = chipRow();
        toggle(t2, "Prossimi impegni", "saverAgenda", true, null);
        toggle(t2, "Di notte (23–7) luce bassa e solo l'ora", "saverNight", true, null);
        content.addView(Ui.text(a, "Non parte mentre giochi o guardi le telecamere. Il riquadro cambia angolo ogni due minuti per non segnare lo schermo.", 11, Ui.FAINT));
    }

    /** Le nostre foto: quante sono, ogni quanto cambiano, e il QR per caricarle dal PC (una cartella intera) o dal telefono. */
    private void album() {
        content.addView(Ui.bold(a, "📷 Le nostre foto", 13, Ui.TEXT));
        if (!Config.GENITORI) {
            content.addView(Ui.bold(a, "Quale album far girare", 13, Ui.TEXT));
            content.addView(Ui.text(a, "Scegli qui sotto. Foto nuove da Telegram: \"salva Nome 26/12/2026\".\nGli album restano 30 giorni, poi si tolgono da soli (avviso 3 giorni prima).", 12, Ui.MUTED));
        }
        LinearLayout albRow = Config.GENITORI ? null : chipRow();
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(8));
        ImageView qr = new ImageView(a);
        String url = Config.WORKER_URL.replaceAll("/+$", "") + "/impostazioni/album?key=" + Config.WORKER_KEY;
        try { qr.setImageBitmap(Ui.qr(url, dp(150))); } catch (Exception ignored) { }
        qr.setBackgroundColor(0xFFFFFFFF);
        qr.setPadding(dp(6), dp(6), dp(6), dp(6));
        row.addView(qr, new LinearLayout.LayoutParams(dp(160), dp(160)));
        LinearLayout tx = Ui.col(a);
        tx.setPadding(dp(16), 0, 0, 0);
        TextView count = Ui.bold(a, "Conto le foto…", 14, Ui.ACCENT);
        tx.addView(count);
        tx.addView(Ui.text(a, "Inquadra il QR col telefono, oppure apri lo stesso indirizzo dal PC:\n" + Config.WORKER_URL.replaceAll("/+$", "").replace("https://", "") + "/impostazioni/album\n(dal PC scegli una cartella e le carica tutte; le rimpicciolisco per la TV).", 12, Ui.TEXT));
        row.addView(tx, Ui.weightW(1));
        content.addView(row);
        // 🖼 quale album far girare (solo TV nostra): lo scegli tu, un album nuovo non si attiva da solo
        Backend.api("/api/album", 0, (o, s2) -> {
            int n = o != null && o.optJSONArray("photos") != null ? o.optJSONArray("photos").length() : 0;
            int tot = o != null ? o.optInt("total", n) : n;
            count.setText(tot == 0 ? "L'album è vuoto: carica le prime foto" : n + " foto in giro" + (tot != n ? " (su " + tot + ")" : "") + " · in ordine casuale");
            if (albRow == null || o == null || o.optJSONArray("albums") == null) return;
            albRow.removeAllViews();
            String act = o.optString("active", "all");
            java.util.List<String[]> ch = new java.util.ArrayList<>();
            ch.add(new String[]{"all", "Tutte"});
            ch.add(new String[]{"recent", "Ultimi 30 giorni"});
            org.json.JSONArray al = o.optJSONArray("albums");
            for (int i = 0; i < al.length(); i++) { org.json.JSONObject x = al.optJSONObject(i); ch.add(new String[]{x.optString("id"), x.optString("name") + " (" + x.optInt("n") + ")"}); }
            for (String[] g : ch) {
                boolean on = act.equals(g[0]);
                TextView t = Ui.chip(a, (on ? "✓ " : "") + g[1], x -> {
                    try {
                        Backend.post("/album/active", new org.json.JSONObject().put("active", g[0]), (r, s3) -> Backend.api("/api/album", 0, (o2, s4) -> { show(); refocusChip(g[1]); }));
                    } catch (Exception ignored) { }
                });
                if (on) { t.setTextColor(0xFF000000); Ui.focusable(t, 18, Ui.ACCENT); }
                albRow.addView(t);
                albRow.addView(Ui.space(a, 6, 1));
            }
        });
        content.addView(Ui.bold(a, "Cambia foto ogni", 13, Ui.TEXT));
        LinearLayout sec = chipRow();
        for (int v : new int[]{10, 20, 30, 60}) {
            boolean on = ScreensaverScreen.slideSeconds() == v;
            String lab = v + " secondi";
            TextView t = Ui.chip(a, (on ? "✓ " : "") + lab, x -> { Prefs.put("saverSlide", String.valueOf(v)); show(); refocusChip(lab); });
            if (on) { t.setTextColor(0xFF000000); Ui.focusable(t, 18, Ui.ACCENT); }
            sec.addView(t);
            sec.addView(Ui.space(a, 6, 1));
        }
        LinearLayout fit = chipRow();
        TextView ft = Ui.chip(a, ("fit".equals(Prefs.str("saverFit", "fill")) ? "✓ " : "✗ ") + "Mostra la foto intera (con bande nere) invece di riempire lo schermo", null);
        ft.setOnClickListener(v -> { Prefs.put("saverFit", "fit".equals(Prefs.str("saverFit", "fill")) ? "fill" : "fit"); show(); });
        fit.addView(ft);
    }

    private void refocusChip(String label) {
        content.post(() -> focusIn(content, label));
    }

    private boolean focusIn(ViewGroup g, String label) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof TextView && v.isFocusable() && ((TextView) v).getText().toString().replace("✓ ", "").equals(label)) { v.requestFocus(); return true; }
            if (v instanceof ViewGroup && focusIn((ViewGroup) v, label)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ stato dei dati

    private void status() {
        title("📡 Stato dei dati", "Quando si è aggiornata ogni fonte e come sono andati i lavori automatici. Se qualcosa si ferma ti arriva un messaggio su Telegram.");
        LinearLayout list = Ui.col(a);
        content.addView(list);
        list.addView(Ui.text(a, "Controllo…", 12, Ui.FAINT));
        LinearLayout r = chipRow();
        r.addView(Ui.chip(a, "🔄 Ricontrolla", v -> loadStatus(list, true)));
        loadStatus(list, false);
    }

    private void loadStatus(LinearLayout list, boolean fresh) {
        Backend.api("/api/status" + (fresh ? "?fresh=1" : ""), 0, (o, s2) -> {
            list.removeAllViews();
            if (o == null) { list.addView(Ui.text(a, "Il backend non risponde: controlla internet.", 12, Ui.RED)); return; }
            int bad = o.optInt("bad");
            list.addView(Ui.bold(a, bad == 0 ? "✅ Tutto aggiornato" : "⚠️ " + bad + (bad == 1 ? " cosa da controllare" : " cose da controllare"), 15, bad == 0 ? Ui.GREEN : Ui.YELLOW));
            list.addView(SportViews.section(a, "Fonti dei dati"));
            org.json.JSONArray it = o.optJSONArray("items");
            for (int i = 0; it != null && i < it.length(); i++) {
                org.json.JSONObject x = it.optJSONObject(i);
                boolean ok = x.optBoolean("ok"), never = x.optBoolean("never");
                String when = never ? "in attesa del primo aggiornamento" : "aggiornato " + Rss.ago(x.optLong("at"));
                list.addView(statusRow(never ? "⚪" : ok ? "🟢" : "🔴", x.optString("name"), when + (x.optInt("maxH") > 0 && !ok && !never ? " · dovrebbe ogni " + hours(x.optDouble("maxH")) : ""), ok || never ? Ui.MUTED : Ui.RED));
            }
            list.addView(SportViews.section(a, "Lavori automatici (GitHub)"));
            org.json.JSONArray rn = o.optJSONArray("runs");
            for (int i = 0; rn != null && i < rn.length(); i++) {
                org.json.JSONObject x = rn.optJSONObject(i);
                boolean running = x.optBoolean("running"), ok = x.optBoolean("ok");
                list.addView(statusRow(running ? "🔵" : ok ? "🟢" : "🔴", x.optString("name"), (running ? "in corso" : ok ? "riuscito" : "non riuscito (" + x.optString("conclusion") + ")") + " · " + Rss.ago(x.optLong("at")), ok || running ? Ui.MUTED : Ui.RED));
            }
        });
    }

    private static String hours(double h) { return h < 1 ? Math.round(h * 60) + " min" : h >= 48 ? Math.round(h / 24) + " giorni" : Math.round(h) + " ore"; }

    private View statusRow(String dot, String name, String sub, int subColor) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(8), dp(5), dp(8), dp(5));
        Ui.focusable(r, 8, Ui.BG);
        r.addView(Ui.text(a, dot, 13, Ui.TEXT), new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.oneLine(Ui.bold(a, name, 13, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.addView(Ui.oneLine(Ui.text(a, sub, 11, subColor)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        return r;
    }

    // ------------------------------------------------------------------ informazioni

    private void info() {
        title("ℹ Informazioni", "Versione, copia di sicurezza e pulizia.");
        content.addView(Ui.bold(a, "MOOT LAB TV " + (Config.GENITORI ? "· versione genitori" : "· versione di casa"), 14, Ui.TEXT));
        content.addView(Ui.text(a, "Versione " + BuildInfo.version(a), 12, Ui.MUTED));
        TextView bk = Ui.text(a, "", 12, Ui.MUTED);
        content.addView(bk);
        // 💾 backup: si fa dal PC (Impostazioni › Backup e ripristino); qui solo lo stato
        TextView bk2 = Ui.text(a, "", 12, Ui.MUTED);
        content.addView(bk2);
        if (!Config.GENITORI) Backend.api("/api/backup-info", 30 * 60_000, (o, s2) -> {
            if (o == null) return;
            org.json.JSONObject m = o.optJSONObject("manual"), au = o.optJSONObject("auto");
            long mAt = m != null ? m.optLong("at") : 0;
            long days = mAt > 0 ? (System.currentTimeMillis() - mAt) / 86_400_000L : -1;
            bk.setText(mAt > 0 ? "💾 Ultimo backup scaricato dal PC: " + Rss.ago(mAt) + (days > 30 ? " · ⚠️ è ora di rifarlo" : " ✓") : "💾 Backup dal PC: mai fatto · Impostazioni › Backup e ripristino sul PC");
            bk.setTextColor(days > 30 || mAt == 0 ? Ui.ORANGE : Ui.MUTED);
            bk2.setText(au != null && au.optLong("at") > 0 ? "🗓 Copia automatica cifrata: " + Rss.ago(au.optLong("at")) + " · " + o.optInt("copies") + " copie salvate (ogni domenica)" : "🗓 Copia automatica: la prima parte domenica notte");
        });
        LinearLayout r = chipRow();
        r.addView(Ui.chip(a, "🧹 Svuota la cache delle immagini", v -> { Img.clear(); a.toast("Cache delle immagini svuotata"); }));
        r.addView(Ui.space(a, 8, 1));
        r.addView(Ui.chip(a, "Diagnostica", v -> a.open(new DiagScreen(a))));
    }

    private void buildGrid() {
        grid.removeAllViews();
        LinearLayout row = null;
        int cur = Wallpaper.current();
        for (int i = 0; i < Wallpaper.NAMES.length; i++) {
            if (i % 4 == 0) { row = Ui.row(a); grid.addView(row); grid.addView(Ui.space(a, 1, 8)); }
            final int idx = i;
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(5), dp(5), dp(5), dp(5));
            Ui.focusable(c, 12, i == cur ? 0xFF3A3420 : Ui.SURFACE);
            FrameLayout prev = new FrameLayout(a);
            prev.setClipToOutline(true);
            prev.setBackground(Ui.round(Ui.SURFACE_2, dp(8)));
            prev.addView(new Wallpaper(a, i), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            c.addView(prev, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68)));
            TextView t = Ui.oneLine(Ui.bold(a, (i == cur ? "✓ " : "") + Wallpaper.NAMES[i], 11, i == cur ? Ui.ACCENT : Ui.TEXT));
            t.setPadding(dp(2), dp(4), 0, 0);
            c.addView(t);
            c.setOnClickListener(v -> {
                Prefs.put("wallpaper", String.valueOf(idx));
                if (idx == Wallpaper.PHOTO && Prefs.str("wallpaperAt", "0").equals("0"))
                    a.toast("Carica prima una foto dal telefono: inquadra il QR a destra");
                buildGrid();
            });
            if (i == cur) first = c;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            p.setMargins(i % 4 == 0 ? 0 : dp(8), 0, 0, 0);
            row.addView(c, p);
        }
        if (row != null) for (int k = Wallpaper.NAMES.length % 4; k != 0 && k < 4; k++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 1, 1);
            p.setMargins(dp(8), 0, 0, 0);
            row.addView(new View(a), p);
        }
    }

    private void buildFx(LinearLayout r) {
        r.addView(Ui.space(a, 1, 10));
        TextView fx = Ui.chip(a, (Prefs.bool("weatherFx", true) ? "✓ " : "") + "Sfondo vivo col meteo (pioggia, neve, sole, stelle)", null);
        fx.setOnClickListener(v -> {
            boolean on = !Prefs.bool("weatherFx", true);
            Prefs.putBool("weatherFx", on);
            ((TextView) v).setText((on ? "✓ " : "") + "Sfondo vivo col meteo (pioggia, neve, sole, stelle)");
        });
        r.addView(fx);
    }

    private void phone(LinearLayout r) {
        title("📱 Dal telefono", Config.GENITORI
                ? "Inquadra il codice con la fotocamera del telefono: aggiungete eventi al calendario (si vedono anche sulla TV di Cri)."
                : "Inquadra il codice con la fotocamera: calendario, turni di Giulia, compleanni, cantina, garage, foto per lo sfondo e VO₂max.");
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView qr = new ImageView(a);
        String path = Config.GENITORI ? "/impostazioni/calendario" : "/impostazioni";
        try { qr.setImageBitmap(Ui.qr(Config.WORKER_URL.replaceAll("/+$", "") + path + "?key=" + Config.WORKER_KEY, dp(200))); } catch (Exception ignored) { }
        qr.setBackgroundColor(0xFFFFFFFF);
        qr.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.addView(qr, new LinearLayout.LayoutParams(dp(216), dp(216)));
        TextView t = Ui.text(a, "• Funziona da qualsiasi telefono, anche fuori casa.\n• Le modifiche arrivano sulla TV in pochi minuti.\n• Il codice contiene la chiave della TV: non mandarlo a nessuno.", 13, Ui.TEXT);
        t.setPadding(dp(18), 0, 0, 0);
        row.addView(t, Ui.weightW(1));
        r.addView(row);
    }

    private void boot(LinearLayout r) {
        title("▶ Avvio e app", "Accensione, schermata Home e app installate.");
        bootChip = Ui.chip(a, "", v -> {
            BootReceiver.set(a, !BootReceiver.enabled(a));
            if (BootReceiver.enabled(a) && !BootReceiver.canStart(a)) {
                try { a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + a.getPackageName()))); } catch (Exception ignored) { }
            }
            labels();
        });
        r.addView(bootChip);
        r.addView(Ui.space(a, 1, 6));
        homeChip = Ui.chip(a, "", v -> { a.setHomeLauncher(!a.isHomeLauncher()); labels(); });
        r.addView(homeChip);
        r.addView(Ui.space(a, 1, 6));
        r.addView(Ui.chip(a, "Tutte le app", v -> a.open(new AppsScreen(a))));
        r.addView(Ui.space(a, 1, 6));
        r.addView(Ui.chip(a, "Impostazioni TV", v -> {
            try { a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_SETTINGS)); } catch (Exception e) { a.toast("Non disponibili"); }
        }));
        r.addView(Ui.space(a, 1, 6));
        labels();
    }

    private void labels() {
        if (bootChip == null) return;
        bootChip.setText("Avvio all'accensione: " + (BootReceiver.enabled(a) ? (BootReceiver.canStart(a) ? "SÌ" : "manca permesso") : "NO"));
        homeChip.setText("Proponi come Home: " + (a.isHomeLauncher() ? "SÌ" : "NO"));
    }

    @Override public View firstFocus() { return first; }
    @Override public void onShow() { if ("update".equals(section) && content != null) show(); else if (bootChip != null) labels(); }
}
