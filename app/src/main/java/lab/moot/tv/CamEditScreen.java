package lab.moot.tv;

import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Aggiungi / modifica una telecamera di casa. I dati vengono cifrati appena salvati. */
public class CamEditScreen extends Screen {

    private final int index; // -1 = nuova
    private HomeCams.Cam cam;
    private EditText name, ip, user, pass, path, port;
    private TextView brandTapo, brandEzviz, brandOther, help, error;
    private View first;

    public CamEditScreen(MainActivity a, int index) { super(a); this.index = index; }

    @Override
    protected View build() {
        List<HomeCams.Cam> cams = HomeCams.load(a);
        cam = index >= 0 && index < cams.size() ? cams.get(index) : new HomeCams.Cam();

        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(index < 0 ? "Nuova telecamera" : "Modifica telecamera", "I dati restano solo su questa TV, cifrati", 0xFFE74C3C));
        ScrollView sv = new ScrollView(a);
        LinearLayout form = Ui.col(a);
        sv.addView(form);
        main.addView(sv, Ui.weightV(1));

        LinearLayout brands = Ui.row(a);
        brandTapo = Ui.chip(a, "Tapo", v -> setBrand(HomeCams.TAPO));
        brandEzviz = Ui.chip(a, "EZVIZ", v -> setBrand(HomeCams.EZVIZ));
        brandOther = Ui.chip(a, "Altra (RTSP)", v -> setBrand(HomeCams.OTHER));
        brands.addView(brandTapo);
        brands.addView(Ui.space(a, 8, 1));
        brands.addView(brandEzviz);
        brands.addView(Ui.space(a, 8, 1));
        brands.addView(brandOther);
        form.addView(brands);
        first = brandTapo;
        help = Ui.text(a, "", 12, Ui.MUTED);
        help.setPadding(0, dp(8), 0, dp(8));
        form.addView(help);

        LinearLayout r1 = Ui.row(a);
        name = field(r1, "Nome (es. Ingresso)", cam.name, InputType.TYPE_CLASS_TEXT, 1);
        ip = field(r1, "Indirizzo IP (es. 192.168.1.50)", cam.ip, InputType.TYPE_CLASS_TEXT, 1);
        port = field(r1, "Porta", String.valueOf(cam.port), InputType.TYPE_CLASS_NUMBER, 0.4f);
        form.addView(r1);
        LinearLayout r2 = Ui.row(a);
        user = field(r2, "Utente", cam.user, InputType.TYPE_CLASS_TEXT, 1);
        pass = field(r2, "Password / codice di verifica", cam.pass, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 1);
        path = field(r2, "Percorso (solo \"Altra\")", cam.path, InputType.TYPE_CLASS_TEXT, 1);
        form.addView(r2);

        error = Ui.bold(a, "", 13, Ui.ORANGE);
        error.setPadding(0, dp(8), 0, dp(8));
        form.addView(error);

        LinearLayout buttons = Ui.row(a);
        buttons.addView(Ui.chip(a, "Salva", v -> save()));
        buttons.addView(Ui.space(a, 8, 1));
        if (index >= 0) {
            buttons.addView(Ui.chip(a, "Elimina", v -> delete()));
            buttons.addView(Ui.space(a, 8, 1));
        }
        buttons.addView(Ui.chip(a, "Annulla", v -> a.back()));
        form.addView(buttons);
        setBrand(cam.brand);
        return root;
    }

    private EditText field(LinearLayout parent, String hint, String value, int type, float w) {
        LinearLayout c = Ui.col(a);
        c.addView(Ui.text(a, hint, 11, Ui.FAINT));
        EditText e = new EditText(a);
        e.setText(value);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(15);
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        e.setBackground(Ui.roundStroke(Ui.SURFACE, dp(8), dp(1), Ui.LINE));
        c.addView(e, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
        p.setMargins(0, dp(4), dp(10), dp(4));
        parent.addView(c, p);
        return e;
    }

    private void setBrand(String b) {
        cam.brand = b;
        brandTapo.setTextColor(b.equals(HomeCams.TAPO) ? Ui.ACCENT : Ui.TEXT);
        brandEzviz.setTextColor(b.equals(HomeCams.EZVIZ) ? Ui.ACCENT : Ui.TEXT);
        brandOther.setTextColor(b.equals(HomeCams.OTHER) ? Ui.ACCENT : Ui.TEXT);
        switch (b) {
            case HomeCams.TAPO:
                help.setText("Tapo: usa l'Account telecamera creato nell'app Tapo (Impostazioni avanzate → Account telecamera), non il tuo account TP-Link.");
                break;
            case HomeCams.EZVIZ:
                help.setText("EZVIZ: utente admin, password = codice di verifica (6 lettere maiuscole sull'etichetta). Se non si collega, attiva RTSP / LAN nell'app EZVIZ.");
                if (user.getText().length() == 0) user.setText("admin");
                break;
            default:
                help.setText("Altra telecamera RTSP: indica il percorso del flusso, es. /live o /Streaming/Channels/101.");
                break;
        }
        path.setEnabled(b.equals(HomeCams.OTHER));
    }

    private void save() {
        String ipV = ip.getText().toString().trim();
        if (name.getText().toString().trim().isEmpty()) { error.setText("Scrivi un nome per la telecamera"); return; }
        if (!HomeCams.isPrivateIp(ipV)) { error.setText("Serve un indirizzo della rete di casa (192.168.x.x, 10.x.x.x o 172.16-31.x.x)"); return; }
        cam.name = name.getText().toString().trim();
        cam.ip = ipV;
        try { cam.port = Integer.parseInt(port.getText().toString().trim()); } catch (Exception e) { cam.port = 554; }
        cam.user = user.getText().toString().trim();
        cam.pass = pass.getText().toString();
        cam.path = path.getText().toString().trim();
        List<HomeCams.Cam> cams = HomeCams.load(a);
        if (index >= 0 && index < cams.size()) cams.set(index, cam);
        else {
            if (cams.size() >= 4) { error.setText("Massimo 4 telecamere"); return; }
            cams.add(cam);
        }
        HomeCams.save(a, cams);
        a.toast("Telecamera salvata (cifrata)");
        a.back();
    }

    private void delete() {
        List<HomeCams.Cam> cams = HomeCams.load(a);
        if (index >= 0 && index < cams.size()) cams.remove(index);
        HomeCams.save(a, cams);
        a.toast("Telecamera eliminata");
        a.back();
    }

    @Override public View firstFocus() { return first; }
}
