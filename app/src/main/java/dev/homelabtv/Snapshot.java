package dev.homelabtv;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** One poll of Prometheus and Alertmanager, already classified. */
public final class Snapshot {
    public List<App> apps = new ArrayList<>();
    public Map<String, List<App>> groups;
    public List<Alert> alerts = new ArrayList<>();
    public int nodesUp, nodesTotal, targetsDown, healthy, critical, warning, redApps;
    public Level overall = Level.GREEN;
    public boolean argocd = true;
    public boolean alertsOk = true;
    public long at = System.currentTimeMillis();
    /** Set when something could not be read; the rest of the snapshot is still valid. */
    public String error = "";

    public String pill() {
        if (critical > 0) return critical + " critical";
        if (redApps > 0) return redApps + (redApps == 1 ? " app down" : " apps down");
        return healthy + "/" + apps.size() + " apps healthy";
    }

    public static Snapshot build(List<App> apps, List<Alert> alerts, Config c) {
        Snapshot s = new Snapshot();
        for (App a : apps) {
            if (c.hidden(a.name, a.namespace)) continue;
            for (Alert al : alerts) if (al.namespace.equals(a.namespace)) a.alerts.add(al);
            a.alerts.sort((x, y) -> {
                Level lx = Classifier.alertLevel(x, c), ly = Classifier.alertLevel(y, c);
                return Integer.compare(ly == null ? -1 : ly.ordinal(), lx == null ? -1 : lx.ordinal());
            });
            a.level = Classifier.appLevel(a.health, a.sync, a.alerts, c);
            s.apps.add(a);
            if (a.health.equalsIgnoreCase("healthy")) s.healthy++;
            if (a.level == Level.RED) s.redApps++;
            if (a.level.ordinal() > s.overall.ordinal()) s.overall = a.level;
        }
        s.alerts = alerts;
        s.critical = Classifier.count(alerts, c, Level.RED);
        s.warning = Classifier.count(alerts, c, Level.AMBER);
        if (s.critical > 0) s.overall = Level.RED;
        s.groups = Grouper.group(s.apps, c);
        return s;
    }
}
