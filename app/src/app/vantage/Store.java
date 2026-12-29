package app.vantage;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Everything the app remembers: what's set, favourites, options, and the files already on the phone. */
final class Store {
    static final String HOME = "home", LOCK = "lock", DAILY = "daily", THEME = "theme", STRIP = "strip", SLIDE = "slide", ERROR = "error";
    static final int LOOP = 1, ONCE = 2;
    static SharedPreferences of(Context c) { return c.getSharedPreferences("vantage", Context.MODE_PRIVATE); }

    static File dir(Context c) { File d = new File(c.getFilesDir(), "videos"); d.mkdirs(); return d; }
    /** The finished file for a wallpaper, or null if it isn't on the phone. */
    static File file(Context c, String id) { if (id == null || id.isEmpty()) return null; File d = dir(c); for (String x : new String[]{".mp4", ".webm"}) { File f = new File(d, id + x); if (f.exists()) return f; } return null; }
    static List<String> have(Context c) {
        File[] fs = dir(c).listFiles(); ArrayList<String> l = new ArrayList<String>(); if (fs == null) return l;
        Arrays.sort(fs, new java.util.Comparator<File>() { @Override public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); } });
        for (File f : fs) { String n = f.getName(); int i = n.lastIndexOf('.'); if (n.endsWith(".mp4") || n.endsWith(".webm")) l.add(n.substring(0, i)); } return l;
    }
    static long used(Context c) { long z = 0; File[] fs = dir(c).listFiles(); if (fs != null) for (File f : fs) z += f.length(); return z; }

    // ---- favourites, newest first
    static List<String> favs(SharedPreferences p) { String s = p.getString("favs", ""); return s.isEmpty() ? new ArrayList<String>() : new ArrayList<String>(Arrays.asList(s.split("\n"))); }
    static boolean fav(SharedPreferences p, String id) { return ("\n" + p.getString("favs", "") + "\n").contains("\n" + id + "\n"); }
    static boolean flip(SharedPreferences p, String id) { List<String> l = favs(p); boolean on = !l.remove(id); if (on) l.add(0, id); StringBuilder b = new StringBuilder(); for (String s : l) b.append(b.length() > 0 ? "\n" : "").append(s); p.edit().putString("favs", b.toString()).apply(); return on; }

    // ---- options for one wallpaper
    static float speed(SharedPreferences p, String id) { return p.getFloat("speed_" + id, 1f); }
    static float dim(SharedPreferences p, String id) { return p.getFloat("dim_" + id, 0f); }
    static float place(SharedPreferences p, String id, float usual) { return p.getFloat("place_" + id, usual); }
    /** Loop or play once. Short clips that end somewhere else than they began play once unless told otherwise. */
    static int play(SharedPreferences p, String id, int loop) { return p.getInt("play_" + id, loop == Item.ONCE ? ONCE : LOOP); }
    static void forget(SharedPreferences p, String id) { p.edit().remove("speed_" + id).remove("dim_" + id).remove("place_" + id).remove("play_" + id).remove("end_" + id).apply(); }

    // ---- a new favourite each day
    private static long today() { long t = System.currentTimeMillis(); return Math.floorDiv(t + java.util.TimeZone.getDefault().getOffset(t) - 4*3600000L, 86400000L); }   // the day turns at 4 AM
    /** Moves on to the next downloaded favourite when the day has changed. Returns true if it did. */
    static boolean turn(Context c, SharedPreferences p) {
        if (!p.getBoolean(DAILY, false)) return false; long d = today(); if (p.getLong("day", 0) == d) return false; ArrayList<String> l = new ArrayList<String>(); for (String s : favs(p)) if (file(c, s) != null) l.add(s);
        SharedPreferences.Editor e = p.edit().putLong("day", d); if (l.size() < 2 || p.getLong("day", 0) == 0) { e.apply(); return false; }
        int i = l.indexOf(p.getString(HOME, "")); String next = l.get((i + 1) % l.size()); e.putString(HOME, next); if (p.getString(LOCK, "").equals(p.getString(HOME, ""))) e.putString(LOCK, next); e.apply(); return true;
    }
    static void startDaily(SharedPreferences p, boolean on) { p.edit().putBoolean(DAILY, on).putLong("day", on ? today() : 0).apply(); }
    private Store() {}
}
