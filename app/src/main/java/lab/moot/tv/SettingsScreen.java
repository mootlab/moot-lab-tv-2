package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** ⚙️ Impostazioni: sfondo (con anteprime e foto personale), avvio, Home, app e diagnostica. */
public class SettingsScreen extends Screen {

    private LinearLayout grid;
    private TextView bootChip, homeChip;
    private View first;

    public SettingsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("⚙️ Impostazioni", "Sfondo · avvio · Home · app", Ui.MUTED));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.col(a);
        left.addView(SportViews.section(a, "🖼 Sfondo della Home"));
        grid = Ui.col(a);
        left.addView(grid);
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f));
        cols.addView(Ui.space(a, 14, 1));
        LinearLayout right = Ui.panel(a);
        cols.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        main.addView(cols, Ui.weightV(1));
        buildGrid();
        buildRight(right);
        return root;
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

    private void buildRight(LinearLayout r) {
        TextView fx = Ui.chip(a, (Prefs.bool("weatherFx", true) ? "✓ " : "") + "Sfondo vivo col meteo (pioggia, neve, sole, stelle)", null);
        fx.setOnClickListener(v -> {
            boolean on = !Prefs.bool("weatherFx", true);
            Prefs.putBool("weatherFx", on);
            ((TextView) v).setText((on ? "✓ " : "") + "Sfondo vivo col meteo (pioggia, neve, sole, stelle)");
        });
        r.addView(fx);
        r.addView(Ui.space(a, 1, 10));
        if (!Config.GENITORI) phone(r);
        boot(r);
    }

    private void phone(LinearLayout r) {
        r.addView(Ui.bold(a, "📱 Dal telefono", 13, Ui.TEXT));
        TextView t = Ui.text(a, "Carica una tua foto come sfondo e aggiorna il VO₂max se Garmin non lo manda.", 10, Ui.MUTED);
        t.setPadding(0, dp(4), 0, dp(6));
        r.addView(t);
        ImageView qr = new ImageView(a);
        try { qr.setImageBitmap(Ui.qr(Config.WORKER_URL.replaceAll("/+$", "") + "/impostazioni?key=" + Config.WORKER_KEY, dp(130))); } catch (Exception ignored) { }
        r.addView(qr, new LinearLayout.LayoutParams(dp(130), dp(130)));
        r.addView(Ui.space(a, 1, 10));
    }

    private void boot(LinearLayout r) {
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
        r.addView(Ui.chip(a, "Diagnostica", v -> a.open(new DiagScreen(a))));
        TextView ver = Ui.text(a, "Versione " + BuildInfo.version(a), 10, Ui.FAINT);
        ver.setPadding(0, dp(8), 0, 0);
        r.addView(ver);
        labels();
    }

    private void labels() {
        bootChip.setText("Avvio all'accensione: " + (BootReceiver.enabled(a) ? (BootReceiver.canStart(a) ? "SÌ" : "manca permesso") : "NO"));
        homeChip.setText("Proponi come Home: " + (a.isHomeLauncher() ? "SÌ" : "NO"));
    }

    @Override public View firstFocus() { return first; }
    @Override public void onShow() { if (bootChip != null) labels(); }
}
