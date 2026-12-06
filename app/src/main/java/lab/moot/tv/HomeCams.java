package lab.moot.tv;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Telecamere di casa (Tapo, EZVIZ, altre RTSP). Dati salvati solo cifrati, solo indirizzi della rete locale. */
final class HomeCams {
    private HomeCams() {}

    static final String TAPO = "tapo", EZVIZ = "ezviz", OTHER = "altro";

    static final class Cam {
        String name = "", brand = TAPO, ip = "", user = "", pass = "", path = "";
        int port = 554;

        String url(boolean hd) {
            String p;
            switch (brand) {
                case TAPO: p = hd ? "/stream1" : "/stream2"; break;
                case EZVIZ: p = hd ? "/h264/ch1/main/av_stream" : "/h264/ch1/sub/av_stream"; break;
                default: p = path.startsWith("/") ? path : "/" + path; break;
            }
            String auth = user.isEmpty() ? "" : Uri.encode(user) + ":" + Uri.encode(pass) + "@";
            return "rtsp://" + auth + ip + ":" + port + p;
        }

        JSONObject json() throws Exception {
            return new JSONObject().put("name", name).put("brand", brand).put("ip", ip).put("port", port)
                    .put("user", user).put("pass", pass).put("path", path);
        }

        static Cam from(JSONObject o) {
            Cam c = new Cam();
            c.name = o.optString("name");
            c.brand = o.optString("brand", TAPO);
            c.ip = o.optString("ip");
            c.port = o.optInt("port", 554);
            c.user = o.optString("user");
            c.pass = o.optString("pass");
            c.path = o.optString("path");
            return c;
        }
    }

    static List<Cam> load(Context ctx) {
        List<Cam> out = new ArrayList<>();
        String s = SecureStore.get(ctx, "cams");
        if (s == null) return out;
        try {
            JSONArray a = new JSONArray(s);
            for (int i = 0; i < a.length(); i++) out.add(Cam.from(a.getJSONObject(i)));
        } catch (Exception ignored) { }
        return out;
    }

    static void save(Context ctx, List<Cam> cams) {
        try {
            JSONArray a = new JSONArray();
            for (Cam c : cams) a.put(c.json());
            SecureStore.put(ctx, "cams", a.toString());
        } catch (Exception ignored) { }
    }

    /** Solo indirizzi privati di casa: lo streaming non può mai uscire su internet. */
    static boolean isPrivateIp(String ip) {
        String[] p = ip.trim().split("\\.");
        if (p.length != 4) return false;
        try {
            int a = Integer.parseInt(p[0]), b = Integer.parseInt(p[1]);
            for (String x : p) { int v = Integer.parseInt(x); if (v < 0 || v > 255) return false; }
            return a == 10 || (a == 172 && b >= 16 && b <= 31) || (a == 192 && b == 168);
        } catch (Exception e) {
            return false;
        }
    }
}
