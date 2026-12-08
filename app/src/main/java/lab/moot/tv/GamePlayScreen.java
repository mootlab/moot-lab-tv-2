package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** Partita: il gioco a sinistra, a destra chi gioca, punteggio, il suo record e la classifica. */
public class GamePlayScreen extends Screen {

    private final String id, title, player;
    private Arcade game;
    private TextView scoreTv, bestTv, msg;
    private LinearLayout side;
    private JSONObject data;
    private int best;

    public GamePlayScreen(MainActivity a, String id, String title, String player) {
        super(a);
        this.id = id; this.title = title; this.player = player;
    }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        root.addView(cols);
        game = Arcade.create(a, id);
        game.setBackground(Ui.round(0xFF0B0F16, dp(12)));
        cols.addView(game, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2.6f));
        cols.addView(Ui.space(a, 12, 1));
        LinearLayout right = Ui.panel(a);
        cols.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        right.addView(Ui.bold(a, title, 20, Ui.TEXT));
        right.addView(Ui.bold(a, "👤 " + player, 14, GamesScreen.GAME));
        scoreTv = Ui.light(a, "0", 44, Ui.TEXT);
        right.addView(scoreTv);
        bestTv = Ui.text(a, "Il tuo record: –", 12, Ui.MUTED);
        right.addView(bestTv);
        msg = Ui.bold(a, "", 13, 0xFFF5C542);
        msg.setPadding(0, dp(6), 0, dp(4));
        right.addView(msg);
        String help = "";
        for (String[] g : Arcade.GAMES) if (g[0].equals(id)) help = g[2];
        right.addView(Ui.text(a, help + "\nIndietro per uscire", 10, Ui.FAINT));
        side = Ui.col(a);
        right.addView(side, Ui.weightV(1));
        game.setListener(new Arcade.Listener() {
            @Override public void score(int s) {
                scoreTv.setText(String.valueOf(s));
                scoreTv.setTextColor(best > 0 && s > best ? 0xFFF5C542 : Ui.TEXT);
            }
            @Override public void over(int s) { save(s); }
        });
        load();
        return root;
    }

    @Override public View firstFocus() { return game; }

    private void load() {
        Backend.api("/api/games", 0, (o, s) -> { if (o != null) { data = o; render(); } });
    }

    private void save(int s) {
        if (s <= 0) { msg.setText("Nessun punto questa volta: riprova!"); return; }
        msg.setText("Salvo il punteggio…");
        JSONObject b = new JSONObject();
        try { b.put("game", id); b.put("player", player); b.put("score", s); } catch (Exception ignored) { }
        boolean record = s > best;
        Backend.post("/api/games", b, (o, t) -> {
            if (o == null || !o.optBoolean("ok")) { msg.setText("Punteggio non salvato (niente internet?)"); return; }
            data = o;
            int rank = o.optInt("rank");
            msg.setText((record ? "🎉 Nuovo record personale! " : "") + (rank > 0 && rank <= 10 ? "Sei " + rank + "° in classifica" : "Salvato"));
            render();
        });
    }

    private void render() {
        JSONObject topAll = data != null ? data.optJSONObject("top") : null;
        JSONArray top = topAll != null ? topAll.optJSONArray(id) : null;
        best = 0;
        for (int i = 0; top != null && i < top.length(); i++) if (top.optJSONObject(i).optString("p").equals(player)) { best = top.optJSONObject(i).optInt("s"); break; }
        bestTv.setText("Il tuo record: " + (best > 0 ? best : "–"));
        side.removeAllViews();
        side.addView(SportViews.section(a, "🏆 Classifica"));
        if (top == null || top.length() == 0) side.addView(Ui.text(a, "Ancora nessun punteggio", 11, Ui.FAINT));
        for (int i = 0; top != null && i < Math.min(8, top.length()); i++) side.addView(GamesScreen.row(a, i + 1, top.optJSONObject(i), player));
    }

    @Override
    public void onHide() {
        super.onHide();
        if (game != null && !game.over) game.paused = true;
    }
}
