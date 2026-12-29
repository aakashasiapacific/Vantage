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
        private final int B; private final String url; private final long base; private long size = -1; volatile long bytes; volatile IOException bad; private final LinkedHashMap<Long, byte[]> map = new LinkedHashMap<Long, byte[]>(32, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<Long, byte[]> e) { return size() > 28; } };
        Range(String url) throws IOException { this(url, 0, 0, 1<<19); }
        /** Only the bytes from base on, len of them, as when a video sits inside a zip. */
        Range(String url, long base, long len, int block) throws IOException { this.url = url; this.base = base; B = block; if (len > 0) size = len; block(0); if (size <= 0) throw new IOException("the source can't send parts of a file"); }
        @Override public long getSize() { return size; }
        @Override public int readAt(long at, byte[] b, int off, int len) throws IOException {
            if (at >= size) return -1; if (len == 0) return 0; int got = 0; while (len > 0 && at < size) { byte[] x = block(at/B); int o = (int)(at % B), n = Math.min(len, x.length - o); if (n <= 0) break; System.arraycopy(x, o, b, off, n); at += n; off += n; len -= n; got += n; } return got == 0 ? -1 : got;
        }
        private byte[] block(long n) throws IOException {
            byte[] x = map.get(n); if (x != null) return x; IOException last = null;
            for (int k = 0; k < 4; k++) {
                HttpURLConnection h = null; try { h = Net.open(url, base + n*B, base + n*B + B - 1); if (h.getResponseCode() != 206) throw new IOException("HTTP " + h.getResponseCode()); if (size < 0) size = Loads.total(h.getHeaderField("Content-Range")); int want = (int)Math.min(B, size - n*B), at = 0, r; x = new byte[want]; InputStream in = h.getInputStream(); while (at < want && (r = in.read(x, at, want-at)) > 0) at += r; in.close(); if (at < want) throw new IOException("cut short"); bytes += want; map.put(n, x); return x; }
                catch (IOException e) { last = e; if (h != null) h.disconnect(); try { Thread.sleep(800L << k); } catch (InterruptedException i) { break; } }
            }
            bad = last; throw last;
        }
        @Override public void close() { map.clear(); }
    }
    /** The first half megabyte of a video that sits squeezed in an online zip: its index and its first picture. */
    @TargetApi(23) static final class Head extends MediaDataSource {
        private final byte[] b = new byte[1<<19]; private int n; private final long size;
        Head(String url, long at, long size) throws IOException {
            this.size = size; HttpURLConnection h = Net.open(url, at, at + b.length + 8191);
            try { if (h.getResponseCode() != 206) throw new IOException("HTTP " + h.getResponseCode()); InputStream in = new java.util.zip.InflaterInputStream(h.getInputStream(), new java.util.zip.Inflater(true), 1<<16); int r; while (n < b.length && (r = in.read(b, n, b.length-n)) > 0) n += r; }
            catch (java.io.EOFException e) { /* that is all of the part asked for */ } finally { h.disconnect(); }
            if (n < 1<<15) throw new IOException("cut short");
        }
        @Override public long getSize() { return size; }
        @Override public int readAt(long at, byte[] to, int off, int len) { if (at >= n) return -1; int k = (int)Math.min(len, n-at); System.arraycopy(b, (int)at, to, off, k); return k; }
        @Override public void close() {}
    }
    /** Takes len seconds out of a stream: finds its sharpest version, downloads only the pieces it needs, and joins them. */
    static String pieces(String url, File out, float from, final float len, final On on) throws IOException {
        String[] l = new String(Net.get(url, 1<<20), "UTF-8").split("\\r?\\n"); String best = null; long most = -1, rate = 0; java.util.regex.Pattern size = java.util.regex.Pattern.compile("RESOLUTION=(\\d+)x(\\d+)"), speed = java.util.regex.Pattern.compile("[:,]BANDWIDTH=(\\d+)");
        for (int i = 0; i + 1 < l.length; i++) { java.util.regex.Matcher m = size.matcher(l[i]), b = speed.matcher(l[i]); if (l[i].startsWith("#EXT-X-STREAM-INF") && m.find()) { long n = Long.parseLong(m.group(1))*Long.parseLong(m.group(2)); if (n > most) { most = n; best = new java.net.URL(new java.net.URL(url), l[i+1].trim()).toString(); rate = b.find() ? Long.parseLong(b.group(1)) : 0; } } }
        if (best == null) throw new IOException("no stream"); l = new String(Net.get(best, 4<<20), "UTF-8").split("\\r?\\n"); java.util.ArrayList<String> want = new java.util.ArrayList<String>(); float t = 0, got = 0;
        for (int i = 0; i < l.length; i++) if (l[i].startsWith("#EXTINF:")) { float s = Float.parseFloat(l[i].substring(8).split(",")[0]); int n = i + 1; while (n < l.length && l[n].startsWith("#")) n++; if (n >= l.length) break; if (t + s > from + .1f && got < len) { want.add(new java.net.URL(new java.net.URL(best), l[n].trim()).toString()); got += s; } t += s; }
        if (want.isEmpty()) throw new IOException("no pieces"); File tmp = new File(out.getPath() + ".ts"); final long[] sum = {0}; final long all = Math.max(1, (long)(rate/8f*got)); java.io.FileOutputStream o = new java.io.FileOutputStream(tmp);
        try {
            try { byte[] b = new byte[1<<16]; for (String u : want) { for (int k = 0; ; k++) { long at = sum[0]; HttpURLConnection h = null; try { h = Net.open(u, 0, -1); if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode()); long size0 = h.getContentLengthLong(), n0 = 0; InputStream in = h.getInputStream(); int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); n0 += n; sum[0] += n; if (!on.at(Math.min(.97f, sum[0]/(float)all), sum[0])) return ".mp4"; } if (size0 > 0 && n0 != size0) throw new IOException("cut short"); break; } catch (IOException e) { if (k >= 4) throw e; o.flush(); o.getChannel().truncate(at); o.getChannel().position(at); sum[0] = at; try { Thread.sleep(800L << k); } catch (InterruptedException x) { throw e; } } finally { if (h != null) h.disconnect(); } } } } finally { Net.shut(o); }
            return run(null, tmp, out, 0, len, 0, new On() { @Override public boolean at(float part, long bytes) { return on.at(1, sum[0]); } });
        } finally { tmp.delete(); }
    }
    /** Copies len seconds from the first key frame at or after from, but nothing after stop. Returns the file ending to use. */
    static String run(String url, File out, float from, float len, float stop, On on) throws IOException { return url.contains(".m3u8") ? pieces(url, out, from, len, on) : run(new Range(url), null, out, from, len, stop, on); }
    private static String run(Range r, File file, File out, float from, float len, float stop, On on) throws IOException {
        MediaExtractor ex = new MediaExtractor(); MediaMuxer mx = null; boolean going = false;
        try {
            if (r != null) ex.setDataSource(r); else ex.setDataSource(file.getPath()); MediaFormat f = Clip.track(ex); if (f == null) throw new IOException("no video"); String mime = f.getString(MediaFormat.KEY_MIME); boolean web = mime.endsWith("vp8") || mime.endsWith("vp9") || mime.endsWith("vp9".toUpperCase(java.util.Locale.ROOT)) || mime.contains("x-vnd.on2");
            if (from > 0) ex.seekTo((long)(from*1e6), MediaExtractor.SEEK_TO_NEXT_SYNC); long t0 = ex.getSampleTime(); if (from > 0 && (t0 < 0 || t0 > from*1e6 + 9e6 || stop > 0 && t0 > stop*1e6 - 5e6)) { ex.seekTo((long)(from*1e6), MediaExtractor.SEEK_TO_CLOSEST_SYNC); t0 = ex.getSampleTime(); } if (t0 < 0) { ex.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC); t0 = Math.max(0, ex.getSampleTime()); }
            mx = new MediaMuxer(out.getPath(), web ? MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM : MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4); int tr = mx.addTrack(f); if (!web && f.containsKey(MediaFormat.KEY_ROTATION)) mx.setOrientationHint(f.getInteger(MediaFormat.KEY_ROTATION)); mx.start(); going = true;
            int max = f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE) ? Math.max(1<<20, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)) : 8<<20; ByteBuffer b = ByteBuffer.allocateDirect(max); MediaCodec.BufferInfo i = new MediaCodec.BufferInfo(); long end = t0 + (long)(len*1e6), edge = -1; if (stop > 0) end = Math.min(end, (long)(stop*1e6)); int n = 0;
            while (true) {
                i.size = ex.readSampleData(b, 0); if (r != null && r.bad != null) throw r.bad; if (i.size < 0) break; long t = ex.getSampleTime(); if (edge >= 0 && t > edge) break; if (t >= end && edge < 0) { if ((ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0) break; edge = t; }       // frames that come out of order need the later one they lean on
                if (t >= t0) { i.offset = 0; i.presentationTimeUs = t - t0; i.flags = (ex.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0 ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0; mx.writeSampleData(tr, b, i); n++; if (!on.at((t-t0)/(len*1e6f), r == null ? 0 : r.bytes)) return ".mp4"; } ex.advance();
            }
            if (n < 10) throw new IOException("too little video"); return web ? ".webm" : ".mp4";
        } catch (IllegalStateException e) { throw new IOException(e); } catch (IllegalArgumentException e) { throw new IOException(e); }
        finally { ex.release(); if (mx != null) { try { if (going) mx.stop(); } catch (IllegalStateException e) { /* nothing was written */ } mx.release(); } if (r != null) r.close(); }
    }
}
