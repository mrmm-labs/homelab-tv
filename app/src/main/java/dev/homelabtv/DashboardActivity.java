package dev.homelabtv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;

/** The full dashboard: totals on top, a tile per app below, worst first. OK on a tile opens its drill-down. */
public class DashboardActivity extends Activity {
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout stats, content;
    private TextView pill, status, notice;
    private View settingsButton;
    private ViewGroup pillHolder;
    private String signature = "", focusedKey = "";
    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            Monitor.refresh(DashboardActivity.this, DashboardActivity.this::render);
            h.postDelayed(this, Math.max(15, ConfigStore.get(DashboardActivity.this).pollSeconds) * 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(Ui.dp(this, 36), Ui.dp(this, 22), Ui.dp(this, 36), Ui.dp(this, 10));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setClipChildren(false);
        root.setClipChildren(false);
        head.addView(Ui.text(this, "Homelab", 28, Ui.TEXT, true));
        pillHolder = new LinearLayout(this);
        ((LinearLayout) pillHolder).setPadding(Ui.dp(this, 16), 0, 0, 0);
        head.addView(pillHolder);
        View fill = new View(this);
        head.addView(fill, Ui.lp(0, 1, 1));
        status = Ui.text(this, "", 14, Ui.MUTED, false);
        head.addView(status);
        LinearLayout btn = Ui.focusable(this, Ui.PANEL, Ui.tint(Color.WHITE, 0.25f));
        btn.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        btn.addView(Ui.text(this, "Settings", 16, Ui.TEXT, true));
        btn.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
        blp.leftMargin = Ui.dp(this, 20);
        head.addView(btn, blp);
        settingsButton = btn;
        root.addView(head);
        root.addView(Ui.spacer(this, 12));

        stats = new LinearLayout(this);
        stats.setClipChildren(false);
        root.addView(stats, new LinearLayout.LayoutParams(-1, -2));
        notice = Ui.text(this, "", 15, Ui.AMBER, false);
        notice.setPadding(0, Ui.dp(this, 8), 0, 0);
        root.addView(notice);

        ScrollView scroll = new ScrollView(this);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 12));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            MonitorService.start(this);
        } catch (RuntimeException ignored) {
        }
        if (Monitor.last != null) render(Monitor.last);
        h.post(poll);
    }

    @Override
    protected void onPause() {
        h.removeCallbacksAndMessages(null);
        super.onPause();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onKeyDown(keyCode, e);
    }

    private void render(Snapshot s) {
        View f = getCurrentFocus();
        if (f != null && f.getTag() instanceof String) focusedKey = (String) f.getTag();
        status.setText((s.error.isEmpty() ? "Updated " : "Stale, ") + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(s.at)));
        Config c = ConfigStore.get(this);
        String sig = s.pill() + s.nodesUp + s.nodesTotal + s.targetsDown + s.error + c.demo + c.promUrl.isEmpty();
        for (App a : s.apps) sig += "|" + a.name + a.level + a.health + a.sync + a.alerts.size();
        if (sig.equals(signature)) return;
        signature = sig;

        pillHolder.removeAllViews();
        if (!s.apps.isEmpty()) pillHolder.addView(Ui.pill(this, s.pill(), Ui.color(s.overall), 18));
        notice.setText(c.promUrl.isEmpty() && !c.demo
                ? "Not set up yet. Open Settings to enter your Prometheus URL, or push a config.json from a computer (see the README)."
                : s.error);
        notice.setVisibility(notice.getText().length() == 0 ? View.GONE : View.VISIBLE);

        stats.removeAllViews();
        stat("Nodes up", s.nodesUp + "/" + s.nodesTotal, s.nodesTotal > 0 && s.nodesUp < s.nodesTotal ? Ui.RED : Ui.GREEN, false);
        stat(s.argocd ? "Apps healthy" : "Namespaces healthy", s.healthy + "/" + s.apps.size(), s.healthy < s.apps.size() ? Ui.AMBER : Ui.GREEN, false);
        stat("Critical alerts", String.valueOf(s.critical), s.critical > 0 ? Ui.RED : Ui.GREEN, true);
        stat("Targets down", String.valueOf(s.targetsDown), s.targetsDown > 0 ? Ui.AMBER : Ui.GREEN, false);

        content.removeAllViews();
        View focusTarget = null, firstTile = null;
        int cols = 5;
        for (Map.Entry<String, List<App>> g : s.groups.entrySet()) {
            Level worst = g.getValue().get(0).level;
            TextView t = Ui.text(this, g.getKey().toUpperCase() + "  " + g.getValue().size(), 15, worst == Level.GREEN ? Ui.MUTED : Ui.color(worst), true);
            t.setLetterSpacing(0.08f);
            t.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, Ui.dp(this, 6));
            content.addView(t);
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(cols);
            grid.setClipChildren(false);
            for (App a : g.getValue()) {
                View tile = tile(a);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                lp.width = 0;
                lp.height = Ui.dp(this, 66);
                int m = Ui.dp(this, 5);
                lp.setMargins(m, m, m, m);
                grid.addView(tile, lp);
                if (firstTile == null) firstTile = tile;
                if (a.name.equals(focusedKey)) focusTarget = tile;
            }
            content.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        }
        View target = focusTarget != null ? focusTarget : firstTile != null ? firstTile : settingsButton;
        // The system parks focus on the Settings button before the first render; move it to the worst tile.
        if (focusTarget != null || f == null || f == settingsButton || !f.isAttachedToWindow()) target.requestFocus();
    }

    private void stat(String label, String value, int color, boolean focusable) {
        LinearLayout box = focusable ? Ui.focusable(this, Ui.PANEL, Ui.tint(color, 0.7f)) : new LinearLayout(this);
        if (!focusable) {
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(Ui.box(this, Ui.PANEL, Ui.tint(color, 0.7f), 2, 10));
        } else {
            box.setOnClickListener(v -> startActivity(new Intent(this, DetailActivity.class).putExtra("app", "*")));
        }
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        box.addView(Ui.text(this, label, 14, Ui.MUTED, false));
        box.addView(Ui.text(this, value, 36, color, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
        stats.addView(box, lp);
    }

    private View tile(App a) {
        int col = Ui.color(a.level);
        LinearLayout t = Ui.focusable(this, a.level == Level.GREEN ? Ui.PANEL : Ui.tint(col, 0.22f), a.level == Level.GREEN ? Ui.tint(Color.WHITE, 0.12f) : col);
        t.setTag(a.name);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        TextView name = Ui.text(this, a.name, 16, Ui.TEXT, true);
        name.setMaxLines(2);
        t.addView(name);
        int real = Classifier.relevant(a.alerts, ConfigStore.get(this)).size();
        String sub = a.health + (a.sync.isEmpty() || a.sync.equalsIgnoreCase("synced") ? "" : " / " + a.sync) + (real > 0 ? "  " + real + " alert" + (real == 1 ? "" : "s") : "");
        TextView st = Ui.text(this, sub, 12, a.level == Level.GREEN ? Ui.MUTED : col, false);
        st.setSingleLine(true);
        t.addView(st);
        t.setOnClickListener(v -> startActivity(new Intent(this, DetailActivity.class).putExtra("app", a.name)));
        return t;
    }
}
