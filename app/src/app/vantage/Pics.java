package app.vantage;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Preview pictures: from the app, from the phone, or from the source once and then kept. */
final class Pics {
    interface Got { void pic(String id, Bitmap b); }
    static final int W = 324; private static Pics one; private final Context c; private final LruCache<String, Bitmap> mem; private final ArrayDeque<Job> jobs = new ArrayDeque<Job>(); private final HashSet<String> missing = new HashSet<String>(); private final Handler ui = new Handler(Looper.getMainLooper()); private boolean started; volatile int saving = -1, saveOf; private final File dir; private final HashSet<String> packed = new HashSet<String>();
    private static final class Job { final Item i; final Got g; final java.lang.ref.WeakReference<Object> who; Job(Item i, Got g, Object who) { this.i = i; this.g = g; this.who = new java.lang.ref.WeakReference<Object>(who); } }
    static synchronized Pics get(Context c) { if (one == null) one = new Pics(c.getApplicationContext()); return one; }
    private Pics(Context c) { this.c = c; int mb = ((ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryClass(); mem = new LruCache<String, Bitmap>(Math.min(96, Math.max(24, mb/5))<<20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } }; dir = new File(c.getFilesDir(), "previews"); dir.mkdirs(); try { String[] a = c.getAssets().list("p"); if (a != null) for (String s : a) packed.add(s.replace(".webp", "")); } catch (IOException e) { /* none packed */ } }

    Bitmap ready(String id) { return mem.get(id); }
    /** Asks for a picture. The newest question is answered first, and one whose view has moved on is dropped. */
    void want(Item i, Object who, Got g) { synchronized (jobs) { if (missing.contains(i.id)) return; jobs.addFirst(new Job(i, g, who)); while (jobs.size() > 90) jobs.removeLast(); jobs.notify(); if (started) return; started = true; } for (int n = 0; n < 4; n++) { Thread t = new Thread("vantage-pics") { @Override public void run() { work(); } }; t.setDaemon(true); t.setPriority(Thread.NORM_PRIORITY - 1); t.start(); } }
    void forget() { synchronized (jobs) { missing.clear(); } }
    private void work() {
        while (true) {
            final Job j; synchronized (jobs) { while (jobs.isEmpty()) try { jobs.wait(); } catch (InterruptedException e) { return; } j = jobs.pollFirst(); }
            Object w = j.who.get(); if (w == null || w instanceof Tile && ((Tile)w).item != j.i) continue; Bitmap b = mem.get(j.i.id); if (b == null) try { b = load(j.i); } catch (IOException e) { b = null; android.util.Log.w("vantage", "no picture for " + j.i.id + ": " + e); } catch (OutOfMemoryError e) { mem.evictAll(); } if (b == null) { synchronized (jobs) { missing.add(j.i.id); } continue; }
            mem.put(j.i.id, b); final Bitmap r = b; ui.post(new Runnable() { @Override public void run() { j.g.pic(j.i.id, r); } });
        }
    }
    File kept(String id) { return new File(dir, id + ".webp"); }
    private Bitmap load(Item i) throws IOException {
        File f = kept(i.id); if (f.exists()) { Bitmap b = BitmapFactory.decodeFile(f.getPath()); if (b != null) return b; f.delete(); }
        if (packed.contains(i.id)) { InputStream in = c.getAssets().open("p/" + i.id + ".webp"); try { return BitmapFactory.decodeStream(in); } finally { Net.shut(in); } }
        File v = Store.file(c, i.id); if (v != null && !i.preview.startsWith("https://")) { Bitmap b = frame(v); if (b != null) keep(f, b); return b; }
        return i.pictured() ? fetch(i, f) : null;
    }
    private Bitmap fetch(Item i, File f) throws IOException {
        if (i.framed()) { Bitmap b = far(i); if (b == null) throw new IOException("no frame"); keep(f, b); return b; }
        byte[] d = Net.get(i.preview, 12<<20); BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, 0, d.length, o); int s = 1; while (o.outWidth/(s*2) >= W*(o.outWidth > o.outHeight ? 2 : 1)) s *= 2;
        o.inJustDecodeBounds = false; o.inSampleSize = s; Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length, o); if (b == null) throw new IOException("not a picture"); b = small(b, i.place); keep(f, b); return b;
    }
    /** Cuts to a phone's shape and size. */
    static Bitmap small(Bitmap b, float place) {
        int w = b.getWidth(), h = b.getHeight(); float want = 9/19.5f; int cw = w, ch = h; if (w/(float)h > want) cw = Math.round(h*want); else if (w/(float)h < want*.9f) ch = Math.round(w/want); float s = Math.min(1, W/(float)cw); Matrix m = new Matrix(); m.setScale(s, s); Bitmap r = Bitmap.createBitmap(b, Math.round((w-cw)*place), (h-ch)/2, Math.max(1, cw), Math.max(1, ch), m, true); return r;
    }
    @SuppressWarnings("deprecation") private static void keep(File f, Bitmap b) { File t = new File(f.getPath() + Thread.currentThread().getId() + ".tmp"); FileOutputStream o = null; boolean ok = false; try { o = new FileOutputStream(t); ok = b.compress(Build.VERSION.SDK_INT >= 30 ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP, 82, o); } catch (IOException e) { /* kept only in memory */ } finally { Net.shut(o); } if (!ok || !t.renameTo(f)) t.delete(); }
    /** One frame of a video at its source: its index and that frame are all that is downloaded. */
    private static Bitmap far(Item i) throws IOException {
        long t = i.packed ? 0 : (long)(i.secs*5e5); Cut.Range r = i.packed ? null : new Cut.Range(i.url, i.zipAt, i.zipLen, 1<<16); android.media.MediaDataSource d = i.packed ? new Cut.Head(i.url, i.zipAt, i.size) : r;
        Bitmap b = null; try { b = Still.of(d, null, t); } catch (IOException e) { android.util.Log.w("vantage", "no picture the first way: " + e); } if (r != null && r.bad != null) throw r.bad; if (b == null) { b = quick(d, null, t); if (r != null && r.bad != null) throw r.bad; } return b == null ? null : small(b, i.place);
    }
    private static Bitmap frame(File f) { Bitmap b = null; try { b = Still.of(null, f.getPath(), 500000); } catch (IOException e) { android.util.Log.w("vantage", "no picture the first way: " + e); } if (b == null) b = quick(null, f.getPath(), 500000); return b == null ? null : small(b, .5f); }
    /** The usual way to read a picture. It fails for some videos with 10-bit colour. */
    private static Bitmap quick(android.media.MediaDataSource d, String path, long t) {
        android.media.MediaMetadataRetriever m = new android.media.MediaMetadataRetriever(); try { if (d != null) m.setDataSource(d); else m.setDataSource(path); return m.getFrameAtTime(t, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC); } catch (RuntimeException e) { return null; } finally { try { m.release(); } catch (Exception e) { /* nothing left to do */ } }
    }

    // ---- keeping every preview for browsing with no internet
    List<Item> left(List<Item> all) { ArrayList<Item> l = new ArrayList<Item>(); for (Item i : all) if (i.pictured() && !packed.contains(i.id) && !kept(i.id).exists()) l.add(i); return l; }
    void saveAll(final List<Item> l, final Runnable tick) {
        if (saving >= 0) return; saving = 0; saveOf = l.size(); final int[] next = {0};
        for (int n = 0; n < 3; n++) new Thread("vantage-save") { @Override public void run() { while (true) { Item i; synchronized (next) { if (saving < 0 || next[0] >= l.size()) break; i = l.get(next[0]++); } try { fetch(i, kept(i.id)); synchronized (jobs) { missing.remove(i.id); } } catch (IOException e) { /* tried again next time */ } synchronized (next) { if (saving >= 0) saving++; } ui.post(tick); } synchronized (next) { if (saving >= saveOf) saving = -1; } ui.post(tick); } }.start();
    }
    void stopSaving() { saving = -1; }
    void clear() { mem.evictAll(); File[] fs = dir.listFiles(); if (fs != null) for (File f : fs) f.delete(); forget(); }
}
