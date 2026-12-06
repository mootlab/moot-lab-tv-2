package lab.moot.tv;

import android.annotation.SuppressLint;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

/** Pagina web a schermo intero (video webcam, articoli). Indietro = pagina precedente del sito, poi chiude. */
public class WebScreen extends Screen implements MainActivity.Overlay {
    private final String title, url;
    private WebView web;

    public WebScreen(MainActivity a, String title, String url) { super(a); this.title = title; this.url = url; }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected View build() {
        FrameLayout f = new FrameLayout(a);
        f.setBackgroundColor(0xFF000000);
        web = new WebView(a);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setTextZoom(130);
        ProgressBar pb = new ProgressBar(a);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String u) { pb.setVisibility(View.GONE); }
        });
        web.setWebChromeClient(new WebChromeClient());
        f.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(48), dp(48));
        lp.gravity = android.view.Gravity.CENTER;
        f.addView(pb, lp);
        web.loadUrl(url);
        return f;
    }

    @Override public View firstFocus() { return web; }

    @Override
    public boolean consumeBack() {
        if (web != null && web.canGoBack()) { web.goBack(); return true; }
        return false;
    }

    @Override
    public void onHide() {
        if (web != null) { web.onPause(); web.loadUrl("about:blank"); }
        root = null; // ricrea alla prossima apertura
    }
}
