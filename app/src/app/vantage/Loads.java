package app.vantage;

import android.content.Context;
import android.content.Intent;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Downloads, one at a time. A broken connection carries on from where it stopped, also after the app was closed. */
final class Loads {
    static final int WAIT = 0, RUN = 1, FAIL = 2, DONE = 3;
    static final class Load { Item item; String url; boolean cut; volatile int state; volatile long done, total; volatile String why = ""; volatile boolean stop; String cookie, agent, from; float part() { return total <= 0 ? 0 : Math.min(1, done/(float)total); } }
    interface On { void load(Load l); }
    private static final Map<String, Load> live = new LinkedHashMap<String, Load>(); private static final List<On> ons = new ArrayList<On>(); private static final Handler ui = new Handler(Looper.getMainLooper()); private static Thread worker;

    static void on(On o) { ons.add(o); } static void off(On o) { ons.remove(o); }
    static Load of(String id) { synchronized (live) { return live.get(id); } }
    static int count() { int n = 0; synchronized (live) { for (Load l : live.values()) if (l.state <= RUN) n++; } return n; }
    /** Is part of this one already here from an earlier try? */
    static long begun(Context c, String id) { return new File(Store.dir(c), id + ".part").length(); }
    static void start(Context c, Item i, String url, boolean cut) { cut |= i.stream(); Load l = new Load(); l.item = i; l.url = url; l.cut = cut; l.total = cut ? i.loopSize(url.equals(i.big)) : url.equals(i.big) ? i.bigSize : i.size; start(c, l); }
    static void start(final Context any, Load l) {
        final Context c = any.getApplicationContext(); synchronized (live) { Load x = live.get(l.item.id); if (x != null && x.state <= RUN) return; l.done = l.cut ? 0 : begun(c, l.item.id); live.put(l.item.id, l); if (worker == null || !worker.isAlive()) { worker = new Thread("vantage-load") { @Override public void run() { work(c); } }; worker.start(); } live.notifyAll(); }
        tell(l); try { Intent s = new Intent(c, LoadService.class); if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s); else c.startService(s); } catch (RuntimeException e) { /* not in front: carries on without the notice */ }
    }
    static void stop(Context c, String id, boolean forget) { Load l = of(id); if (l != null) { l.stop = true; synchronized (live) { live.remove(id); } } if (forget) { new File(Store.dir(c), id + ".part").delete(); new File(Store.dir(c), id + ".tag").delete(); } if (l != null) tell(l); }
    private static void tell(final Load l) { ui.post(new Runnable() { @Override public void run() { for (On o : new ArrayList<On>(ons)) o.load(l); } }); }

    private static void work(Context c) {
        while (true) {
            Load l = null; synchronized (live) { for (Load x : live.values()) if (x.state == WAIT && !x.stop) { l = x; break; } if (l == null) { worker = null; LoadService.done(c); return; } l.state = RUN; } tell(l);
            for (int n = 0; ; n++) {
                try { if (l.cut) cut(c, l); else fetch(c, l); if (l.stop) break; l.state = DONE; l.done = l.total; synchronized (live) { live.remove(l.item.id); } finish(c, l); break; }
                catch (Gone e) { l.state = FAIL; l.why = e.getMessage(); break; }
                catch (Exception e) { android.util.Log.w("vantage", "load " + l.item.id, e); if (l.stop) break; if (n >= 4) { l.state = FAIL; l.why = e instanceof java.net.UnknownHostException ? "No internet. Tap to try again." : l.cut ? "Couldn't make the short loop. Try the full video." : "The connection broke. Tap to carry on."; break; } l.why = "Reconnecting"; tell(l); try { Thread.sleep(1500L << n); } catch (InterruptedException x) { break; } l.why = ""; }
            }
            tell(l);
        }
    }
    private static final class Gone extends IOException { Gone(String s) { super(s); } }
    private static HttpURLConnection open(Load l, long from) throws IOException {
        if (l.item.zipLen > 0) return Net.open(l.url, l.item.zipAt + from, l.item.zipAt + l.item.zipLen);      // one byte more than it needs, which the unpacker wants
        if (l.cookie == null && l.agent == null) return Net.open(l.url, from, -1);
        HttpURLConnection h = (HttpURLConnection)new java.net.URL(l.url).openConnection(); h.setConnectTimeout(15000); h.setReadTimeout(25000); h.setRequestProperty("Accept-Encoding", "identity"); if (l.cookie != null) h.setRequestProperty("Cookie", l.cookie); if (l.agent != null) h.setRequestProperty("User-Agent", l.agent); if (l.from != null) h.setRequestProperty("Referer", l.from); if (from > 0) h.setRequestProperty("Range", "bytes=" + from + "-"); return h;
    }
    private static String ext(String url) { String u = url.toLowerCase(java.util.Locale.ROOT); int q = u.indexOf('?'); if (q > 0) u = u.substring(0, q); return u.endsWith(".webm") ? ".webm" : ".mp4"; }
    private static void fetch(Context c, Load l) throws IOException {
        File d = Store.dir(c), part = new File(d, l.item.id + ".part"), tag = new File(d, l.item.id + ".tag"); String was = tag.exists() ? new String(Catalog.read(new FileInputStream(tag)), "UTF-8") : ""; long have = was.isEmpty() ? 0 : part.length(); final boolean zip = l.item.zipLen > 0; if (l.item.packed) have = 0;
        HttpURLConnection h = open(l, have);
        try {
            int s = h.getResponseCode(); if (s == 404 || s == 410 || s == 403) throw new Gone("The source no longer offers this one."); if (s == 416) { part.delete(); tag.delete(); throw new IOException("start over"); } if (s != 200 && s != 206 || zip && s != 206) throw new IOException("HTTP " + s);
            String type = String.valueOf(h.getContentType()); if (type.startsWith("text/")) throw new Gone(l.url.contains("drive.usercontent") ? "Google Drive is limiting this file right now. Try again tomorrow." : "The source sent a page, not a video."); long all = zip ? l.item.size : s == 206 ? total(h.getHeaderField("Content-Range")) : h.getContentLengthLong(); String mark = l.url + "\n" + h.getHeaderField("ETag") + "\n" + all;
            if (s == 206 && have > 0 && !mark.equals(was)) { part.delete(); tag.delete(); throw new IOException("the file changed at the source"); } if (s == 200) have = 0; if (d.getUsableSpace() < (all < 0 ? 0 : all - have) + (50L<<20)) throw new Gone("Not enough space on the phone."); FileOutputStream t = new FileOutputStream(tag); try { t.write(mark.getBytes("UTF-8")); } finally { Net.shut(t); }
            if (all > 0) l.total = all; l.done = have; InputStream in = h.getInputStream(); if (l.item.packed) in = new java.util.zip.InflaterInputStream(in, new java.util.zip.Inflater(true), 1<<16); FileOutputStream o = new FileOutputStream(part, have > 0); long last = 0;
            try { byte[] b = new byte[1<<16]; int n; while (!l.stop && (all <= 0 || !zip || l.done < all) && (n = in.read(b, 0, zip ? (int)Math.min(b.length, all - l.done) : b.length)) > 0) { o.write(b, 0, n); l.done += n; long now = android.os.SystemClock.elapsedRealtime(); if (now - last > 200) { last = now; tell(l); } } } finally { Net.shut(o); }
            if (l.stop) return; if (all > 0 && part.length() != all) throw new IOException("cut short"); drop(d, l.item.id); if (!part.renameTo(new File(d, l.item.id + ext(l.url)))) throw new IOException("couldn't save"); tag.delete(); Store.of(c).edit().remove("cut_" + l.item.id).apply();
        } finally { h.disconnect(); }
    }
    private static void drop(File d, String id) { new File(d, id + ".mp4").delete(); new File(d, id + ".webm").delete(); }
    static long total(String range) { try { return range == null ? -1 : Long.parseLong(range.substring(range.indexOf('/') + 1).trim()); } catch (NumberFormatException e) { return -1; } }
    private static void cut(Context c, final Load l) throws IOException {
        File d = Store.dir(c), t = new File(d, l.item.id + ".cut"); t.delete(); final long[] last = {0}; final float len = l.item.loopSecs(l.url.equals(l.item.big));
        try { String e = Cut.run(l.url, t, l.item.loopFrom(len), len, l.item.scene() ? l.item.from + l.item.most : 0, new Cut.On() { @Override public boolean at(float part, long bytes) { l.done = bytes; if (part > .03f) l.total = (long)(bytes/part); long now = android.os.SystemClock.elapsedRealtime(); if (now - last[0] > 200) { last[0] = now; tell(l); } return !l.stop; } }); if (l.stop) return; drop(d, l.item.id); if (!t.renameTo(new File(d, l.item.id + e))) throw new IOException("couldn't save"); Store.of(c).edit().putString("cut_" + l.item.id, Math.round(len) + (l.url.equals(l.item.big) ? "+" : "")).apply(); } finally { t.delete(); }
    }
    /** Notes what a clip from a page turned out to be. */
    private static void finish(Context c, Load l) {
        File f = Store.file(c, l.item.id); if (f == null || !(l.item.own() || l.item.site())) return; MediaExtractor ex = new MediaExtractor(); try { ex.setDataSource(f.getPath()); MediaFormat m = Clip.track(ex); if (m == null) { f.delete(); l.state = FAIL; l.why = "That file isn't a video."; return; } Store.of(c).edit().putInt("w_" + l.item.id, m.getInteger(MediaFormat.KEY_WIDTH)).putInt("h_" + l.item.id, m.getInteger(MediaFormat.KEY_HEIGHT)).putString("name_" + l.item.id, l.item.title).putString("from_" + l.item.id, l.item.phone).commit(); l.item.w = m.getInteger(MediaFormat.KEY_WIDTH); l.item.h = m.getInteger(MediaFormat.KEY_HEIGHT); l.item.size = f.length(); } catch (IOException e) { f.delete(); l.state = FAIL; l.why = "That file isn't a video."; } finally { ex.release(); }
    }
}
