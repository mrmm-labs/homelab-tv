package dev.homelabtv;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.WindowManager;

/**
 * Puts the dashboard over whatever screensaver is running. An app cannot end or replace another app's screensaver, but
 * an overlay window sits above it, so this is how the dashboard takes a turn. It never takes focus: any key still goes
 * to the screensaver underneath and wakes the TV.
 */
final class SaverCover {
    private static SaverPanel shown;

    private SaverCover() {}

    static boolean showing() {
        return shown != null;
    }

    static void show(Context ctx, Snapshot s) {
        if (shown != null || !Overlay.allowed(ctx)) return;
        Context c = ctx.getApplicationContext();
        SaverPanel v = new SaverPanel(c);
        if (s != null) v.draw(s);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.OPAQUE);
        try {
            ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).addView(v, p);
            shown = v;
        } catch (RuntimeException ignored) {
        }
    }

    static void update(Snapshot s) {
        if (shown != null) shown.draw(s);
    }

    static void hide(Context c) {
        if (shown == null) return;
        try {
            ((WindowManager) c.getApplicationContext().getSystemService(Context.WINDOW_SERVICE)).removeView(shown);
        } catch (RuntimeException ignored) {
        }
        shown = null;
    }
}
