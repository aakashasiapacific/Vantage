package app.vantage;

import android.graphics.SurfaceTexture;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.opengl.GLES11Ext;
import android.opengl.GLES30;
import android.os.Build;
import android.os.Handler;
import android.view.Surface;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;

/**
 * One video on one GL texture, decoded by the phone's video chip. It decodes a few frames ahead and then waits, so a still
 * wallpaper costs nothing. Everything here runs on the GL thread.
 */
final class Clip extends MediaCodec.Callback implements SurfaceTexture.OnFrameAvailableListener {
    interface Host { void frame(Clip c); void broken(Clip c, Throwable t); }
    private static final class Out { final int i; final long t; final boolean last; Out(int i, long t, boolean last) { this.i = i; this.t = t; this.last = last; } }
    final int tex; final float[] m = new float[16]; int w = 9, h = 16; long length; String decoder = "";
    private final SurfaceTexture st; private final Surface sf; private MediaExtractor ex; private MediaCodec dec; private final Host host; private final boolean round, plain; private final ArrayDeque<Out> ready = new ArrayDeque<Out>();
    private long turn, step = 33333, lastIn; private boolean fed, over, closed; private int waiting; boolean shown, fresh, /** its first picture is really in the texture */ has;

    /** round: start again at the end without a gap. from: where to begin, in microseconds. soft: use Android's own decoder, after the chip's one gave up. */
    Clip(File f, boolean round, long from, boolean soft, Handler gl, Host host) throws IOException {
        this.host = host; plain = soft; this.round = round; int[] t = new int[1]; GLES30.glGenTextures(1, t, 0); tex = t[0]; GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex);
        for (int k : new int[]{GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER}) GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, k, GLES30.GL_LINEAR); for (int k : new int[]{GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T}) GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, k, GLES30.GL_CLAMP_TO_EDGE);
        st = new SurfaceTexture(tex); st.setOnFrameAvailableListener(this, gl); sf = new Surface(st); android.opengl.Matrix.setIdentityM(m, 0);
        try {
            ex = new MediaExtractor(); ex.setDataSource(f.getPath()); MediaFormat fm = track(ex); if (fm == null) throw new IOException("no video in this file");
            w = fm.getInteger(MediaFormat.KEY_WIDTH); h = fm.getInteger(MediaFormat.KEY_HEIGHT); if (fm.containsKey(MediaFormat.KEY_ROTATION) && fm.getInteger(MediaFormat.KEY_ROTATION) % 180 != 0) { int x = w; w = h; h = x; }
            length = fm.containsKey(MediaFormat.KEY_DURATION) ? fm.getLong(MediaFormat.KEY_DURATION) : 0; if (fm.containsKey(MediaFormat.KEY_FRAME_RATE)) step = 1000000L/Math.max(1, fm.getInteger(MediaFormat.KEY_FRAME_RATE)); if (from > 0) ex.seekTo(from, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            dec = pick(fm); dec.setCallback(this, gl); fm.setInteger(MediaFormat.KEY_PRIORITY, 0); dec.configure(fm, sf, null, 0); dec.start();
        } catch (IOException e) { close(); throw e; } catch (RuntimeException e) { close(); throw new IOException(String.valueOf(e), e); }
    }
    static MediaFormat track(MediaExtractor ex) { for (int i = 0; i < ex.getTrackCount(); i++) { MediaFormat f = ex.getTrackFormat(i); if (String.valueOf(f.getString(MediaFormat.KEY_MIME)).startsWith("video/")) { ex.selectTrack(i); return f; } } return null; }
    /** The hardware decoder if there is one for this video. */
    private MediaCodec pick(MediaFormat f) throws IOException {
        String mime = f.getString(MediaFormat.KEY_MIME), soft = null; Integer fr = f.containsKey(MediaFormat.KEY_FRAME_RATE) ? Integer.valueOf(f.getInteger(MediaFormat.KEY_FRAME_RATE)) : null; if (fr != null) f.setString(MediaFormat.KEY_FRAME_RATE, null);
        for (MediaCodecInfo i : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
            if (i.isEncoder()) continue; boolean ok = false; for (String t : i.getSupportedTypes()) ok |= t.equalsIgnoreCase(mime); if (!ok) continue; try { if (!i.getCapabilitiesForType(mime).isFormatSupported(f)) continue; } catch (IllegalArgumentException e) { continue; }
            boolean hw = Build.VERSION.SDK_INT >= 29 ? i.isHardwareAccelerated() : !i.getName().startsWith("OMX.google.") && !i.getName().startsWith("c2.android."); if (plain && !Still.own(i.getName())) continue; if (hw) { decoder = i.getName(); break; } if (soft == null) soft = i.getName();
        }
        if (fr != null) f.setInteger(MediaFormat.KEY_FRAME_RATE, fr); if (decoder.isEmpty() && soft != null) decoder = soft + " (software)"; if (decoder.isEmpty()) return MediaCodec.createDecoderByType(mime); return MediaCodec.createByCodecName(decoder.replace(" (software)", ""));
    }

    // ---- the decoder asks for data and hands back frames
    @Override public void onInputBufferAvailable(MediaCodec c, int i) {
        if (closed || c != dec || fed) return;
        try {
            ByteBuffer b = c.getInputBuffer(i); int n = b == null ? -1 : ex.readSampleData(b, 0);
            if (n < 0 && round && lastIn > 0) { long end = Math.max(length, lastIn + step); turn += end; ex.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC); if (length < end) length = end; n = ex.readSampleData(b, 0); }
            if (n < 0) { fed = true; c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); return; }
            long t = ex.getSampleTime(); lastIn = Math.max(lastIn, t); c.queueInputBuffer(i, 0, n, t + turn, 0); ex.advance();
        } catch (RuntimeException e) { host.broken(this, e); }
    }
    @Override public void onOutputBufferAvailable(MediaCodec c, int i, MediaCodec.BufferInfo b) {
        if (closed || c != dec) return; boolean end = (b.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
        if (b.size <= 0) { try { c.releaseOutputBuffer(i, false); } catch (IllegalStateException e) { /* already stopped */ } if (end) { over = true; host.frame(this); } return; }
        ready.add(new Out(i, b.presentationTimeUs, end)); if (!shown || waiting > 0) host.frame(this);
    }
    @Override public void onError(MediaCodec c, MediaCodec.CodecException e) { if (!closed && c == dec) host.broken(this, e); }
    @Override public void onOutputFormatChanged(MediaCodec c, MediaFormat f) {}
    @Override public void onFrameAvailable(SurfaceTexture x) { if (closed) return; fresh = true; host.frame(this); }

    /** Shows the newest frame due at time t. Returns the time the next one is due, -1 if it isn't decoded yet, or Long.MAX_VALUE after the last. */
    long show(long t) {
        if (closed || dec == null) return Long.MAX_VALUE; Out due = null; waiting = 0;
        try { while (!ready.isEmpty() && (ready.peek().t <= t || !shown)) { if (due != null) dec.releaseOutputBuffer(due.i, false); due = ready.poll(); shown = true; if (due.last) over = true; } if (due != null) dec.releaseOutputBuffer(due.i, true); }
        catch (IllegalStateException e) { host.broken(this, e); return Long.MAX_VALUE; }
        if (!ready.isEmpty()) return ready.peek().t; if (over) return Long.MAX_VALUE; waiting = 1; return -1;
    }
    boolean over() { return over && ready.isEmpty(); }
    /** Takes the newest frame into the texture. */
    void latch() { if (!fresh || closed && dec == null && !fresh) return; fresh = false; try { st.updateTexImage(); st.getTransformMatrix(m); has = true; } catch (RuntimeException e) { /* context gone */ } }
    /** Lets the decoder go and keeps the last picture. */
    void rest() { MediaCodec d = dec; dec = null; ready.clear(); if (d != null) { try { d.stop(); } catch (IllegalStateException e) { /* already stopped */ } d.release(); } if (ex != null) { ex.release(); ex = null; } }
    boolean soft() { return plain || decoder.endsWith("(software)"); }
    boolean resting() { return dec == null; }
    void close() { if (closed) return; closed = true; rest(); sf.release(); st.release(); GLES30.glDeleteTextures(1, new int[]{tex}, 0); }
}
