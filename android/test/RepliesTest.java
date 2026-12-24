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
        int[] px = new int[100];
        for (int i = 0; i < 100; i++) px[i] = i < 80 ? 0xFFFFFFFF : i < 99 ? 0xFFD01F2E : 0x00123456;
        eq(0xFFD01F2E, Replies.mainColor(px, 0));
        eq(7, Replies.mainColor(new int[3], 7));
        Replies k = Replies.parse("{\"tiles\":[{\"id\":\"a\",\"name\":\"A\",\"pkg\":\"a.b\",\"own\":true},"
                + "{\"id\":\"b\",\"name\":\"B\",\"pkg\":\"a.b\",\"lock\":true}],\"replies\":[]}");
        eq("a.b", k.tiles.get(0).pkg);
        eq(true, k.tiles.get(0).ownColor);
        eq("", k.tiles.get(1).pkg);
        eq(" hai", Replies.withGap("i", "hai"));
        eq("hai", Replies.withGap(" ", "hai"));
        eq("hai", Replies.withGap(null, "hai"));
        String key = "0123456789abcdef0123456789abcdef";
        eq(key, Replies.validKey(key));
        for (String weak : new String[] {null, "", "abc", key + "Z"}) eq("", Replies.validKey(weak));
        eq(true, Replies.silent(key, key, false));
        eq(false, Replies.silent(key, key, true));
        eq(false, Replies.silent(key, "", false));
        eq(false, Replies.silent("", "", false));
        eq(false, Replies.silent(key, key.replace('0', '1'), false));
        String base = "{\"tiles\":[{\"id\":\"a\",\"name\":\"A\",\"color\":\"%s\"}],\"replies\":[{\"tile\":\"a\",\"text\":\"%s\"}]}";
        String sig = Replies.parse(String.format(base, "#111111", "hai")).signature();
        eq(sig, Replies.parse(String.format(base, "#222222", "hai")).signature());
        eq(false, sig.equals(Replies.parse(String.format(base, "#111111", "helo")).signature()));
        if (a.length > 1) eq(true, Replies.parse(new String(Files.readAllBytes(Paths.get(a[1])), "UTF-8")).count > 0);
        for (String bad : new String[] {"", "[]", "{}", "{\"tiles\":[],\"replies\":[{}]}"}) {
            boolean ok = false;
            try { Replies.parse(bad); } catch (org.json.JSONException e) { ok = true; }
            eq(true, ok);
        }
        System.out.println("Semua ujian lulus, " + d.count + " jawapan contoh");
    }
}
