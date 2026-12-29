package app.vantage;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** A wallpaper that is an app of its own: what it does, what is known about it, and where to see it and get it. */
public class Engine extends Activity {
    private Ui u; private LinearLayout box;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); u = new Ui(this, Ui.dark(this)); Ui.bars(this, u.dark, u.bg); Catalog.Link k = null; String t = getIntent().getStringExtra("t"); for (Catalog.Link x : Catalog.get(this).engines) if (x.title.equals(t)) k = x; if (k == null) { finish(); return; }
        ScrollView sc = new ScrollView(this); sc.setBackgroundColor(u.bg); sc.setFillViewport(true); LinearLayout mid = new LinearLayout(this); mid.setGravity(Gravity.CENTER_HORIZONTAL); box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); mid.addView(box, new LinearLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels, u.dp(620)), -2)); sc.addView(mid); setContentView(sc);
        Ui.Icon i = new Ui.Icon(u, Ui.Icon.BACK, u.text, 24); i.setContentDescription("Back"); i.setFocusable(true); i.setBackground(u.press(null, 23)); i.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } }); LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(u.dp(48), u.dp(48)); il.leftMargin = -u.dp(12); box.addView(i, il);
        TextView a = u.label(k.title, 27, u.text, true); a.setMaxLines(3); a.setPadding(0, u.dp(18), 0, 0); box.addView(a); if (!k.by.isEmpty()) { TextView s = u.label(k.by, 15, u.sub, false); s.setPadding(0, u.dp(6), 0, 0); box.addView(s); }
        part("What it does", k.note); part("On your phone", k.works); part("Before you install", "It's an app from outside the Play Store, so Android asks you to allow it. After that, set it from Android's own live wallpaper list. Vantage can't dim it or slow it down.");
        View gap = new View(this); box.addView(gap, new LinearLayout.LayoutParams(-1, u.dp(14))); if (!k.see.isEmpty()) go("See it moving", k.see, true); go(k.label, k.url, k.see.isEmpty()); if (!k.more.isEmpty()) go("Read the XDA thread", k.more, false);
        sc.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets w) { box.setPadding(u.dp(20) + w.getSystemWindowInsetLeft(), w.getSystemWindowInsetTop() + u.dp(10), u.dp(20) + w.getSystemWindowInsetRight(), w.getSystemWindowInsetBottom() + u.dp(24)); return w; } });
    }
    private void part(String a, String s) { if (s.isEmpty()) return; TextView h = u.label(a, 13.5f, u.sub, true); h.setPadding(0, u.dp(24), 0, u.dp(6)); box.addView(h); box.addView(u.para(s, 16, u.text)); }
    private void go(String s, final String url, boolean main) { TextView t = u.button(s, main); t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (ActivityNotFoundException e) { Toast.makeText(Engine.this, "No browser on this phone.", Toast.LENGTH_SHORT).show(); } } }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = u.dp(10); box.addView(t, lp); }
}
