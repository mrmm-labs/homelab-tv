package dev.homelabtv;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Read-only GETs. Credentials from the config go in an Authorization header, never in the URL. */
public final class Http {
    private static final int LIMIT = 8 * 1024 * 1024;

    private Http() {}

    public static String get(String url, Config c) throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        try {
            con.setRequestMethod("GET");
            con.setConnectTimeout(6000);
            con.setReadTimeout(12000);
            con.setRequestProperty("Accept", "application/json");
            if (c.authType.equals("basic")) {
                String raw = c.authUser + ":" + c.authPassword;
                con.setRequestProperty("Authorization", "Basic " + Base64.encodeToString(raw.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
            } else if (c.authType.equals("bearer")) {
                con.setRequestProperty("Authorization", "Bearer " + c.authToken);
            }
            int code = con.getResponseCode();
            if (code / 100 != 2) throw new IOException("HTTP " + code + " from " + new URL(url).getHost());
            try (InputStream in = con.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > LIMIT) throw new IOException("response too large");
                }
                return out.toString("UTF-8");
            }
        } finally {
            con.disconnect();
        }
    }
}
