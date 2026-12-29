package app.vantage;

import org.json.JSONObject;

/** One wallpaper in the catalogue, or one clip the person added. */
final class Item {
    static final int CLEAN = 0, FADE = 1, ONCE = 2;                  // how it behaves at its end
    String id = "", title = "", brand = "", phone = "", group = "", url = "", big = "", preview = "", date = "", credit = "", licence = "", page = "", colour = "", moods = "", codec = "";
    long size, bigSize; int w, h, loop, previewSize; float secs, fps; final int[] tones = {0xFF26262B, 0xFF1B1B1F, 0xFF111114}; private String hay;

    static Item of(JSONObject o) {
        Item i = new Item(); i.id = o.optString("id"); i.title = o.optString("t"); i.brand = o.optString("b"); i.phone = o.optString("p"); i.group = o.optString("g"); i.url = o.optString("u"); i.big = o.optString("u4"); i.preview = o.optString("v"); i.date = o.optString("d");
        i.credit = o.optString("by"); i.licence = o.optString("lic"); i.page = o.optString("pg"); i.colour = o.optString("k"); i.moods = o.optString("m"); i.codec = o.optString("x"); i.size = o.optLong("z"); i.bigSize = o.optLong("z4"); i.previewSize = o.optInt("vz");
        i.w = o.optInt("w"); i.h = o.optInt("h"); i.secs = (float)o.optDouble("s", 0); i.fps = (float)o.optDouble("f", 30); i.loop = o.optInt("l", FADE); tones(i, o.optString("c")); return i;
    }
    static void tones(Item i, String c) { if (c.length() < 20) return; try { for (int n = 0; n < 3; n++) i.tones[n] = 0xFF000000 | Integer.parseInt(c.substring(n*7, n*7+6), 16); } catch (NumberFormatException e) { /* keeps the neutral card */ } }
    boolean own() { return id.startsWith("own-"); }
    boolean site() { return id.startsWith("page-"); }
    boolean stock() { return "Stock".equals(group); }
    boolean wide() { return w > h; }
    /** Is it long and heavy enough to be worth cutting down before it is downloaded? */
    boolean heavy() { return secs > 32 && size > 24L<<20; }
    long loopSize(float len, boolean fine) { long z = fine && bigSize > 0 ? bigSize : size; return secs <= 0 ? z : (long)(z*Math.min(1, len/secs)); }
    /** Phone name for stock, place or subject for the rest. */
    String under() { return phone.isEmpty() ? group : phone; }
    boolean has(String mood) { return (" " + moods + " ").contains(" " + mood + " "); }
    boolean matches(String[] words) { if (hay == null) hay = (title + " " + brand + " " + phone + " " + group + " " + colour + " " + moods + " " + credit).toLowerCase(java.util.Locale.ROOT); for (String s : words) if (!hay.contains(s)) return false; return true; }
    static String bytes(long z) { return z <= 0 ? "" : z < 1000000 ? Math.max(1, Math.round(z/1000f)) + " KB" : z < 10000000 ? String.format(java.util.Locale.ROOT, "%.1f MB", z/1e6) : z < 1000000000 ? Math.round(z/1e6) + " MB" : String.format(java.util.Locale.ROOT, "%.1f GB", z/1e9); }
}
