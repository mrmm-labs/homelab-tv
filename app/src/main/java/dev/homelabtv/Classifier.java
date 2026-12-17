package dev.homelabtv;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The colour rules. Red: a critical alert or health Degraded/Missing. Amber: any other real alert, Progressing or OutOfSync. */
public final class Classifier {
    private Classifier() {}

    /** Level one alert contributes, or null when its severity is ignored (info, none). */
    public static Level alertLevel(Alert a, Config c) {
        String s = a.severity.toLowerCase(Locale.ROOT);
        if (c.ignoreSeverities.contains(s)) return null;
        return c.redSeverities.contains(s) ? Level.RED : Level.AMBER;
    }

    public static Level appLevel(String health, String sync, List<Alert> alerts, Config c) {
        Level level = Level.GREEN;
        String h = health.toLowerCase(Locale.ROOT), s = sync.toLowerCase(Locale.ROOT);
        if (c.redHealth.contains(h)) return Level.RED;
        if (c.amberHealth.contains(h) || c.amberSync.contains(s)) level = Level.AMBER;
        for (Alert a : alerts) {
            Level l = alertLevel(a, c);
            if (l == Level.RED) return Level.RED;
            if (l == Level.AMBER) level = Level.AMBER;
        }
        return level;
    }

    /** Alerts that count at all, worst first. */
    public static List<Alert> relevant(List<Alert> alerts, Config c) {
        List<Alert> out = new ArrayList<>();
        for (Alert a : alerts) if (alertLevel(a, c) != null) out.add(a);
        out.sort((x, y) -> alertLevel(y, c).compareTo(alertLevel(x, c)));
        return out;
    }

    public static int count(List<Alert> alerts, Config c, Level level) {
        int n = 0;
        for (Alert a : alerts) if (alertLevel(a, c) == level) n++;
        return n;
    }
}
