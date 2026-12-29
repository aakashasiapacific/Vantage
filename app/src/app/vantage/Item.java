package app.vantage;

import org.json.JSONObject;

/** One wallpaper in the catalogue, or one clip the person added. */
final class Item {
    static final int CLEAN = 0, FADE = 1, ONCE = 2;                  // how it behaves at its end
    String id = "", title = "", brand = "", phone = "", group = "", url = "", big = "", preview = "", date = "", credit = "", licence = "", page = "", colour = "", moods = "", codec = "";
    /** Where this video sits inside a zip at the source, and how many bytes it takes there. */ long zipAt, zipLen; boolean packed;
    long size, bigSize; int w, h, loop, previewSize; float secs, fps, from, most, place = .5f; final int[] tones = {0xFF26262B, 0xFF1B1B1F, 0xFF111114}; private String hay;

    static Item of(JSONObject o) {
        Item i = new Item(); i.id = o.optString("id"); i.title = o.optString("t"); i.brand = o.optString("b"); i.phone = o.optString("p"); i.group = o.optString("g"); i.url = o.optString("u"); i.big = o.optString("u4"); i.preview = o.optString("v"); if (i.preview.isEmpty() && "Open".equals(i.group)) i.preview = Catalog.HOME.replace("catalog.json", "p/" + i.id + ".webp"); i.date = o.optString("d");
        i.credit = o.optString("by"); i.licence = o.optString("lic"); i.page = o.optString("pg"); i.colour = o.optString("k"); i.moods = o.optString("m"); i.codec = o.optString("x"); i.size = o.optLong("z"); i.bigSize = o.optLong("z4"); i.previewSize = o.optInt("vz"); org.json.JSONArray zp = o.optJSONArray("zp"); if (zp != null) { i.zipAt = zp.optLong(0); i.zipLen = zp.optLong(1); i.packed = zp.optInt(2) != 0; }
        i.w = o.optInt("w"); i.h = o.optInt("h"); i.secs = (float)o.optDouble("s", 0); i.fps = (float)o.optDouble("f", 30); i.loop = o.optInt("l", FADE); i.from = (float)o.optDouble("a", 0); i.place = (float)o.optDouble("o", .5); i.most = (float)o.optDouble("n", 0); tones(i, o.optString("c")); return i;
    }
    static void tones(Item i, String c) { if (c.length() < 20) return; try { for (int n = 0; n < 3; n++) i.tones[n] = 0xFF000000 | Integer.parseInt(c.substring(n*7, n*7+6), 16); } catch (NumberFormatException e) { /* keeps the neutral card */ } }
    /** Is there a picture to fetch, either as one or as a frame of the video itself? */
    boolean pictured() { return preview.startsWith("https://") || framed(); }
    /** No picture is offered at the source, so one frame of the video is read there instead. */
    boolean framed() { return "frame".equals(preview); }
    boolean own() { return id.startsWith("own-"); }
    boolean site() { return id.startsWith("page-"); }
    /** A stream in pieces, not one file. */
    boolean stream() { return url.contains(".m3u8"); }
    boolean stock() { return "Stock".equals(group); }
    /** Stock first, then Apple TV, then the open videos. */
    int rank() { return stock() ? 0 : "Apple TV".equals(group) ? 1 : "Space".equals(brand) ? 2 : "Night sky".equals(brand) ? 3 : 4; }
    boolean wide() { return w > h; }
    /** Is it long and heavy enough to be worth cutting down before it is downloaded? */
    boolean heavy() { return zipLen == 0 && (scene() || size > 30000000L && secs > 12 && loopSecs(false) < secs*.8f); }
    /** How much of it to take: 6 to 20 seconds, aiming at 25 MB, and never past the end of the scene. */
    int loopSecs(boolean fine) { long z = fine && bigSize > 0 ? bigSize : size; int n = z <= 0 || secs <= 0 ? 20 : Math.round(Math.max(6, Math.min(20, 25e6f*secs/z))); return most > 0 ? Math.min(n, (int)most) : n; }
    /** One scene of a long film, where only the scene is worth having. */
    boolean scene() { return most > 0; }
    /** Is this an upright screen? Then a 1080p film would be cut to a strip 500 px wide, so the 4K one comes first. */
    static boolean tall = true;
    boolean fine() { return tall && bigSize > 0 && sharp(); }
    private static Boolean sharp;
    /** Can this phone play Apple's 4K videos? They are 10-bit HEVC. */
    static boolean sharp() {
        if (sharp == null) try { android.media.MediaFormat f = android.media.MediaFormat.createVideoFormat("video/hevc", 3840, 2160); f.setInteger(android.media.MediaFormat.KEY_PROFILE, android.media.MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10); sharp = new android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).findDecoderForFormat(f) != null; } catch (RuntimeException e) { sharp = false; }
        return sharp;
    }
    long loopSize(boolean fine) { long z = fine && bigSize > 0 ? bigSize : size; return secs <= 0 ? z : (long)(z*Math.min(1, loopSecs(fine)/secs)); }
    /** Where the short loop starts: the best part if the list names one, else past the opening. */
    float loopFrom(float len) { return Math.max(0, Math.min(secs - len - .5f, from > 0 ? from : secs > 120 ? 12 : Math.min(6, secs*.1f))); }
    /** Phone name for stock, place or subject for the rest. */
    String under() { return phone.isEmpty() ? group : phone; }
    boolean has(String mood) { return (" " + moods + " ").contains(" " + mood + " "); }
    boolean matches(String[] words) { if (hay == null) hay = (title + " " + brand + " " + phone + " " + group + " " + colour + " " + moods + " " + credit).toLowerCase(java.util.Locale.ROOT); for (String s : words) if (!hay.contains(s)) return false; return true; }
    static String bytes(long z) { return z <= 0 ? "" : z < 1000000 ? Math.max(1, Math.round(z/1000f)) + " KB" : z < 10000000 ? String.format(java.util.Locale.ROOT, "%.1f MB", z/1e6) : z < 1000000000 ? Math.round(z/1e6) + " MB" : String.format(java.util.Locale.ROOT, "%.1f GB", z/1e9); }
}
