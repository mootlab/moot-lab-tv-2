package lab.moot.tv;

import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Lettura di un articolo sulla TV: foto, titolo, riassunto e QR code per continuare sul telefono.
 * Il QR funziona sempre (anche con siti a pagamento o link Google News), per questo è la via principale.
 */
public class ArticleScreen extends Screen {
    private final Rss.Item it;
    private TextView open;

    public ArticleScreen(MainActivity a, Rss.Item it) { super(a); this.it = it; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        root.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        LinearLayout body = Ui.col(a);
        sv.addView(body);
        body.addView(Ui.bold(a, Ui.or(it.source, "Notizia") + "  ·  " + Rss.ago(it.time), 13, Ui.ACCENT));
        TextView title = Ui.bold(a, it.title, 30, Ui.TEXT);
        title.setLineSpacing(0, 1.1f);
        title.setPadding(0, dp(10), 0, dp(14));
        body.addView(title);
        ImageView img = Ui.image(a, ViewGroup.LayoutParams.MATCH_PARENT, 260);
        img.setBackground(Ui.round(Ui.SURFACE, dp(12)));
        img.setClipToOutline(true);
        body.addView(img);
        if (!it.image.isEmpty()) Img.load(img, it.image, 1280);
        else if (!it.link.contains("news.google.")) {
            Og.image(it.link, u -> { if (u != null) { it.image = u; Img.load(img, u, 1280); } else img.setVisibility(View.GONE); });
        } else img.setVisibility(View.GONE);
        TextView sum = Ui.text(a, it.summary.isEmpty() ? "Il riassunto non è disponibile per questa fonte: inquadra il QR code per leggere l'articolo completo sul telefono." : it.summary, 18, Ui.TEXT);
        sum.setLineSpacing(0, 1.25f);
        sum.setPadding(0, dp(14), 0, 0);
        body.addView(sum);
        row.addView(sv, Ui.weight(1));

        row.addView(Ui.space(a, 28, 1));

        LinearLayout side = Ui.col(a);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout qrBox = Ui.col(a);
        qrBox.setGravity(Gravity.CENTER);
        qrBox.setPadding(dp(10), dp(10), dp(10), dp(10));
        qrBox.setBackground(Ui.round(0xFFFFFFFF, dp(14)));
        ImageView qr = new ImageView(a);
        Bitmap b = Ui.qr(it.link, dp(200));
        if (b != null) qr.setImageBitmap(b);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrBox.addView(qr, new LinearLayout.LayoutParams(dp(200), dp(200)));
        side.addView(qrBox);
        TextView hint = Ui.text(a, "Inquadra col telefono\nper leggere tutto", 13, Ui.MUTED);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(10), 0, dp(18));
        side.addView(hint);
        open = Ui.chip(a, "Apri sulla TV", v -> a.open(new WebScreen(a, it.title, it.link)));
        side.addView(open, Ui.lp(dp(200), ViewGroup.LayoutParams.WRAP_CONTENT));
        side.addView(Ui.space(a, 1, 10));
        side.addView(Ui.chip(a, "Indietro", v -> a.back()), Ui.lp(dp(200), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(side, Ui.lp(dp(230), ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    @Override public View firstFocus() { return open; }
}
