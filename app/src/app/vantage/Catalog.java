package app.vantage;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The list of wallpapers. It ships inside the app and is replaced by a newer copy from the project's page when there is one. */
final class Catalog {
    static final String HOME = "https://raw.githubusercontent.com/aakashasiapacific/Vantage/main/catalog/catalog.json";
    static final String[] COLOURS = {"red", "orange", "gold", "green", "teal", "blue", "purple", "pink", "black", "grey", "white"};
    static final int[] SWATCH = {0xFFE5484D, 0xFFF2813A, 0xFFE8B93C, 0xFF4CAF68, 0xFF2FB5AC, 0xFF3D7DF2, 0xFF8B63E6, 0xFFEB7BB3, 0xFF000000, 0xFF8A8A92, 0xFFF4F4F6};
    static final String[] MOODS = {"Dark", "Bright", "Calm", "Lively", "Nature", "Space", "Ocean", "City", "Abstract"};
    /** A page of wallpapers that can't be downloaded from here, or an app with an engine of its own. */
    static final class Link { String title = "", by = "", note = "", works = "", url = "", label = "", more = "", see = "", date = "", tip = ""; int count; }

    final List<Item> all = new ArrayList<Item>(); final Map<String, Item> byId = new HashMap<String, Item>(); final List<Link> sets = new ArrayList<Link>(), engines = new ArrayList<Link>(); String updated = "";
    private static Catalog now;

    static synchronized Catalog get(Context c) { if (now == null) now = load(c.getApplicationContext()); return now; }
    static synchronized Catalog peek() { return now; }
    private static Catalog load(Context c) {
        Catalog in = new Catalog(), got = null; try { in = parse(read(c.getAssets().open("catalog.json"))); } catch (Exception e) { android.util.Log.e("vantage", "catalog", e); }
        File f = new File(c.getFilesDir(), "catalog.json"); if (f.exists()) try { got = parse(read(new FileInputStream(f))); } catch (Exception e) { f.delete(); }
        Catalog r = got != null && got.updated.compareTo(in.updated) > 0 && !got.all.isEmpty() ? got : in; r.own(c); return r;
    }
    static byte[] read(InputStream in) throws IOException { try { ByteArrayOutputStream o = new ByteArrayOutputStream(1<<18); byte[] b = new byte[1<<15]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); return o.toByteArray(); } finally { Net.shut(in); } }
    static Catalog parse(byte[] b) throws JSONException {
        JSONObject o = new JSONObject(new String(b, java.nio.charset.StandardCharsets.UTF_8)); if (o.optInt("v") != 1) throw new JSONException("a newer kind of list"); Catalog c = new Catalog(); c.updated = o.optString("updated"); JSONArray a = o.getJSONArray("items");
        for (int i = 0; i < a.length(); i++) { Item x = Item.of(a.getJSONObject(i)); if (!x.id.isEmpty() && x.url.startsWith("https://") && !c.byId.containsKey(x.id)) { c.all.add(x); c.byId.put(x.id, x); } }
        JSONArray m = o.optJSONArray("new");      // the ones that need version 0.3 or later, each with its place among the others
        for (int i = 0; m != null && i < m.length(); i++) { Item x = Item.of(m.getJSONObject(i)); if (!x.id.isEmpty() && x.url.startsWith("https://") && !c.byId.containsKey(x.id)) { c.all.add(Math.min(c.all.size(), m.getJSONObject(i).optInt("i")), x); c.byId.put(x.id, x); } }
        links(o.optJSONArray("sets"), c.sets); links(o.optJSONArray("engines"), c.engines); return c;
    }
    private static void links(JSONArray a, List<Link> l) { for (int i = 0; a != null && i < a.length(); i++) { JSONObject o = a.optJSONObject(i); Link x = new Link(); x.title = o.optString("t"); x.by = o.optString("b"); x.note = o.optString("n"); x.tip = o.optString("h"); x.works = o.optString("w"); x.url = o.optString("u"); x.more = o.optString("u2"); x.label = o.optString("ul", "Open its page"); x.see = o.optString("s"); x.date = o.optString("d"); x.count = o.optInt("c"); if (x.url.startsWith("https://")) l.add(x); } }

    /** Clips the person added or saved from a page. They live beside the list, not in it. */
    void own(Context c) {
        SharedPreferences p = Store.of(c); for (String id : Store.have(c)) if (!byId.containsKey(id) && (id.startsWith("own-") || id.startsWith("page-"))) { Item i = new Item(); i.id = id; i.title = p.getString("name_" + id, "My video"); i.group = "Yours"; i.phone = p.getString("from_" + id, ""); i.loop = p.getInt("end_" + id, Item.FADE); File f = Store.file(c, id); i.size = f == null ? 0 : f.length(); i.w = p.getInt("w_" + id, 9); i.h = p.getInt("h_" + id, 16); byId.put(id, i); }
    }
    Item item(Context c, String id) { Item i = byId.get(id); if (i == null && id != null && (id.startsWith("own-") || id.startsWith("page-"))) { own(c); i = byId.get(id); } return i; }

    /** Looks for a newer list. Returns how many wallpapers it adds, 0 if there's nothing new, or -1 if it couldn't be reached. */
    static int refresh(Context c, boolean force) {
        SharedPreferences p = Store.of(c); long t = System.currentTimeMillis(); if (!force && t - p.getLong("looked", 0) < 24*3600000L) return 0;
        try {
            byte[] b = Net.get(HOME, 8<<20); Catalog n = parse(b), old = get(c); p.edit().putLong("looked", t).apply(); if (n.updated.compareTo(old.updated) <= 0 || n.all.size() < old.all.size()/2) return 0;
            int add = 0; for (Item i : n.all) if (!old.byId.containsKey(i.id)) add++; File f = new File(c.getFilesDir(), "catalog.json"), tmp = new File(c.getFilesDir(), "catalog.tmp"); FileOutputStream o = new FileOutputStream(tmp); try { o.write(b); } finally { Net.shut(o); } if (!tmp.renameTo(f)) return -1;
            synchronized (Catalog.class) { n.own(c); now = n; } return add;
        } catch (Exception e) { return -1; }
    }

    // ---- choosing
    static final class Pick { String brand = "", phone = "", colour = "", mood = "", words = ""; boolean fresh; boolean none() { return brand.isEmpty() && phone.isEmpty() && colour.isEmpty() && mood.isEmpty() && words.trim().isEmpty() && !fresh; } }
    List<Item> find(Pick k) {
        ArrayList<Item> l = new ArrayList<Item>(); String t = k.words.trim().toLowerCase(java.util.Locale.ROOT); String[] w = t.isEmpty() ? new String[0] : t.split("\\s+");
        for (Item i : all) if ((k.brand.isEmpty() || k.brand.equals(i.brand)) && (k.phone.isEmpty() || k.phone.equals(i.phone)) && (k.colour.isEmpty() || k.colour.equals(i.colour)) && (k.mood.isEmpty() || i.has(k.mood)) && i.matches(w)) l.add(i);
        if (k.fresh) l = new ArrayList<Item>(newest(l, 120)); return l;
    }
    /** The newest, with stock ones and the rest taking turns so that neither fills the list. */
    static List<Item> newest(List<Item> from, int n) {
        ArrayList<Item> s = new ArrayList<Item>(), o = new ArrayList<Item>(), l = new ArrayList<Item>(); for (Item i : from) (i.stock() ? s : o).add(i); Comparator<Item> c = new Comparator<Item>() { @Override public int compare(Item a, Item b) { return b.date.compareTo(a.date); } }; Collections.sort(s, c); Collections.sort(o, c);
        for (int i = 0; l.size() < n && (i < s.size() || i < o.size()); i++) { if (i < s.size()) l.add(s.get(i)); if (i < o.size() && l.size() < n) l.add(o.get(i)); } return l;
    }
    List<Item> of(String brand) { ArrayList<Item> l = new ArrayList<Item>(); for (Item i : all) if (i.brand.equals(brand)) l.add(i); return l; }
    /** Names with how many wallpapers each has: phone makers first, most first. field: b brand, p phone or kind. Without a brand, only phones are named. */
    Map<String, Integer> count(char field, Pick k) {
        final HashMap<String, Integer> m = new HashMap<String, Integer>(), rk = new HashMap<String, Integer>(); Pick q = new Pick(); q.words = k.words; q.colour = k.colour; q.mood = k.mood; if (field == 'p') q.brand = k.brand;
        for (Item i : find(q)) { String s = field == 'b' ? i.brand : i.phone; if (s.isEmpty() || field == 'p' && k.brand.isEmpty() && !i.stock()) continue; rk.put(s, i.rank()); Integer n = m.get(s); m.put(s, n == null ? 1 : n + 1); } ArrayList<String> l = new ArrayList<String>(m.keySet());
        Collections.sort(l, new Comparator<String>() { @Override public int compare(String a, String b) { int d = rk.get(a) - rk.get(b); if (d == 0) d = m.get(b) - m.get(a); return d != 0 ? d : a.compareToIgnoreCase(b); } }); LinkedHashMap<String, Integer> r = new LinkedHashMap<String, Integer>(); for (String s : l) r.put(s, m.get(s)); return r;
    }
}
