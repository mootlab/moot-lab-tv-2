package lab.moot.tv;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Tutte le app installate. OK = apri · tieni premuto OK (o tasto Menu) = aggiungi/togli dai preferiti. */
public class AppsScreen extends Screen {

    private LinearLayout grid;
    private View first;
    private TextView homeChip, bootChip, guardChip;

    public AppsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Tutte le app", "OK apri · tieni premuto OK per aggiungere o togliere dai preferiti (★)", Ui.ACCENT));
        LinearLayout bar = Ui.row(a);
        homeChip = Ui.chip(a, "", v -> {
            a.setHomeLauncher(!a.isHomeLauncher());
            updateHomeChip();
            if (a.isHomeLauncher()) a.toast("Ora premi Home e scegli MOOT LAB come predefinita");
        });
        bar.addView(homeChip);
        bar.addView(Ui.space(a, 8, 1));
        guardChip = Ui.chip(a, "★ Home definitiva: come fare", v -> {
            Rss.Item it = new Rss.Item();
            it.title = "Rendere MOOT LAB la Home definitiva";
            it.source = "MOOT LAB";
            it.summary = "1) Accensione: già automatica (Avvio all'accensione: SÌ).\n"
                    + "2) Tasto Home: premilo; se Android chiede quale Home usare scegli MOOT LAB → Sempre.\n"
                    + "3) Se torna alla Home Google serve un comando dal PC, una volta sola: sulla chiavetta Impostazioni → Preferenze dispositivo → Info → premi 7 volte Build; poi Opzioni sviluppatore → Debug USB attivo. "
                    + "Dal PC: adb connect IP-CHIAVETTA:5555 e poi adb shell pm disable-user --user 0 com.google.android.tvlauncher\n"
                    + "Per l'avvio all'accensione: adb shell appops set " + a.getPackageName() + " SYSTEM_ALERT_WINDOW allow\n"
                    + "Per tornare indietro: adb shell pm enable com.google.android.tvlauncher";
            it.link = "https://developer.android.com/tools/releases/platform-tools";
            a.open(new ArticleScreen(a, it));
        });
        bar.addView(guardChip);
        bar.addView(Ui.space(a, 8, 1));
        bootChip = Ui.chip(a, "", v -> toggleBoot());
        bar.addView(bootChip);
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "Impostazioni TV", v -> {
            try { a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_SETTINGS)); }
            catch (Exception e) { a.toast("Impostazioni non disponibili"); }
        }));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "Ripristina preferiti", v -> resetFavs()));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "Diagnostica", v -> a.open(new DiagScreen(a))));
        bar.addView(Ui.space(a, 8, 1));
        TextView wp = Ui.chip(a, "Sfondo Home: " + Wallpaper.NAMES[Wallpaper.current()], null);
        wp.setOnClickListener(v -> { Wallpaper.next(); wp.setText("Sfondo Home: " + Wallpaper.NAMES[Wallpaper.current()]); });
        bar.addView(wp);
        bar.addView(Ui.space(a, 16, 1));
        bar.addView(Ui.text(a, "Versione " + BuildInfo.version(a), 11, Ui.FAINT));
        android.widget.HorizontalScrollView hbar = new android.widget.HorizontalScrollView(a);
        hbar.setHorizontalScrollBarEnabled(false);
        hbar.setFocusable(false);
        hbar.setClipToPadding(false);
        hbar.setPadding(dp(4), dp(4), dp(4), dp(4));
        hbar.addView(bar);
        main.addView(hbar);
        main.addView(Ui.space(a, 1, 10));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        grid = Ui.col(a);
        sv.addView(grid);
        main.addView(sv, Ui.weightV(1));
        updateHomeChip();
        return root;
    }

    private void resetFavs() {
        // cancella la scelta: al prossimo avvio vengono ridedotti dalle parole chiave
        a.getSharedPreferences("mootlab", 0).edit().remove("favorites").apply();
        render();
    }

    private void updateHomeChip() {
        homeChip.setText(a.isHomeLauncher() ? "Schermata Home: ATTIVA" : "Usa come schermata Home");
        boolean on = BootReceiver.enabled(a);
        bootChip.setText(!on ? "Avvio all'accensione: NO"
                : BootReceiver.canStart(a) ? "Avvio all'accensione: SÌ" : "Avvio all'accensione: manca permesso");
    }

    private void toggleBoot() {
        boolean on = !BootReceiver.enabled(a);
        BootReceiver.set(a, on);
        if (on && !BootReceiver.canStart(a)) {
            // Android 10+: serve "Mostra sopra altre app"
            try {
                a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:" + a.getPackageName())));
                a.toast("Attiva \"Mostra sopra altre app\" per MOOT LAB, poi torna qui");
            } catch (Exception e) {
                a.toast("Permesso da dare via ADB (vedi guida): appops set " + a.getPackageName() + " SYSTEM_ALERT_WINDOW allow");
            }
        } else if (on) a.toast("Alla prossima accensione si apre MOOT LAB");
        updateHomeChip();
    }

    @Override public View firstFocus() { return first; }

    @Override public void onShow() { render(); if (bootChip != null) updateHomeChip(); }

    private void render() {
        grid.removeAllViews();
        List<Apps.App> all = Apps.all(a);
        List<Apps.App> fav = Apps.favorites(a, all);
        HomeScreen hs = new HomeScreen(a);
        int cols = 7;
        LinearLayout row = null;
        first = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % cols == 0) {
                row = Ui.row(a);
                LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(80));
                p.bottomMargin = dp(10);
                grid.addView(row, p);
            }
            Apps.App app = all.get(i);
            LinearLayout cell = Ui.col(a);
            View tile = hs.appTile(app);
            boolean isFav = false;
            for (Apps.App f : fav) if (f.pkg.equals(app.pkg)) { isFav = true; break; }
            cell.addView(tile, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));
            TextView label = Ui.oneLine(Ui.text(a, (isFav ? "★ " : "") + app.label, 10, isFav ? Ui.ACCENT : Ui.MUTED));
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(4), 0, 0);
            cell.addView(label);
            tile.setOnLongClickListener(v -> { toggle(app); return true; });
            tile.setOnKeyListener((v, code, ev) -> {
                if (code == KeyEvent.KEYCODE_MENU && ev.getAction() == KeyEvent.ACTION_UP) { toggle(app); return true; }
                return false;
            });
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.setMargins(dp(5), 0, dp(5), 0);
            row.addView(cell, p);
            if (first == null) first = tile;
        }
        while (row != null && row.getChildCount() < cols) row.addView(new View(a), Ui.weight(1));
    }

    private void toggle(Apps.App app) {
        List<String> cur = Prefs.favorites();
        if (cur == null) cur = new java.util.ArrayList<>();
        boolean adding = !cur.contains(app.pkg);
        if (adding && cur.size() >= 7) { a.toast("Massimo 7 preferiti: togline uno prima"); return; }
        Prefs.toggleFavorite(app.pkg, cur);
        a.toast(adding ? "Aggiunta ai preferiti" : "Tolta dai preferiti");
        render();
    }
}
