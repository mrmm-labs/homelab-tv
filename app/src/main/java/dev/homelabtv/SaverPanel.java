package dev.homelabtv;

import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;

/**
 * The screensaver picture: a dim summary on black that drifts slowly (a full lap every 10 and 7 minutes) so no pixel
 * stays lit. Quiet when all is well, brighter when something needs you. Used by the dream and by the cover over other screensavers.
 */
final class SaverPanel extends FrameLayout {
    private final LinearLayout panel;
    private final float ampX, ampY;
    private final long t0 = System.currentTimeMillis();
    private final Runnable drift = new Runnable() {
        @Override
        public void run() {
            double t = (System.currentTimeMillis() - t0) / 1000.0;
            panel.setTranslationX((float) (ampX * Math.sin(t * 2 * Math.PI / 600)));
            panel.setTranslationY((float) (ampY * Math.cos(t * 2 * Math.PI / 420)));
            postDelayed(this, 2000);
        }
    };

    SaverPanel(Context c) {
        super(c);
        setBackgroundColor(0xFF000000);
        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.START);
        addView(panel, new FrameLayout.LayoutParams(Ui.dp(c, 640), -2, Gravity.CENTER));
        ampX = Ui.dp(c, 90);
        ampY = Ui.dp(c, 50);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(drift);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(drift);
        super.onDetachedFromWindow();
    }

    void draw(Snapshot s) {
        Context c = getContext();
        Config cfg = ConfigStore.get(c);
        panel.removeAllViews();
        panel.setAlpha(s.overall == Level.GREEN ? 0.45f : s.overall == Level.AMBER ? 0.7f : 0.95f);
        panel.addView(Ui.text(c, DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()), 56, Ui.TEXT, false));
        TextView pill = Ui.pill(c, s.apps.isEmpty() ? (cfg.demo ? "demo" : "no data") : s.pill(), s.apps.isEmpty() ? Ui.MUTED : Ui.color(s.overall), 28);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = Ui.dp(c, 12);
        lp.bottomMargin = Ui.dp(c, 14);
        panel.addView(pill, lp);
        panel.addView(Ui.text(c, "Nodes " + s.nodesUp + "/" + s.nodesTotal + "     Targets down " + s.targetsDown + "     Alerts " + s.critical + " critical", 18, Ui.MUTED, false));
        int shown = 0;
        for (App a : s.apps) {
            if (a.level == Level.GREEN || shown == 5) continue;
            shown++;
            TextView t = Ui.text(c, (a.level == Level.RED ? "●  " : "○  ") + a.name + "   " + a.health, 24, Ui.color(a.level), true);
            t.setSingleLine(true);
            t.setPadding(0, Ui.dp(c, shown == 1 ? 18 : 6), 0, 0);
            panel.addView(t);
        }
        if (shown == 0 && !s.apps.isEmpty()) {
            TextView t = Ui.text(c, "All apps healthy", 26, Ui.GREEN, false);
            t.setPadding(0, Ui.dp(c, 18), 0, 0);
            panel.addView(t);
        }
    }
}
