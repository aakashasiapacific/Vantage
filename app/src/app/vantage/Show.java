package app.vantage;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Collections;
import java.util.List;

/** One wallpaper, full screen and moving, with its size, its options and the button that sets it. */
public class Show extends Activity implements SurfaceHolder.Callback, Loads.On, Player.Trouble {
    static List<Item> around = Collections.emptyList(); private static final int PANEL = 0xF0101013, SOFT = 0x33FFFFFF, SUB = 0xFFA9A9B1, TEXT = 0xFFF5F5F7;
    private Ui u; private SharedPreferences p; private Item item; private Player r; private SurfaceView sv; private ImageView still; private FrameLayout stage; private LinearLayout box; private View panel, back; private boolean wide, tuning, choosing, bare, moving; private int insetBottom; private boolean waiting;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); p = Store.of(this); u = new Ui(this, true); Ui.bars(this, true, 0xFF000000); item = Catalog.get(this).item(this, b != null ? b.getString("id") : getIntent().getStringExtra("id")); if (item == null) { finish(); return; } wide = getResources().getConfiguration().screenWidthDp >= 720 && getResources().getConfiguration().screenWidthDp > getResources().getConfiguration().screenHeightDp;
        final FrameLayout root = new FrameLayout(this); stage = new FrameLayout(this); FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -1); if (wide) sl.rightMargin = u.dp(400); root.addView(stage, sl); r = new Player(this); r.trouble(this); sv = new SurfaceView(this); sv.getHolder().addCallback(this); still = new ImageView(this); still.setScaleType(ImageView.ScaleType.CENTER_CROP); stage.addView(sv, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); stage.addView(still, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() { @Override public boolean onDown(MotionEvent e) { return true; } @Override public boolean onSingleTapUp(MotionEvent e) { if (!wide) hide(!bare); return true; } @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) { if (Math.abs(vx) > Math.abs(vy)*1.5f && Math.abs(vx) > u.dp(300)) { step(vx < 0 ? 1 : -1); return true; } return false; } });
        stage.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent e) { return gd.onTouchEvent(e); } }); Ui.Icon bk = new Ui.Icon(u, Ui.Icon.BACK, 0xFFFFFFFF, 25); bk.setContentDescription("Back"); bk.setBackground(u.press(u.round(0x55000000, 23, 0), 23)); bk.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } }); back = bk; final FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(u.dp(46), u.dp(46)); bl.leftMargin = u.dp(12); root.addView(bk, bl);
        ScrollView sc = new ScrollView(this) { @Override protected void onMeasure(int a, int b) { int max = wide ? MeasureSpec.getSize(b) : (int)(MeasureSpec.getSize(b)*.72f); super.onMeasure(a, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST)); } }; sc.setVerticalScrollBarEnabled(false); sc.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS); box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(u.dp(20), u.dp(18), u.dp(20), u.dp(18)); sc.addView(box); sc.setBackground(u.round(PANEL, 28, 0)); u.dp(1); panel = sc;
        final FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(wide ? u.dp(368) : Math.min(getResources().getDisplayMetrics().widthPixels - u.dp(24), u.dp(520)), -2, wide ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); pl.rightMargin = wide ? u.dp(16) : 0; root.addView(sc, pl); setContentView(root);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { bl.topMargin = i.getSystemWindowInsetTop() + u.dp(8); back.setLayoutParams(bl); pl.bottomMargin = wide ? 0 : i.getSystemWindowInsetBottom() + u.dp(12); pl.topMargin = i.getSystemWindowInsetTop(); panel.setLayoutParams(pl); return i; } });
        stage.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { @Override public void onLayoutChange(View v, int l, int t, int rr, int bb, int a, int b2, int c, int d) { if (rr-l != c-a || bb-t != d-b2) stage.post(new Runnable() { @Override public void run() { shape(); } }); } });
        Loads.on(this); open(item);
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); if (item != null) b.putString("id", item.id); }
    /** On a big screen, phone-shaped clips keep a phone's shape instead of being cropped to a slice. */
    private void shape() { int w = stage.getWidth(), h = stage.getHeight(), sw = -1, sh = -1; if (w > h && !item.wide()) { sh = h - u.dp(48); sw = Math.round(sh*9/19.5f); } for (View v : new View[]{sv, still}) { FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)v.getLayoutParams(); if (lp.width != sw || lp.height != sh) { lp.width = sw; lp.height = sh; v.setLayoutParams(lp); } } }
    private void open(Item i) {
        item = i; tuning = choosing = false; moving = false; shape(); GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, i.tones); still.animate().cancel(); still.setAlpha(1f); still.setImageDrawable(null); still.setBackground(g); still.setVisibility(View.VISIBLE); sv.setContentDescription(i.title + ", moving preview"); Bitmap b = Pics.get(this).ready(i.id); if (b != null) still.setImageBitmap(b); else Pics.get(this).want(i, this, new Pics.Got() { @Override public void pic(String id, Bitmap b) { if (item.id.equals(id)) still.setImageBitmap(b); } }); play(); fill();
    }
    private void step(int d) { int n = around.indexOf(item); if (n < 0 || around.size() < 2) return; open(around.get((n + d + around.size()) % around.size())); }
    @Override public boolean onKeyDown(int k, KeyEvent e) { if ((k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) && !(getCurrentFocus() instanceof Ui.Slider)) { step(k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1); return true; } if (k == KeyEvent.KEYCODE_ESCAPE) { finish(); return true; } return super.onKeyDown(k, e); }
    private void hide(boolean on) { bare = on; panel.setVisibility(on ? View.GONE : View.VISIBLE); back.setVisibility(on ? View.GONE : View.VISIBLE); View d = getWindow().getDecorView(); int f = View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY; d.setSystemUiVisibility(on ? d.getSystemUiVisibility() | f : d.getSystemUiVisibility() & ~f); }
    private boolean here() { return Store.file(this, item.id) != null; }
    private void play() { if (!here()) { r.look(new Player.Look()); return; } Player.Look l = Wall.look(this, p, item.id); r.look(l); moving = true; }
    /** After an option changes. */
    private void again() { if (here()) r.look(Wall.look(this, p, item.id)); }

    // ---- the panel
    private void fill() {
        box.removeAllViews(); LinearLayout h = new LinearLayout(this); h.setGravity(Gravity.CENTER_VERTICAL); LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); TextView a = u.label(item.title, 19, TEXT, true); a.setMaxLines(2); t.addView(a); String by = item.brand.isEmpty() ? item.under() : item.brand.equals(item.under()) || item.under().startsWith(item.brand) ? item.under() : item.brand + " · " + item.under(); TextView s = u.label(by, 13.5f, SUB, false); s.setPadding(0, u.dp(5), 0, 0); t.addView(s); h.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        final boolean f = Store.fav(p, item.id); final Ui.Icon hr = new Ui.Icon(u, f ? Ui.Icon.HEARTED : Ui.Icon.HEART, f ? Ui.ACCENT : TEXT, 24); hr.setBackground(u.press(null, 23)); hr.setFocusable(true); hr.setContentDescription(f ? "Remove from favourites" : "Add to favourites"); hr.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { boolean on = Store.flip(p, item.id); hr.kind(on ? Ui.Icon.HEARTED : Ui.Icon.HEART, on ? Ui.ACCENT : TEXT); hr.setContentDescription(on ? "Remove from favourites" : "Add to favourites"); } }); h.addView(hr, new LinearLayout.LayoutParams(u.dp(46), u.dp(46))); box.addView(h);
        TextView d = u.para(facts(), 13, SUB); d.setPadding(0, u.dp(10), 0, u.dp(16)); box.addView(d); final Loads.Load l = Loads.of(item.id);
        if (l != null) loading(l); else if (!here()) offer(); else if (choosing) screens(); else { LinearLayout b = new LinearLayout(this); b.setGravity(Gravity.CENTER_VERTICAL); TextView set = u.button("Set wallpaper", true); set.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { choosing = true; tuning = false; fill(); } }); b.addView(set, new LinearLayout.LayoutParams(0, -2, 1)); Ui.Icon tn = new Ui.Icon(u, Ui.Icon.TUNE, tuning ? Ui.ACCENT : TEXT, 23); tn.setContentDescription("Options"); tn.setFocusable(true); tn.setBackground(u.press(u.round(0xFF2A2A30, 24, 0), 24)); tn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { tuning = !tuning; fill(); } }); tn.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { say(r.info.isEmpty() ? "Let it play for a few seconds first." : r.info); return true; } }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(u.dp(56), u.dp(48)); lp.leftMargin = u.dp(10); b.addView(tn, lp); box.addView(b); if (tuning) options(); }
    }
    private String facts() { StringBuilder b = new StringBuilder(); String kept = here() ? p.getString("cut_" + item.id, "") : ""; boolean cut = item.scene() && !here(), big = kept.endsWith("+") || !here() && item.heavy() && item.fine(); float secs = !kept.isEmpty() ? Integer.parseInt(kept.replace("+", "")) : item.scene() ? item.loopSecs(false) : item.secs; if (item.w > 20) b.append(big ? 3840 : item.w).append(" × ").append(big ? 2160 : item.h); if (secs > 0) b.append(b.length() > 0 ? "  ·  " : "").append(secs < 60 ? (secs < 10 ? String.format(java.util.Locale.ROOT, "%.1f", secs) : "" + Math.round(secs)) + " s" : Math.round(secs/60) + " min"); java.io.File f = Store.file(this, item.id); long z = f != null ? f.length() : cut ? item.loopSize(false) : item.size; if (z > 0) b.append(b.length() > 0 ? "  ·  " : "").append(Item.bytes(z)); return b.append(item.credit.isEmpty() ? "" : "\n" + item.credit + (item.licence.isEmpty() ? "" : ", " + item.licence)).toString(); }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private void get(String url, boolean cut) { Loads.start(this, item, url, cut); fill(); }
    private void offer() {
        long begun = Loads.begun(this, item.id); if (item.heavy()) {
            final boolean fine = item.fine(); TextView a = u.button(item.loopSecs(fine) + "-second loop  ·  " + Item.bytes(item.loopSize(fine)), true); a.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { get(fine ? item.big : item.url, true); } }); box.addView(a, new LinearLayout.LayoutParams(-1, -2));
            if (!item.big.isEmpty() && Item.sharp()) row((fine ? "Softer 1080p, " : "Sharper 4K, ") + item.loopSecs(!fine) + "-second loop  ·  " + Item.bytes(item.loopSize(!fine)), new View.OnClickListener() { @Override public void onClick(View v) { get(fine ? item.url : item.big, true); } }); if (!item.stream() && !item.scene() && item.size < 1500000000L) row(begun > 0 ? "Carry on with the full video  ·  " + Item.bytes(item.size - begun) + " left" : "Full video  ·  " + Item.bytes(item.size), new View.OnClickListener() { @Override public void onClick(View v) { get(item.url, false); } });
        } else { TextView a = u.button(begun > 0 ? "Carry on  ·  " + Item.bytes(Math.max(0, item.size - begun)) + " left" : "Download  ·  " + Item.bytes(item.size), true); a.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { get(item.url, false); } }); box.addView(a, new LinearLayout.LayoutParams(-1, -2)); }
    }
    private void row(String s, View.OnClickListener go) { TextView t = u.button(s, false); t.setOnClickListener(go); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = u.dp(8); box.addView(t, lp); }
    private TextView words; private View bar; private FrameLayout track; private void loading(final Loads.Load l) {
        if (l.state == Loads.FAIL) { box.addView(u.para(l.why, 14, 0xFFFF8A7A)); TextView a = u.button("Try again", true); a.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Loads.stop(Show.this, item.id, false); get(l.url, l.cut); } }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = u.dp(12); box.addView(a, lp); row("Not now", new View.OnClickListener() { @Override public void onClick(View v) { Loads.stop(Show.this, item.id, false); fill(); } }); return; }
        LinearLayout b = new LinearLayout(this); b.setGravity(Gravity.CENTER_VERTICAL); track = new FrameLayout(this); track.setBackground(u.round(0xFF2A2A30, 24, 0)); track.setClipToOutline(true); bar = new View(this); bar.setBackgroundColor(Ui.ACCENT); track.addView(bar, new FrameLayout.LayoutParams(0, -1)); words = u.label("", 14.5f, TEXT, true); words.setGravity(Gravity.CENTER); track.addView(words, new FrameLayout.LayoutParams(-1, -1)); b.addView(track, new LinearLayout.LayoutParams(0, u.dp(48), 1));
        Ui.Icon x = new Ui.Icon(u, Ui.Icon.CLOSE, TEXT, 22); x.setContentDescription("Stop downloading"); x.setFocusable(true); x.setBackground(u.press(u.round(0xFF2A2A30, 24, 0), 24)); x.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Loads.stop(Show.this, item.id, false); fill(); } }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(u.dp(56), u.dp(48)); lp.leftMargin = u.dp(10); b.addView(x, lp); box.addView(b); track.post(new Runnable() { @Override public void run() { progress(l); } }); progress(l);
    }
    private void progress(Loads.Load l) { if (words == null) return; String w = l.state == Loads.WAIT ? "Waiting for the one before it" : l.why.isEmpty() ? Item.bytes(Math.max(1, l.done)) + " of " + (l.cut ? "about " : "") + Item.bytes(l.total) : l.why; words.setText(w); bar.getLayoutParams().width = Math.round(track.getWidth()*l.part()); bar.requestLayout(); }
    @Override public void load(Loads.Load l) { if (!l.item.id.equals(item.id)) return; if (l.state == Loads.DONE && here()) { play(); fill(); } else if (l.state <= Loads.RUN && Loads.of(item.id) == l && words != null && words.isAttachedToWindow()) progress(l); else fill(); }

    private void screens() {
        TextView t = u.label("Where should it go?", 14, SUB, false); t.setPadding(0, 0, 0, u.dp(10)); box.addView(t); String[] n = {"Home screen", "Lock screen", "Both"}; for (int i = 0; i < 3; i++) { final int w = i + 1; TextView b = u.button(n[i], i == 2); b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { set(w); } }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = i == 0 ? 0 : u.dp(8); box.addView(b, lp); }
    }
    /** 1 home, 2 lock, 3 both. Changes at once if Vantage already runs there. Otherwise Android asks once. */
    private void set(int w) {
        SharedPreferences.Editor e = p.edit().remove(Wall.PREVIEW); String h = p.getString(Store.HOME, ""), l = p.getString(Store.LOCK, ""); int on = Wall.covers(this); if ((w & 1) != 0) { if (w == 1 && l.isEmpty() && !h.isEmpty()) e.putString(Store.LOCK, h); e.putString(Store.HOME, item.id); } if ((w & 2) != 0) { if (w == 2 && h.isEmpty() && !l.isEmpty()) e.putString(Store.HOME, l); e.putString(Store.LOCK, item.id); } if (w == 3) e.putString(Store.HOME, item.id).putString(Store.LOCK, item.id);
        choosing = false; if ((on & w) == w) { e.apply(); say(w == 1 ? "Set on your home screen." : w == 2 ? "Set on your lock screen." : "Set on both screens."); fill(); return; } e.putString(Wall.PREVIEW, item.id).apply(); fill(); waiting = true;
        ComponentName me = new ComponentName(this, Wall.class); try { startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, me)); } catch (ActivityNotFoundException x) { try { startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); } catch (ActivityNotFoundException y) { say("This phone has no live wallpaper picker."); } }
    }

    private TextView head(String a, String b) { LinearLayout l = new LinearLayout(this); l.setPadding(0, u.dp(16), 0, 0); l.addView(u.label(a, 14.5f, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1)); TextView t = u.label(b, 14, SUB, false); l.addView(t); box.addView(l); return t; }
    private static String times(float v) { return (v == Math.round(v) ? "" + Math.round(v) : ("" + v).replaceAll("0+$", "")) + "×"; }
    private static final float[] SPEEDS = {.25f, .5f, .75f, 1, 1.25f, 1.5f, 2};
    private void options() {
        final String id = item.id; float sp = Store.speed(p, id); int at = 3; for (int i = 0; i < SPEEDS.length; i++) if (Math.abs(SPEEDS[i]-sp) < .01f) at = i;
        final TextView s = head("Speed", times(sp)); box.addView(new Ui.Slider(u, at/6f, SOFT, new Ui.On() { @Override public void set(float v, boolean done) { float x = SPEEDS[Math.round(v*6)]; s.setText(times(x)); if (Math.abs(x - Store.speed(p, id)) > .01f) { p.edit().putFloat("speed_" + id, x).apply(); again(); } } }));
        float dm = Store.dim(p, id); final TextView d = head("Dim", Math.round(dm*100) + "%"); box.addView(new Ui.Slider(u, dm/.7f, SOFT, new Ui.On() { @Override public void set(float v, boolean done) { float x = Math.round(v*14)*.05f; d.setText(Math.round(x*100) + "%"); p.edit().putFloat("dim_" + id, x).apply(); again(); } }));
        if (item.wide()) { head("Part shown on the phone", ""); box.addView(new Ui.Slider(u, Store.place(p, id, item.place), SOFT, new Ui.On() { @Override public void set(float v, boolean done) { p.edit().putFloat("place_" + id, v).apply(); again(); } })); }
        final boolean once = Store.play(p, id, item.loop) == Store.ONCE; head("Play", ""); LinearLayout seg = new LinearLayout(this); seg.setBackground(u.round(0xFF26262B, 22, 0)); seg.setPadding(u.dp(3), u.dp(3), u.dp(3), u.dp(3)); String[] n = {"All the time", "Once on unlock"}; for (int i = 0; i < 2; i++) { final int k = i; boolean on = once == (i == 1); TextView t = u.label(n[i], 14, on ? 0xFFFFFFFF : SUB, true); t.setGravity(Gravity.CENTER); t.setSelected(on); t.setFocusable(true); t.setBackground(on ? u.round(0xFF48484F, 19, 0) : null); t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { p.edit().putInt("play_" + id, k == 1 ? Store.ONCE : Store.LOOP).apply(); again(); fill(); } }); seg.addView(t, new LinearLayout.LayoutParams(0, -1, 1)); } LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, u.dp(44)); lp.topMargin = u.dp(10); box.addView(seg, lp);
        if (once) { TextView x = u.para("It plays when you unlock, then stays still until next time. That uses the least battery.", 13, SUB); x.setPadding(0, u.dp(10), 0, 0); box.addView(x); }
        if (!item.page.isEmpty()) link("See its page", Ui.Icon.OUT, new View.OnClickListener() { @Override public void onClick(View v) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(item.page))); } catch (ActivityNotFoundException e) { say("No browser on this phone."); } } });
        link("Delete from this phone", -1, new View.OnClickListener() { @Override public void onClick(View v) { if (id.equals(p.getString(Store.HOME, "")) && (Wall.covers(Show.this) & 1) != 0 || id.equals(p.getString(Store.LOCK, "")) && (Wall.covers(Show.this) & 2) != 0) { say("It's your wallpaper right now. Set another one first."); return; } r.look(new Player.Look()); java.io.File f = Store.file(Show.this, id); if (f != null) f.delete(); if (item.own() || item.site()) { Store.forget(p, id); if (Store.fav(p, id)) Store.flip(p, id); finish(); } else open(item); } });
    }
    private void link(String s, int icon, View.OnClickListener go) { TextView t = u.label(s, 14.5f, TEXT, true); t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(u.dp(44)); t.setFocusable(true); t.setOnClickListener(go); t.setBackground(u.press(null, 12)); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = u.dp(8); box.addView(t, lp); }

    /** The video is on the screen, so the still picture above it can go. */
    @Override public void playing(final String id) { runOnUiThread(new Runnable() { @Override public void run() { if (moving && item != null && item.id.equals(id)) still.animate().alpha(0).setDuration(160).withEndAction(new Runnable() { @Override public void run() { if (moving) still.setVisibility(View.GONE); still.setAlpha(1f); } }); } }); }
    @Override public void broken(final String id, final String why) { runOnUiThread(new Runnable() { @Override public void run() { if (item != null && item.id.equals(id) && !isDestroyed()) { moving = false; still.setVisibility(View.VISIBLE); say("This phone couldn't play it: " + why); } } }); }
    @Override public void surfaceCreated(SurfaceHolder h) {}
    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) { r.surface(h.getSurface(), w, hh); }
    @Override public void surfaceDestroyed(SurfaceHolder h) { r.noSurface(); }
    @Override protected void onResume() { super.onResume(); if (r != null) r.visible(true); if (waiting) { waiting = false; p.edit().remove(Wall.PREVIEW).apply(); } }
    @Override protected void onPause() { super.onPause(); if (r != null) r.visible(false); }
    @Override protected void onDestroy() { Loads.off(this); if (r != null) { r.quit(); r = null; } super.onDestroy(); }
}
