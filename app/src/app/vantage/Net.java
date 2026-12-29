package app.vantage;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Plain HTTPS. Which certificates each host may use is set in res/xml/net.xml. */
final class Net {
    static final String AGENT = "Vantage/2 (Android wallpaper app)";
    static HttpURLConnection open(String url, long from, long to) throws IOException {
        String u = url; for (int n = 0; n < 6; n++) {
            HttpURLConnection c = (HttpURLConnection)new URL(u).openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(25000); c.setInstanceFollowRedirects(false); c.setRequestProperty("User-Agent", AGENT); c.setRequestProperty("Accept-Encoding", "identity");
            if (from > 0 || to >= 0) c.setRequestProperty("Range", "bytes=" + from + "-" + (to >= 0 ? to : "")); int s = c.getResponseCode();
            if (s < 300 || s >= 400 || s == 304) return c; String l = c.getHeaderField("Location"); c.disconnect(); if (l == null) throw new IOException("moved nowhere"); u = new URL(new URL(u), l).toString(); if (!u.startsWith("https:")) throw new IOException("not a secure address");
        }
        throw new IOException("moved too often");
    }
    static byte[] get(String url, int max) throws IOException {
        HttpURLConnection c = open(url, 0, -1); try { if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode()); InputStream in = c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[1<<15]; int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > max) throw new IOException("too big"); } return o.toByteArray(); } finally { c.disconnect(); }
    }
    static void shut(Closeable c) { if (c != null) try { c.close(); } catch (IOException e) { /* nothing left to do */ } }
    private Net() {}
}
