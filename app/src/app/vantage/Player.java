package app.vantage;

import android.content.Context;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES30;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.Surface;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Plays wallpapers on one surface. It has a GL thread of its own and draws only when a new video frame is due.
 * A clip whose end doesn't match its start is faded into its own beginning, so a loop never jumps.
 */
final class Player implements Choreographer.FrameCallback, Clip.Host {
    /** What to play and how. */
    static final class Look { String id = ""; File file; int loop; boolean once; float speed = 1, dim, place = .5f; boolean same(Look o) { return o != null && id.equals(o.id) && loop == o.loop && once == o.once; } }
    interface Trouble { void broken(String id, String why); /** Its first picture is on the screen. */ void playing(String id); }
    private static final float FADE = .8f, SWAP = .25f; private static final long LINGER = 8000;
    private final Context c; private final HandlerThread th; private final Handler h; private Trouble trouble;
    private EGLDisplay dpy = EGL14.EGL_NO_DISPLAY; private EGLContext ctx = EGL14.EGL_NO_CONTEXT; private EGLConfig cfg; private EGLSurface out = EGL14.EGL_NO_SURFACE, idle = EGL14.EGL_NO_SURFACE; private int prog, w, hh;
    private Look look, want; private Clip a, b; private long aBase, bBase, aAt; private boolean visible, held, queued, failed, dirty; private float mix, page, strip; private long mixAt, last; private boolean swapping, soft, single, told; private int tries; private long triedAt, softAt; private final int[] u = new int[9];

    Player(Context c) { this.c = c; th = new HandlerThread("vantage-play", android.os.Process.THREAD_PRIORITY_DISPLAY); th.start(); h = new Handler(th.getLooper()); }
    void trouble(Trouble t) { trouble = t; }

    // ---- calls from the main thread
    void surface(final Surface s, final int w, final int h) { sync(new Runnable() { @Override public void run() { bind(s, w, h); } }); }
    void noSurface() { sync(new Runnable() { @Override public void run() { unbind(); } }); }
    /** Changes the wallpaper, or only its options if it's the same one. */
    void look(final Look l) { h.post(new Runnable() { @Override public void run() { boolean same = l.same(look); if (same) { retime(l.speed); look = l; dirty = true; if (failed) { failed = false; same = false; } else { kick(0); return; } } want = l; failed = soft = single = false; tries = 0; next(); } }); }
    void visible(final boolean v) { h.post(new Runnable() { @Override public void run() { show(v); } }); }
    /** Starts a play-once clip from its beginning. */
    void replay() { h.post(new Runnable() { @Override public void run() { held = false; if (look == null || !look.once || !visible) return; if (a != null && !a.resting() && aAt == 0 && aBase == 0) { kick(0); return; } want = look; next(); } }); }
    /** Shows a play-once clip's first frame and waits for replay. */
    void hold() { h.post(new Runnable() { @Override public void run() { if (look == null || !look.once) return; held = true; want = look; next(); } }); }
    void page(final float x) { h.post(new Runnable() { @Override public void run() { page = x; if (a != null && a.w*(long)hh > a.h*(long)w) { dirty = true; kick(0); } } }); }
    void strip(final float px) { h.post(new Runnable() { @Override public void run() { strip = px; dirty = true; kick(0); } }); }
    void quit() { sync(new Runnable() { @Override public void run() { visible = false; Choreographer.getInstance().removeFrameCallback(Player.this); unbind(); if (dpy != EGL14.EGL_NO_DISPLAY) { current(); drop(); EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(dpy, idle); EGL14.eglDestroyContext(dpy, ctx); dpy = EGL14.EGL_NO_DISPLAY; } h.removeCallbacksAndMessages(null); } }); th.quitSafely(); }
    private void sync(final Runnable r) {
        final CountDownLatch l = new CountDownLatch(1); if (!h.post(new Runnable() { @Override public void run() { try { r.run(); } finally { l.countDown(); } } })) return;
        try { l.await(1500, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    /** For the hidden speed readout: frames drawn, slowest gap and the decoder in use. */
    volatile String info = ""; private int frames; private long worst, since, lastDraw;

    // ---- GL thread
    private void egl() {
        if (dpy != EGL14.EGL_NO_DISPLAY) return; dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); int[] v = new int[2]; EGL14.eglInitialize(dpy, v, 0, v, 1); EGLConfig[] cs = new EGLConfig[64]; int[] n = new int[1];
        EGL14.eglChooseConfig(dpy, new int[]{EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT|EGL14.EGL_PBUFFER_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_NONE}, 0, cs, 0, 64, n, 0);
        for (int i = n[0]-1; i > 0; i--) if (bits(cs[i], EGL14.EGL_RED_SIZE) == 8 && bits(cs[i], EGL14.EGL_DEPTH_SIZE) == 0 && bits(cs[i], EGL14.EGL_SAMPLES) == 0) cs[0] = cs[i];
        cfg = cs[0]; ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0); if (ctx == null || ctx == EGL14.EGL_NO_CONTEXT) throw new RuntimeException("no OpenGL ES 3");
        idle = EGL14.eglCreatePbufferSurface(dpy, cfg, new int[]{EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0); current();
        prog = program("#version 300 es\nvoid main(){ vec2 p=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.); gl_Position=vec4(p,0.,1.); }",
            "#version 300 es\n#extension GL_OES_EGL_image_external_essl3 : require\nprecision highp float; uniform samplerExternalOES ta,tb; uniform mat4 ma,mb; uniform vec4 ca,cb; uniform vec2 res; uniform float mx,dim,strip; out vec4 o;\n"
            + "float r(vec2 p){ return fract(52.9829189*fract(dot(p,vec2(.06711056,.00583715)))); }\n"
            + "void main(){ if(gl_FragCoord.y<strip){ o=vec4(0.,0.,0.,1.); return; } vec2 q=gl_FragCoord.xy/res; vec3 c=texture(ta,(ma*vec4(q*ca.xy+ca.zw,0.,1.)).xy).rgb; if(mx>0.) c=mix(c,texture(tb,(mb*vec4(q*cb.xy+cb.zw,0.,1.)).xy).rgb,mx);\n"
            + " c*=1.-dim; if(dim>0.||mx>0.) c+=(r(gl_FragCoord.xy)-.5)/255.; o=vec4(c,1.); }");
        String[] n2 = {"ta", "tb", "ma", "mb", "ca", "cb", "res", "mx", "dim"}; for (int i = 0; i < 9; i++) u[i] = GLES30.glGetUniformLocation(prog, n2[i]);
    }
    private static int program(String v, String f) { int p = GLES30.glCreateProgram(); int[] ok = new int[1]; int[] t = {GLES30.GL_VERTEX_SHADER, GLES30.GL_FRAGMENT_SHADER}; String[] s = {v, f}; for (int i = 0; i < 2; i++) { int x = GLES30.glCreateShader(t[i]); GLES30.glShaderSource(x, s[i]); GLES30.glCompileShader(x); GLES30.glGetShaderiv(x, GLES30.GL_COMPILE_STATUS, ok, 0); if (ok[0] == 0) throw new RuntimeException("shader " + GLES30.glGetShaderInfoLog(x)); GLES30.glAttachShader(p, x); GLES30.glDeleteShader(x); } GLES30.glLinkProgram(p); GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0); if (ok[0] == 0) throw new RuntimeException("link " + GLES30.glGetProgramInfoLog(p)); return p; }
    private int bits(EGLConfig c, int what) { int[] v = new int[1]; EGL14.eglGetConfigAttrib(dpy, c, what, v, 0); return v[0]; }
    private void current() { EGLSurface s = out != EGL14.EGL_NO_SURFACE ? out : idle; EGL14.eglMakeCurrent(dpy, s, s, ctx); }
    private void bind(Surface s, int w, int h) {
        try { egl(); if (out != EGL14.EGL_NO_SURFACE) unbind(); out = EGL14.eglCreateWindowSurface(dpy, cfg, s, new int[]{EGL14.EGL_NONE}, 0); this.w = w; hh = h; current(); dirty = true; if (want != null) next(); draw(); kick(0); } catch (RuntimeException e) { fail(e); }
    }
    private void unbind() { if (out == EGL14.EGL_NO_SURFACE) return; EGL14.eglMakeCurrent(dpy, idle, idle, ctx); EGL14.eglDestroySurface(dpy, out); out = EGL14.EGL_NO_SURFACE; }
    private void drop() { if (a != null) a.close(); if (b != null) b.close(); a = b = null; swapping = false; mix = 0; }

    private static long now() { return System.nanoTime()/1000; }
    /** Where the clip a is, in its own time. */
    private long at() { return aBase == 0 ? aAt : aAt + (long)((now() - aBase)*look.speed); }
    private void retime(float speed) { if (look != null && speed != look.speed && aBase != 0) { aAt = at(); aBase = now(); } }
    /** Brings in the wanted wallpaper: quickly faded over the old picture, or straight away if there is none. */
    private void next() {
        if (want == null || out == EGL14.EGL_NO_SURFACE && a == null) return; if (dpy == EGL14.EGL_NO_DISPLAY) return; current(); Look l = want; want = null; if (l.file == null) { drop(); look = l; dirty = true; kick(0); return; }
        try { if (b != null) { b.close(); b = null; } Clip n = new Clip(l.file, l.loop == Item.CLEAN && !l.once, 0, soft, h, this); if (look == null || !l.id.equals(look.id)) told = false; look = l; if (a == null || !a.has) { if (a != null) a.close(); a = n; aBase = aAt = 0; mix = 0; swapping = false; } else { a.rest(); b = n; bBase = 0; mix = 0; mixAt = 0; swapping = true; } kick(0); }
        catch (Exception e) { look = l; retry(e); }
    }
    private void show(boolean v) {
        if (v == visible) return; visible = v; h.removeCallbacks(sleep); since = lastDraw = 0;
        if (v) { current(); if (look != null && (failed || soft && now()-softAt > 600000000L)) { failed = soft = false; tries = 0; want = look; next(); } if (a != null && a.resting() && b == null && look != null && !look.once) { want = look; next(); } else if (aAt > 0 && aBase == 0 && a != null && !a.resting()) aBase = now(); dirty = true; kick(0); }
        else { Choreographer.getInstance().removeFrameCallback(this); queued = false; if (aBase != 0) { aAt = at(); aBase = 0; } if (b != null && !swapping) { b.close(); b = null; mix = 0; aAt = 0; if (a != null) a.rest(); } h.postDelayed(sleep, LINGER); }
    }
    /** Hidden for a while: give the video chip back and keep the last picture. */
    private final Runnable sleep = new Runnable() { @Override public void run() { if (visible || a == null) return; current(); a.rest(); aAt = 0; aBase = 0; if (b != null) { b.close(); b = null; swapping = false; mix = 0; want = look; } } };
    private void kick(long inMs) { if (!visible || failed || out == EGL14.EGL_NO_SURFACE) return; if (queued && inMs > 3) return; if (queued) Choreographer.getInstance().removeFrameCallback(this); queued = true; if (inMs > 3) Choreographer.getInstance().postFrameCallbackDelayed(this, inMs - 2); else Choreographer.getInstance().postFrameCallback(this); }
    @Override public void frame(Clip x) { if (x == a || x == b) { if (x.fresh) dirty = true; kick(0); } }
    @Override public void broken(Clip x, Throwable t) { if (x != a && x != b) return; current();
        if (x == b && !swapping) { Log.w("vantage", "no second decoder", t); b.close(); b = null; mix = 0; single = true; kick(0); return; }       // it then starts over without the long fade
        if (x == b) { b.close(); b = null; swapping = false; mix = 0; } else { a.rest(); if (b != null) { b.close(); b = null; mix = 0; } } retry(t);
    }
    /** Another app can take the video chip away, and a chip can trip over a video. The last picture stays while this tries again: first the same way, then with Android's own decoder. */
    private void retry(Throwable t) {
        if (look == null || ++tries > 4) { fail(t); return; } Log.w("vantage", "playing stopped, try " + tries, t); triedAt = now(); if (tries == 2 && !soft) { soft = true; softAt = now(); } else if (tries == 4) soft = false; want = look; aAt = aBase = 0; h.removeCallbacks(again); h.postDelayed(again, tries == 1 ? 150 : 500L*tries);
    }
    private final Runnable again = new Runnable() { @Override public void run() { kick(0); } };

    @Override public void doFrame(long ns) {
        queued = false; if (!visible || out == EGL14.EGL_NO_SURFACE || failed) return; current(); if (want != null && now()-triedAt > 100000) next(); if (tries > 0 && now()-triedAt > 8000000 && aBase != 0) tries = 0; if (a == null) { if (dirty) draw(); return; } long wait = Long.MAX_VALUE;
        if (swapping) {
            b.show(0); if (b.fresh && mixAt == 0) mixAt = now(); if (mixAt > 0) { mix = Math.min(1, (now()-mixAt)/1e6f/SWAP); dirty = true; if (mix >= 1) { if (b.fresh) b.latch(); a.close(); a = b; b = null; swapping = false; mix = 0; aAt = 0; aBase = look.once && held ? 0 : now(); } wait = 0; }
        } else if (!a.resting()) {
            long t = at(), due; if (aBase == 0) { due = a.show(0); if (a.shown && !(look.once && held)) { aAt = 0; aBase = now(); due = 0; } else due = a.shown ? Long.MAX_VALUE : -1; } else due = a.show(t);
            if (due == Long.MAX_VALUE) { if (a.over() && look.once && !a.fresh && !dirty) a.rest(); } else if (due >= 0) wait = Math.max(0, (long)((due-t)/1000/look.speed));
            if (!look.once && look.loop != Item.CLEAN && aBase != 0) wait = Math.min(wait, blend(t));
        }
        if (dirty || a.fresh || b != null && b.fresh) draw(); if (wait < Long.MAX_VALUE) kick(wait);
    }
    /** Near the end, starts the same clip again beside this one and fades across. */
    private long blend(long t) {
        long f = (long)(Math.min(FADE*1e6f*look.speed, a.length*.25f)), from = a.length - f; if (a.length <= 0) return Long.MAX_VALUE;
        if (single) { if (a.over() && !a.fresh) { want = look; next(); return 0; } return a.over() ? 5 : Math.max(5, (long)((a.length-t)/1000/look.speed)); }
        if (b == null) { long open = from - (long)(700000*look.speed); if (t < open) return (long)((open-t)/1000/look.speed) + 1; try { b = new Clip(look.file, false, 0, soft, h, this); bBase = 0; } catch (Exception e) { Log.w("vantage", "no second decoder", e); single = true; return 5; } }
        if (t < from && !a.over()) { b.show(0); return (long)((from-t)/1000/look.speed) + 1; }
        if (bBase == 0) { if (!b.shown) { b.show(0); return 5; } bBase = now(); mixAt = bBase; }
        long tb = (long)((now()-bBase)*look.speed), d = b.show(tb); float x = Math.min(1, tb/(float)Math.max(1, f)); mix = x*x*(3-2*x); dirty = true;
        if (x >= 1) { if (b.fresh) b.latch(); a.close(); a = b; b = null; aAt = 0; aBase = bBase; mix = 0; }
        return 0;
    }
    private void crop(int loc, Clip x) {
        double v = x.w/(double)x.h, s = w/(double)hh, cx = s < v ? s/v : 1, cy = s < v ? 1 : v/s, pos = Math.max(0, Math.min(1, look.place + (s < v ? page*.18f : 0))); GLES30.glUniform4f(loc, (float)cx, (float)cy, (float)((1-cx)*pos), (float)((1-cy)*.5));
    }
    private void draw() {
        if (out == EGL14.EGL_NO_SURFACE) return; dirty = false; GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0); GLES30.glViewport(0, 0, w, hh); if (a != null) a.latch(); if (b != null) b.latch();
        if (a == null || !a.has) { GLES30.glClearColor(0, 0, 0, 1); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT); }
        else {
            Clip y = b != null && b.has ? b : a; GLES30.glUseProgram(prog); GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, a.tex); GLES30.glActiveTexture(GLES30.GL_TEXTURE1); GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, y.tex);
            GLES30.glUniform1i(u[0], 0); GLES30.glUniform1i(u[1], 1); GLES30.glUniformMatrix4fv(u[2], 1, false, a.m, 0); GLES30.glUniformMatrix4fv(u[3], 1, false, y.m, 0); crop(u[4], a); crop(u[5], y); GLES30.glUniform2f(u[6], w, hh); GLES30.glUniform1f(u[7], y == a ? 0 : mix); GLES30.glUniform1f(u[8], look.dim); GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "strip"), strip);
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
        }
        if (!told && a != null && a.has && !swapping && look != null) { told = true; if (trouble != null) trouble.playing(look.id); }
        if (!EGL14.eglSwapBuffers(dpy, out)) { int e = EGL14.eglGetError(); Log.w("vantage", "swap " + e); }
        long n = SystemClock.elapsedRealtime(); if (since == 0) { since = n; frames = 0; worst = 0; } else { frames++; worst = Math.max(worst, n-lastDraw); } lastDraw = n; if (n-since > 3000) { info = Math.round(frames*1000f/(n-since)) + " fps, slowest gap " + worst + " ms\n" + (a == null ? "" : a.w + " × " + a.h + ", " + a.decoder); since = 0; }
    }
    private void fail(Throwable t) { Log.e("vantage", "play", t); failed = true; if (trouble != null) trouble.broken(look == null ? "" : look.id, String.valueOf(t.getMessage())); try { current(); if (b != null) { b.close(); b = null; swapping = false; mix = 0; } } catch (RuntimeException e) { /* already broken */ } }
}
