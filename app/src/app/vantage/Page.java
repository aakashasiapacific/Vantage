package app.vantage;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A set's own page. The person picks and downloads there; the file lands in Saved instead of a folder. */
public class Page extends Activity implements Loads.On {
    private Ui u; private WebView w; private TextView foot; private String name; private String mine = "";
    @SuppressLint("SetJavaScriptEnabled") @Override protected void onCreate(Bundle b) {
        super.onCreate(b); u = new Ui(this, Ui.dark(this)); Ui.bars(this, u.dark, u.bg); final String url = getIntent().getStringExtra("url"); name = getIntent().getStringExtra("name"); if (url == null || !url.startsWith("https://")) { finish(); return; }
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); final LinearLayout h = new LinearLayout(this); h.setGravity(Gravity.CENTER_VERTICAL); h.addView(icon(Ui.Icon.CLOSE, "Close", new Runnable() { @Override public void run() { finish(); } })); LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); TextView a = u.label(name, 16, u.text, true); a.setSingleLine(true); t.addView(a); TextView s = u.label(Uri.parse(url).getHost(), 12.5f, u.sub, false); s.setPadding(0, u.dp(3), 0, 0); t.addView(s); h.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); h.addView(icon(Ui.Icon.OUT, "Open in browser", new Runnable() { @Override public void run() { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(w.getUrl() == null ? url : w.getUrl()))); } catch (android.content.ActivityNotFoundException e) { /* no browser */ } } })); root.addView(h);
        w = new WebView(this); root.addView(w, new LinearLayout.LayoutParams(-1, 0, 1)); String tip = getIntent().getStringExtra("tip"); foot = u.para(tip == null || tip.isEmpty() ? "Open a live wallpaper and download it there. It then shows up in Saved." : tip, 13.5f, u.sub); foot.setPadding(u.dp(20), u.dp(12), u.dp(20), u.dp(12)); root.addView(foot); setContentView(root);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) { h.setPadding(i.getSystemWindowInsetLeft() + u.dp(6), i.getSystemWindowInsetTop() + u.dp(6), i.getSystemWindowInsetRight() + u.dp(6), u.dp(6)); foot.setPadding(u.dp(20), u.dp(12), u.dp(20), i.getSystemWindowInsetBottom() + u.dp(12)); return i; } });
        WebSettings g = w.getSettings(); g.setJavaScriptEnabled(true); g.setDomStorageEnabled(true); g.setSupportMultipleWindows(false); g.setAllowFileAccess(false); g.setAllowContentAccess(false); g.setMediaPlaybackRequiresUserGesture(true); w.setBackgroundColor(u.bg);
        w.setWebViewClient(new WebViewClient() { @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) { Uri x = q.getUrl(); if ("tg".equals(x.getScheme()) && q.hasGesture()) try { startActivity(new Intent(Intent.ACTION_VIEW, x)); } catch (android.content.ActivityNotFoundException e) { /* no Telegram here */ } if (!"https".equals(x.getScheme())) return true; String end = String.valueOf(x.getPath()).toLowerCase(java.util.Locale.ROOT); if (q.isForMainFrame() && (end.endsWith(".mp4") || end.endsWith(".mov") || end.endsWith(".webm"))) { take(x.toString(), w.getSettings().getUserAgentString(), null, "video/mp4", 0); return true; } String host = String.valueOf(x.getHost()), mine = String.valueOf(Uri.parse(url).getHost()); if (host.equals(mine) || host.endsWith("." + mine)) return false; if (!q.hasGesture()) return true; try { startActivity(new Intent(Intent.ACTION_VIEW, x)); } catch (android.content.ActivityNotFoundException e) { /* no browser */ } return true; } });
        w.setDownloadListener(new DownloadListener() { @Override public void onDownloadStart(String link, String agent, String how, String type, long size) { take(link, agent, how, type, size); } }); Loads.on(this); w.loadUrl(url);
    }
    private View icon(int k, String n, final Runnable r) { Ui.Icon i = new Ui.Icon(u, k, u.text, 22); i.setContentDescription(n); i.setFocusable(true); i.setBackground(u.press(null, 23)); i.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } }); i.setLayoutParams(new LinearLayout.LayoutParams(u.dp(46), u.dp(46))); return i; }
    /** The page offers a file: save it here as the browser would, for this person, once. */
    private void take(String link, String agent, String how, String type, long size) {
        String f = android.webkit.URLUtil.guessFileName(link, how, type); if (!link.startsWith("https://")) { foot.setText("This page hands over its file in a way the app can't catch. Use the button at the top right to open it in your browser, download it there, then add it under Saved."); return; }
        if (type != null && type.startsWith("image/")) { foot.setText("That one is a still picture. Live wallpapers are the ones with a play button."); return; } Item i = new Item(); i.id = "page-" + System.currentTimeMillis(); i.title = f.replaceAll("\\.[A-Za-z0-9]{2,4}$", "").replace('-', ' ').replace('_', ' '); i.phone = name; i.group = "Yours"; i.size = size; i.loop = Item.FADE;
        Loads.Load l = new Loads.Load(); l.item = i; l.url = link; l.total = size; l.cookie = CookieManager.getInstance().getCookie(link); l.agent = agent; l.from = w.getUrl(); mine = i.id; Loads.start(this, l);
    }
    @Override public void load(final Loads.Load l) { if (!l.item.id.equals(mine)) return; if (l.state == Loads.DONE) { foot.setText("Saved. Tap here to see it."); foot.setTextColor(Ui.ACCENT); foot.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(Page.this, Show.class).putExtra("id", l.item.id)); } }); } else foot.setText(l.state == Loads.FAIL ? l.why : "Downloading " + Item.bytes(l.done) + (l.total > 0 ? " of " + Item.bytes(l.total) : "")); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (w != null && w.canGoBack()) w.goBack(); else super.onBackPressed(); }
    @Override protected void onPause() { super.onPause(); if (w != null) w.onPause(); } @Override protected void onResume() { super.onResume(); if (w != null) w.onResume(); }
    @Override protected void onDestroy() { Loads.off(this); if (w != null) { w.destroy(); w = null; } super.onDestroy(); }
}
