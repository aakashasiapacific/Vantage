package app.vantage;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.media.MediaCodec;
import android.media.MediaDataSource;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** One picture out of a video, taken the way the wallpaper itself plays: the video chip decodes one key frame onto a texture, which is drawn small and read back. So a video that plays also has a picture. */
@TargetApi(23) final class Still {
    private Still() {}
    /** Is this one of the decoders that come with Android itself and run without the video chip? */
    static boolean own(String decoder) { return decoder.startsWith("c2.android.") || decoder.startsWith("OMX.google."); }

    /** The key frame nearest to time t, from an online source or from a file. Only one is made at a time, to leave decoders for the wallpaper. */
    static synchronized Bitmap of(MediaDataSource from, String path, long t) throws IOException {
        MediaExtractor ex = new MediaExtractor(); MediaCodec d = null; SurfaceTexture st = null; Surface sf = null; EGLDisplay dpy = EGL14.EGL_NO_DISPLAY; EGLContext ctx = null; EGLSurface out = null; String name = "";
        try {
            if (from != null) ex.setDataSource(from); else ex.setDataSource(path); MediaFormat f = Clip.track(ex); if (f == null) return null; ex.seekTo(t, MediaExtractor.SEEK_TO_CLOSEST_SYNC); String mime = f.getString(MediaFormat.KEY_MIME);
            int w = f.getInteger(MediaFormat.KEY_WIDTH), h = f.getInteger(MediaFormat.KEY_HEIGHT); if (f.containsKey(MediaFormat.KEY_ROTATION) && f.getInteger(MediaFormat.KEY_ROTATION) % 180 != 0) { int x = w; w = h; h = x; } float s = Math.min(1, 2f*Pics.W/Math.min(w, h)); w = Math.max(1, Math.round(w*s)); h = Math.max(1, Math.round(h*s));
            dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); int[] v = new int[2], n = new int[1]; EGL14.eglInitialize(dpy, v, 0, v, 1); EGLConfig[] c = new EGLConfig[1];
            EGL14.eglChooseConfig(dpy, new int[]{EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE}, 0, c, 0, 1, n, 0);
            ctx = EGL14.eglCreateContext(dpy, c[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0); out = EGL14.eglCreatePbufferSurface(dpy, c[0], new int[]{EGL14.EGL_WIDTH, w, EGL14.EGL_HEIGHT, h, EGL14.EGL_NONE}, 0); if (!EGL14.eglMakeCurrent(dpy, out, out, ctx)) throw new IOException("no drawing surface");
            GLES20.glGenTextures(1, n, 0); final Semaphore ready = new Semaphore(0); st = new SurfaceTexture(n[0]); st.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() { @Override public void onFrameAvailable(SurfaceTexture x) { ready.release(); } }, new Handler(Looper.getMainLooper())); sf = new Surface(st);
            d = MediaCodec.createDecoderByType(mime); name = d.getName(); if (!feed(d, ex, f, sf) || !ready.tryAcquire(4, TimeUnit.SECONDS)) return null; st.updateTexImage(); float[] m = new float[16]; st.getTransformMatrix(m); return draw(n[0], m, w, h);
        } catch (InterruptedException e) { throw new IOException("stopped"); } catch (RuntimeException e) { throw new IOException(name + ": " + e, e); } finally {
            if (d != null) { try { d.stop(); } catch (IllegalStateException e) { /* never started */ } d.release(); } ex.release(); if (sf != null) sf.release(); if (st != null) st.release();
            if (dpy != EGL14.EGL_NO_DISPLAY) { EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); if (out != null) EGL14.eglDestroySurface(dpy, out); if (ctx != null) EGL14.eglDestroyContext(dpy, ctx); EGL14.eglReleaseThread(); }
        }
    }
    /** Puts one key frame through the decoder and onto its surface. */
    private static boolean feed(MediaCodec d, MediaExtractor ex, MediaFormat f, Surface sf) {
        d.configure(f, sf, null, 0); d.start(); MediaCodec.BufferInfo b = new MediaCodec.BufferInfo(); int sent = 0; long end = android.os.SystemClock.elapsedRealtime() + 8000;
        while (android.os.SystemClock.elapsedRealtime() < end) {
            if (sent < 2) { int i = d.dequeueInputBuffer(20000); if (i >= 0) { int n = sent == 0 ? ex.readSampleData(d.getInputBuffer(i), 0) : -1; if (n < 0) { d.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); sent = 2; } else { d.queueInputBuffer(i, 0, n, 0, 0); sent = 1; } } }
            int o = d.dequeueOutputBuffer(b, 20000); if (o < 0) continue; boolean got = b.size > 0; d.releaseOutputBuffer(o, got); if (got || (b.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return got;
        }
        return false;
    }
    private static Bitmap draw(int tex, float[] m, int w, int h) {
        int p = GLES20.glCreateProgram(); String[] s = {"attribute vec2 a; uniform mat4 m; varying vec2 t; void main() { t = (m*vec4(a.x*.5+.5, .5-a.y*.5, 0., 1.)).xy; gl_Position = vec4(a, 0., 1.); }", "#extension GL_OES_EGL_image_external : require\nprecision mediump float; uniform samplerExternalOES s; varying vec2 t; void main() { gl_FragColor = vec4(texture2D(s, t).rgb, 1.); }"};
        for (int i = 0; i < 2; i++) { int x = GLES20.glCreateShader(i == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER); GLES20.glShaderSource(x, s[i]); GLES20.glCompileShader(x); GLES20.glAttachShader(p, x); } GLES20.glBindAttribLocation(p, 0, "a"); GLES20.glLinkProgram(p); GLES20.glUseProgram(p);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex); int[] k = {GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE}; for (int i = 0; i < 8; i += 2) GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, k[i], k[i+1]);
        FloatBuffer q = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer(); q.put(new float[]{-1, -1, 1, -1, -1, 1, 1, 1}).position(0); GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, q); GLES20.glEnableVertexAttribArray(0); GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(p, "m"), 1, false, m, 0); GLES20.glUniform1i(GLES20.glGetUniformLocation(p, "s"), 0);
        GLES20.glViewport(0, 0, w, h); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4); ByteBuffer b = ByteBuffer.allocateDirect(w*h*4).order(ByteOrder.nativeOrder()); GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b); int e = GLES20.glGetError(); if (e != 0) throw new RuntimeException("drawing error " + e);
        b.position(0); Bitmap r = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); r.copyPixelsFromBuffer(b); return r;
    }
}
