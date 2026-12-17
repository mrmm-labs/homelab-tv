package dev.homelabtv;

import java.util.ArrayList;
import java.util.List;

/** Made-up data for screenshots and for trying the app without a homelab. */
public final class Demo {
    private Demo() {}

    private static final String[][] APPS = {
        // name, project, health, sync
        {"jellyfin", "media", "Healthy", "Synced"}, {"sonarr", "media", "Healthy", "Synced"},
        {"radarr", "media", "Healthy", "Synced"}, {"prowlarr", "media", "Healthy", "Synced"},
        {"qbittorrent", "media", "Healthy", "Synced"}, {"audiobookshelf", "media", "Healthy", "Synced"},
        {"immich", "media", "Progressing", "Synced"}, {"navidrome", "media", "Healthy", "Synced"},
        {"traefik", "infra", "Healthy", "Synced"}, {"cert-manager", "infra", "Healthy", "Synced"},
        {"cilium", "infra", "Healthy", "Synced"}, {"coredns", "infra", "Healthy", "Synced"},
        {"external-dns", "infra", "Healthy", "Synced"}, {"metallb", "infra", "Healthy", "Synced"},
        {"longhorn", "infra", "Healthy", "Synced"}, {"argocd", "infra", "Healthy", "Synced"},
        {"grafana", "observability", "Healthy", "OutOfSync"}, {"prometheus", "observability", "Healthy", "Synced"},
        {"loki", "observability", "Healthy", "Synced"}, {"alertmanager", "observability", "Healthy", "Synced"},
        {"uptime-kuma", "observability", "Healthy", "Synced"}, {"ntfy", "observability", "Healthy", "Synced"},
        {"vaultwarden", "security", "Healthy", "Synced"}, {"authelia", "security", "Healthy", "Synced"},
        {"crowdsec", "security", "Healthy", "Synced"}, {"wireguard", "security", "Healthy", "Synced"},
        {"nextcloud", "data", "Degraded", "Synced"}, {"postgres", "data", "Healthy", "Synced"},
        {"redis", "data", "Healthy", "Synced"}, {"minio", "data", "Healthy", "Synced"},
        {"paperless", "data", "Healthy", "Synced"}, {"syncthing", "data", "Healthy", "Synced"},
        {"home-assistant", "home", "Healthy", "Synced"}, {"mosquitto", "home", "Healthy", "Synced"},
        {"zigbee2mqtt", "home", "Healthy", "Synced"}, {"frigate", "home", "Healthy", "Synced"},
    };

    public static Snapshot snapshot(Config c) {
        long now = System.currentTimeMillis();
        List<App> apps = new ArrayList<>();
        for (String[] a : APPS) apps.add(new App(a[0], a[0], a[1], a[2], a[3]));
        List<Alert> alerts = new ArrayList<>();
        alerts.add(new Alert("KubePodCrashLooping", "critical", "nextcloud", "demo0001", "Pod nextcloud-web is restarting often", now - 47 * 60_000L));
        alerts.add(new Alert("KubeDeploymentReplicasMismatch", "critical", "nextcloud", "demo0002", "Deployment nextcloud has not matched the expected replicas", now - 3 * 3_600_000L));
        alerts.add(new Alert("TargetDown", "critical", "qbittorrent", "demo0003", "1 of 1 targets is down", now - 12 * 60_000L));
        alerts.add(new Alert("CPUThrottlingHigh", "warning", "loki", "demo0004", "38% throttling of CPU", now - 26 * 3_600_000L));
        alerts.add(new Alert("KubeJobFailed", "warning", "paperless", "demo0005", "Job failed to complete", now - 5 * 3_600_000L));
        alerts.add(new Alert("Watchdog", "none", "", "demo0006", "Always firing", now - 9 * 86_400_000L));
        alerts.add(new Alert("InfoInhibitor", "info", "", "demo0007", "Info only", now - 86_400_000L));
        Snapshot s = Snapshot.build(apps, alerts, c);
        s.nodesTotal = 4;
        s.nodesUp = 4;
        s.targetsDown = 2;
        return s;
    }

    public static Detail detail(App app) {
        Detail d = new Detail();
        int h = Math.abs(app.name.hashCode());
        d.podsTotal = 1.0 + h % 3;
        d.podsReady = app.level == Level.RED ? Math.max(0, d.podsTotal - 1) : d.podsTotal;
        d.restarts = app.level == Level.RED ? 14.0 : (double) (h % 3);
        d.cpuCores = 0.02 + (h % 50) / 100.0;
        d.memoryBytes = (64 + h % 900) * 1024.0 * 1024.0;
        return d;
    }
}
