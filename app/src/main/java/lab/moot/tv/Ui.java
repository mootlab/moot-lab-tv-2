package lab.moot.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.nayuki.qrcodegen.QrCode;

/** Design system: colori, misure, testi e "card" focusabili per il telecomando. */
public final class Ui {
    private Ui() {}

    // Palette della plancia: blu notte, uguale su TV, PC e telefono (si cambia qui)
    public static final int BG = 0xFF0A1020;
    public static final int SURFACE = 0xFF15203A;
    public static final int SURFACE_2 = 0xFF1E2C4E;
    public static final int LINE = 0xFF2B3B5C;
    public static final int TEXT = 0xFFF2F4F7;
    public static final int MUTED = 0xFF9FB0CC;
    public static final int FAINT = 0xFF7386A8;
    public static final int ACCENT = 0xFFFFD43B;     // giallo Hellas
    public static final int BLUE = 0xFF2F6FED;       // blu Hellas
    public static final int GREEN = 0xFF3DDC97;
    public static final int YELLOW = 0xFFFFD43B;
    public static final int ORANGE = 0xFFFFB454;
    public static final int RED = 0xFFFF5D6C;
    public static final int FOCUS = 0xFFFFFFFF;

    // Margini "overscan-safe" consigliati da Google per la TV (5%)
    public static final int SAFE_H = 48;
    public static final int SAFE_V = 27;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    // emoji nuove (Unicode 13-15) che il font di alcune TV non sa disegnare: le sostituisco con una simile, solo se mancano
    private static final String[][] EMO = {{"🪪", "📇"}, {"🛞", "⚙️"}, {"🫧", "💧"}, {"🫁", "💨"}, {"🛟", "⛑"}, {"🫀", "❤️"}, {"🪫", "🔋"}, {"🩻", "🩺"}, {"🫶", "❤️"}, {"🪴", "🌱"}, {"🛻", "🚙"}, {"🪨", "⛰"}, {"🪵", "🌲"}, {"🧋", "🥤"}, {"🫐", "🍇"}, {"🪣", "🧺"}, {"🪜", "🔧"}, {"🫂", "🤗"}, {"🥷", "👤"}, {"🪄", "✨"}, {"🩷", "💗"}, {"🩵", "💙"}, {"🩶", "🤍"}, {"🫠", "😅"}, {"🥹", "🥲"}, {"🫡", "👍"}, {"🪬", "🧿"}};
    private static String[][] emoMissing;
    public static String emo(String s) {
        if (s == null || s.isEmpty()) return s;
        if (emoMissing == null) {
            java.util.ArrayList<String[]> m = new java.util.ArrayList<>();
            android.graphics.Paint p = new android.graphics.Paint();
            for (String[] e : EMO) { boolean ok; try { ok = android.os.Build.VERSION.SDK_INT >= 23 && p.hasGlyph(e[0]); } catch (Throwable x) { ok = false; } if (!ok) m.add(e); }
            emoMissing = m.toArray(new String[0][]);
        }
        for (String[] e : emoMissing) if (s.contains(e[0])) s = s.replace(e[0], e[1]);
        return s;
    }

    public static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(emo(s));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView bold(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    public static TextView light(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        return t;
    }

    public static TextView oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    public static TextView lines(TextView t, int n) {
        t.setMaxLines(n);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        if (color == SURFACE) { // i riquadri hanno la stessa sfumatura della plancia
            g.setOrientation(GradientDrawable.Orientation.TL_BR);
            g.setColors(new int[]{0xFF1C2B52, SURFACE, 0xFF111A30});
        } else g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** Sfondo di tutte le schermate: luce blu in alto a destra, come nella plancia. */
    public static GradientDrawable page() {
        return new GradientDrawable(GradientDrawable.Orientation.TR_BL, new int[]{0xFF17306B, 0xFF0E1A38, BG, BG});
    }

    public static GradientDrawable roundStroke(int color, float radiusPx, int strokePx, int strokeColor) {
        GradientDrawable g = round(color, radiusPx);
        g.setStroke(strokePx, strokeColor);
        return g;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w);
    }

    /** Peso orizzontale con altezza "quanto serve": per colonne di testo dentro una riga (evita testo tagliato). */
    public static LinearLayout.LayoutParams weightW(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public static LinearLayout.LayoutParams weightV(float w) {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, w);
    }

    public static View space(Context c, int wDp, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, wDp), dp(c, hDp)));
        return v;
    }

    public static View hline(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }

    /** Pannello non focusabile. */
    public static LinearLayout panel(Context c) {
        LinearLayout p = col(c);
        int pad = dp(c, 12);
        p.setPadding(pad, pad, pad, pad);
        p.setBackground(round(SURFACE, dp(c, 14)));
        return p;
    }

    /** Rende una vista selezionabile col telecomando con bordo bianco e leggero ingrandimento. */
    public static void focusable(View v, float radiusDp, int baseColor) {
        Context c = v.getContext();
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, roundStroke(lighten(lighten(baseColor)), dp(c, radiusDp), dp(c, 3), FOCUS));
        s.addState(new int[]{}, round(baseColor, dp(c, radiusDp)));
        v.setBackground(s);
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener((view, has) -> {
            // ingrandimento solo per le cose piccole e al massimo di pochi pixel per lato: i riquadri larghi
            // (schede, righe a tutta larghezza) non crescono, così non escono mai dallo schermo; si vede il bordo
            float sc = 1f;
            if (has && view.getWidth() > 0) {
                int screenW = view.getResources().getDisplayMetrics().widthPixels;
                if (view.getWidth() < screenW * 0.35f) sc = Math.min(1.05f, 1f + dp(c, 10) / (float) Math.max(1, Math.max(view.getWidth(), view.getHeight())));
            }
            view.animate().scaleX(sc).scaleY(sc).setDuration(120).start();
            if (has) view.setElevation(dp(c, 6)); else view.setElevation(0);
        });
    }

    public static int lighten(int color) {
        int r = Math.min(255, Color.red(color) + 18);
        int g = Math.min(255, Color.green(color) + 18);
        int b = Math.min(255, Color.blue(color) + 18);
        return Color.argb(Color.alpha(color), r, g, b);
    }

    /** Pulsante "chip" compatto. */
    public static TextView chip(Context c, String label, View.OnClickListener click) {
        TextView t = bold(c, label, 13, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(dp(c, 14), dp(c, 7), dp(c, 14), dp(c, 7));
        focusable(t, 18, SURFACE_2);
        t.setOnClickListener(click);
        return t;
    }

    /** Barra di pulsanti tutti uguali: ogni pulsante prende la stessa larghezza, una riga sola e la stessa altezza. */
    public static void equal(LinearLayout row) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            if (v instanceof TextView) v.setLayoutParams(new LinearLayout.LayoutParams(0, dp(v.getContext(), 40), 1));
        }
    }

    public static TextView badge(Context c, String label, int bg, int fg) {
        TextView t = bold(c, label, 10, fg);
        t.setPadding(dp(c, 6), dp(c, 2), dp(c, 6), dp(c, 2));
        t.setBackground(round(bg, dp(c, 6)));
        return t;
    }

    public static View dot(Context c, int color, int sizeDp) {
        View v = new View(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        v.setBackground(g);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    public static ImageView image(Context c, int wDp, int hDp) {
        ImageView iv = new ImageView(c);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setLayoutParams(new LinearLayout.LayoutParams(wDp < 0 ? wDp : dp(c, wDp), hDp < 0 ? hDp : dp(c, hDp)));
        return iv;
    }

    /** QR code per aprire un link sul telefono. */
    public static Bitmap qr(String text, int sizePx) {
        try {
            QrCode q = QrCode.encodeText(text, QrCode.Ecc.LOW);
            int border = 2;
            int n = q.size + border * 2;
            int scale = Math.max(1, sizePx / n);
            Bitmap b = Bitmap.createBitmap(n * scale, n * scale, Bitmap.Config.ARGB_8888);
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    boolean on = q.getModule(x - border, y - border);
                    int col = on ? Color.BLACK : Color.WHITE;
                    for (int dy = 0; dy < scale; dy++)
                        for (int dx = 0; dx < scale; dx++) b.setPixel(x * scale + dx, y * scale + dy, col);
                }
            }
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    /** Contenitore radice con margini overscan-safe. */
    public static FrameLayout safeRoot(Context c) {
        FrameLayout f = new FrameLayout(c);
        f.setPadding(dp(c, SAFE_H), dp(c, SAFE_V), dp(c, SAFE_H), dp(c, SAFE_V));
        return f;
    }

    public static String or(String s, String def) {
        return s == null || s.trim().isEmpty() ? def : s;
    }
}
