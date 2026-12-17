# Homelab TV

A health dashboard for your homelab on an Android TV. It reads Prometheus and Alertmanager (plain read-only HTTP GETs), shows what is red or amber, and can take over the screensaver or pop a small card over another app when a new critical alert fires.

Plain Java, no AndroidX. The only runtime dependency is `zxing-core` (QR code). Android 8+ (minSdk 26).

| Dashboard | Drill-down |
| --- | --- |
| ![dashboard](docs/screenshots/dashboard.png) | ![drill-down](docs/screenshots/drilldown.png) |
| **Screensaver cover** | **Settings** |
| ![screensaver](docs/screenshots/screensaver.png) | ![settings](docs/screenshots/settings.png) |

Screenshots use the built-in demo data (Settings, "Demo data").

## What it does

- **Dashboard**: D-pad friendly, large text, dark. Top row: nodes up, apps healthy, critical alerts, targets down. Below, tiles grouped by namespace (or your own groups), worst first.
- **Drill-down** (press OK on a tile): ArgoCD health and sync, pods ready x/y, restarts in 24 h, CPU, memory, and the alerts in that namespace with severity and age.
- **Colours**: red = a critical alert, or health Degraded/Missing. Amber = a warning alert, or Progressing/OutOfSync. `info`/`none` alerts are ignored. All of it is configurable (`rules`).
- **Screensaver cover**: see below.
- **Critical card**: a small card in the corner, only for a *new* critical alert (deduplicated by Alertmanager fingerprint), hidden after 10 s. Polled about every 60 s. The first poll after start only records what is already firing, so a reboot does not replay old alerts.
- **Launcher card**: a "Homelab" card for launchers that read `DOCK_CARD` activities. That card format is static (a label and a caption), so it cannot show a live status pill. Open the app for the live view.
- **Graceful degradation**: no ArgoCD in your cluster? The apps query falls back to `queries.appsFallback` (deployments with missing replicas). Every query is configurable.

## Build

Needs Docker only.

```sh
tools/docker-build.sh testReleaseUnitTest assembleRelease
```

The first run builds the `homelab-tv-android-build` image from `tools/docker/Dockerfile` (JDK 17, Android SDK 34). Unit test reports land in `app/build/test-results/`. The APK is `app/build/outputs/apk/release/app-release.apk` (about 57 KB). Set `IMAGE` and `GRADLE_VOLUME` to reuse another image or cache volume.

## Install

Enable developer options and network debugging on the TV, then:

```sh
TV_HOST=<tv-ip> scripts/install.sh
```

This runs `adb install -r`, grants "draw over other apps" with `appops set dev.homelabtv SYSTEM_ALERT_WINDOW allow` (needed for the critical card and the screensaver cover; on Android 11 TV there is no settings screen to grant it by hand), and opens the app. Set `ADB=/path/to/adb` if `adb` is not on your PATH.

## Configure

Three ways, all writing the same config. Settings made one way show up in the others.

1. **On the TV**: press MENU on the dashboard (or open Settings from the tile). Everything is driven with the remote.
2. **From your computer**:
   ```sh
   cp config.example.json config.json   # edit the URLs
   TV_HOST=<tv-ip> scripts/setup.sh config.json
   ```
   `config.json` is gitignored. Only the keys you set are changed. The file is pushed through the app's own content provider, which accepts calls from adb shell only.
3. **From a phone**: Settings, "Set up from a phone (QR code)". Scan the code (same Wi-Fi). The page is served by the TV only while the QR screen is open, for at most five minutes. The QR holds a one-time token; the page can be loaded once and saved once. There is no always-on write endpoint.

Keys, with defaults, are in [`config.example.json`](config.example.json): `prometheus`, `alertmanager`, `auth` (`none`, `basic` or `bearer`, stored on the device only), `pollSeconds`, `rules`, `groups` (`by`, `hide` regexes, `rules` mapping app names to groups), `screensaver`, `overlay`, `queries`, `alerts`, `demo`.

The app only ever sends GET requests, to the two URLs you give it.

## Screensaver

Your screensaver stays your screensaver. Android will not swap a running screensaver for another one, so Homelab TV does not try to replace it. Instead a foreground service watches for the screensaver starting and stopping (`ACTION_DREAMING_STARTED`/`STOPPED`). While it runs:

- Every `screensaver.everyMinutes` (default 5) a full-screen, non-touchable, non-focusable overlay window covers the screensaver with the dashboard for `dashboardSeconds` (default 60), then goes away.
- While anything is red and `whileRed` is on, the cover shows immediately and stays until the problem clears or the screensaver ends.
- Keys still reach the screensaver beneath, so any button press wakes the TV as usual.

Burn-in protection: pure black background, a fixed-width panel that drifts slowly (sinusoidal, periods of 600 s horizontally and 420 s vertically, up to 90 dp and 50 dp, moved every 2 s), and dimming: 45% brightness when green, 70% amber, 95% red.

Optional: `scripts/install.sh --dashboard-only` instead sets Homelab TV's own dream as the system screensaver (no cover). The previous value is saved on the TV and restored by `scripts/uninstall.sh`.

## Privacy

No analytics, no cloud. The app talks to the Prometheus and Alertmanager URLs you configure, and nothing else. Credentials stay in the app's private storage and are never part of this repo or of the phone page's URL.

## Uninstall

```sh
TV_HOST=<tv-ip> scripts/uninstall.sh
```

This restores the screensaver saved by `install.sh --dashboard-only` (if you used it) and removes the app. To restore a screensaver by hand:

```sh
adb shell settings put secure screensaver_components <package>/<dream-class>
```

## Credits

The Docker build setup, the adb install/setup scripts and the content-provider config push follow the pattern of [CleanYourTV](https://github.com/Gathin23/cleanyourtv) (MIT, (c) 2026 Gathin). Used with attribution; the Dockerfile says so too.

## License

MIT, see [LICENSE](LICENSE).
