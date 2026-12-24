package my.balaskomen;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Simpan dan baca data jawapan dalam storan peribadi app. */
final class Store {
    static String raw(Context c) {
        String s = c.getSharedPreferences("data", 0).getString("json", null);
        return s != null ? s : defaults(c);
    }

    static void save(Context c, String json) {
        c.getSharedPreferences("data", 0).edit().putString("json", json).apply();
    }

    static Replies load(Context c) {
        try {
            return Replies.parse(raw(c));
        } catch (Exception e) {
            return new Replies();
        }
    }

    /** default.js ialah fail yang sama digunakan oleh web. */
    private static String defaults(Context c) {
        try {
            InputStream in = c.getAssets().open("default.js");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            in.close();
            String s = out.toString("UTF-8");
            return s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1);
        } catch (IOException e) {
            return "{\"apps\":[],\"cats\":[],\"replies\":[]}";
        }
    }
}
