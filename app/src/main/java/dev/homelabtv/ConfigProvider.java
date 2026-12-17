package dev.homelabtv;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;

import org.json.JSONObject;

import java.io.File;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * scripts/setup.sh pushes config.json here: `content write` stages the file, `content call --method apply` validates it and
 * swaps it in. Write-only, one file name, and only the ADB shell can call it (WRITE_SECURE_SETTINGS on the provider), so
 * secrets travel as a file and never on a command line.
 */
public class ConfigProvider extends ContentProvider {
    private static final String STAGE = "config.incoming.json";

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!mode.contains("w") || !Config.FILE.equals(uri.getLastPathSegment())) throw new FileNotFoundException(uri.toString());
        return ParcelFileDescriptor.open(new File(getContext().getFilesDir(), STAGE),
                ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Bundle out = new Bundle();
        if (!"apply".equals(method)) {
            out.putString("result", "unknown method");
            return out;
        }
        File f = new File(getContext().getFilesDir(), STAGE);
        try {
            String err = ConfigStore.save(getContext(), new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)), true);
            out.putString("result", err.isEmpty() ? "applied" : "error: " + err);
        } catch (Exception e) {
            out.putString("result", "error: " + e.getMessage());
        } finally {
            f.delete();
        }
        return out;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Cursor query(Uri uri, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
}
