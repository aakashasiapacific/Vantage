package app.vantage;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaDataSource;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.SystemClock;
import java.io.IOException;
import java.nio.ByteBuffer;

/** One picture out of a video, decoded by Android's own decoder. For videos the usual way can't read a picture from, such as some with 10-bit colour. */
@TargetApi(23) final class Still {
    private Still() {}
    /** Is this one of the decoders that come with Android itself and run without the video chip? */
    static boolean own(String decoder) { return decoder.startsWith("c2.android.") || decoder.startsWith("OMX.google."); }
    private static String own(String mime, MediaCodecInfo[] all) { for (MediaCodecInfo i : all) if (!i.isEncoder() && own(i.getName())) for (String t : i.getSupportedTypes()) if (t.equalsIgnoreCase(mime)) return i.getName(); return null; }

    /** The key frame nearest to time t, from an online source or from a file. */
    static Bitmap of(MediaDataSource from, String path, long t) throws IOException {
        MediaExtractor ex = new MediaExtractor(); MediaCodec d = null; String name = null;
        try {
            if (from != null) ex.setDataSource(from); else ex.setDataSource(path); MediaFormat f = Clip.track(ex); if (f == null) return null; ex.seekTo(t, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
            String mime = f.getString(MediaFormat.KEY_MIME); name = own(mime, new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()); d = name == null ? MediaCodec.createDecoderByType(mime) : MediaCodec.createByCodecName(name);
            f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible); d.configure(f, null, null, 0); d.start(); MediaCodec.BufferInfo b = new MediaCodec.BufferInfo(); int sent = 0; long end = SystemClock.elapsedRealtime() + 8000;
            while (SystemClock.elapsedRealtime() < end) {
                if (sent < 2) { int i = d.dequeueInputBuffer(20000); if (i >= 0) { int n = sent == 0 ? ex.readSampleData(d.getInputBuffer(i), 0) : -1; if (n < 0) { d.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); sent = 2; } else { d.queueInputBuffer(i, 0, n, 0, 0); sent = 1; } } }
                int o = d.dequeueOutputBuffer(b, 20000); if (o < 0) continue; Bitmap r = null; if (b.size > 0) { Image m = d.getOutputImage(o); if (m != null) r = picture(m, d.getOutputFormat(), f.containsKey(MediaFormat.KEY_ROTATION) ? f.getInteger(MediaFormat.KEY_ROTATION) : 0); } d.releaseOutputBuffer(o, false); if (r != null || (b.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return r;
            }
            return null;
        } catch (RuntimeException e) { throw new IOException(name + ": " + e, e); } finally { if (d != null) { try { d.stop(); } catch (IllegalStateException e) { /* never started */ } d.release(); } ex.release(); }
    }

    /** Turns the decoder's brightness and colour planes into a bitmap a few hundred pixels wide. A 10-bit plane keeps its eight highest bits in the second byte. */
    private static Bitmap picture(Image m, MediaFormat f, int turn) {
        Rect c = m.getCropRect(); int w = c.width(), h = c.height(), step = Math.max(1, (int)(Math.min(w, h)/(float)Pics.W)), W = w/step, H = h/step, hi = m.getFormat() == 54 ? 1 : 0; Image.Plane[] p = m.getPlanes();
        boolean full = f.containsKey(MediaFormat.KEY_COLOR_RANGE) && f.getInteger(MediaFormat.KEY_COLOR_RANGE) == MediaFormat.COLOR_RANGE_FULL; int std = f.containsKey(MediaFormat.KEY_COLOR_STANDARD) ? f.getInteger(MediaFormat.KEY_COLOR_STANDARD) : 1;
        float kr = std == 6 ? .2627f : std == 2 || std == 4 ? .299f : .2126f, kb = std == 6 ? .0593f : std == 2 || std == 4 ? .114f : .0722f, kg = 1-kr-kb, ys = full ? 1 : 255/219f, cs = full ? 1 : 255/224f, rv = 2*(1-kr)*cs, bu = 2*(1-kb)*cs, gu = -kb*bu/kg, gv = -kr*rv/kg;
        ByteBuffer yb = p[0].getBuffer(), ub = p[1].getBuffer(), vb = p[2].getBuffer(); int yr = p[0].getRowStride(), yp = p[0].getPixelStride(), ur = p[1].getRowStride(), up = p[1].getPixelStride(), vr = p[2].getRowStride(), vp = p[2].getPixelStride(); int[] out = new int[W*H]; int k = Math.max(1, step/2);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int X = c.left + x*step, Y = c.top + y*step, s = 0; for (int j = 0; j < 2; j++) for (int i = 0; i < 2; i++) s += yb.get(Math.min(Y+j*k, c.bottom-1)*yr + Math.min(X+i*k, c.right-1)*yp + hi) & 255;
            float l = (s/4f - (full ? 0 : 16))*ys; int u = (ub.get(Y/2*ur + X/2*up + hi) & 255) - 128, v = (vb.get(Y/2*vr + X/2*vp + hi) & 255) - 128; out[y*W+x] = 0xff000000 | b(l + rv*v)<<16 | b(l + gu*u + gv*v)<<8 | b(l + bu*u);
        }
        Bitmap r = Bitmap.createBitmap(out, W, H, Bitmap.Config.ARGB_8888); if (turn % 360 == 0) return r; Matrix q = new Matrix(); q.setRotate(turn); return Bitmap.createBitmap(r, 0, 0, W, H, q, true);
    }
    private static int b(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int)(v+.5f); }
}
