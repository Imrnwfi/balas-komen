package my.balaskomen;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Data petak dan jawapan. Tiada kod Android di sini supaya boleh diuji di komputer. */
final class Replies {
    static final int MAX_CHARS = 500000;
    private static final String[] PLAIN = {"#FF9466", "#F2C6A8", "#8C4A33", "#59301F"};

    static final class Tile {
        String id, name, icon;
        int color;
        final List<String> texts = new ArrayList<String>();
    }

    final List<Tile> tiles = new ArrayList<Tile>();
    int count;

    static Replies parse(String json) throws JSONException {
        if (json == null || json.length() > MAX_CHARS) throw new JSONException("Data kosong atau terlalu besar");
        JSONObject o = new JSONObject(json);
        Replies r = new Replies();
        // Data versi 1 menyimpan kategori; setiap kategori menjadi petak.
        boolean old = !o.has("tiles");
        JSONArray a = o.getJSONArray(old ? "cats" : "tiles");
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            r.add(x.getString("id"), x.getString("name"), x.optString("color", ""), x.optString("icon", ""));
        }
        a = o.getJSONArray("replies");
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            String text = x.getString("text");
            Tile t = r.find(x.optString(old ? "cat" : "tile", ""));
            if (t == null) t = r.find("lain");
            if (t == null) t = r.add("lain", "Lain-lain", PLAIN[3], "");
            t.texts.add(text);
            r.count++;
        }
        return r;
    }

    private Tile add(String id, String name, String color, String icon) {
        Tile t = new Tile();
        t.id = id;
        t.name = name;
        t.icon = icon;
        String c = color.matches("#[0-9A-Fa-f]{6}") ? color : PLAIN[tiles.size() % 4];
        t.color = 0xFF000000 | Integer.parseInt(c.substring(1), 16);
        tiles.add(t);
        return t;
    }

    Tile find(String id) {
        for (Tile t : tiles) if (t.id.equals(id)) return t;
        return null;
    }

    /** Warna tulisan yang jelas di atas warna petak. Sama seperti onColor dalam app.js. */
    static int textOn(int c) {
        double l = 0.2126 * lin(c >> 16 & 255) + 0.7152 * lin(c >> 8 & 255) + 0.0722 * lin(c & 255);
        return l > 0.24 ? 0xFF241009 : 0xFFFFFFFF;
    }

    private static double lin(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    /** Tambah jarak jika kursor betul-betul selepas perkataan, contohnya "@nama". */
    static String withGap(CharSequence before, String text) {
        boolean gap = before != null && before.length() > 0
                && !Character.isWhitespace(before.charAt(before.length() - 1));
        return gap ? " " + text : text;
    }
}
