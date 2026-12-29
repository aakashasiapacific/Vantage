package app.vantage;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** One wallpaper in a list: its picture, its name, and small marks. Drawn as a single view so long lists stay fast. */
final class Tile extends View implements Pics.Got {
    static final float SHAPE = 1.96f; Item item; private Bitmap pic; private final Ui u; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG); private final TextPaint t1 = new TextPaint(Paint.ANTI_ALIAS_FLAG), t2 = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Path heart = new Path(), tick = new Path();
    private String a = "", b = ""; private CharSequence ca, cb; private int fit = -1; private boolean fav, here, used; private Shader tone; private final int cap; private final float rad;
    Tile(Ui u) {
        super(u.c); this.u = u; cap = u.dp(38); rad = u.dp(16); t1.setColor(u.text); t1.setTypeface(Ui.MED); t2.setColor(u.sub); float s = u.c.getResources().getDisplayMetrics().scaledDensity; t1.setTextSize(12.5f*s); t2.setTextSize(11.5f*s); q.setStyle(Paint.Style.STROKE); setFocusable(true); setClickable(true);
        setForeground(new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, u.round(-1, 16, 0)), 0, 0, 0, cap)); Ui.Icon.shape(heart, Ui.Icon.HEARTED); Ui.Icon.shape(tick, Ui.Icon.CHECK);
    }
    void bind(Item i, boolean fav, boolean here, boolean used) {
        this.fav = fav; this.here = here; this.used = used; if (i != item) { item = i; fit = -1; tone = null; pic = null; if (i != null) { a = i.title; String z = Item.bytes(i.size); b = here ? "On your phone" : i.heavy() ? "From " + Item.bytes(i.loopSize(Loads.CUT, false)) : z; pic = Pics.get(u.c).ready(i.id); if (pic == null) Pics.get(u.c).want(i, this, this); } } else if (i != null) { String n = here ? "On your phone" : i.heavy() ? "From " + Item.bytes(i.loopSize(Loads.CUT, false)) : Item.bytes(i.size); if (!n.equals(b)) { b = n; fit = -1; } if (pic == null) { pic = Pics.get(u.c).ready(i.id); if (pic == null) Pics.get(u.c).want(i, this, this); } }
        setVisibility(i == null ? INVISIBLE : VISIBLE); if (i != null) setContentDescription(a + ", " + i.brand + " " + i.under() + ", " + b + (fav ? ", favourite" : "") + (used ? ", in use" : "")); invalidate();
    }
    @Override public void pic(String id, Bitmap b) { if (item != null && item.id.equals(id)) { pic = b; invalidate(); } }
    @Override protected void onMeasure(int w, int h) { int x = MeasureSpec.getSize(w); setMeasuredDimension(x, Math.round(x*SHAPE) + cap); }
    @Override protected void onDraw(Canvas g) {
        if (item == null) return; int w = getWidth(), h = getHeight() - cap;
        if (pic != null) { BitmapShader s = new BitmapShader(pic, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); float k = Math.max(w/(float)pic.getWidth(), h/(float)pic.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((w-pic.getWidth()*k)/2, (h-pic.getHeight()*k)/2); s.setLocalMatrix(m); p.setShader(s); }
        else { if (tone == null) tone = new LinearGradient(0, 0, 0, h, item.tones, null, Shader.TileMode.CLAMP); p.setShader(tone); }
        g.drawRoundRect(0, 0, w, h, rad, rad, p); boolean f = isFocused() || used; float s = f ? u.dp(2.5f) : Math.max(1, u.d*.75f); q.setStrokeWidth(s); q.setColor(used ? Ui.ACCENT : f ? u.text : u.dark ? 0x1CFFFFFF : 0x16000000); g.drawRoundRect(s/2, s/2, w-s/2, h-s/2, rad-s/2, rad-s/2, q);
        if (fav) mark(g, heart, w - u.dp(24), u.dp(8), Paint.Style.FILL); if (here) mark(g, tick, w - u.dp(24), h - u.dp(24), Paint.Style.STROKE);
        if (fit != w) { fit = w; ca = TextUtils.ellipsize(a, t1, w - u.dp(4), TextUtils.TruncateAt.END); cb = TextUtils.ellipsize(b, t2, w - u.dp(4), TextUtils.TruncateAt.END); }
        g.drawText(ca, 0, ca.length(), u.dp(2), h + u.dp(16), t1); t2.setColor(used ? Ui.ACCENT : u.sub); CharSequence x = used ? "In use" : cb; g.drawText(x, 0, x.length(), u.dp(2), h + u.dp(31), t2);
    }
    private void mark(Canvas g, Path m, float x, float y, Paint.Style st) { g.save(); g.translate(x, y); float s = u.dp(16)/24f; p.setShader(null); p.setColor(0x66000000); g.drawCircle(u.dp(8), u.dp(8), u.dp(11), p); g.scale(s, s); p.setColor(0xFFFFFFFF); p.setStyle(st); p.setStrokeWidth(2.4f); p.setStrokeCap(Paint.Cap.ROUND); g.drawPath(m, p); p.setStyle(Paint.Style.FILL); g.restore(); }
    @Override protected void onFocusChanged(boolean on, int d, android.graphics.Rect r) { super.onFocusChanged(on, d, r); invalidate(); }
}
