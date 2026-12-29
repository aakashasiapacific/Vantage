package app.vantage;

import android.annotation.TargetApi;
import android.media.MediaCodec;
import android.media.MediaDataSource;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;

/** Saves a few seconds out of a long online video. Only those seconds are downloaded, and nothing is compressed again. */
final class Cut {
    interface On { boolean at(float part, long bytes); }
    /** Reads any part of an online file, in blocks. */
    @TargetApi(23) static final class Range extends MediaDataSource {
        private static final int B = 1<<19; private final String url; private long size = -1; volatile long bytes; volatile IOException bad; private final LinkedHashMap<Long, byte[]> map = new LinkedHashMap<Long, byte[]>(32, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<Long, byte[]> e) { return size() > 28; } };
        Range(String url) throws IOException { this.url = url; block(0); if (size <= 0) throw new IOException("the source can't send parts of a file"); }
        @Override public long getSize() { return size; }
        @Override public int readAt(long at, byte[] b, int off, int len) throws IOException {
            if (at >= size) return -1; if (len == 0) return 0; int got = 0; while (len > 0 && at < size) { byte[] x = block(at/B); int o = (int)(at % B), n = Math.min(len, x.length - o); if (n <= 0) break; System.arraycopy(x, o, b, off, n); at += n; off += n; len -= n; got += n; } return got == 0 ? -1 : got;
        }
        private byte[] block(long n) throws IOException {
            byte[] x = map.get(n); if (x != null) return x; IOException last = null;
            for (int k = 0; k < 4; k++) {
                HttpURLConnection h = null; try { h = Net.open(url, n*B, n*B + B - 1); if (h.getResponseCode() != 206) throw new IOException("HTTP " + h.getResponseCode()); if (size < 0) size = Loads.total(h.getHeaderField("Content-Range")); int want = (int)Math.min(B, size - n*B), at = 0, r; x = new byte[want]; InputStream in = h.getInputStream(); while (at < want && (r = in.read(x, at, want-at)) > 0) at += r; in.close(); if (at < want) throw new IOException("cut short"); bytes += want; map.put(n, x); return x; }
                catch (IOException e) { last = e; if (h != null) h.disconnect(); try { Thread.sleep(800L << k); } catch (InterruptedException i) { break; } }
            }
            bad = last; throw last;
        }
        @Override public void close() { map.clear(); }
    }
    /** Copies len seconds from the key frame nearest to from. Returns the file ending to use. */
    static String run(String url, File out, float from, float len, On on) throws IOException {
        Range r = new Range(url); MediaExtractor ex = new MediaExtractor(); MediaMuxer mx = null; boolean going = false;
        try {
            ex.setDataSource(r); MediaFormat f = Clip.track(ex); if (f == null) throw new IOException("no video"); String mime = f.getString(MediaFormat.KEY_MIME); boolean web = mime.endsWith("vp8") || mime.endsWith("vp9") || mime.endsWith("vp9".toUpperCase(java.util.Locale.ROOT)) || mime.contains("x-vnd.on2");
            ex.seekTo((long)(from*1e6), MediaExtractor.SEEK_TO_CLOSEST_SYNC); long t0 = ex.getSampleTime(); if (t0 < 0) { ex.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC); t0 = Math.max(0, ex.getSampleTime()); }
            mx = new MediaMuxer(out.getPath(), web ? MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM : MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4); int tr = mx.addTrack(f); if (!web && f.containsKey(MediaFormat.KEY_ROTATION)) mx.setOrientationHint(f.getInteger(MediaFormat.KEY_ROTATION)); mx.start(); going = true;
            int max = f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE) ? Math.max(1<<20, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)) : 8<<20; ByteBuffer b = ByteBuffer.allocateDirect(max); MediaCodec.BufferInfo i = new MediaCodec.BufferInfo(); long end = t0 + (long)(len*1e6); int late = 0, n = 0;
            while (true) {
                i.size = ex.readSampleData(b, 0); if (r.bad != null) throw r.bad; if (i.size < 0) break; long t = ex.getSampleTime(); if (t >= end) { if (++late > 4 || (ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0) break; ex.advance(); continue; }
                if (t >= t0) { i.offset = 0; i.presentationTimeUs = t - t0; i.flags = (ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0 ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0; mx.writeSampleData(tr, b, i); n++; if (!on.at((t-t0)/(len*1e6f), r.bytes)) return ".mp4"; } ex.advance();
            }
            if (n < 10) throw new IOException("too little video"); return web ? ".webm" : ".mp4";
        } catch (IllegalStateException e) { throw new IOException(e); } catch (IllegalArgumentException e) { throw new IOException(e); }
        finally { ex.release(); if (mx != null) { try { if (going) mx.stop(); } catch (IllegalStateException e) { /* nothing was written */ } mx.release(); } r.close(); }
    }
}
