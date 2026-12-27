package lab.moot.tv;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Home minimal: orologio grande, meteo, semaforo scooter, tre schede informative, dock preferiti centrato
 * e una riga di scorciatoie. Tutto dentro i margini sicuri della TV (niente testo tagliato).
 */
public class HomeScreen extends Screen {

    private FestiveView festive;
    private WeatherIcon wIcon;
    private TextView clock, date, countdown, temp, wDesc, wMinMax, alertBar, alertLine, ticker, dlLine, updLine;
    private java.util.List<Rss.Item> headlines = new java.util.ArrayList<>();
    private int headIdx;
    private long lastNews;
    private TextView rideDot, rideText;
    private LinearLayout dock;
    private TextView hellasTitle, hellasSub, siteTitle, siteSub, cryptoTitle, cryptoSub;
    private View siteDot;
    private ImageView hellasHome, hellasAway;
    private long lastWeather, lastCrypto, lastHellas, lastSite;
    private View firstDock;

    public HomeScreen(MainActivity a) { super(a); }

    @Override public boolean isHome() { return true; }

    private Wallpaper wallpaper;
    private TextView fuelLine;
    private long lastFuel;
    private WeatherFx fx;
    private TextView airLine, pollenLine;

    /** Semaforo pollini: verde pochi, arancione medi, rosso tanti (granuli/m³). */
    private static int pollenColor(double v) { return v < 10 ? Ui.GREEN : v < 50 ? Ui.ORANGE : Ui.RED; }
    private long lastAir;

    @Override
    protected View build() {
        FrameLayout outer = new FrameLayout(a);
        outer.setBackgroundColor(Ui.BG);
        wallpaper = new Wallpaper(a);
        outer.addView(wallpaper, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fx = new WeatherFx(a);
        outer.addView(fx, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout root = Ui.safeRoot(a);
        outer.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout main = Ui.col(a);
        root.addView(main, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Avviso meteo ufficiale (nascosto se non ce ne sono)
        alertBar = Ui.bold(a, "", 13, Color.BLACK);
        alertBar.setPadding(dp(12), dp(6), dp(12), dp(6));
        alertBar.setBackground(Ui.round(Ui.ORANGE, dp(8)));
        alertBar.setVisibility(View.GONE);
        main.addView(alertBar, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---------- riga alta: orologio | meteo
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.TOP);
        LinearLayout left = Ui.col(a);
        TextView brand = Ui.bold(a, "M O O T   L A B", 12, Ui.FAINT);
        left.addView(brand);
        clock = Ui.light(a, Screen.clock(), 104, Ui.TEXT);
        clock.setPadding(0, dp(4), 0, 0);
        // orologio + decorazione delle feste (albero, fuochi, torta…) solo nei giorni giusti
        LinearLayout clockRow = Ui.row(a);
        clockRow.setGravity(Gravity.CENTER_VERTICAL);
        clockRow.addView(clock);
        festive = new FestiveView(a);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(dp(104), dp(104));
        fp.setMargins(dp(14), dp(6), 0, 0);
        clockRow.addView(festive, fp);
        left.addView(clockRow);
        clock.setIncludeFontPadding(true);
        date = Ui.text(a, "", 20, Ui.MUTED);
        date.setIncludeFontPadding(true);
        date.setPadding(dp(4), dp(2), 0, dp(4));
        left.addView(date);
        // conto alla rovescia per la prossima festa importante (una sola, discreta)
        countdown = Ui.text(a, Feste.next(Calendar.getInstance()), 15, 0xFFB9D7F0);
        countdown.setPadding(dp(4), 0, 0, dp(6));
        left.addView(countdown);
        top.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        LinearLayout right = Ui.col(a);
        right.setGravity(Gravity.END);
        temp = Ui.light(a, "–°", 56, Ui.TEXT);
        temp.setGravity(Gravity.END);
        // icona del meteo disegnata (nitida) accanto ai gradi
        LinearLayout tempRow = Ui.row(a);
        tempRow.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        wIcon = new WeatherIcon(a);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(68), dp(68));
        ip.setMargins(0, 0, dp(10), 0);
        tempRow.addView(wIcon, ip);
        tempRow.addView(temp);
        right.addView(tempRow);
        wDesc = Ui.text(a, Config.CITY, 16, Ui.MUTED);
        wDesc.setGravity(Gravity.END);
        right.addView(wDesc);
        wMinMax = Ui.text(a, "", 13, Ui.FAINT);
        wMinMax.setGravity(Gravity.END);
        wMinMax.setPadding(0, dp(3), 0, dp(4));
        right.addView(wMinMax);
        alertLine = Ui.bold(a, "Allerta meteo: verifica…", 12, Ui.FAINT);
        alertLine.setGravity(Gravity.END);
        alertLine.setPadding(0, 0, 0, dp(3));
        right.addView(alertLine);
        airLine = Ui.bold(a, "", 12, Ui.FAINT);
        airLine.setGravity(Gravity.END);
        airLine.setPadding(0, 0, 0, dp(3));
        right.addView(airLine);
        pollenLine = Ui.text(a, "", 11, Ui.MUTED);
        pollenLine.setGravity(Gravity.END);
        pollenLine.setPadding(0, 0, 0, dp(3));
        right.addView(pollenLine);
        dlLine = Ui.oneLine(Ui.bold(a, "", 12, Ui.FAINT));
        dlLine.setGravity(Gravity.END);
        dlLine.setPadding(0, 0, 0, dp(8));
        Ui.focusable(dlLine, 6, Ui.BG);
        dlLine.setFocusable(false);
        dlLine.setVisibility(View.GONE); // compare solo con una scadenza entro 30 giorni (prima restava un riquadro nero vuoto)
        dlLine.setOnClickListener(v -> a.open(new DeadlinesScreen(a)));
        if (!Config.GENITORI && !Privacy.guest()) right.addView(dlLine); // le scadenze sono solo nostre (e mai agli ospiti)
        // c'è una versione nuova dell'app: un tasto porta ad Impostazioni → Aggiornamento
        updLine = Ui.oneLine(Ui.bold(a, "⬆  Nuova versione dell'app: premi per aggiornare", 13, 0xFF000000));
        updLine.setPadding(dp(12), dp(6), dp(12), dp(6));
        Ui.focusable(updLine, 14, Ui.GREEN);
        updLine.setVisibility(View.GONE);
        updLine.setOnClickListener(v -> a.open(new SettingsScreen(a)));
        LinearLayout.LayoutParams ulp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.gravity = Gravity.END;
        ulp.setMargins(0, 0, 0, dp(8));
        right.addView(updLine, ulp);

        // semaforo scooter
        LinearLayout ride = Ui.row(a);
        ride.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.focusable(ride, 12, Ui.SURFACE);
        rideDot = Ui.bold(a, "●", 16, Ui.GREEN);
        ride.addView(rideDot);
        ride.addView(Ui.space(a, 8, 1));
        rideText = Ui.lines(Ui.text(a, Config.RIDE_NAME + ": carico previsioni…", 13, Ui.TEXT), 2);
        rideText.setMaxWidth(dp(300));
        ride.addView(rideText);
        ride.setOnClickListener(v -> a.open(new WeatherScreen(a)));
        right.addView(ride, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        top.addView(right, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        main.addView(top, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        main.addView(Ui.space(a, 1, 1), Ui.weightV(1));

        // ---------- tre schede informative
        LinearLayout info = Ui.row(a);
        info.setGravity(Gravity.CENTER);

        LinearLayout hellas = infoCard();
        LinearLayout hRow = Ui.row(a);
        hellasHome = Ui.image(a, 22, 22); hellasHome.setScaleType(ImageView.ScaleType.FIT_CENTER);
        hellasAway = Ui.image(a, 22, 22); hellasAway.setScaleType(ImageView.ScaleType.FIT_CENTER);
        hRow.addView(hellasHome);
        hRow.addView(Ui.space(a, 6, 1));
        hellasTitle = Ui.oneLine(Ui.bold(a, "Hellas Verona", 14, Ui.TEXT));
        hellasTitle.setMaxWidth(dp(200));
        hRow.setGravity(Gravity.CENTER_VERTICAL);
        hRow.addView(hellasTitle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        hRow.addView(Ui.space(a, 6, 1));
        hRow.addView(hellasAway); // lo stemma degli avversari subito dopo il nome, non in fondo a destra
        hRow.addView(Ui.space(a, 1, 1), Ui.weightW(1));
        // riga del titolo ad altezza fissa: gli stemmi non possono allargarla e spingere fuori la riga sotto (ora, stadio, classifica)
        hellas.addView(hRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(26)));
        hellasSub = Ui.lines(Ui.text(a, "Classifica e prossime partite", 12, 0xFFD6DEE8), 2);
        hellasSub.setPadding(0, dp(4), 0, 0);
        hellas.addView(hellasSub);
        hellas.setOnClickListener(v -> {
            HellasData.Data d = HellasData.cached();
            if (d != null && d.live != null) a.open(new MatchScreen(a, d.live)); else a.open(new HellasScreen(a));
        });
        info.addView(hellas, new LinearLayout.LayoutParams(dp(300), dp(84)));
        info.addView(Ui.space(a, 12, 1));

        LinearLayout site = infoCard();
        LinearLayout sRow = Ui.row(a);
        siteDot = Ui.dot(a, Ui.FAINT, 10);
        sRow.addView(siteDot);
        sRow.addView(Ui.space(a, 8, 1));
        siteTitle = Ui.oneLine(Ui.bold(a, Config.SITE_NAME, 14, Ui.TEXT));
        sRow.addView(siteTitle);
        site.addView(sRow);
        siteSub = Ui.oneLine(Ui.text(a, "Controllo in corso…", 12, Ui.MUTED));
        siteSub.setPadding(0, dp(4), 0, 0);
        site.addView(siteSub);
        site.setOnClickListener(v -> a.open(new SiteScreen(a)));
        info.addView(site, new LinearLayout.LayoutParams(dp(260), dp(84)));
        info.addView(Ui.space(a, 12, 1));

        LinearLayout crypto = infoCard();
        cryptoTitle = Ui.oneLine(Ui.bold(a, "₿ —", 14, Ui.TEXT));
        crypto.addView(cryptoTitle);
        cryptoSub = Ui.oneLine(Ui.text(a, "Ξ —", 12, Ui.MUTED));
        cryptoSub.setPadding(0, dp(4), 0, 0);
        crypto.addView(cryptoSub);
        fuelLine = Ui.oneLine(Ui.text(a, "⛽ —", 11, Ui.FAINT));
        fuelLine.setPadding(0, dp(2), 0, 0);
        crypto.addView(fuelLine);
        crypto.setOnClickListener(v -> a.open(new PricesScreen(a)));
        info.addView(crypto, new LinearLayout.LayoutParams(dp(260), dp(84)));
        main.addView(info, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        main.addView(Ui.space(a, 1, 12));

        // ---------- dock preferiti (centrato, larghezza fissa per elemento)
        dock = Ui.row(a);
        dock.setGravity(Gravity.CENTER);
        main.addView(dock, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(70)));

        main.addView(Ui.space(a, 1, 12));

        // ---------- scorciatoie
        LinearLayout sc = Ui.row(a);
        sc.setGravity(Gravity.CENTER);
                // i 9 contenitori (vedi Hubs): massimo 2 passaggi per arrivare a qualsiasi cosa
        boolean guest = Privacy.guest();
        for (Hubs.Hub h : Hubs.all()) {
            if (guest) { boolean any = false; for (Hubs.Tile t : h.tiles) if (!Privacy.hiddenTile(a, t)) { any = true; break; } if (!any) continue; }
            addChip(sc, h.emoji + " " + h.name, () -> a.open(new HubScreen(a, h)));
            // 📺 Stasera in TV a portata di mano, subito dopo Casa (anche nella versione dei miei)
            if ("casa".equals(h.id)) addChip(sc, "📺 Stasera in TV", () -> a.open(new TvGuideScreen(a)));
        }
        if (!guest) addChip(sc, "🧹", () -> Cleaner.run(a));
        if (!guest) addChip(sc, "⚙️", () -> a.open(new SettingsScreen(a)));
        // 👥 modalità ospiti: accesa senza PIN, spenta solo col PIN (o da Telegram)
        if (!Config.GENITORI) addChip(sc, guest ? "👥 Ospiti attiva · togli" : "👥", () -> { if (Privacy.guest()) a.open(new PinScreen(a, true)); else Privacy.guestOn(a); });
        android.widget.HorizontalScrollView hsc = new android.widget.HorizontalScrollView(a);
        hsc.setHorizontalScrollBarEnabled(false);
        hsc.setFillViewport(true);
        hsc.setFocusable(false);
        hsc.setClipToPadding(false);
        hsc.setPadding(dp(4), dp(6), dp(4), dp(6));
        // niente gravity sul figlio: con fillViewport i chip restano centrati quando ci stanno,
        // e quando sono più larghi dello schermo si scorre dall'inizio (prima il primo chip finiva fuori)
        hsc.addView(sc, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        main.addView(hsc, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---------- ultim'ora (una notizia alla volta, cambia ogni 7 secondi: prima cronaca di Verona, poi mondo)
        ticker = Ui.oneLine(Ui.text(a, "", 13, Ui.MUTED));
        ticker.setGravity(Gravity.CENTER);
        Ui.focusable(ticker, 8, Ui.BG);
        ticker.setPadding(dp(40), dp(10), dp(40), 0);
        ticker.setOnClickListener(v -> { if (!headlines.isEmpty()) a.open(new ArticleScreen(a, headlines.get(headIdx % headlines.size()))); });
        main.addView(ticker, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Net.MAIN.postDelayed(rotate, 7_000);
        return outer;
    }

    private final Runnable rotate = new Runnable() {
        @Override public void run() {
            if (!headlines.isEmpty()) {
                headIdx = (headIdx + 1) % headlines.size();
                showHeadline();
            }
            Net.MAIN.postDelayed(this, 7_000);
        }
    };

    private void showHeadline() {
        if (headlines.isEmpty()) return;
        Rss.Item it = headlines.get(headIdx % headlines.size());
        android.text.SpannableString sp = new android.text.SpannableString("ULTIM'ORA   " + it.title + "   ·   " + Ui.or(it.source, "") + " " + Rss.ago(it.time));
        sp.setSpan(new android.text.style.ForegroundColorSpan(Ui.ACCENT), 0, 9, 0);
        sp.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, 9, 0);
        ticker.setText(sp);
    }

    private void loadHeadlines() {
        Net.POOL.execute(() -> {
            // Verona prima (cronaca), poi mondo (cronaca, guerre): si alternano, 2 di Verona e 1 dal mondo
            java.util.List<java.util.List<Rss.Item>> vr = new java.util.ArrayList<>(), wo = new java.util.ArrayList<>();
            for (String f : new String[]{Rss.googleNews("Verona cronaca when:1d"), "https://www.ansa.it/veneto/notizie/veneto_rss.xml", Rss.googleNews("Verona when:1d")})
                vr.add(Rss.parse(Net.sync("news-" + f, f, null, 5 * 60_000), f.contains("ansa") ? "ANSA" : ""));
            for (String f : new String[]{"https://www.ansa.it/sito/notizie/mondo/mondo_rss.xml", "https://www.ansa.it/sito/notizie/cronaca/cronaca_rss.xml", "https://www.ansa.it/sito/notizie/topnews/topnews_rss.xml"})
                wo.add(Rss.parse(Net.sync("news-" + f, f, null, 5 * 60_000), "ANSA"));
            java.util.List<Rss.Item> v = Rss.merge(vr, 16), w = Rss.merge(wo, 8);
            java.util.List<Rss.Item> m = new java.util.ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (int i = 0, j = 0; i < v.size() || j < w.size(); ) {
                for (int k = 0; k < 2 && i < v.size(); k++, i++) if (seen.add(v.get(i).title)) m.add(v.get(i));
                if (j < w.size()) { if (seen.add(w.get(j).title)) m.add(w.get(j)); j++; }
            }
            Net.MAIN.post(() -> { headlines = m; headIdx = 0; showHeadline(); });
        });
    }

    private LinearLayout infoCard() {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.focusable(c, 12, Ui.SURFACE);
        return c;
    }

    private void updBanner() {
        if (updLine != null) updLine.setVisibility(Prefs.bool("updBanner", true) && Updater.available(a) ? View.VISIBLE : View.GONE);
    }

    private void addChip(LinearLayout parent, String label, Runnable r) {
        TextView t = Ui.chip(a, label, v -> r.run());
        LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(4), 0, dp(4), 0);
        parent.addView(t, p);
    }

    @Override public View firstFocus() { return firstDock; }

    private static long guardHintAt;

    @Override
    public void onShow() {

        if (wallpaper != null) wallpaper.reload();
        buildDock();
        refresh();
    }

    private void buildDock() {
        dock.removeAllViews();
        List<Apps.App> all = Apps.all(a);
        List<Apps.App> fav = Apps.favorites(a, all);
        firstDock = null;
        int max = Math.min(fav.size(), 7);
        for (int i = 0; i < max; i++) {
            Apps.App app = fav.get(i);
            View tile = appTile(app);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(96), dp(54));
            p.setMargins(dp(5), 0, dp(5), 0);
            dock.addView(tile, p);
            if (firstDock == null) firstDock = tile;
        }
        // tile "altre app"
        TextView more = Ui.bold(a, "⋯\nAltre app", 12, Ui.MUTED);
        more.setGravity(Gravity.CENTER);
        Ui.focusable(more, 10, Ui.SURFACE);
        more.setOnClickListener(v -> a.open(new AppsScreen(a)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(76), dp(54));
        p.setMargins(dp(5), 0, dp(5), 0);
        dock.addView(more, p);
        if (firstDock == null) firstDock = more;
    }

    View appTile(Apps.App app) {
        FrameLayout f = new FrameLayout(a);
        Ui.focusable(f, 10, Ui.SURFACE_2);
        f.setClipToOutline(true);
        if (app.banner != null) {
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageDrawable(app.banner);
            f.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            LinearLayout c = Ui.col(a);
            c.setGravity(Gravity.CENTER);
            ImageView iv = new ImageView(a);
            if (app.icon != null) iv.setImageDrawable(app.icon);
            c.addView(iv, new LinearLayout.LayoutParams(dp(30), dp(30)));
            TextView t = Ui.oneLine(Ui.text(a, app.label, 10, Ui.TEXT));
            t.setGravity(Gravity.CENTER);
            c.addView(t);
            f.addView(c, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        f.setContentDescription(app.label);
        f.setOnClickListener(v -> a.launchApp(app.pkg));
        return f;
    }

    /** 🏥 conto alla rovescia per il nuovo lavoro (la data arriva dal Worker, non è nel codice). */
    private long careerAt;
    private String aouiCountdown(Calendar now) {
        if (Config.GENITORI || Privacy.guest()) return "";
        if (System.currentTimeMillis() - careerAt > 6 * 3600_000L) {
            careerAt = System.currentTimeMillis();
            Backend.api("/api/career", 6 * 3600_000, (o, s2) -> {
                if (o != null && !o.optString("aouiFrom").isEmpty()) Prefs.put("aoui_from", o.optString("aouiFrom"));
                if (o != null) Prefs.put("prob_to", o.optString("probTo"));
            });
        }
        String f = Prefs.str("aoui_from", "");
        if (f.length() < 10) return "";
        try {
            Calendar t = Calendar.getInstance(); t.clear();
            t.set(Integer.parseInt(f.substring(0, 4)), Integer.parseInt(f.substring(5, 7)) - 1, Integer.parseInt(f.substring(8, 10)));
            Calendar n = Calendar.getInstance(); n.clear(); n.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
            long d = Math.round((t.getTimeInMillis() - n.getTimeInMillis()) / 86_400_000.0);
            if (d < 0) {
                // ⏱ in prova: conto alla rovescia fino al "fisso", e il giorno dopo la fine 🎉
                String pt = Prefs.str("prob_to", "");
                if (pt.length() < 10) return "";
                Calendar e = Calendar.getInstance(); e.clear();
                e.set(Integer.parseInt(pt.substring(0, 4)), Integer.parseInt(pt.substring(5, 7)) - 1, Integer.parseInt(pt.substring(8, 10)));
                long left = Math.round((e.getTimeInMillis() - n.getTimeInMillis()) / 86_400_000.0) + 1;
                if (left == 0) return "   ·   🎉  Da oggi sei fisso: prova superata!";
                if (left < 0 || left > 90) return "";
                return "   ·   ⏱  −" + left + " giorni al fisso (fine prova)";
            }
            if (d > 400) return "";
            return d == 0 ? "   ·   🏥  Oggi primo giorno all'AOUI!" : d == 1 ? "   ·   🏥  Domani si comincia all'AOUI" : "   ·   🏥  −" + d + " giorni all'AOUI";
        } catch (Exception e) { return ""; }
    }

    @Override
    public void tick() {
        super.tick();
        clock.setText(Screen.clock());
        Calendar c = Calendar.getInstance();
        String[] days = {"", "domenica", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato"};
        String[] months = {"gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"};
        String d = days[c.get(Calendar.DAY_OF_WEEK)];
        date.setText(Character.toUpperCase(d.charAt(0)) + d.substring(1) + " " + c.get(Calendar.DAY_OF_MONTH) + " " + months[c.get(Calendar.MONTH)] + " " + c.get(Calendar.YEAR));
        festive.update();
        String cd = annLine.isEmpty() ? FestiveView.memorialText(c) : annLine;
        if (cd.isEmpty()) cd = FestiveView.voteText(c);
        if (cd.isEmpty()) cd = Feste.next(c);
        cd = cd + aouiCountdown(c);
        if (!bellLine.isEmpty()) cd = cd + (cd.isEmpty() ? "" : "   ·   ") + bellLine;
        if (!cd.contentEquals(countdown.getText())) countdown.setText(cd);
        countdown.setTextColor(annLine.isEmpty() ? 0xFFB9D7F0 : annColor);
        countdown.setTypeface(null, annLine.isEmpty() ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
        long checked = 0;
        try { checked = Long.parseLong(Prefs.str("upd_checked", "0")); } catch (Exception ignored) { }
        if (System.currentTimeMillis() - checked > 6 * 3600_000L) { Prefs.put("upd_checked", String.valueOf(System.currentTimeMillis())); Updater.check((o, s2) -> updBanner()); }
        updBanner();
        refresh();
    }

    /** 🔔 "Oggi esce…": i titoli con la campanella che escono oggi (da Prossimamente). */
    private String bellLine = "", annLine = "";
    private int annColor = 0xFF3DDC84;
    private long lastBells;

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - lastBells > 60 * 60_000) {
            lastBells = System.currentTimeMillis();
            Backend.api("/api/upcoming", 60 * 60_000, (o, s2) -> {
                org.json.JSONArray tb = o != null ? o.optJSONArray("todayBells") : null;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; tb != null && i < Math.min(2, tb.length()); i++) sb.append(i == 0 ? "🔔 Oggi esce: " : ", ").append(tb.optJSONObject(i).optString("title"));
                if (tb != null && tb.length() > 2) sb.append(" e altri ").append(tb.length() - 2);
                bellLine = sb.toString();
            });
        }
        // giorni delle torte di compleanno (dal backend, non scritti nell'app)
        Backend.api("/api/calendar", 3 * 3600_000L, (o, s2) -> {
            if (o == null) return;
            org.json.JSONArray arr = o.optJSONArray("cakes");
            java.util.List<String> l = new java.util.ArrayList<>();
            if (arr != null) for (int i = 0; i < arr.length(); i++) l.add(arr.optString(i));
            FestiveView.setCakes(l);
            org.json.JSONArray rr = o.optJSONArray("rings");
            java.util.List<String> lr = new java.util.ArrayList<>();
            if (rr != null) for (int i = 0; i < rr.length(); i++) lr.add(rr.optString(i));
            FestiveView.setRings(lr);
            org.json.JSONArray vv = o.optJSONArray("votes");
            java.util.List<String[]> lv = new java.util.ArrayList<>();
            for (int i = 0; vv != null && i < vv.length(); i++) { org.json.JSONObject x = vv.optJSONObject(i); if (x != null) lv.add(new String[]{x.optString("date"), x.optString("name")}); }
            FestiveView.setVotes(lv);
            org.json.JSONArray mm = o.optJSONArray("memorials");
            java.util.List<String[]> lm = new java.util.ArrayList<>();
            for (int i = 0; mm != null && i < mm.length(); i++) { org.json.JSONObject x = mm.optJSONObject(i); if (x != null) lm.add(new String[]{x.optString("md"), x.optString("name"), x.optString("born")}); }
            FestiveView.setMemorials(lm);
            // 🎉 notizie belle del giorno (es. "Cri è fisso all'ospedale!"), in verde e in grassetto
            org.json.JSONArray an = o.optJSONArray("announce");
            org.json.JSONObject a0 = an != null && an.length() > 0 ? an.optJSONObject(0) : null;
            annLine = a0 != null ? a0.optString("text") : "";
            try { annColor = a0 != null ? android.graphics.Color.parseColor(a0.optString("color", "#3DDC84")) : 0xFF3DDC84; } catch (Exception e) { annColor = 0xFF3DDC84; }
            if (festive != null) festive.update();
        });
        long now = System.currentTimeMillis();
        if (now - lastWeather > 10 * 60_000) { lastWeather = now; loadWeather(); }
        if (now - lastCrypto > 5 * 60_000) { lastCrypto = now; loadCrypto(); }
        boolean matchSoon = HellasData.hot();
        if (now - lastHellas > (matchSoon ? 60_000 : 15 * 60_000)) { lastHellas = now; loadHellas(); }
        if (now - lastSite > 60_000) { lastSite = now; loadSite(); }
        if (now - lastNews > 5 * 60_000) { lastNews = now; loadHeadlines(); }
        if (now - lastFuel > 60 * 60_000) {
            lastFuel = now;
            Backend.api("/api/data?name=prices", 60 * 60_000, (o, saved) -> {
                JSONObject f = o != null ? o.optJSONObject("fuel") : null;
                if (f == null || fuelLine == null) return;
                JSONObject b = f.optJSONObject("benzina"), d = f.optJSONObject("diesel");
                double bv = b != null ? b.optDouble("self", 0) : 0, dv = d != null ? d.optDouble("self", 0) : 0;
                if (Double.isNaN(bv)) bv = 0;
                if (Double.isNaN(dv)) dv = 0;
                if (bv <= 0 && dv <= 0) { fuelLine.setText("⛽ prezzi carburanti non disponibili"); return; }
                String fs = "⛽ " + (bv > 0 ? String.format(Locale.ITALY, "Benzina %.3f", bv) : "") + (bv > 0 && dv > 0 ? " · " : "") + (dv > 0 ? String.format(Locale.ITALY, "Diesel %.3f", dv) : "");
                long fa = o.optLong("fuelAt", 0);
                if (o.optBoolean("fuelStale") && fa > 0) fs += new java.text.SimpleDateFormat(" (al dd/MM)", Locale.ITALY).format(new java.util.Date(fa));
                fuelLine.setText(fs);
            });
        }
        if (now - lastAir > 20 * 60_000) { lastAir = now; loadAir(); }
    }

    private void loadWeather() {
        Net.cached("weather", Weather.url(), null, 10 * 60_000, (body, fresh, saved) -> {
            Weather w = Weather.parse(body);
            if (w == null) return;
            temp.setText(Weather.fmt(w.curTemp) + "°");
            wIcon.set(w.curCode, w.isDay, w.curTemp);
            wDesc.setText(Config.CITY + " · " + Weather.desc(w.curCode));
            if (fx != null) fx.set(w.curCode, w.isDay, w.curTemp);
            if (!w.days.isEmpty()) {
                Weather.Day today = w.days.size() > 1 ? w.days.get(1) : w.days.get(0); // past_days=1 → indice 1 = oggi
                Weather.Day tom = w.days.size() > 2 ? w.days.get(2) : null;
                String s = "oggi " + Weather.fmt(today.min) + "° / " + Weather.fmt(today.max) + "°";
                if (tom != null) s += "   ·   domani " + Weather.icon(tom.code, true) + " " + Weather.fmt(tom.min) + "° / " + Weather.fmt(tom.max) + "°";
                wMinMax.setText(s);
            }
            List<Weather.Ride> rides = w.nextRides(1);
            if (!rides.isEmpty()) {
                Weather.Ride r = rides.get(0);
                rideDot.setTextColor(Weather.color(r.level));
                rideText.setText(Config.RIDE_NAME + " " + r.label + " " + r.window + "\n" + Weather.verdict(r.level) + " · " + r.reasons.get(0));
            }
        });
        Backend.state((o, saved) -> {
            JSONObject man = o != null ? o.optJSONObject("manual") : null;
            if (man != null && man.optLong("wallpaperAt") > 0 && !String.valueOf(man.optLong("wallpaperAt")).equals(Prefs.str("wallpaperAt", "0"))) {
                Prefs.put("wallpaperAt", String.valueOf(man.optLong("wallpaperAt")));
                // foto nuova mandata come "sfondo" da Telegram: la TV nostra passa da sola allo sfondo "Foto mia"
                if (man.optBoolean("wallpaperPhoto") && !Config.GENITORI) Prefs.put("wallpaper", String.valueOf(Wallpaper.PHOTO));
                if (wallpaper != null) wallpaper.reload();
            }
            org.json.JSONArray dl = o != null ? o.optJSONArray("deadlines") : null;
            JSONObject near = dl != null && dl.length() > 0 ? dl.optJSONObject(0) : null;
            if (near != null && near.optInt("days") <= 30) {
                int lv = Math.max(0, Math.min(3, near.optInt("level")));
                String g = near.optString("group");
                dlLine.setText("📅  " + near.optString("title") + (g.isEmpty() ? "" : " " + g) + ": " + DeadlinesScreen.when(near)
                        + (dl.length() > 1 && dl.optJSONObject(1).optInt("days") <= 30 ? "  (+altre)" : ""));
                dlLine.setTextColor(DeadlinesScreen.COLORS[lv]);
                dlLine.setFocusable(true);
                dlLine.setVisibility(View.VISIBLE);
            } else { dlLine.setText(""); dlLine.setFocusable(false); dlLine.setVisibility(View.GONE); }
            // 🧊 grandine sopra casa: barra in alto (rossa se prevista, arancione se possibile)
            JSONObject hl = o != null ? o.optJSONObject("hail") : null;
            if (hl != null && !"yellow".equals(hl.optString("level"))) {
                boolean red = "red".equals(hl.optString("level"));
                alertBar.setText(hl.optString("title") + " · " + hl.optString("when") + "  →  copri le auto col telo, pluriball sui vetri");
                alertBar.setTextColor(red ? Color.WHITE : Color.BLACK);
                alertBar.setBackground(Ui.round(((red ? Ui.RED : Ui.ORANGE) & 0x00FFFFFF) | 0xB3000000, dp(8))); // ~70%: si vede lo sfondo
                alertBar.setTextColor(Color.WHITE);
                alertBar.setShadowLayer(dp(2), 0, dp(1), 0xCC000000);
                alertBar.setVisibility(View.VISIBLE);
            } else if (o != null) alertBar.setVisibility(View.GONE);
            JSONObject al = o != null ? o.optJSONObject("alerts") : null;
            if (al == null) { alertLine.setText(o == null ? "" : "Allerta meteo: dato non disponibile"); return; }
            org.json.JSONArray items = al.optJSONArray("items");
            if (items == null || items.length() == 0) {
                alertLine.setText("●  Allerta meteo: nessuna");
                alertLine.setTextColor(Ui.GREEN);
            } else {
                JSONObject it = items.optJSONObject(0);
                String lv = it.optString("level", "yellow");
                alertLine.setText("⚠  " + it.optString("event") + (items.length() > 1 ? "  (+" + (items.length() - 1) + ")" : ""));
                alertLine.setTextColor(lv.equals("red") ? Ui.RED : lv.equals("orange") ? Ui.ORANGE : Ui.YELLOW);
            }
        });
    }

    /** Qualità dell'aria (indice europeo EAQI, Copernicus via Open-Meteo) per il CAP di casa. */
    private void loadAir() {
        String url = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=" + Config.LAT + "&longitude=" + Config.LON
                + "&current=european_aqi,pm10,pm2_5,nitrogen_dioxide,ozone,grass_pollen,olive_pollen&timezone=Europe%2FRome";
        Net.cached("air", url, null, 20 * 60_000, (body, fresh, saved) -> {
            try {
                JSONObject c = new JSONObject(body).getJSONObject("current");
                int aqi = (int) Math.round(c.optDouble("european_aqi"));
                String q; int col;
                if (aqi <= 20) { q = "buona"; col = Ui.GREEN; }
                else if (aqi <= 40) { q = "discreta"; col = 0xFF9BE15D; }
                else if (aqi <= 60) { q = "moderata"; col = Ui.YELLOW; }
                else if (aqi <= 80) { q = "scadente"; col = Ui.ORANGE; }
                else if (aqi <= 100) { q = "molto scadente"; col = Ui.RED; }
                else { q = "pessima"; col = 0xFFB0306A; }
                airLine.setText("🍃  Aria " + q + " · AQI " + aqi + " · PM10 " + Math.round(c.optDouble("pm10")) + " · PM2,5 " + Math.round(c.optDouble("pm2_5")));
                airLine.setTextColor(col);
                double gr = c.optDouble("grass_pollen", 0), ol = c.optDouble("olive_pollen", 0);
                if (Double.isNaN(gr)) gr = 0;
                if (Double.isNaN(ol)) ol = 0;
                android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
                sb.append("Graminacee ");
                int st = sb.length(); sb.append("●"); sb.setSpan(new android.text.style.ForegroundColorSpan(pollenColor(gr)), st, sb.length(), 0);
                sb.append("   Ulivo ");
                st = sb.length(); sb.append("●"); sb.setSpan(new android.text.style.ForegroundColorSpan(pollenColor(ol)), st, sb.length(), 0);
                pollenLine.setText(sb);
            } catch (Exception ignored) { }
        });
    }

    private void loadCrypto() {
        String url = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=eur&include_24hr_change=true";
        java.util.Map<String, String> h = null;
        if (!Config.COINGECKO_DEMO_KEY.isEmpty()) { h = new java.util.HashMap<>(); h.put("x-cg-demo-api-key", Config.COINGECKO_DEMO_KEY); }
        Net.cached("crypto", url, h, 5 * 60_000, (body, fresh, saved) -> {
            try {
                JSONObject o = new JSONObject(body);
                cryptoTitle.setText(coin("₿", o.getJSONObject("bitcoin")));
                String eth = coin("Ξ", o.getJSONObject("ethereum"));
                cryptoSub.setText(eth);
            } catch (Exception ignored) { }
        });
    }

    private static String coin(String sym, JSONObject o) {
        double p = o.optDouble("eur"), ch = o.optDouble("eur_24h_change", 0);
        String price = String.format(Locale.ITALY, "%,.0f €", p);
        return sym + "  " + price + "   " + (ch >= 0 ? "▲" : "▼") + String.format(Locale.ITALY, "%.1f%%", Math.abs(ch));
    }

    /** Stemma della squadra: quello di ESPN o, se il calendario non lo dà, dall'id della squadra (mai quello della partita prima). */
    private static String crest(Espn.Team t) {
        if (t == null) return "";
        if (!t.logo.isEmpty()) return t.logo;
        return t.id.isEmpty() ? "" : "https://a.espncdn.com/i/teamlogos/soccer/500/" + t.id + ".png";
    }

    private void loadHellas() {
        HellasData.load(d -> {
            if (d == null) return;
            String pos = d.me != null ? d.me.rank + "° in " + d.league.name : "";
            Espn.Match recent = !d.last.isEmpty() && System.currentTimeMillis() - d.last.get(0).time < 6 * 3600_000L ? d.last.get(0) : null;
            String sub;
            if (d.live != null) {
                // 🔴 in corso: risultato live nel titolo, minuto e stadio sotto
                Espn.Match m = d.live;
                hellasTitle.setText(m.home.shortName + " " + m.home.score + "-" + m.away.score + " " + m.away.shortName);
                hellasTitle.setTextColor(Ui.RED);
                sub = "🔴 LIVE · " + m.detail + (m.venue.isEmpty() ? "" : " · " + m.venue);
                Img.load(hellasHome, crest(m.home), 64);
                Img.load(hellasAway, crest(m.away), 64);
            } else if (recent != null) {
                // finita da poco: resta il risultato per qualche ora
                hellasTitle.setTextColor(Ui.TEXT);
                hellasTitle.setText(recent.home.shortName + " " + recent.home.score + "-" + recent.away.score + " " + recent.away.shortName);
                sub = "Finita" + (recent.venue.isEmpty() ? "" : " · " + recent.venue) + (pos.isEmpty() ? "" : " · " + pos);
                Img.load(hellasHome, crest(recent.home), 64);
                Img.load(hellasAway, crest(recent.away), 64);
            } else if (!d.next.isEmpty()) {
                // prossima: giorno e ora, stadio, posizione in classifica
                Espn.Match m = d.next.get(0);
                hellasTitle.setTextColor(Ui.TEXT);
                hellasTitle.setText(m.home.shortName + " – " + m.away.shortName);
                String when = m.stale() ? "● in corso · aggiorno il risultato…" : Espn.when(m.time);
                if (m.stale()) hellasTitle.setTextColor(Ui.ORANGE);
                sub = (when.isEmpty() ? "" : when) + (m.venue.isEmpty() ? "" : (when.isEmpty() ? "" : " · ") + m.venue) + (pos.isEmpty() ? "" : " · " + pos);
                Img.load(hellasHome, crest(m.home), 64);
                Img.load(hellasAway, crest(m.away), 64);
            } else {
                sub = d.me != null ? pos + " · " + d.me.points + " punti" : "";
            }
            hellasSub.setText(sub.trim().isEmpty() ? "Classifica e prossime partite" : sub);
            hellasSub.setVisibility(View.VISIBLE);
        });
    }

    private void loadSite() {
        Backend.siteStatus(c -> {
            ((android.graphics.drawable.GradientDrawable) siteDot.getBackground()).setColor(c.up ? Ui.GREEN : Ui.RED);
            siteTitle.setText(Config.SITE_NAME + (c.up ? "" : " · OFFLINE"));
            siteTitle.setTextColor(c.up ? Ui.TEXT : Ui.RED);
            final String base = c.up ? "Online · " + c.ms + " ms (" + SiteScreen.speed(c.ms) + ")" : c.error;
            siteSub.setText(base);
            Backend.state((o, saved) -> {
                if (o == null) return;
                JSONObject ga = o.optJSONObject("analytics");
                if (ga == null) return;
                int rt = ga.optInt("realtime", -1);
                JSONObject today = ga.optJSONObject("today");
                String extra = "";
                if (rt >= 0) extra += " · " + rt + " ora";
                if (today != null) extra += " · " + today.optInt("users") + " oggi";
                siteSub.setText(base + extra);
            });
        });
    }
}
