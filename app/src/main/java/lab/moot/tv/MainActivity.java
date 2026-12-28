package lab.moot.tv;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.util.ArrayDeque;

/**
 * Un'unica Activity che ospita le pagine. Tasto Indietro = pagina precedente, fino alla Home.
 * Lo schermo resta acceso mentre l'app è in primo piano, così la Home funziona da "orologio da parete".
 */
public class MainActivity extends Activity {

    private FrameLayout stage;
    private final ArrayDeque<Screen> stack = new ArrayDeque<>();
    private HomeScreen home;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            Screen s = stack.peek();
            if (s != null) s.tick();
            maybeScreensaver();
            // allinea il tick al cambio di minuto per l'orologio
            long now = System.currentTimeMillis();
            long next = 30_000 - (now % 30_000) + 50;
            Net.MAIN.postDelayed(this, next);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        Prefs.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        stage = new FrameLayout(this);
        stage.setBackgroundColor(Ui.BG);
        setContentView(stage);
        home = new HomeScreen(this);
        open(home);
    }

    public void open(Screen s) {
        // 👥 in modalità ospiti le pagine personali non si aprono; 🔒 quelle private chiedono il PIN
        if (Privacy.hidden(s)) { android.widget.Toast.makeText(this, "👥 Non disponibile in modalità ospiti", android.widget.Toast.LENGTH_SHORT).show(); return; }
        if (Privacy.needsPin(s) && !Privacy.unlocked() && !(s instanceof PinScreen)) { s = new PinScreen(this, s); }
        Screen cur = stack.peek();
        if (cur != null) cur.onHide();
        stack.push(s);
        show(s);
    }

    private void show(Screen s) {
        stage.removeAllViews();
        View v = s.view();
        if (v.getParent() != null) ((FrameLayout) v.getParent()).removeView(v);
        stage.addView(v, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        s.onShow();
        s.tick();
        View f = s.firstFocus();
        if (f != null) f.post(f::requestFocus);
    }

    private long lastInput = System.currentTimeMillis(), saverAt;

    /** Ogni tasto conta come "attività"; se è acceso il salvaschermo, il primo tasto lo chiude e basta. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        lastInput = System.currentTimeMillis();
        if (stack.peek() instanceof PhotoShowScreen && ((PhotoShowScreen) stack.peek()).key(e)) return true; // ◀ ▶ tra le foto
        if (stack.peek() instanceof ScreensaverScreen) {
            if (e.getAction() == KeyEvent.ACTION_UP && System.currentTimeMillis() - saverAt > 800) back();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private void maybeScreensaver() {
        int min = ScreensaverScreen.minutes();
        Screen s = stack.peek();
        if (min <= 0 || s == null || s instanceof ScreensaverScreen || s instanceof GamePlayScreen || s instanceof ExercisePlayScreen || s instanceof CamerasScreen) return;
        if (System.currentTimeMillis() - lastInput >= min * 60_000L) { saverAt = System.currentTimeMillis(); open(ScreensaverScreen.create(this)); }
    }

    /** "Prova adesso" dalle Impostazioni. */
    public void startPhotoShow() { lastInput = saverAt = System.currentTimeMillis(); open(new PhotoShowScreen(this)); }
    public void startScreensaver() { lastInput = saverAt = System.currentTimeMillis(); open(ScreensaverScreen.create(this)); }

    public void back() {
        if (stack.size() <= 1) return;
        Screen top = stack.pop();
        top.onHide();
        show(stack.peek());
    }

    /** Rifà la Home da zero (es. quando entra o esce la modalità ospiti). */
    public void rebuildHome() {
        while (stack.size() > 0) stack.pop().onHide();
        home = new HomeScreen(this);
        stack.push(home);
        show(home);
    }

    /** Dopo il PIN giusto: tolgo la schermata del PIN e apro la pagina chiesta. */
    public void replaceTop(Screen s) {
        if (stack.size() > 1) stack.pop().onHide();
        open(s);
    }

    public void goHome() {
        while (stack.size() > 1) stack.pop().onHide();
        show(stack.peek());
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            Screen s = stack.peek();
            if (s instanceof Overlay && ((Overlay) s).consumeBack()) return true;
            if (stack.size() > 1) { back(); return true; }
            if (isHomeLauncher()) return true; // da launcher il tasto Indietro non esce
            return super.onKeyDown(keyCode, event);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        lastInput = System.currentTimeMillis();
        Net.MAIN.removeCallbacks(ticker);
        Net.MAIN.post(ticker);
        Screen s = stack.peek();
        if (s != null) s.refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Net.MAIN.removeCallbacks(ticker);
    }

    /** Quando apri un'altra app (es. MigliorPlus): spegne telecamere/video e libera la memoria delle immagini. */
    @Override
    protected void onStop() {
        super.onStop();
        Screen s = stack.peek();
        if (s != null) s.onHide();
        Img.clear();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        Screen s = stack.peek();
        if (s != null) s.onShow();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_LOW) Img.clear();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // premendo Home (quando è launcher) si torna sempre alla Home
        if (intent != null && (intent.hasCategory(Intent.CATEGORY_HOME) || intent.getBooleanExtra("fromGuard", false))) goHome();
    }

    // ------------------------------------------------------------------ utilità condivise

    public void launchApp(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) { toast("App non trovata"); return; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(i); } catch (Exception e) { toast("Impossibile aprire l'app"); }
    }

    public void openUrlExternal(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            open(new WebScreen(this, url, url));
        }
    }

    public void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    public boolean isHomeLauncher() {
        ComponentName cn = new ComponentName(this, "lab.moot.tv.HomeAlias");
        int st = getPackageManager().getComponentEnabledSetting(cn);
        // nel manifest è acceso: "default" vuol dire acceso
        return st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
    }

    /** Attiva/disattiva la possibilità di scegliere MOOT LAB come schermata Home di sistema. */
    public void setHomeLauncher(boolean on) {
        ComponentName cn = new ComponentName(this, "lab.moot.tv.HomeAlias");
        getPackageManager().setComponentEnabledSetting(cn,
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }

    /** Pagine che gestiscono da sole il tasto Indietro (es. chiudere un dettaglio). */
    public interface Overlay { boolean consumeBack(); }
}
