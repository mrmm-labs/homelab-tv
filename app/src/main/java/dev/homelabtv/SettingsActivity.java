package dev.homelabtv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Settings you can drive with a remote. Every change is saved at once. */
public class SettingsActivity extends Activity {
    private LinearLayout list;
    private String focusTitle = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(Ui.dp(this, 64), Ui.dp(this, 24), Ui.dp(this, 64), Ui.dp(this, 12));
        root.addView(Ui.text(this, "Settings", 30, Ui.TEXT, true));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.setClipChildren(false);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        Config c = ConfigStore.get(this);
        list.removeAllViews();
        section("Data sources");
        toggle("Demo data", () -> c.demo, v -> c.demo = v);
        text("Prometheus URL", () -> c.promUrl.isEmpty() ? "not set" : c.promUrl, c.promUrl, InputType.TYPE_TEXT_VARIATION_URI, v -> c.promUrl = v);
        text("Alertmanager URL", () -> c.amUrl.isEmpty() ? "not set" : c.amUrl, c.amUrl, InputType.TYPE_TEXT_VARIATION_URI, v -> c.amUrl = v);
        cycle("Authentication", () -> c.authType, new String[] {"none", "basic", "bearer"}, v -> c.authType = v);
        if (c.authType.equals("basic")) {
            text("Username", () -> c.authUser.isEmpty() ? "not set" : c.authUser, c.authUser, InputType.TYPE_CLASS_TEXT, v -> c.authUser = v);
            text("Password", () -> c.authPassword.isEmpty() ? "not set" : "set", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, v -> c.authPassword = v);
        } else if (c.authType.equals("bearer")) {
            text("Token", () -> c.authToken.isEmpty() ? "not set" : "set", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, v -> c.authToken = v);
        }
        cycle("Poll every (seconds)", () -> String.valueOf(c.pollSeconds), new String[] {"30", "60", "120", "300"}, v -> c.pollSeconds = Integer.parseInt(v));
        action("Test connection", "", this::testConnection);
        action("Set up from a phone (QR code)", "", () -> startActivity(new Intent(this, QrActivity.class)));

        section("Critical alert pop-up");
        toggle("Show a card over other apps", () -> c.overlayEnabled, v -> c.overlayEnabled = v);
        info("Permission to draw over apps", Overlay.allowed(this) ? "granted" : "not granted, see README (appops)");

        section("Screensaver");
        toggle("Dashboard takes turns over the screensaver", () -> c.ssEnabled, v -> c.ssEnabled = v);
        cycle("Dashboard every (minutes)", () -> String.valueOf(c.ssEveryMinutes), new String[] {"2", "5", "10", "15", "30", "60"}, v -> c.ssEveryMinutes = Integer.parseInt(v));
        cycle("Dashboard stays (seconds)", () -> String.valueOf(c.ssDashboardSeconds), new String[] {"30", "60", "120", "300"}, v -> c.ssDashboardSeconds = Integer.parseInt(v));
        toggle("Stay on the dashboard while something is red", () -> c.ssWhileRed, v -> c.ssWhileRed = v);

        View target = null;
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            if (!v.isFocusable()) continue;
            if (target == null) target = v;
            if (focusTitle.equals(v.getTag())) target = v;
        }
        if (target != null) target.requestFocus();
    }

    private void section(String s) {
        TextView t = Ui.text(this, s.toUpperCase(), 14, Ui.MUTED, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(Ui.dp(this, 6), Ui.dp(this, 18), 0, Ui.dp(this, 4));
        list.addView(t);
    }

    private void info(String title, String value) {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(Ui.dp(this, 18), Ui.dp(this, 6), Ui.dp(this, 18), Ui.dp(this, 6));
        r.addView(Ui.text(this, title, 16, Ui.MUTED, false), Ui.lp(0, -2, 1f));
        r.addView(Ui.text(this, value, 16, value.startsWith("granted") ? Ui.GREEN : Ui.AMBER, false));
        list.addView(r);
    }

    private LinearLayout row(String title, Supplier<String> value, Runnable click) {
        LinearLayout r = Ui.focusable(this, Ui.PANEL, Ui.tint(Color.WHITE, 0.10f), false);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setTag(title);
        r.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 18), Ui.dp(this, 10));
        r.addView(Ui.text(this, title, 18, Ui.TEXT, true), Ui.lp(0, -2, 1f));
        TextView v = Ui.text(this, value.get(), 18, Ui.GREEN, false);
        v.setSingleLine(true);
        v.setMaxWidth(Ui.dp(this, 420));
        r.addView(v);
        r.setOnClickListener(x -> {
            focusTitle = title;
            click.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        list.addView(r, lp);
        return r;
    }

    private void commit() {
        try {
            ConfigStore.put(this, ConfigStore.get(this));
        } catch (IOException e) {
            new AlertDialog.Builder(this).setMessage("Could not save: " + e.getMessage()).setPositiveButton("OK", null).show();
        }
        build();
    }

    private void toggle(String title, Supplier<Boolean> get, Consumer<Boolean> set) {
        row(title, () -> get.get() ? "On" : "Off", () -> {
            set.accept(!get.get());
            commit();
        });
    }

    private void cycle(String title, Supplier<String> get, String[] values, Consumer<String> set) {
        row(title, get, () -> {
            int i = 0;
            for (int k = 0; k < values.length; k++) if (values[k].equals(get.get())) i = k;
            set.accept(values[(i + 1) % values.length]);
            commit();
        });
    }

    private void text(String title, Supplier<String> shown, String current, int type, Consumer<String> set) {
        row(title, shown, () -> {
            EditText e = new EditText(this);
            e.setInputType(type);
            e.setSingleLine(true);
            e.setText(current);
            e.setSelection(current.length());
            new AlertDialog.Builder(this).setTitle(title).setView(e)
                    .setPositiveButton("Save", (d, w) -> {
                        set.accept(e.getText().toString().trim());
                        commit();
                    }).setNegativeButton("Cancel", null).show();
        });
    }

    private void action(String title, String value, Runnable run) {
        row(title, () -> value, run);
    }

    private void testConnection() {
        Config c = ConfigStore.get(this);
        AlertDialog d = new AlertDialog.Builder(this).setMessage("Testing...").setPositiveButton("OK", null).show();
        new Thread(() -> {
            String r = Repo.test(c);
            runOnUiThread(() -> d.setMessage(r));
        }).start();
    }
}
