package my.balaskomen;

import java.nio.file.Files;
import java.nio.file.Paths;

public class RepliesTest {
    static void eq(Object want, Object got) {
        if (!want.equals(got)) throw new AssertionError("jangka " + want + ", dapat " + got);
    }

    public static void main(String[] a) throws Exception {
        String s = new String(Files.readAllBytes(Paths.get(a[0])), "UTF-8");
        Replies d = Replies.parse(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1));
        eq("tiktok", d.appFor("com.ss.android.ugc.trill"));
        eq("youtube", d.appFor("com.google.android.youtube"));
        eq("", d.appFor("com.contoh.lain"));
        eq(d.replies.size(), d.filter("", "").size());
        Replies t = Replies.parse("{\"apps\":[],\"cats\":[],\"replies\":["
                + "{\"text\":\"a\",\"cat\":\"x\",\"apps\":[]},{\"text\":\"b\",\"cat\":\"x\",\"apps\":[\"youtube\"]}]}");
        eq(1, t.filter("tiktok", "x").size());
        eq(2, t.filter("youtube", "x").size());
        eq(0, t.filter("youtube", "y").size());
        eq(" hai", Replies.withGap("i", "hai"));
        eq("hai", Replies.withGap(" ", "hai"));
        eq("hai", Replies.withGap(null, "hai"));
        for (String bad : new String[] {"", "[]", "{}", "{\"apps\":[],\"cats\":[],\"replies\":[{}]}"}) {
            boolean ok = false;
            try { Replies.parse(bad); } catch (org.json.JSONException e) { ok = true; }
            eq(true, ok);
        }
        System.out.println("Semua ujian lulus, " + d.replies.size() + " jawapan contoh");
    }
}
