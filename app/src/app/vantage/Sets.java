package app.vantage;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** A plain list: the stock sets that open on their own pages, or the credits. */
public class Sets extends Activity {
    private Ui u; private final List<Catalog.Link> l = new ArrayList<Catalog.Link>();
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); u = new Ui(this, Ui.dark(this)); Ui.bars(this, u.dark, u.bg); final boolean credits = getIntent().getBooleanExtra("credits", false), engines = getIntent().getBooleanExtra("engines", false); Catalog c = Catalog.get(this); if (credits) credits(c); else l.addAll(engines ? c.engines : c.sets);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); final LinearLayout h = new LinearLayout(this); h.setGravity(Gravity.CENTER_VERTICAL); Ui.Icon i = new Ui.Icon(u, Ui.Icon.BACK, u.text, 24); i.setContentDescription("Back"); i.setFocusable(true); i.setBackground(u.press(null, 23)); i.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } }); h.addView(i, new LinearLayout.LayoutParams(u.dp(48), u.dp(48))); h.addView(u.label(credits ? "Where they come from" : engines ? "Interactive" : "More stock", 21, u.text, true)); root.addView(h);
        final ListView v = new ListView(this); v.setDivider(null); v.setSelector(new android.graphics.drawable.ColorDrawable(0)); v.setVerticalScrollBarEnabled(false); v.setClipToPadding(false); v.setItemsCanFocus(true); root.addView(v, new LinearLayout.LayoutParams(-1, 0, 1)); setContentView(root);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View x, WindowInsets w) { h.setPadding(w.getSystemWindowInsetLeft() + u.dp(6), w.getSystemWindowInsetTop() + u.dp(10), u.dp(16), u.dp(10)); v.setPadding(w.getSystemWindowInsetLeft(), 0, w.getSystemWindowInsetRight(), w.getSystemWindowInsetBottom() + u.dp(16)); return w; } });
        v.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return l.size(); } @Override public Object getItem(int n) { return l.get(n); } @Override public long getItemId(int n) { return n; }
            @Override public View getView(int n, View old, ViewGroup g) {
                LinearLayout r = (LinearLayout)old; if (r == null) { r = new LinearLayout(Sets.this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(u.dp(20), u.dp(12), u.dp(14), u.dp(12)); LinearLayout t = new LinearLayout(Sets.this); t.setOrientation(LinearLayout.VERTICAL); t.addView(u.label("", 16, u.text, true)); TextView s = u.para("", 13.5f, u.sub); s.setPadding(0, u.dp(5), 0, 0); t.addView(s); r.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); r.addView(new Ui.Icon(u, Ui.Icon.NEXT, u.sub, 20), new LinearLayout.LayoutParams(u.dp(36), u.dp(36))); r.setFocusable(true); }
                final Catalog.Link k = l.get(n); LinearLayout t = (LinearLayout)r.getChildAt(0); ((TextView)t.getChildAt(0)).setText(k.title); ((TextView)t.getChildAt(1)).setText(credits || engines ? k.note : k.by + "  ·  " + k.count + (k.count == 1 ? " live wallpaper" : " live wallpapers") + (k.note.isEmpty() ? "" : "  ·  " + k.note)); r.getChildAt(1).setVisibility(k.url.isEmpty() ? View.GONE : View.VISIBLE); r.setBackground(k.url.isEmpty() ? null : u.press(null, 0));
                r.setOnClickListener(k.url.isEmpty() ? null : new View.OnClickListener() { @Override public void onClick(View x) { if (engines) startActivity(new Intent(Sets.this, Engine.class).putExtra("t", k.title)); else if (credits || k.url.startsWith("https://t.me/")) try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(k.url))); } catch (android.content.ActivityNotFoundException e) { /* no browser */ } else startActivity(new Intent(Sets.this, Page.class).putExtra("url", k.url).putExtra("name", k.title).putExtra("tip", k.tip)); } }); return r;
            }
        });
    }
    private void add(String t, String n, String url) { Catalog.Link k = new Catalog.Link(); k.title = t; k.note = n; k.url = url; l.add(k); }
    private void credits(Catalog c) {
        int st = 0, ap = 0, op = 0; for (Item i : c.all) if (i.stock()) st++; else if (i.brand.equals("Apple TV")) ap++; else op++;
        add("Phone makers", st + " stock live wallpapers, each belonging to its maker. The app links to Binary Cores, which offers them, and copies nothing.", "https://binarycores.com/wallpapers/"); add("Apple", ap + " Apple TV aerial videos, from Apple's own server. They belong to Apple.", ""); add("Open videos", op + " videos of space and nature from ESO, ESA/Webb, NOIRLab, NASA, Dareful and others, free to use with credit. Each one's credit and licence are on its own page here.", ""); add("PhWalls", "Its sets open on its own pages.", "https://phwalls.com"); add("Internet Archive", "A few Sony sets open in their folders there.", "https://archive.org/details/SonyXperiaMedia");
        add("Not affiliated", "Vantage isn't made or approved by any of these companies. Names are used only to say where a wallpaper comes from.", ""); java.util.TreeSet<String> s = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER); for (Item i : c.all) if (!i.credit.isEmpty()) s.add(i.credit + (i.licence.isEmpty() ? "" : ", " + i.licence)); StringBuilder b = new StringBuilder(); for (String x : s) b.append(b.length() > 0 ? "\n" : "").append(x); if (b.length() > 0) add("Credits", b.toString(), "");
    }
}
