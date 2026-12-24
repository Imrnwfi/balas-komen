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
        eq(4, d.tiles.size());
        eq(14, d.count);
        eq(0xFFFF9466, d.tiles.get(0).color);
        Replies v1 = Replies.parse("{\"apps\":[],\"cats\":[{\"id\":\"x\",\"name\":\"X\"}],\"replies\":["
                + "{\"text\":\"a\",\"cat\":\"x\"},{\"text\":\"b\",\"cat\":\"\"}]}");
        eq(2, v1.tiles.size());
        eq("a", v1.find("x").texts.get(0));
        eq("b", v1.find("lain").texts.get(0));
        eq(0xFFFFFFFF, Replies.textOn(0xFF000000));
        eq(0xFFFFFFFF, Replies.textOn(0xFFFF0000));
        eq(0xFF241009, Replies.textOn(0xFFFFCC00));
        eq(" hai", Replies.withGap("i", "hai"));
        eq("hai", Replies.withGap(" ", "hai"));
        eq("hai", Replies.withGap(null, "hai"));
        for (String bad : new String[] {"", "[]", "{}", "{\"tiles\":[],\"replies\":[{}]}"}) {
            boolean ok = false;
            try { Replies.parse(bad); } catch (org.json.JSONException e) { ok = true; }
            eq(true, ok);
        }
        System.out.println("Semua ujian lulus, " + d.count + " jawapan contoh");
    }
}
