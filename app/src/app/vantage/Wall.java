package app.vantage;

import android.app.KeyguardManager;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.Display;
import android.view.SurfaceHolder;

/** The live wallpaper itself. One engine serves the home screen, the lock screen, or both. */
public class Wall extends WallpaperService {
    static final String PREVIEW = "trying";
    @Override public Engine onCreateEngine() { return new Eng(); }

    final class Eng extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener, Player.Trouble {
        private Player r; private SharedPreferences p; private KeyguardManager km; private boolean locked, seen; private long freed; private String now = ""; private int which = 3; private final Handler ui = new Handler(Looper.getMainLooper());
        private final BroadcastReceiver rx = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { String a = i.getAction(); if (Intent.ACTION_USER_PRESENT.equals(a)) unlock(); else if (Intent.ACTION_SCREEN_OFF.equals(a)) lock(); } };

        @Override public void onCreate(SurfaceHolder s) {
            super.onCreate(s); setTouchEventsEnabled(false); setOffsetNotificationsEnabled(true); p = Store.of(Wall.this); km = (KeyguardManager)getSystemService(KEYGUARD_SERVICE); locked = !isPreview() && km != null && km.isKeyguardLocked(); if (Build.VERSION.SDK_INT >= 34) which = getWallpaperFlags();
            r = new Player(screen()); r.trouble(this); p.registerOnSharedPreferenceChangeListener(this); IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT); f.addAction(Intent.ACTION_SCREEN_OFF); registerReceiver(rx, f); if (!isPreview()) Store.turn(Wall.this, p); choose();
        }
        private Context screen() { if (Build.VERSION.SDK_INT >= 29) { Context c = getDisplayContext(); if (c != null) return c; } return Wall.this; }
        /** Is this the monitor of a phone running DeX? */
        private boolean monitor() { if (Build.VERSION.SDK_INT < 29) return false; Context c = getDisplayContext(); Display d = c == null ? null : ((android.view.WindowManager)c.getSystemService(WINDOW_SERVICE)).getDefaultDisplay(); return d != null && d.getDisplayId() != Display.DEFAULT_DISPLAY; }
        private String key() {
            String h = p.getString(Store.HOME, ""), l = p.getString(Store.LOCK, ""), t = p.getString(PREVIEW, ""); if (isPreview() && !t.isEmpty()) return t; if (h.isEmpty()) h = l; if (l.isEmpty()) l = h; if (monitor()) return h;
            if (Build.VERSION.SDK_INT >= 34 && which == WallpaperManager.FLAG_LOCK) return l; if (Build.VERSION.SDK_INT >= 34 && which == WallpaperManager.FLAG_SYSTEM) return h; return locked ? l : h;
        }
        private void choose() { String k = key(); boolean swap = !k.equals(now); now = k; if (r == null) return; r.look(look(Wall.this, p, k)); if (swap && seen && Build.VERSION.SDK_INT >= 27) notifyColorsChanged(); seen = true; }
        private void unlock() { boolean was = locked; locked = false; freed = android.os.SystemClock.elapsedRealtime(); if (r == null) return; choose(); if (was) r.replay(); }
        private void lock() { if (isPreview() || monitor()) return; locked = true; if (r == null) return; choose(); r.hold(); }
        @Override public void onVisibilityChanged(boolean v) {
            if (r == null) return; if (v && !isPreview()) { if (Store.turn(Wall.this, p)) choose(); if (!monitor()) { boolean k = km != null && km.isKeyguardLocked(); if (k && !locked && android.os.SystemClock.elapsedRealtime() - freed > 1500) lock(); else if (!k && locked) unlock(); } ui.removeCallbacks(late); ui.postDelayed(late, 1000); } r.visible(v);
        }
        /** The lock screen can still count as there for a moment after a fast fingerprint unlock, so look once more. */
        private final Runnable late = new Runnable() { @Override public void run() { if (r != null && locked && km != null && !km.isKeyguardLocked() && isVisible()) unlock(); } };
        /** Android tells wallpapers the moment the lock screen starts to leave, a little before the unlock broadcast. */
        @Override public Bundle onCommand(String a, int x, int y, int z, Bundle b, boolean w) { if ("android.wallpaper.keyguardgoingaway".equals(a) && locked) unlock(); return super.onCommand(a, x, y, z, b, w); }
        @Override public void onWallpaperFlagsChanged(int f) { which = f; ui.post(new Runnable() { @Override public void run() { choose(); } }); }
        @Override public void onSurfaceChanged(SurfaceHolder s, int f, int w, int h) { super.onSurfaceChanged(s, f, w, h); if (r == null) return; r.strip(monitor() && w > h && p.getBoolean(Store.STRIP, true) ? Math.round(h*57/1080f) : 0); r.surface(s.getSurface(), w, h); }
        @Override public void onSurfaceDestroyed(SurfaceHolder s) { if (r != null) r.noSurface(); super.onSurfaceDestroyed(s); }
        @Override public void onOffsetsChanged(float x, float y, float sx, float sy, int px, int py) { if (r != null) r.page(sx > 0 && sx < 1 && p.getBoolean(Store.SLIDE, true) ? x*2 - 1 : 0); }
        @Override public void onSharedPreferenceChanged(SharedPreferences q, String k) { if (r == null || k == null) return; if (Store.HOME.equals(k) || Store.LOCK.equals(k) || PREVIEW.equals(k) || k.endsWith("_" + now)) choose(); else if (Store.STRIP.equals(k)) { SurfaceHolder s = getSurfaceHolder(); int h = s.getSurfaceFrame().height(); r.strip(monitor() && p.getBoolean(k, true) ? Math.round(h*57/1080f) : 0); } }
        @Override public void playing(String id) {}
        @Override public void broken(String id, String why) { p.edit().putString(Store.ERROR, id + ": " + why).apply(); }
        @Override public WallpaperColors onComputeColors() { if (Build.VERSION.SDK_INT < 27) return null; Item i = Catalog.get(Wall.this).item(Wall.this, now); if (i == null) return null; return new WallpaperColors(Color.valueOf(i.tones[1]), Color.valueOf(i.tones[0]), Color.valueOf(i.tones[2])); }
        @Override public void onDestroy() { p.unregisterOnSharedPreferenceChangeListener(this); try { unregisterReceiver(rx); } catch (IllegalArgumentException e) { /* was not registered */ } Player x = r; r = null; if (x != null) x.quit(); super.onDestroy(); }
    }
    static Player.Look look(Context c, SharedPreferences p, String id) {
        Player.Look l = new Player.Look(); l.id = id; l.file = Store.file(c, id); Item i = Catalog.get(c).item(c, id); int end = i == null ? Item.FADE : i.loop; if (p.contains("end_" + id)) end = p.getInt("end_" + id, end);
        l.loop = end; l.once = Store.play(p, id, end) == Store.ONCE; if (l.loop == Item.ONCE) l.loop = Item.FADE; l.speed = Store.speed(p, id); l.dim = Store.dim(p, id); l.place = Store.place(p, id, i == null ? .5f : i.place); return l;
    }

    /** Which screens show this app right now: 1 home, 2 lock, 3 both. */
    static int covers(Context c) {
        try {
            WallpaperManager m = WallpaperManager.getInstance(c); String me = c.getPackageName(); boolean h = m.getWallpaperInfo() != null && me.equals(m.getWallpaperInfo().getPackageName()), l; if (Build.VERSION.SDK_INT >= 34) { android.app.WallpaperInfo i = m.getWallpaperInfo(WallpaperManager.FLAG_LOCK); l = i != null ? me.equals(i.getPackageName()) : h && m.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0; } else l = h && m.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0; return (h ? 1 : 0) | (l ? 2 : 0);
        } catch (RuntimeException e) { return 0; }
    }
}
