package app.vantage;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

/** Colours, text styles and the few controls the app uses. Flat, no shadows. */
final class Ui {
    static final int ACCENT = 0xFFD97757; static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    final Context c; final boolean dark; final int bg, card, line, text, sub; final float d;
    Ui(Context c, boolean dark) { this.c = c; this.dark = dark; d = c.getResources().getDisplayMetrics().density; if (c instanceof android.app.Activity) Item.tall = c.getResources().getDisplayMetrics().heightPixels > c.getResources().getDisplayMetrics().widthPixels; bg = dark ? 0xFF000000 : 0xFFF7F7F9; card = dark ? 0xFF141417 : 0xFFFFFFFF; line = dark ? 0xFF26262B : 0xFFE1E1E6; text = dark ? 0xFFF5F5F7 : 0xFF111114; sub = dark ? 0xFF9A9AA2 : 0xFF5F5F67; }
    static boolean dark(Context c) { String t = Store.of(c).getString(Store.THEME, "dark"); return "auto".equals(t) ? (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES : !"light".equals(t); }
    int dp(float x) { return Math.round(x*d); }
    TextView label(CharSequence s, float sp, int col, boolean med) { TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(col); t.setIncludeFontPadding(false); if (med) t.setTypeface(MED); return t; }
    TextView para(CharSequence s, float sp, int col) { TextView t = label(s, sp, col, false); t.setLineSpacing(dp(3), 1); return t; }
    Drawable round(int fill, float r, int stroke) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(r)); if (stroke != 0) g.setStroke(Math.max(1, dp(1)), stroke); return g; }
    Drawable press(Drawable base, float r) { return new RippleDrawable(ColorStateList.valueOf(dark ? 0x22FFFFFF : 0x18000000), base, round(0xFFFFFFFF, r, 0)); }
    TextView button(String s, boolean main) { TextView t = label(s, 15, main ? 0xFF000000 : 0xFFF5F5F7, true); t.setGravity(android.view.Gravity.CENTER); t.setPadding(dp(18), 0, dp(18), 0); t.setSingleLine(true); t.setMinHeight(dp(48)); t.setBackground(new RippleDrawable(ColorStateList.valueOf(main ? 0x22000000 : 0x22FFFFFF), round(main ? 0xFFFFFFFF : 0xFF2A2A30, 24, 0), round(-1, 24, 0))); return t; }
    static void bars(Activity a, boolean lightIcons, int col) {
        a.getWindow().setStatusBarColor(0); a.getWindow().setNavigationBarColor(0); a.getWindow().getDecorView().setBackgroundColor(col); if (Build.VERSION.SDK_INT >= 29) a.getWindow().setNavigationBarContrastEnforced(false);
        a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | (lightIcons ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
    }

    /** Line icons, drawn on a 24 grid. */
    static final class Icon extends View {
        static final int BACK = 0, PLUS = 1, TUNE = 2, NEXT = 3, CHECK = 4, SEARCH = 5, HEART = 6, HEARTED = 7, DICE = 8, GEAR = 9, HOME = 10, GRID = 11, SAVED = 12, CLOSE = 13, OUT = 14, DOWN = 15; private int k; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final float size; private final Path q = new Path();
        Icon(Ui u, int kind, int col, float sizeDp) { super(u.c); size = u.dp(sizeDp); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); kind(kind, col); }
        void kind(int x, int col) { k = x; p.setColor(col); shape(q, k); p.setStyle(k == HEARTED ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE); invalidate(); }
        static void shape(Path q, int k) {
            q.reset(); switch (k) {
                case BACK: q.moveTo(15, 5); q.lineTo(8, 12); q.lineTo(15, 19); break; case NEXT: q.moveTo(9.5f, 6); q.lineTo(15.5f, 12); q.lineTo(9.5f, 18); break; case PLUS: q.moveTo(12, 5); q.lineTo(12, 19); q.moveTo(5, 12); q.lineTo(19, 12); break; case CHECK: q.moveTo(5, 12.5f); q.lineTo(10, 17.5f); q.lineTo(19, 7); break; case CLOSE: q.moveTo(6, 6); q.lineTo(18, 18); q.moveTo(18, 6); q.lineTo(6, 18); break;
                case TUNE: q.moveTo(4, 8); q.lineTo(12.6f, 8); q.moveTo(17.4f, 8); q.lineTo(20, 8); q.addCircle(15, 8, 2.4f, Path.Direction.CW); q.moveTo(4, 16); q.lineTo(6.6f, 16); q.moveTo(11.4f, 16); q.lineTo(20, 16); q.addCircle(9, 16, 2.4f, Path.Direction.CW); break;
                case SEARCH: q.addCircle(10.6f, 10.6f, 6.1f, Path.Direction.CW); q.moveTo(15.2f, 15.2f); q.lineTo(20, 20); break;
                case HEART: case HEARTED: q.moveTo(12, 19.6f); q.cubicTo(5.2f, 15.2f, 3.4f, 11.9f, 3.9f, 8.9f); q.cubicTo(4.5f, 5.3f, 9.4f, 3.6f, 12, 7.6f); q.cubicTo(14.6f, 3.6f, 19.5f, 5.3f, 20.1f, 8.9f); q.cubicTo(20.6f, 11.9f, 18.8f, 15.2f, 12, 19.6f); q.close(); break;
                case DICE: q.addRoundRect(new RectF(4.2f, 4.2f, 19.8f, 19.8f), 4.4f, 4.4f, Path.Direction.CW); for (float[] c : new float[][]{{8.7f, 8.7f}, {15.3f, 8.7f}, {12, 12}, {8.7f, 15.3f}, {15.3f, 15.3f}}) q.addCircle(c[0], c[1], .35f, Path.Direction.CW); break;
                case GEAR: q.addCircle(12, 12, 3.1f, Path.Direction.CW); for (int i = 0; i <= 48; i++) { double a = i*Math.PI/24, r = 7.7 + .95*Math.tanh(3*Math.sin(a*8)); float x = 12 + (float)(Math.cos(a)*r), y = 12 + (float)(Math.sin(a)*r); if (i == 0) q.moveTo(x, y); else q.lineTo(x, y); } q.close(); break;
                case HOME: q.moveTo(4.5f, 10.6f); q.lineTo(12, 4.4f); q.lineTo(19.5f, 10.6f); q.lineTo(19.5f, 19.4f); q.lineTo(4.5f, 19.4f); q.close(); break;
                case GRID: for (int i = 0; i < 4; i++) q.addRoundRect(new RectF(4.4f + i%2*8.6f, 4.4f + i/2*8.6f, 11 + i%2*8.6f, 11 + i/2*8.6f), 1.8f, 1.8f, Path.Direction.CW); break;
                case SAVED: q.moveTo(6.4f, 4.6f); q.lineTo(17.6f, 4.6f); q.lineTo(17.6f, 19.6f); q.lineTo(12, 15.4f); q.lineTo(6.4f, 19.6f); q.close(); break;
                case OUT: q.moveTo(9.4f, 5.4f); q.lineTo(5, 5.4f); q.lineTo(5, 19); q.lineTo(18.6f, 19); q.lineTo(18.6f, 14.6f); q.moveTo(13.4f, 4.6f); q.lineTo(19.4f, 4.6f); q.lineTo(19.4f, 10.6f); q.moveTo(19, 5); q.lineTo(11.4f, 12.6f); break;
                case DOWN: q.moveTo(12, 4.6f); q.lineTo(12, 15.4f); q.moveTo(7.2f, 10.8f); q.lineTo(12, 15.6f); q.lineTo(16.8f, 10.8f); q.moveTo(5, 19.4f); q.lineTo(19, 19.4f); break; default:
            }
        }
        @Override protected void onDraw(Canvas g) { float s = size/24f; g.translate((getWidth()-size)/2f, (getHeight()-size)/2f); g.scale(s, s); p.setStrokeWidth(1.7f); g.drawPath(q, p); }
    }

    interface On { void set(float v, boolean done); }
    /** A thin slider with a round knob. */
    static final class Slider extends View {
        private final Ui u; private float v; private final On on; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int track;
        Slider(Ui u, float v, int track, On on) { super(u.c); this.u = u; this.v = v; this.on = on; this.track = track; setFocusable(true); }
        @Override protected void onMeasure(int a, int b) { setMeasuredDimension(MeasureSpec.getSize(a), u.dp(40)); }
        @Override protected void onDraw(Canvas g) { float r = u.dp(10), y = getHeight()/2f, x0 = r, x1 = getWidth()-r, x = x0 + (x1-x0)*v; p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(u.dp(4)); p.setColor(track); g.drawLine(x0, y, x1, y, p); p.setColor(ACCENT); if (x > x0) g.drawLine(x0, y, x, y, p); p.setColor(Color.WHITE); g.drawCircle(x, y, r, p); }
        private void to(float x, boolean done) { v = Math.max(0, Math.min(1, x)); invalidate(); on.set(v, done); }
        @Override public boolean onTouchEvent(MotionEvent e) { float r = u.dp(10); if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true); to((e.getX()-r)/(getWidth()-2*r), e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL); return true; }
        @Override public boolean onKeyDown(int k, android.view.KeyEvent e) { if (k == android.view.KeyEvent.KEYCODE_DPAD_LEFT || k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) { to(v + (k == android.view.KeyEvent.KEYCODE_DPAD_LEFT ? -.05f : .05f), true); return true; } return super.onKeyDown(k, e); }
        void value(float x) { v = x; invalidate(); }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(i); i.setClassName("android.widget.SeekBar"); i.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_PERCENT, 0, 100, v*100)); }
    }
    /** An on-off switch. */
    static final class Toggle extends View {
        private final Ui u; boolean on; private float t; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int off;
        Toggle(Ui u, boolean on, int off) { super(u.c); this.u = u; this.on = on; t = on ? 1 : 0; this.off = off; }
        @Override protected void onMeasure(int a, int b) { setMeasuredDimension(u.dp(46), u.dp(28)); }
        void set(boolean x) { on = x; t = x ? 1 : 0; invalidate(); } void flip() { on = !on; performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); invalidate(); }
        @Override protected void onDraw(Canvas g) { float to = on ? 1 : 0; t += (to-t)*.4f; if (Math.abs(to-t) > .01f) postInvalidateOnAnimation(); else t = to; float h = getHeight(), w = getWidth(), m = u.dp(3), r = h/2-m; p.setColor(mix(off, ACCENT, t)); g.drawRoundRect(0, 0, w, h, h/2, h/2, p); p.setColor(Color.WHITE); g.drawCircle(h/2 + (w-h)*t, h/2, r, p); }
    }
    static int mix(int a, int b, float t) { int r = 0; for (int s = 0; s < 32; s += 8) { int x = a>>>s&255, y = b>>>s&255; r |= Math.round(x+(y-x)*t)<<s; } return r; }
}
