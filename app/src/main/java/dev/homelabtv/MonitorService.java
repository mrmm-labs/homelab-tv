package dev.homelabtv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The one background piece: polls every pollSeconds, pops the overlay for new critical alerts, and lets the dashboard
 * cover the screensaver on its turn. Both need the "draw over other apps" permission (setup grants it).
 */
public class MonitorService extends Service {
    private final Handler h = new Handler(Looper.getMainLooper());
    private long lastPoll, coverStart, lastCover;
    private boolean dreaming;

    private final BroadcastReceiver dreamReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            dreaming = Intent.ACTION_DREAMING_STARTED.equals(i.getAction());
            lastCover = System.currentTimeMillis();
            screensaver(lastCover);
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long now = System.currentTimeMillis();
            Config c = ConfigStore.get(MonitorService.this);
            if (now - lastPoll >= c.pollSeconds * 1000L) {
                lastPoll = now;
                Monitor.refresh(MonitorService.this, MonitorService.this::onSnapshot);
            }
            screensaver(now);
            h.postDelayed(this, 10_000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("monitor", "Monitoring", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "monitor").setSmallIcon(R.drawable.icon)
                .setContentTitle("Homelab TV is watching your homelab").setOngoing(true).build();
        startForeground(1, n);
        IntentFilter f = new IntentFilter(Intent.ACTION_DREAMING_STARTED);
        f.addAction(Intent.ACTION_DREAMING_STOPPED);
        registerReceiver(dreamReceiver, f);
        h.post(tick);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        unregisterReceiver(dreamReceiver);
        SaverCover.hide(this);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void onSnapshot(Snapshot s) {
        Config c = ConfigStore.get(this);
        SaverCover.update(s);
        if (!s.alertsOk) return;
        List<Alert> red = new ArrayList<>();
        for (Alert a : s.alerts) if (Classifier.alertLevel(a, c) == Level.RED) red.add(a);
        SharedPreferences p = getSharedPreferences("seen", MODE_PRIVATE);
        boolean seeded = p.contains("fp");
        Set<String> seen = new HashSet<>(p.getStringSet("fp", new HashSet<>()));
        List<Alert> fresh = NewAlerts.fresh(seen, red);
        p.edit().putStringSet("fp", NewAlerts.fingerprints(red)).apply();
        // The first poll ever only records what is already firing, so installing the app does not announce old alerts.
        if (seeded && !fresh.isEmpty() && c.overlayEnabled) Overlay.show(this, fresh, c.overlaySeconds);
    }

    private void screensaver(long now) {
        Config c = ConfigStore.get(this);
        Snapshot s = Monitor.last;
        boolean red = c.ssWhileRed && s != null && s.overall == Level.RED;
        // When the dashboard is the screensaver itself there is nothing to cover.
        boolean ours = dreaming && String.valueOf(Settings.Secure.getString(getContentResolver(), "screensaver_components")).startsWith(getPackageName() + "/");
        boolean covered = SaverCover.showing();
        switch (SaverPolicy.decide(dreaming && !ours, covered, red, now - coverStart, now - lastCover, c)) {
            case SHOW:
                SaverCover.show(this, s);
                if (SaverCover.showing()) coverStart = now;
                break;
            case HIDE:
                SaverCover.hide(this);
                lastCover = now;
                break;
            default: break;
        }
    }

    public static void start(Context c) {
        c.startForegroundService(new Intent(c, MonitorService.class));
    }
}
