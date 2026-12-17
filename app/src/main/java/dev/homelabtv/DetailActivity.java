package dev.homelabtv;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** One app: ArgoCD state, pods, restarts, CPU, memory, and the alerts firing in its namespace. app="*" lists every alert. */
public class DetailActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Config c = ConfigStore.get(this);
        Snapshot s = Monitor.last;
        String key = getIntent().getStringExtra("app");
        App app = null;
        if (s != null) for (App a : s.apps) if (a.name.equals(key)) app = a;
        boolean all = "*".equals(key);
        if (app == null && !all) {
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(Ui.dp(this, 48), Ui.dp(this, 28), Ui.dp(this, 48), Ui.dp(this, 20));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(this, all ? "Alerts firing" : app.name, 32, Ui.TEXT, true));
        if (!all) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = Ui.dp(this, 18);
            head.addView(Ui.pill(this, app.level == Level.RED ? "RED" : app.level == Level.AMBER ? "AMBER" : "OK", Ui.color(app.level), 16), lp);
        }
        root.addView(head);

        List<Alert> alerts;
        if (all) {
            alerts = Classifier.relevant(s == null ? new ArrayList<>() : s.alerts, c);
        } else {
            alerts = Classifier.relevant(app.alerts, c);
            root.addView(Ui.text(this, "namespace " + app.namespace + (app.project.isEmpty() ? "" : "   project " + app.project), 15, Ui.MUTED, false));
            root.addView(Ui.spacer(this, 14));
            LinearLayout row = new LinearLayout(this);
            row.addView(info("ArgoCD health", app.health.isEmpty() ? "n/a" : app.health, healthColor(app.health, c)));
            row.addView(info("Sync", app.sync.isEmpty() ? "n/a" : app.sync, c.amberSync.contains(app.sync.toLowerCase()) ? Ui.AMBER : Ui.TEXT));
            root.addView(row);
            LinearLayout row2 = new LinearLayout(this);
            TextView pods = value(), restarts = value(), cpu = value(), mem = value();
            row2.addView(box("Pods ready", pods));
            row2.addView(box("Restarts, 24 h", restarts));
            row2.addView(box("CPU", cpu));
            row2.addView(box("Memory", mem));
            root.addView(row2);
            Monitor.detail(this, app, d -> {
                pods.setText(d.podsReady == null ? "n/a" : Ui.num(d.podsReady) + " / " + Ui.num(d.podsTotal));
                if (d.podsReady != null && d.podsTotal != null && d.podsReady < d.podsTotal) pods.setTextColor(Ui.AMBER);
                restarts.setText(Ui.num(d.restarts));
                if (d.restarts != null && d.restarts > 0) restarts.setTextColor(Ui.AMBER);
                cpu.setText(d.cpuCores == null ? "n/a" : Ui.cpu(d.cpuCores));
                mem.setText(d.memoryBytes == null ? "n/a" : Ui.bytes(d.memoryBytes));
                if (!d.error.isEmpty()) pods.setText("error");
            });
        }

        root.addView(Ui.spacer(this, 16));
        root.addView(Ui.text(this, alerts.isEmpty() ? "No alerts firing" : alerts.size() + (alerts.size() == 1 ? " alert firing" : " alerts firing"), 18, alerts.isEmpty() ? Ui.GREEN : Ui.TEXT, true));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        View first = null;
        for (Alert a : alerts) {
            Level l = Classifier.alertLevel(a, c);
            LinearLayout r = Ui.focusable(this, Ui.PANEL, Ui.tint(Ui.color(l), 0.8f), false);
            r.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            LinearLayout top = new LinearLayout(this);
            top.addView(Ui.text(this, a.severity.isEmpty() ? "none" : a.severity.toUpperCase(), 14, Ui.color(l), true));
            TextView n = Ui.text(this, "   " + a.name + (all && !a.namespace.isEmpty() ? "  (" + a.namespace + ")" : ""), 17, Ui.TEXT, true);
            top.addView(n, Ui.lp(0, -2, 1f));
            top.addView(Ui.text(this, "for " + Ui.ago(a.startsAt), 15, Ui.MUTED, false));
            r.addView(top);
            if (!a.summary.isEmpty()) {
                TextView sum = Ui.text(this, a.summary, 14, Ui.MUTED, false);
                sum.setMaxLines(2);
                r.addView(sum);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            list.addView(r, lp);
            if (first == null) first = r;
        }
        ScrollView sv = new ScrollView(this);
        sv.setClipChildren(false);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        if (first != null) first.requestFocus();
    }

    private int healthColor(String health, Config c) {
        String h = health.toLowerCase();
        return c.redHealth.contains(h) ? Ui.RED : c.amberHealth.contains(h) ? Ui.AMBER : Ui.GREEN;
    }

    private TextView value() {
        return Ui.text(this, "...", 30, Ui.TEXT, true);
    }

    private View info(String label, String value, int color) {
        TextView v = Ui.text(this, value, 30, color, true);
        return box(label, v);
    }

    private View box(String label, TextView value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.box(this, Ui.PANEL, Ui.tint(Color.WHITE, 0.12f), 2, 10));
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        box.addView(Ui.text(this, label, 14, Ui.MUTED, false));
        box.addView(value);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
        box.setLayoutParams(lp);
        return box;
    }
}
