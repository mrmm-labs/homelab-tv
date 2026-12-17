package dev.homelabtv;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Colours and small view builders. Everything is built in code: no layout files, no libraries. */
public final class Ui {
    public static final int BG = Color.parseColor("#0B0F14");
    public static final int PANEL = Color.parseColor("#151C24");
    public static final int TEXT = Color.parseColor("#F2F5F8");
    public static final int MUTED = Color.parseColor("#9AA7B4");
    public static final int RED = Color.parseColor("#E5484D");
    public static final int AMBER = Color.parseColor("#F5A524");
    public static final int GREEN = Color.parseColor("#30A46C");

    private Ui() {}

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static int color(Level l) {
        return l == Level.RED ? RED : l == Level.AMBER ? AMBER : GREEN;
    }

    public static int tint(int color, float alpha) {
        return Color.argb((int) (255 * alpha), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setSingleLine(false);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    public static GradientDrawable box(Context c, int fill, int stroke, int strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        if (strokeDp > 0) d.setStroke(dp(c, strokeDp), stroke);
        return d;
    }

    /** A focusable panel whose border turns white and which grows a little under the D-pad focus. */
    public static LinearLayout focusable(Context c, int fill, int border) {
        return focusable(c, fill, border, true);
    }

    /** grow=false for full-width list rows, which a scale-up would push past the screen edge. */
    public static LinearLayout focusable(Context c, int fill, int border, boolean grow) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setFocusable(true);
        l.setClickable(true);
        l.setBackground(box(c, fill, border, 2, 10));
        l.setOnFocusChangeListener((v, focused) -> {
            l.setBackground(focused ? box(c, fill, Color.WHITE, 4, 10) : box(c, fill, border, 2, 10));
            if (grow) v.animate().scaleX(focused ? 1.05f : 1f).scaleY(focused ? 1.05f : 1f).setDuration(120).start();
            v.setTranslationZ(focused ? 8 : 0);
        });
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static View spacer(Context c, int dpH) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dpH)));
        return v;
    }

    public static TextView pill(Context c, String s, int color, float sp) {
        TextView t = text(c, s, sp, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 5), dp(c, 14), dp(c, 5));
        t.setBackground(box(c, color, 0, 0, 40));
        return t;
    }

    public static String ago(long since) {
        long m = Math.max(0, (System.currentTimeMillis() - since) / 60_000);
        if (m < 1) return "just now";
        if (m < 60) return m + " min";
        if (m < 48 * 60) return (m / 60) + " h " + (m % 60) + " min";
        return (m / 1440) + " d";
    }

    public static String bytes(double b) {
        if (b >= 1024.0 * 1024 * 1024) return String.format(Locale.ROOT, "%.1f GiB", b / (1024.0 * 1024 * 1024));
        return String.format(Locale.ROOT, "%.0f MiB", b / (1024.0 * 1024));
    }

    public static String cpu(double cores) {
        return cores < 1 ? String.format(Locale.ROOT, "%.0f m", cores * 1000) : String.format(Locale.ROOT, "%.2f cores", cores);
    }

    public static String num(Double d) {
        return d == null ? "n/a" : String.format(Locale.ROOT, "%.0f", d);
    }
}
