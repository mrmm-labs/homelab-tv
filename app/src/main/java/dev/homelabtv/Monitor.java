package dev.homelabtv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The latest snapshot, shared by the service, the dashboard and the screensaver. */
public final class Monitor {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "monitor");
        t.setDaemon(true);
        return t;
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static volatile Snapshot last;

    private Monitor() {}

    public interface Callback {
        void done(Snapshot s);
    }

    /** Poll in the background; the callback runs on the main thread. Polls are serial, so callers never overlap. */
    public static void refresh(Context ctx, Callback cb) {
        Context app = ctx.getApplicationContext();
        IO.execute(() -> {
            Snapshot s = Repo.snapshot(ConfigStore.get(app));
            Snapshot prev = last;
            // A failed poll keeps the last good apps on screen, with the error shown beside them.
            if (prev != null && s.apps.isEmpty() && !s.error.isEmpty()) {
                prev.error = s.error;
                s = prev;
            } else {
                last = s;
            }
            Snapshot out = s;
            MAIN.post(() -> cb.done(out));
        });
    }

    public static void detail(Context ctx, App app, java.util.function.Consumer<Detail> cb) {
        Context a = ctx.getApplicationContext();
        IO.execute(() -> {
            Detail d = Repo.detail(ConfigStore.get(a), app);
            MAIN.post(() -> cb.accept(d));
        });
    }
}
