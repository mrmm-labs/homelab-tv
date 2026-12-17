package dev.homelabtv;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** The config file in the app's private storage, re-read only when it changes. */
public final class ConfigStore {
    private static Config cached = new Config();
    private static long stamp = -1;

    private ConfigStore() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), Config.FILE);
    }

    public static synchronized Config get(Context ctx) {
        File f = file(ctx);
        long m = f.exists() ? f.lastModified() + f.length() : 0;
        if (m != stamp) {
            stamp = m;
            try {
                cached = f.exists() ? Config.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)) : new Config();
            } catch (IOException | JSONException e) {
                // A file that does not parse leaves the last good config in place.
            }
        }
        return cached;
    }

    /** Validate JSON, merge it over the stored config, and write it atomically. Returns an error text or "". */
    public static synchronized String save(Context ctx, JSONObject incoming, boolean replace) {
        try {
            Config next = replace ? new Config() : get(ctx);
            Config.keepBlankSecrets(incoming, get(ctx));
            next.apply(incoming);
            write(ctx, next.toJson(false).toString(2));
            stamp = -1;
            return "";
        } catch (JSONException | IOException e) {
            return e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    public static synchronized void put(Context ctx, Config c) throws IOException {
        write(ctx, c.toJson(false).toString());
        stamp = -1;
    }

    private static void write(Context ctx, String text) throws IOException {
        File f = file(ctx), tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!tmp.renameTo(f)) throw new IOException("cannot write config");
        f.setReadable(true, true);
    }
}
