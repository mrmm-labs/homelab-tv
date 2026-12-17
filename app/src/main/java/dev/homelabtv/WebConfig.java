package dev.homelabtv;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * The phone setup page. It runs only while the QR screen is open (and for at most five minutes). The QR carries a
 * one-time token; loading the page with it trades the token for a one-time form id, and saving needs that id, so
 * nobody else on the network can read or write the config. Plain http: use it on a network you trust.
 */
public final class WebConfig {
    public interface Saved {
        void run();
    }

    private static final long LIFETIME_MS = 5 * 60_000L;
    private final Context ctx;
    private final Saved onSaved;
    private final SecureRandom rnd = new SecureRandom();
    private final String token = hex(16);
    private String form;
    private volatile boolean tokenUsed;
    private ServerSocket server;
    private volatile boolean stopped;
    private final long born = System.currentTimeMillis();

    public WebConfig(Context ctx, Saved onSaved) {
        this.ctx = ctx.getApplicationContext();
        this.onSaved = onSaved;
    }

    /** Starts listening and returns the address for the QR code. */
    public String start() throws IOException {
        server = new ServerSocket(0);
        Thread t = new Thread(() -> {
            while (!stopped) {
                try {
                    Socket s = server.accept();
                    s.setSoTimeout(5000);
                    serve(s);
                } catch (IOException e) {
                    if (stopped) return;
                }
            }
        }, "webconfig");
        t.setDaemon(true);
        t.start();
        return "http://" + address() + ":" + server.getLocalPort() + "/?t=" + token;
    }

    public void stop() {
        stopped = true;
        try {
            if (server != null) server.close();
        } catch (IOException ignored) {
        }
    }

    private static String address() throws IOException {
        for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!n.isUp() || n.isLoopback()) continue;
            for (InetAddress a : Collections.list(n.getInetAddresses())) {
                if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
            }
        }
        throw new IOException("No LAN address: connect the TV to your network");
    }

    private synchronized void serve(Socket s) {
        try (Socket sock = s) {
            if (System.currentTimeMillis() - born > LIFETIME_MS) {
                reply(sock, 410, "Link expired. Open the QR screen again on the TV.");
                return;
            }
            InputStream in = sock.getInputStream();
            StringBuilder head = new StringBuilder();
            while (!head.toString().endsWith("\r\n\r\n")) {
                int b = in.read();
                if (b < 0 || head.length() > 16384) return;
                head.append((char) b);
            }
            String[] lines = head.toString().split("\r\n");
            String[] req = lines[0].split(" ");
            int len = 0;
            for (String l : lines) if (l.toLowerCase().startsWith("content-length:")) len = Integer.parseInt(l.substring(15).trim());
            if (req.length < 2) {
                reply(sock, 400, "Bad request");
                return;
            }
            if (req[0].equals("GET")) {
                String q = req[1].contains("?") ? req[1].substring(req[1].indexOf('?') + 1) : "";
                if (!req[1].startsWith("/?") && !req[1].equals("/")) {
                    reply(sock, 404, "Not found");
                } else if (tokenUsed || !same(params(q).get("t"), token)) {
                    reply(sock, 403, "This link was already used or is wrong. Open the QR screen again on the TV for a new one.");
                } else {
                    tokenUsed = true;
                    form = hex(16);
                    reply(sock, 200, page());
                }
            } else if (req[0].equals("POST") && req[1].equals("/save") && len > 0 && len <= 65536) {
                byte[] body = new byte[len];
                int got = 0;
                while (got < len) {
                    int n = in.read(body, got, len - got);
                    if (n < 0) break;
                    got += n;
                }
                Map<String, String> f = params(new String(body, 0, got, StandardCharsets.UTF_8));
                if (form == null || !same(f.get("f"), form)) {
                    reply(sock, 403, "Form expired. Open the QR screen again on the TV.");
                    return;
                }
                form = null;
                String err = save(f);
                if (err.isEmpty()) {
                    reply(sock, 200, wrap("<h2>Saved</h2><p>The TV has the new settings. You can close this page.</p>"));
                    onSaved.run();
                } else {
                    reply(sock, 400, wrap("<h2>Not saved</h2><p>" + esc(err) + "</p><p>Open the QR screen again on the TV to retry.</p>"));
                }
            } else {
                reply(sock, 405, "Method not allowed");
            }
        } catch (IOException | RuntimeException ignored) {
        }
    }

    private String save(Map<String, String> f) {
        try {
            JSONObject o = new JSONObject();
            o.put("prometheus", new JSONObject().put("url", f.getOrDefault("prom", "")));
            o.put("alertmanager", new JSONObject().put("url", f.getOrDefault("am", "")));
            o.put("auth", new JSONObject().put("type", f.getOrDefault("auth", "none")).put("user", f.getOrDefault("user", ""))
                    .put("password", f.getOrDefault("pass", "")).put("token", f.getOrDefault("tok", "")));
            o.put("pollSeconds", Integer.parseInt(f.getOrDefault("poll", "60").trim()));
            o.put("overlay", new JSONObject().put("enabled", f.containsKey("overlay")));
            o.put("screensaver", new JSONObject().put("enabled", f.containsKey("ss"))
                    .put("everyMinutes", Integer.parseInt(f.getOrDefault("every", "5").trim())));
            String adv = f.getOrDefault("adv", "").trim();
            if (!adv.isEmpty()) Config.deepMerge(o, new JSONObject(adv));
            return ConfigStore.save(ctx, o, false);
        } catch (JSONException | NumberFormatException e) {
            return "Invalid value: " + e.getMessage();
        }
    }

    private String page() {
        Config c = ConfigStore.get(ctx);
        return wrap("<h2>Homelab TV setup</h2><form method=post action=/save><input type=hidden name=f value=" + form + ">"
                + field("Prometheus URL", "prom", c.promUrl) + field("Alertmanager URL", "am", c.amUrl)
                + "<label>Authentication<select name=auth>" + opt("none", c.authType) + opt("basic", c.authType) + opt("bearer", c.authType) + "</select></label>"
                + field("User (basic)", "user", c.authUser)
                + "<label>Password (basic), blank keeps the saved one<input type=password name=pass autocomplete=off></label>"
                + "<label>Token (bearer), blank keeps the saved one<input type=password name=tok autocomplete=off></label>"
                + field("Poll every (seconds)", "poll", String.valueOf(c.pollSeconds))
                + "<label class=c><input type=checkbox name=overlay" + (c.overlayEnabled ? " checked" : "") + "> Pop-up card for new critical alerts</label>"
                + "<label class=c><input type=checkbox name=ss" + (c.ssEnabled ? " checked" : "") + "> Dashboard takes turns over the screensaver</label>"
                + field("Dashboard every (minutes)", "every", String.valueOf(c.ssEveryMinutes))
                + "<label>Advanced: JSON merged over the settings (queries, rules, groups)<textarea name=adv rows=5 placeholder='{\"rules\":{\"redSeverities\":[\"critical\"]}}'></textarea></label>"
                + "<button>Save to the TV</button></form>");
    }

    private static String opt(String v, String cur) {
        return "<option" + (v.equals(cur) ? " selected" : "") + ">" + v + "</option>";
    }

    private static String field(String label, String name, String value) {
        return "<label>" + esc(label) + "<input name=" + name + " value=\"" + esc(value) + "\"></label>";
    }

    private static String wrap(String body) {
        return "<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'><title>Homelab TV</title><style>"
                + "body{font:17px system-ui;background:#0b0f14;color:#f2f5f8;max-width:560px;margin:0 auto;padding:16px}"
                + "label{display:block;margin:14px 0;color:#9aa7b4}input:not([type=checkbox]),select,textarea{display:block;width:100%;box-sizing:border-box;margin-top:6px;padding:12px;font-size:17px;background:#151c24;color:#f2f5f8;border:1px solid #33414f;border-radius:8px}"
                + "label.c{color:#f2f5f8}button{width:100%;padding:14px;font-size:18px;background:#30a46c;color:#fff;border:0;border-radius:8px}</style>" + body;
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static void reply(Socket s, int code, String body) throws IOException {
        byte[] b = (body.startsWith("<!doctype") ? body : wrap("<p>" + esc(body) + "</p>")).getBytes(StandardCharsets.UTF_8);
        OutputStream out = s.getOutputStream();
        out.write(("HTTP/1.1 " + code + " X\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(b);
        out.flush();
    }

    private static Map<String, String> params(String q) {
        Map<String, String> m = new HashMap<>();
        for (String kv : q.split("&")) {
            int i = kv.indexOf('=');
            if (i < 0) continue;
            try {
                m.put(URLDecoder.decode(kv.substring(0, i), "UTF-8"), URLDecoder.decode(kv.substring(i + 1), "UTF-8"));
            } catch (IOException | IllegalArgumentException ignored) {
            }
        }
        return m;
    }

    private static boolean same(String a, String b) {
        return a != null && b != null && MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private String hex(int bytes) {
        byte[] b = new byte[bytes];
        rnd.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
