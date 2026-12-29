package app.vantage;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Home, Browse, Saved and Settings. Every page is one recycled list. */
public class Main extends Activity implements Loads.On, SharedPreferences.OnSharedPreferenceChangeListener {
    static final int HOME = 0, BROWSE = 1, SAVED = 2, SETTINGS = 3; private static final int ADD = 7;
    private Ui u; private SharedPreferences p; private Catalog cat; private FrameLayout stage; private LinearLayout nav; private final PageView[] pages = new PageView[4]; private int tab, top, bottom, left, right; private final Catalog.Pick pick = new Catalog.Pick(); private String open = ""; private boolean wide; private Set<String> here = new HashSet<String>(); private int covers; private boolean saved;

    // ---- the frame
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); p = Store.of(this); u = new Ui(this, Ui.dark(this)); Ui.bars(this, u.dark, u.bg); cat = Catalog.get(this); wide = getResources().getConfiguration().screenWidthDp >= 720; if (b != null) { tab = b.getInt("tab"); pick.brand = b.getString("brand", ""); pick.phone = b.getString("phone", ""); pick.colour = b.getString("colour", ""); pick.mood = b.getString("mood", ""); pick.words = b.getString("words", ""); pick.fresh = b.getBoolean("fresh"); open = b.getString("open", ""); saved = b.getBoolean("saved"); }
        LinearLayout root = new LinearLayout(this); root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL); stage = new FrameLayout(this); nav = new LinearLayout(this); nav.setOrientation(wide ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL); nav.setGravity(wide ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
        if (wide) { root.addView(nav, new LinearLayout.LayoutParams(u.dp(84), -1)); root.addView(stage, new LinearLayout.LayoutParams(0, -1, 1)); } else { root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1)); View l = new View(this); l.setBackgroundColor(u.dark ? 0xFF1A1A1E : u.line); root.addView(l, new LinearLayout.LayoutParams(-1, Math.max(1, u.dp(.7f)))); root.addView(nav, new LinearLayout.LayoutParams(-1, u.dp(62))); } setContentView(root);
        String[] n = {"Home", "Browse", "Saved"}; int[] ic = {Ui.Icon.HOME, Ui.Icon.GRID, Ui.Icon.SAVED}; for (int i = 0; i < 3; i++) nav.addView(item(n[i], ic[i], i), wide ? new LinearLayout.LayoutParams(-1, u.dp(68)) : new LinearLayout.LayoutParams(0, -1, 1));
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { top = i.getSystemWindowInsetTop(); left = i.getSystemWindowInsetLeft(); right = i.getSystemWindowInsetRight(); int nb = i.getSystemWindowInsetBottom(); boolean keys = nb > u.dp(120); bottom = wide ? nb : 0; if (wide) nav.setPadding(0, top + u.dp(14), 0, nb); else { nav.setPadding(0, 0, 0, keys ? 0 : nb); ViewGroup.LayoutParams lp = nav.getLayoutParams(); lp.height = keys ? 0 : u.dp(62) + nb; nav.setLayoutParams(lp); if (keys) bottom = nb; } v.setPadding(left, 0, right, 0); if (finder != null) finder.setPadding(0, top, 0, 0); for (final PageView x : pages) if (x != null) { boolean up = x.getFirstVisiblePosition() == 0 && x.getPaddingTop() != top; x.setPadding(0, top, 0, bottom + u.dp(16)); if (up) x.post(new Runnable() { @Override public void run() { x.setSelection(0); } }); } return i; } });
        look(); go(tab); p.registerOnSharedPreferenceChangeListener(this); Loads.on(this); renew(false);
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("tab", tab); b.putString("brand", pick.brand); b.putString("phone", pick.phone); b.putString("colour", pick.colour); b.putString("mood", pick.mood); b.putString("words", pick.words); b.putBoolean("fresh", pick.fresh); b.putString("open", open); b.putBoolean("saved", saved); }
    @Override protected void onDestroy() { Loads.off(this); p.unregisterOnSharedPreferenceChangeListener(this); super.onDestroy(); }
    @Override protected void onResume() { super.onResume(); Pics.get(this).forget(); cat = Catalog.get(this); look(); fresh(); }
    private void look() { here = new HashSet<String>(Store.have(this)); covers = Wall.covers(this); }
    private void fresh() { for (int i = 0; i < 4; i++) if (pages[i] != null) { if (i == tab) pages[i].fill(); else pages[i].old = true; } }
    @Override public void load(Loads.Load l) { if (l.state == Loads.DONE || Loads.of(l.item.id) == null) { look(); fresh(); } }
    @Override public void onSharedPreferenceChanged(SharedPreferences q, String k) { if ("favs".equals(k) || Store.HOME.equals(k) || Store.LOCK.equals(k)) fresh(); }
    /** Asks the project's page for a newer list, at most once a day unless told to. */
    private void renew(final boolean told) { new Thread() { @Override public void run() { final int n = Catalog.refresh(Main.this, told); runOnUiThread(new Runnable() { @Override public void run() { if (isDestroyed()) return; if (n > 0) { cat = Catalog.get(Main.this); fresh(); } if (told) say(n < 0 ? "Couldn't reach the list. Check your internet." : n == 0 ? "You already have the newest list." : n + " new wallpapers added."); } }); } }.start(); }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private View item(String name, int icon, final int to) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER); l.setBackground(u.press(null, 20)); l.setFocusable(true); Ui.Icon i = new Ui.Icon(u, icon, u.sub, 23); l.addView(i, new LinearLayout.LayoutParams(u.dp(40), u.dp(28))); TextView t = u.label(name, 11.5f, u.sub, true); t.setPadding(0, u.dp(3), 0, 0); l.addView(t, new LinearLayout.LayoutParams(-2, -2)); l.setTag(new Object[]{i, t, icon}); l.setContentDescription(name);
        l.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (tab == to && pages[to] != null) pages[to].smoothScrollToPositionFromTop(0, 0, 200); go(to); } }); return l;
    }
    void go(int to) {
        tab = to; if (pages[to] == null) { pages[to] = new PageView(to); stage.addView(pages[to], new FrameLayout.LayoutParams(-1, -1)); if (to == BROWSE) stage.addView(finder, new FrameLayout.LayoutParams(-1, -2)); } else if (pages[to].old) pages[to].fill(); for (int i = 0; i < 4; i++) if (pages[i] != null) pages[i].setVisibility(i == to ? View.VISIBLE : View.GONE); if (finder != null) finder.setVisibility(to == BROWSE ? View.VISIBLE : View.GONE);
        for (int i = 0; i < nav.getChildCount(); i++) { Object[] o = (Object[])nav.getChildAt(i).getTag(); boolean on = i == to; ((Ui.Icon)o[0]).kind((Integer)o[2], on ? u.text : u.sub); ((TextView)o[1]).setTextColor(on ? u.text : u.sub); nav.getChildAt(i).setSelected(on); }
        if (to != BROWSE) ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(stage.getWindowToken(), 0);
    }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (tab == BROWSE && !(pick.none() && open.isEmpty())) { clear(); pages[BROWSE].fill(); } else if (tab != HOME) go(HOME); else super.onBackPressed(); }
    private void clear() { pick.brand = pick.phone = pick.colour = pick.mood = pick.words = ""; pick.fresh = false; open = ""; }
    private void browse(String brand, String mood, boolean fresh) { clear(); pick.brand = brand; pick.mood = mood; pick.fresh = fresh; if (pages[BROWSE] != null) { pages[BROWSE].fill(); pages[BROWSE].setSelection(0); } go(BROWSE); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getAction() == KeyEvent.ACTION_DOWN && e.getKeyCode() == KeyEvent.KEYCODE_F && e.isCtrlPressed()) { search(); return true; }
        if (tab == BROWSE && box != null && e.getAction() == KeyEvent.ACTION_DOWN && !box.hasFocus() && !e.isCtrlPressed() && !e.isAltPressed() && e.getUnicodeChar() > 32) { box.requestFocus(); box.setSelection(box.length()); }      // on a keyboard, just start typing
        return super.dispatchKeyEvent(e); }
    private void search() { go(BROWSE); pages[BROWSE].setSelection(0); focus(); }
    private void surprise() { List<Item> l = cat.find(tab == BROWSE ? pick : new Catalog.Pick()); if (l.isEmpty()) return; Collections.shuffle(l, new Random()); show(l.get(0), l); }
    void show(Item i, List<Item> around) { Show.around = around; startActivity(new Intent(this, Show.class).putExtra("id", i.id)); }
    void web(String url) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (ActivityNotFoundException e) { say("No browser on this phone."); } }

    // ---- rows
    private static final int HEAD = 0, SECTION = 1, RAIL = 2, GRID = 3, PILLS = 4, LINE = 5, NOTE = 6, KINDS = 7;
    static class Row { final int kind; String a = "", b = ""; List<Item> l; int n, icon = -1; Object tag; View.OnClickListener go; Boolean on; List<Chip> chips; Row(int k) { kind = k; } }
    static final class Chip { final String s; final boolean on; final int dot; final Runnable r; Chip(String s, boolean on, int dot, Runnable r) { this.s = s; this.on = on; this.dot = dot; this.r = r; } }
    private Row section(String a, String b, final Runnable more) { Row r = new Row(SECTION); r.a = a; r.b = b; if (more != null) r.go = new View.OnClickListener() { @Override public void onClick(View v) { more.run(); } }; return r; }
    private Row note(String s) { Row r = new Row(NOTE); r.a = s; return r; }
    private Row line(String a, String b, int icon, View.OnClickListener go) { Row r = new Row(LINE); r.a = a; r.b = b; r.icon = icon; r.go = go; return r; }
    private Row rail(List<Item> l) { Row r = new Row(RAIL); r.l = l; return r; }
    private void grid(List<Row> o, List<Item> l, int n) { for (int i = 0; i < l.size(); i += n) { Row r = new Row(GRID); r.l = l; r.n = i; o.add(r); } }

    final class PageView extends ListView {
        final int which; boolean old; private final ArrayList<Row> rows = new ArrayList<Row>(); private int cols = 3; private final Rows ad = new Rows();
        PageView(int w) { super(Main.this); which = w; setDivider(null); setSelector(new android.graphics.drawable.ColorDrawable(0)); setVerticalScrollBarEnabled(false); setClipToPadding(false); setItemsCanFocus(true); setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS); setPadding(0, top, 0, bottom + u.dp(16)); setFastScrollEnabled(false); setScrollingCacheEnabled(false); if (w == BROWSE) follow(); setAdapter(ad); setBackgroundColor(u.bg); }
        /** The title and the search box lie over the list and move with it. They are never part of it, so a list that changes can't touch what is being typed. */
        private void follow() {
            final View top = finder(); top.setPadding(0, Main.this.top, 0, 0); top.measure(MeasureSpec.makeMeasureSpec(getResources().getDisplayMetrics().widthPixels, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); final int tall = top.getMeasuredHeight() - Main.this.top; View gap = new View(Main.this); gap.setLayoutParams(new AbsListView.LayoutParams(-1, tall)); addHeaderView(gap, null, false);
            setOnScrollListener(new AbsListView.OnScrollListener() { @Override public void onScrollStateChanged(AbsListView v, int s) {} @Override public void onScroll(AbsListView v, int first, int n, int all) { View c = v.getChildAt(0); top.setTranslationY(c == null ? 0 : first > 0 ? -top.getHeight() - 10 : c.getTop() - v.getPaddingTop()); } });
        }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); int n = Math.max(3, Math.round(w/(float)u.dp(wide ? 156 : 124))); if (n != cols || rows.isEmpty()) { cols = n; post(new Runnable() { @Override public void run() { fill(); } }); } }
        void fill() { old = false; rows.clear(); if (which == HOME) home(rows); else if (which == BROWSE) { if (!box.getText().toString().equals(pick.words)) { box.setText(pick.words); box.setSelection(pick.words.length()); } browse(rows, cols); } else if (which == SAVED) kept(rows, cols); else settings(rows); ad.notifyDataSetChanged(); }

        final class Rows extends BaseAdapter {
            @Override public int getCount() { return rows.size(); } @Override public Object getItem(int i) { return rows.get(i); } @Override public long getItemId(int i) { return i; } @Override public int getViewTypeCount() { return KINDS; } @Override public int getItemViewType(int i) { return rows.get(i).kind; } @Override public boolean areAllItemsEnabled() { return false; } @Override public boolean isEnabled(int i) { return false; }
            @Override public View getView(int i, View v, ViewGroup g) {
                final Row r = rows.get(i); switch (r.kind) { case HEAD: return head(r); case SECTION: return v == null ? sectionView(null, r) : sectionView((LinearLayout)v, r); case RAIL: return railView((Rail)v, r); case GRID: return gridView((LinearLayout)v, r, cols); case PILLS: return pills(r); case LINE: return lineView((LinearLayout)v, r); default: TextView t = v == null ? u.para("", 13.5f, u.sub) : (TextView)v; t.setText(r.a); t.setPadding(u.dp(20), u.dp(6), u.dp(20), u.dp(14)); return t; }
            }
        }
    }

    private View head(Row r) {
        LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(u.dp(20), u.dp(18), u.dp(8), u.dp(8)); if (r.tag != null) { l.setPadding(u.dp(6), u.dp(18), u.dp(8), u.dp(8)); l.addView(icon(Ui.Icon.BACK, "Back", new Runnable() { @Override public void run() { onBackPressed(); } })); } l.addView(u.label(r.a, 27, u.text, true), new LinearLayout.LayoutParams(0, -2, 1));
        if (r.tag == null) { if (tab != BROWSE) l.addView(icon(Ui.Icon.SEARCH, "Search", new Runnable() { @Override public void run() { search(); } })); l.addView(icon(Ui.Icon.DICE, "Surprise me", new Runnable() { @Override public void run() { surprise(); } })); l.addView(icon(Ui.Icon.GEAR, "Settings", new Runnable() { @Override public void run() { go(SETTINGS); } })); } return l;
    }
    private View icon(int k, String name, final Runnable r) { Ui.Icon i = new Ui.Icon(u, k, u.text, 23); i.setContentDescription(name); i.setBackground(u.press(null, 23)); i.setFocusable(true); i.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } }); i.setLayoutParams(new LinearLayout.LayoutParams(u.dp(46), u.dp(46))); if (android.os.Build.VERSION.SDK_INT >= 26) i.setTooltipText(name); return i; }
    private View sectionView(LinearLayout l, Row r) {
        if (l == null) { l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(u.dp(20), u.dp(22), u.dp(12), u.dp(8)); l.addView(u.label("", 18, u.text, true), new LinearLayout.LayoutParams(0, -2, 1)); TextView t = u.label("", 13.5f, u.sub, true); t.setPadding(u.dp(10), u.dp(8), u.dp(8), u.dp(8)); l.addView(t); }
        ((TextView)l.getChildAt(0)).setText(r.a); TextView t = (TextView)l.getChildAt(1); t.setText(r.b); t.setVisibility(r.b.isEmpty() ? View.GONE : View.VISIBLE); t.setTextColor(r.go == null ? u.sub : Ui.ACCENT); t.setBackground(r.go == null ? null : u.press(null, 14)); t.setOnClickListener(r.go); t.setClickable(r.go != null); t.setFocusable(r.go != null); return l;
    }
    final class Rail extends HorizontalScrollView { final LinearLayout in; List<Item> l; Rail() { super(Main.this); setHorizontalScrollBarEnabled(false); setClipToPadding(false); setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS); setPadding(u.dp(20), 0, u.dp(10), 0); in = new LinearLayout(Main.this); addView(in); } }
    private View railView(Rail v, final Row r) {
        if (v == null) v = new Rail(); int n = Math.min(wide ? 18 : 12, r.l.size()); if (v.l != r.l) { v.scrollTo(0, 0); v.l = r.l; } while (v.in.getChildCount() < n) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(u.dp(wide ? 136 : 112), -2); lp.rightMargin = u.dp(10); v.in.addView(new Tile(u), lp); }
        for (int i = 0; i < v.in.getChildCount(); i++) { Tile t = (Tile)v.in.getChildAt(i); if (i >= n) { t.setVisibility(View.GONE); t.item = null; } else put(t, r.l.get(i), r.l); } return v;
    }
    private View gridView(LinearLayout v, Row r, int cols) {
        if (v == null || v.getChildCount() != cols) { v = new LinearLayout(this); v.setPadding(u.dp(15), u.dp(4), u.dp(15), u.dp(6)); for (int i = 0; i < cols; i++) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = lp.rightMargin = u.dp(5); v.addView(new Tile(u), lp); } }
        for (int i = 0; i < cols; i++) put((Tile)v.getChildAt(i), r.n + i < r.l.size() ? r.l.get(r.n + i) : null, r.l); return v;
    }
    private void put(final Tile t, final Item i, final List<Item> l) { t.bind(i, i != null && Store.fav(p, i.id), i != null && here.contains(i.id), i != null && covers > 0 && ((covers & 1) != 0 && i.id.equals(p.getString(Store.HOME, "")) || (covers & 2) != 0 && i.id.equals(p.getString(Store.LOCK, "")))); t.setOnClickListener(i == null ? null : new View.OnClickListener() { @Override public void onClick(View v) { show(i, l); } }); t.setOnLongClickListener(i == null ? null : new View.OnLongClickListener() { @Override public boolean onLongClick(View v) { say(Store.flip(p, i.id) ? "Added to favourites" : "Removed from favourites"); return true; } }); }
    private View pills(Row r) {
        HorizontalScrollView h = new HorizontalScrollView(this); h.setHorizontalScrollBarEnabled(false); h.setClipToPadding(false); h.setPadding(u.dp(20), u.dp(4), u.dp(12), u.dp(4)); LinearLayout l = new LinearLayout(this); h.addView(l);
        for (final Chip c : r.chips) { TextView t = u.label(c.s, 14, c.on ? (u.dark ? 0xFF000000 : 0xFFFFFFFF) : u.text, true); t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(u.dp(38)); t.setPadding(u.dp(15), 0, u.dp(15), 0); t.setBackground(u.press(u.round(c.on ? u.text : u.card, 19, c.on ? 0 : u.line), 19)); t.setFocusable(true); t.setSelected(c.on);
            if (c.dot != 0) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setColor(c.dot); g.setStroke(1, 0x55808080); g.setBounds(0, 0, u.dp(14), u.dp(14)); t.setCompoundDrawables(g, null, null, null); t.setCompoundDrawablePadding(u.dp(8)); } t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { c.r.run(); } }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = u.dp(8); l.addView(t, lp); } return h;
    }
    private View lineView(LinearLayout l, final Row r) {
        if (l == null) { l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(u.dp(20), u.dp(11), u.dp(16), u.dp(11)); LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.addView(u.label("", 16, u.text, true)); TextView s = u.para("", 13.5f, u.sub); s.setPadding(0, u.dp(4), 0, 0); t.addView(s); l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); l.addView(new Ui.Icon(u, Ui.Icon.NEXT, u.sub, 20), new LinearLayout.LayoutParams(u.dp(36), u.dp(36))); l.addView(new Ui.Toggle(u, false, u.dark ? 0xFF3A3A40 : 0xFFD3D3D9)); }
        LinearLayout t = (LinearLayout)l.getChildAt(0); ((TextView)t.getChildAt(0)).setText(r.a); TextView s = (TextView)t.getChildAt(1); s.setText(r.b); s.setVisibility(r.b.isEmpty() ? View.GONE : View.VISIBLE); Ui.Icon i = (Ui.Icon)l.getChildAt(1); i.setVisibility(r.icon >= 0 ? View.VISIBLE : View.GONE); if (r.icon >= 0) i.kind(r.icon, r.icon == Ui.Icon.CHECK ? Ui.ACCENT : u.sub); final Ui.Toggle g = (Ui.Toggle)l.getChildAt(2); g.setVisibility(r.on != null ? View.VISIBLE : View.GONE); if (r.on != null) g.set(r.on);
        l.setBackground(r.go == null ? null : u.press(null, 0)); l.setOnClickListener(r.go == null ? null : new View.OnClickListener() { @Override public void onClick(View v) { if (r.on != null) { r.on = !r.on; g.flip(); } r.go.onClick(v); } }); l.setClickable(r.go != null); l.setFocusable(r.go != null); return l;
    }

    // ---- Home
    private void home(List<Row> o) {
        Row h = new Row(HEAD); h.a = "Wallpapers"; o.add(h); final String err = p.getString(Store.ERROR, null); if (err != null) o.add(line("A wallpaper stopped working", err + "\nTap to clear this.", -1, new View.OnClickListener() { @Override public void onClick(View v) { p.edit().remove(Store.ERROR).apply(); fresh(); } }));
        List<Item> now = using(); if (!now.isEmpty()) { o.add(section("On your phone now", "", null)); o.add(rail(now)); }
        Row b = new Row(PILLS); b.chips = new ArrayList<Chip>(); for (final Map.Entry<String, Integer> e : cat.count('b', new Catalog.Pick()).entrySet()) b.chips.add(new Chip(e.getKey(), false, 0, new Runnable() { @Override public void run() { browse(e.getKey(), "", false); } })); o.add(b);
        if (!cat.engines.isEmpty()) b.chips.add(new Chip("Interactive", false, 0, new Runnable() { @Override public void run() { interactive(); } })); o.add(section("New", "See all", new Runnable() { @Override public void run() { browse("", "", true); } })); o.add(rail(cat.newest(cat.all, 40)));
        final Pics pics = Pics.get(this); final List<Item> left = pics.left(cat.all); if (pics.saving >= 0) o.add(line("Saving previews: " + pics.saving + " of " + pics.saveOf, "", -1, null)); else if (left.size() > 20 && !p.getBoolean("nosave", false)) { long z = 0; for (Item i : left) z += i.previewSize > 0 ? i.previewSize : 60000; o.add(line("Browse with no internet", "Save the " + left.size() + " previews that aren't in the app, about " + Item.bytes(z) + ". This line then goes away.", Ui.Icon.DOWN, new View.OnClickListener() { @Override public void onClick(View v) { pics.saveAll(left, new Runnable() { @Override public void run() { if (!isDestroyed() && tab == HOME && (pics.saving < 0 || pics.saving % 10 == 0)) pages[HOME].fill(); } }); pages[HOME].fill(); } })); }
        if (!cat.engines.isEmpty()) { o.add(section("Interactive", "", null)); o.add(line(cat.engines.size() + " wallpapers with an engine of their own", "Pixel New Horizons, ColorOS Hawa Mahal, Xiaomi Super Wallpapers and more. They're apps, not videos.", Ui.Icon.NEXT, new View.OnClickListener() { @Override public void onClick(View v) { interactive(); } })); }
        for (final String s : cat.count('b', new Catalog.Pick()).keySet()) { List<Item> l = cat.of(s); if (l.size() < 3) continue; o.add(section(s, "All " + l.size(), new Runnable() { @Override public void run() { browse(s, "", false); } })); o.add(rail(l)); }
        if (!cat.sets.isEmpty()) { int n = 0; for (Catalog.Link k : cat.sets) n += k.count; o.add(section("More stock", "", null)); o.add(line(cat.sets.size() + " sets on other sites", n + " live wallpapers, most of them on PhWalls. Its rules don't let an app copy them, so each set opens on its own page here. What you download there lands in Saved.", Ui.Icon.NEXT, new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(Main.this, Sets.class)); } })); }
    }
    private void interactive() { startActivity(new Intent(this, Sets.class).putExtra("engines", true)); }
    private List<Item> using() { ArrayList<Item> l = new ArrayList<Item>(); for (int i = 0; i < 2; i++) if ((covers & (i + 1)) != 0) { Item x = cat.item(this, p.getString(i == 0 ? Store.HOME : Store.LOCK, "")); if (x == null) x = cat.item(this, p.getString(Store.HOME, "")); if (x != null && !l.contains(x)) l.add(x); } return l; }

    // ---- Browse
    private void browse(List<Row> o, int cols) {
        Row f = new Row(PILLS); f.chips = new ArrayList<Chip>(); if (!pick.none()) f.chips.add(new Chip("Clear", false, 0, new Runnable() { @Override public void run() { clear(); fill(); } }));
        f.chips.add(new Chip("New", pick.fresh, 0, new Runnable() { @Override public void run() { pick.fresh = !pick.fresh; fill(); } })); String[][] k = {{"Brand", pick.brand}, {maker() ? "Phone" : "Kind", pick.phone}, {"Colour", cap(pick.colour)}, {"Mood", pick.mood}}; for (final String[] x : k) f.chips.add(new Chip(x[1].isEmpty() ? x[0] : x[1], !x[1].isEmpty() || open.equals(x[0]), 0, new Runnable() { @Override public void run() { open = open.equals(x[0]) ? "" : x[0]; fill(); } })); o.add(f);
        if (!open.isEmpty()) o.add(choices()); List<Item> l = cat.find(pick); final Row note = note(l.isEmpty() ? "Nothing matches. Try fewer filters." : l.size() + (l.size() == 1 ? " wallpaper" : " wallpapers")); o.add(note); grid(o, l, cols);
        String[] w = pick.words.trim().toLowerCase(java.util.Locale.ROOT).split("\\s+"); if (pick.phone.isEmpty() && pick.colour.isEmpty() && pick.mood.isEmpty() && !pick.fresh && !(pick.brand.isEmpty() && pick.words.trim().isEmpty())) { boolean first = true; for (final Catalog.Link x0 : cat.sets) { String hay = (x0.by + " " + x0.title).toLowerCase(java.util.Locale.ROOT); boolean ok = pick.brand.isEmpty() || pick.brand.equals(x0.by); for (String x : w) ok &= hay.contains(x); if (!ok) continue; if (first) { if (l.isEmpty()) note.a = "None to download here, but these open on their own page."; o.add(section("On other sites", "", null)); first = false; } o.add(line(x0.title, x0.count + (x0.count == 1 ? " live wallpaper" : " live wallpapers") + ", on its own page", Ui.Icon.NEXT, new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(Main.this, Page.class).putExtra("url", x0.url).putExtra("name", x0.title).putExtra("tip", x0.tip)); } })); } }
    }
    /** Is a phone maker chosen, or no brand at all? */
    private boolean maker() { if (pick.brand.isEmpty()) return true; for (Item i : cat.all) if (i.brand.equals(pick.brand)) return i.stock(); return true; }
    private static String cap(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1); }
    private void fill() { pages[BROWSE].fill(); }
    private Row choices() {
        Row r = new Row(PILLS); r.chips = new ArrayList<Chip>(); final String w = open;
        if (w.equals("Colour")) for (int i = 0; i < Catalog.COLOURS.length; i++) { final String s = Catalog.COLOURS[i]; r.chips.add(new Chip(cap(s), s.equals(pick.colour), Catalog.SWATCH[i], new Runnable() { @Override public void run() { pick.colour = s.equals(pick.colour) ? "" : s; fill(); } })); }
        else if (w.equals("Mood")) for (final String s : Catalog.MOODS) r.chips.add(new Chip(s, s.equals(pick.mood), 0, new Runnable() { @Override public void run() { pick.mood = s.equals(pick.mood) ? "" : s; fill(); } }));
        else for (final Map.Entry<String, Integer> e : cat.count(w.equals("Brand") ? 'b' : 'p', pick).entrySet()) { final String s = e.getKey(); boolean on = s.equals(w.equals("Brand") ? pick.brand : pick.phone); r.chips.add(new Chip(s + "  " + e.getValue(), on, 0, new Runnable() { @Override public void run() { if (w.equals("Brand")) { pick.brand = s.equals(pick.brand) ? "" : s; pick.phone = ""; } else pick.phone = s.equals(pick.phone) ? "" : s; fill(); } })); } return r;
    }
    /** The title and the search box. They stay put while the list under them changes, so no typed letter is lost. */
    private EditText box; private LinearLayout finder; private View finder() {
            box = new EditText(this); box.setHint("Search 'S25', 'blue', 'jellyfish'"); box.setHintTextColor(u.sub); box.setTextColor(u.text); box.setTextSize(16); box.setSingleLine(true); box.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH | android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN); box.setBackground(u.round(u.card, 22, u.line)); box.setPadding(u.dp(18), 0, u.dp(18), 0); box.setText(pick.words);
            box.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {} @Override public void onTextChanged(CharSequence s, int a, int b, int c) {} @Override public void afterTextChanged(Editable s) { if (s.toString().equals(pick.words)) return; pick.words = s.toString(); box.removeCallbacks(late); box.postDelayed(late, 120); } });
        Row h = new Row(HEAD); h.a = "Browse"; LinearLayout top = finder = new LinearLayout(this); top.setOrientation(LinearLayout.VERTICAL); top.addView(head(h)); FrameLayout f = new FrameLayout(this); f.setPadding(u.dp(20), u.dp(4), u.dp(20), u.dp(8)); f.addView(box, new FrameLayout.LayoutParams(-1, u.dp(46))); top.addView(f); return top;
    }
    private final Runnable late = new Runnable() { @Override public void run() { if (pages[BROWSE] != null) pages[BROWSE].fill(); } };
    private void focus() { box.postDelayed(new Runnable() { @Override public void run() { box.requestFocus(); ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(box, 0); } }, 60); }

    private String day(String t) { try { java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", java.util.Locale.ROOT); f.setTimeZone(java.util.TimeZone.getTimeZone("UTC")); return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(f.parse(t)); } catch (java.text.ParseException e) { return t; } }

    // ---- Saved
    private void kept(List<Row> o, int cols) {
        Row h = new Row(HEAD); h.a = "Saved"; o.add(h); Row t = new Row(PILLS); t.chips = new ArrayList<Chip>(); t.chips.add(new Chip("Favourites", !saved, 0, new Runnable() { @Override public void run() { saved = false; pages[SAVED].fill(); } })); t.chips.add(new Chip("On this phone", saved, 0, new Runnable() { @Override public void run() { saved = true; pages[SAVED].fill(); } })); o.add(t); List<Item> l = new ArrayList<Item>(); int ready = 0;
        for (String s : saved ? Store.have(this) : Store.favs(p)) { Item i = cat.item(this, s); if (i != null) { l.add(i); if (here.contains(s)) ready++; } }
        if (!saved) { Row d = line("New one every day", "Your home screen moves to the next favourite each morning. It uses the ones you've downloaded" + (ready > 0 ? ": " + ready + " so far." : "."), -1, new View.OnClickListener() { @Override public void onClick(View v) { Store.startDaily(p, !p.getBoolean(Store.DAILY, false)); } }); d.on = p.getBoolean(Store.DAILY, false); o.add(d); if (l.isEmpty()) o.add(note("Tap the heart on a wallpaper to keep it here.")); }
        else { o.add(line("Add a video from your phone", "Any clip can be your wallpaper.", Ui.Icon.PLUS, new View.OnClickListener() { @Override public void onClick(View v) { try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*"), ADD); } catch (ActivityNotFoundException e) { say("No file picker on this phone."); } } })); o.add(note(l.isEmpty() ? "Nothing downloaded yet." : l.size() + " downloaded, " + Item.bytes(Store.used(this)))); }
        grid(o, l, cols);
    }
    @Override protected void onActivityResult(int q, int ok, Intent d) {
        super.onActivityResult(q, ok, d); if (q != ADD || ok != RESULT_OK || d == null || d.getData() == null) return; final Uri uri = d.getData(); say("Adding your video");
        new Thread() { @Override public void run() {
            final String id = "own-" + System.currentTimeMillis(); File tmp = new File(Store.dir(Main.this), id + ".part"), out = new File(Store.dir(Main.this), id + ".mp4"); InputStream in = null; FileOutputStream o = null; boolean good = false; String name = "My video"; android.database.Cursor cu = null; try { cu = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null); if (cu != null && cu.moveToFirst() && cu.getString(0) != null) name = cu.getString(0).replaceAll("\\.[A-Za-z0-9]{2,4}$", ""); } catch (RuntimeException e) { /* keeps the plain name */ } finally { if (cu != null) cu.close(); }
            android.media.MediaExtractor ex = new android.media.MediaExtractor(); try { in = getContentResolver().openInputStream(uri); o = new FileOutputStream(tmp); byte[] b = new byte[1<<16]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); o.close(); ex.setDataSource(tmp.getPath()); android.media.MediaFormat m = Clip.track(ex); good = m != null && tmp.renameTo(out); if (good) p.edit().putString("name_" + id, name).putInt("w_" + id, m.getInteger("width")).putInt("h_" + id, m.getInteger("height")).commit(); } catch (Exception e) { good = false; } finally { ex.release(); Net.shut(in); Net.shut(o); if (!good) tmp.delete(); }
            final boolean g = good; runOnUiThread(new Runnable() { @Override public void run() { if (isDestroyed()) return; if (!g) { say("That video can't be played on this phone."); return; } look(); fresh(); Item i = cat.item(Main.this, id); if (i != null) show(i, Collections.singletonList(i)); } });
        } }.start();
    }

    // ---- Settings
    private void settings(final List<Row> o) {
        Row h = new Row(HEAD); h.a = "Settings"; h.tag = this; o.add(h); o.add(section("Look", "", null)); Row t = new Row(PILLS); t.chips = new ArrayList<Chip>(); String now = p.getString(Store.THEME, "dark"); for (final String[] s : new String[][]{{"Black", "dark"}, {"Light", "light"}, {"Same as phone", "auto"}}) t.chips.add(new Chip(s[0], s[1].equals(now), 0, new Runnable() { @Override public void run() { p.edit().putString(Store.THEME, s[1]).commit(); recreate(); } })); o.add(t);
        o.add(section("Wallpaper", "", null)); Row a = line("Slide with home pages", "Wide videos move a little as you swipe between home pages.", -1, flip(Store.SLIDE, true)); a.on = p.getBoolean(Store.SLIDE, true); o.add(a); Row s = line("Black strip on a monitor", "Keeps the taskbar area black when the phone is on a big screen.", -1, flip(Store.STRIP, true)); s.on = p.getBoolean(Store.STRIP, true); o.add(s);
        o.add(section("Previews", "", null)); final Pics pics = Pics.get(this); List<Item> left = pics.left(cat.all); long z = 0; for (Item i : left) z += i.previewSize > 0 ? i.previewSize : 60000; final List<Item> lf = left;
        if (pics.saving >= 0) o.add(line("Saving previews: " + pics.saving + " of " + pics.saveOf, "Tap to stop.", -1, new View.OnClickListener() { @Override public void onClick(View v) { pics.stopSaving(); pages[SETTINGS].fill(); } })); else if (left.isEmpty()) o.add(line("Every preview is saved", "You can browse the whole list with no internet.", Ui.Icon.CHECK, null)); else o.add(line("Save every preview", left.size() + " pictures, about " + Item.bytes(z) + ". After that you can browse the whole list with no internet.", Ui.Icon.DOWN, new View.OnClickListener() { @Override public void onClick(View v) { pics.saveAll(lf, new Runnable() { @Override public void run() { if (!isDestroyed() && tab == SETTINGS) pages[SETTINGS].fill(); } }); pages[SETTINGS].fill(); } }));
        o.add(section("Catalogue", "", null)); o.add(line(cat.all.size() + " wallpapers", "List from " + day(cat.updated) + ". Tap to look for new ones.", Ui.Icon.NEXT, new View.OnClickListener() { @Override public void onClick(View v) { renew(true); } }));
        o.add(line("Where they come from", "Sources, credits and licences.", Ui.Icon.NEXT, new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(Main.this, Sets.class).putExtra("credits", true)); } })); String ver = ""; try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { /* shown without a number */ } o.add(note("Vantage " + ver));
    }
    private View.OnClickListener flip(final String k, final boolean def) { return new View.OnClickListener() { @Override public void onClick(View v) { p.edit().putBoolean(k, !p.getBoolean(k, def)).apply(); } }; }
}
