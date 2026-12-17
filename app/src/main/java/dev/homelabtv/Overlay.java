package dev.homelabtv;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** A small corner card over whatever is playing; it never takes focus, so the remote keeps working for the app below. */
public final class Overlay {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static View shown;
    private static Runnable hide;

    private Overlay() {}

    public static boolean allowed(Context c) {
        return Settings.canDrawOverlays(c);
    }

    public static void show(Context ctx, List<Alert> fresh, int seconds) {
        if (fresh.isEmpty() || !allowed(ctx)) return;
        Context c = ctx.getApplicationContext();
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        dismiss(c);
        Alert a = fresh.get(0);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(c, 18), Ui.dp(c, 12), Ui.dp(c, 18), Ui.dp(c, 12));
        card.setBackground(Ui.box(c, Ui.tint(Ui.BG, 0.94f), Ui.RED, 3, 12));
        card.addView(Ui.text(c, "CRITICAL ALERT", 12, Ui.RED, true));
        card.addView(Ui.text(c, a.name, 20, Ui.TEXT, true));
        String where = a.namespace.isEmpty() ? a.summary : a.namespace + (a.summary.isEmpty() ? "" : " - " + a.summary);
        if (!where.isEmpty()) {
            TextView t = Ui.text(c, where, 14, Ui.MUTED, false);
            t.setMaxLines(2);
            card.addView(t);
        }
        if (fresh.size() > 1) card.addView(Ui.text(c, "+" + (fresh.size() - 1) + " more", 14, Ui.AMBER, true));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(Ui.dp(c, 380), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.END;
        p.x = Ui.dp(c, 32);
        p.y = Ui.dp(c, 28);
        try {
            wm.addView(card, p);
        } catch (RuntimeException e) {
            return;
        }
        shown = card;
        hide = () -> dismiss(c);
        MAIN.postDelayed(hide, seconds * 1000L);
    }

    public static void dismiss(Context c) {
        if (hide != null) MAIN.removeCallbacks(hide);
        hide = null;
        if (shown != null) {
            try {
                ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).removeView(shown);
            } catch (RuntimeException ignored) {
            }
            shown = null;
        }
    }
}
