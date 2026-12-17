package dev.homelabtv;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Turns a Config into a Snapshot (or a Detail) by asking Prometheus and Alertmanager, or the demo data. */
public final class Repo {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "repo");
        t.setDaemon(true);
        return t;
    });

    private Repo() {}

    public static Snapshot snapshot(Config c) {
        if (c.demo) return Demo.snapshot(c);
        Snapshot s;
        StringBuilder err = new StringBuilder();
        if (c.promUrl.isEmpty()) {
            s = Snapshot.build(new ArrayList<>(), new ArrayList<>(), c);
            err.append("Prometheus URL not set. ");
        } else {
            Future<List<Parse.Sample>> apps = POOL.submit(() -> prom(c, c.qApps));
            Future<List<Parse.Sample>> nodesTotal = POOL.submit(() -> prom(c, c.qNodesTotal));
            Future<List<Parse.Sample>> nodesUp = POOL.submit(() -> prom(c, c.qNodesUp));
            Future<List<Parse.Sample>> down = POOL.submit(() -> prom(c, c.qTargetsDown));
            Future<List<Alert>> alerts = POOL.submit(() -> c.amUrl.isEmpty() ? new ArrayList<Alert>()
                    : Parse.alerts(Http.get(c.amUrl + c.alertsPath, c), c.alertNamespaceLabel));
            List<App> appList = new ArrayList<>();
            boolean argocd = true;
            try {
                for (Parse.Sample p : get(apps)) {
                    String ns = p.labels.getOrDefault("dest_namespace", "");
                    String name = p.labels.getOrDefault("name", ns);
                    appList.add(new App(name, ns, p.labels.getOrDefault("project", ""),
                            p.labels.getOrDefault("health_status", "Unknown"), p.labels.getOrDefault("sync_status", "")));
                }
                if (appList.isEmpty()) {
                    argocd = false;
                    for (Parse.Sample p : prom(c, c.qAppsFallback)) {
                        String ns = p.labels.getOrDefault("namespace", "");
                        if (!ns.isEmpty()) appList.add(new App(ns, ns, "", p.value > 0 ? "Degraded" : "Healthy", ""));
                    }
                }
            } catch (Exception e) {
                err.append(message("Prometheus", e)).append(' ');
            }
            List<Alert> alertList = new ArrayList<>();
            boolean alertsOk = true;
            try {
                alertList = get(alerts);
            } catch (Exception e) {
                err.append(message("Alertmanager", e)).append(' ');
                alertsOk = false;
            }
            s = Snapshot.build(appList, alertList, c);
            s.argocd = argocd;
            s.alertsOk = alertsOk;
            s.nodesTotal = (int) scalar(nodesTotal);
            s.nodesUp = (int) scalar(nodesUp);
            s.targetsDown = (int) scalar(down);
        }
        s.error = err.toString().trim();
        return s;
    }

    public static Detail detail(Config c, App app) {
        if (c.demo) return Demo.detail(app);
        Detail d = new Detail();
        try {
            Future<Double> ready = POOL.submit(() -> forNamespace(c, c.qPodsReady, app.namespace));
            Future<Double> total = POOL.submit(() -> forNamespace(c, c.qPodsTotal, app.namespace));
            Future<Double> restarts = POOL.submit(() -> forNamespace(c, c.qRestarts, app.namespace));
            Future<Double> cpu = POOL.submit(() -> forNamespace(c, c.qCpu, app.namespace));
            Future<Double> mem = POOL.submit(() -> forNamespace(c, c.qMemory, app.namespace));
            d.podsReady = get(ready);
            d.podsTotal = get(total);
            d.restarts = get(restarts);
            d.cpuCores = get(cpu);
            d.memoryBytes = get(mem);
        } catch (Exception e) {
            d.error = message("Prometheus", e);
        }
        return d;
    }

    /** Result for the namespace, or null when the series is absent. */
    private static Double forNamespace(Config c, String query, String ns) throws Exception {
        for (Parse.Sample p : prom(c, query)) if (ns.equals(p.labels.get("namespace"))) return p.value;
        return null;
    }

    public static List<Parse.Sample> prom(Config c, String query) throws Exception {
        if (query.trim().isEmpty()) return new ArrayList<>();
        return Parse.samples(Http.get(c.promUrl + "/api/v1/query?query=" + URLEncoder.encode(query, "UTF-8"), c));
    }

    private static double scalar(Future<List<Parse.Sample>> f) {
        try {
            List<Parse.Sample> l = f.get();
            return l.isEmpty() ? 0 : l.get(0).value;
        } catch (Exception e) {
            return 0;
        }
    }

    private static <T> T get(Future<T> f) throws Exception {
        try {
            return f.get();
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
        }
    }

    private static String message(String who, Exception e) {
        return who + ": " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
    }

    /** One-line check for the Settings "Test connection" row. */
    public static String test(Config c) {
        if (c.demo) return "Demo mode is on: no network used";
        StringBuilder sb = new StringBuilder();
        try {
            sb.append("Prometheus OK, ").append(prom(c, "count(up)").size() > 0 ? "targets found" : "no targets");
        } catch (Exception e) {
            sb.append(message("Prometheus", e));
        }
        sb.append("\n");
        try {
            sb.append("Alertmanager OK, ").append(Parse.alerts(Http.get(c.amUrl + c.alertsPath, c), c.alertNamespaceLabel).size()).append(" alerts");
        } catch (Exception e) {
            sb.append(message("Alertmanager", e));
        }
        return sb.toString();
    }
}
