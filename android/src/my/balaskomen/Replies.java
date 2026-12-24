package my.balaskomen;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Data jawapan. Tiada kod Android di sini supaya boleh diuji di komputer. */
final class Replies {
    static final int MAX_CHARS = 500000;

    static final class App { String id, name; List<String> pkgs = new ArrayList<String>(); }
    static final class Cat { String id, name; }
    static final class Reply { String text, cat; List<String> apps = new ArrayList<String>(); }

    final List<App> apps = new ArrayList<App>();
    final List<Cat> cats = new ArrayList<Cat>();
    final List<Reply> replies = new ArrayList<Reply>();

    static Replies parse(String json) throws JSONException {
        if (json == null || json.length() > MAX_CHARS) throw new JSONException("Data kosong atau terlalu besar");
        JSONObject o = new JSONObject(json);
        Replies r = new Replies();
        JSONArray a = o.getJSONArray("apps");
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            App p = new App();
            p.id = x.getString("id");
            p.name = x.getString("name");
            p.pkgs = strings(x.optJSONArray("pkgs"));
            r.apps.add(p);
        }
        a = o.getJSONArray("cats");
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            Cat c = new Cat();
            c.id = x.getString("id");
            c.name = x.getString("name");
            r.cats.add(c);
        }
        a = o.getJSONArray("replies");
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            Reply p = new Reply();
            p.text = x.getString("text");
            p.cat = x.optString("cat", "");
            p.apps = strings(x.optJSONArray("apps"));
            r.replies.add(p);
        }
        return r;
    }

    private static List<String> strings(JSONArray a) throws JSONException {
        List<String> out = new ArrayList<String>();
        if (a != null) for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        return out;
    }

    /** Id app dalam senarai bagi app yang sedang dibuka, atau "" jika tidak dikenali. */
    String appFor(String pkg) {
        for (App a : apps) if (a.pkgs.contains(pkg)) return a.id;
        return "";
    }

    /** "" bermaksud semua. Jawapan tanpa senarai app muncul di setiap app. */
    List<Reply> filter(String app, String cat) {
        List<Reply> out = new ArrayList<Reply>();
        for (Reply r : replies) {
            boolean okApp = app.isEmpty() || r.apps.isEmpty() || r.apps.contains(app);
            if (okApp && (cat.isEmpty() || cat.equals(r.cat))) out.add(r);
        }
        return out;
    }

    /** Tambah jarak jika kursor betul-betul selepas perkataan, contohnya "@nama". */
    static String withGap(CharSequence before, String text) {
        boolean gap = before != null && before.length() > 0
                && !Character.isWhitespace(before.charAt(before.length() - 1));
        return gap ? " " + text : text;
    }
}
