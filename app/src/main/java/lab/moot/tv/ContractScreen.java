package lab.moot.tv;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 📄 Il mio contratto a tutto schermo: testo grande, si scorre con le frecce del telecomando (ogni blocco è selezionabile). */
public class ContractScreen extends Screen {

    private final JSONObject j;
    private View first;

    public ContractScreen(MainActivity a, JSONObject job) { super(a); this.j = job != null ? job : new JSONObject(); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📄 Il mio lavoro e il contratto", "Usa le frecce su e giù per leggere · Indietro per tornare", 0xFF4FD1C5));
        ScrollView sc = new ScrollView(a);
        LinearLayout b = Ui.col(a);
        sc.addView(b);
        main.addView(sc, Ui.weightV(1));
        int in = j.optInt("startIn", 0);
        block(b, "👷 Profilo", j.optString("role") + "\n" + j.optString("area") + "\n" + j.optString("where"));
        block(b, in > 0 ? "⏳ Si comincia tra " + in + " giorni" : "✅ In servizio", "Dal " + it(j.optString("start")) + "\n🕗 " + j.optString("hours"));
        block(b, "📄 Assunzione", j.optString("act") + (j.optString("gradUntil").isEmpty() ? "" : "\n📋 Graduatoria del concorso valida fino al " + it(j.optString("gradUntil")) + ": serve all'ospedale per chiamare altri idonei, per te non cambia niente."));
        if (!j.optString("stayUntil").isEmpty()) block(b, "🔒 Trasferimenti", "Fino al " + it(j.optString("stayUntil")) + " non puoi chiedere il trasferimento (mobilità) verso altri ospedali o enti pubblici: è la regola dei 5 anni per chi entra con un concorso.\nLicenziarti invece puoi sempre, col preavviso.");
        click(block(b, "📑 Contratto  ›", j.optString("ccnl") + "\nOK per le notizie solo sul tuo contratto e quanto sale il netto."), "contratto");
        JSONArray f = j.optJSONArray("facts");
        for (int i = 0; f != null && i < f.length(); i++) {
            View v = block(b, null, "• " + f.optString(i));
            if (f.optString(i).toLowerCase().contains("tabellare")) click(v, "netto");
        }
        click(block(b, "🧭 Dove posso crescere in ospedale  ›", "Differenziali, incarichi, passaggio ad assistente, ruoli che chiedono la laurea: OK per vederli con requisiti e stipendio."), "carriera");
        return root;
    }

    private void click(View v, String tab) { v.setOnClickListener(x -> a.open(new SalaryScreen(a, tab))); }

    private View block(LinearLayout b, String title, String text) {
        LinearLayout p = Ui.panel(a);
        Ui.focusable(p, 14, Ui.SURFACE);
        if (title != null) p.addView(Ui.bold(a, title, 24, 0xFF4FD1C5));
        p.addView(Ui.text(a, text, 21, Ui.TEXT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(10));
        b.addView(p, lp);
        if (first == null) first = p;
        return p;
    }

    private static String it(String d) { return d != null && d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : ""; }

    @Override public View firstFocus() { return first; }
    @Override public void refresh() { }
}
