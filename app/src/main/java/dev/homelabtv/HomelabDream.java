package dev.homelabtv;

import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;

/** The dashboard as a screensaver of its own. Any key wakes the TV. */
public class HomelabDream extends DreamService {
    private final Handler h = new Handler(Looper.getMainLooper());
    private SaverPanel view;
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            Monitor.refresh(HomelabDream.this, s -> view.draw(s));
            h.postDelayed(this, Math.max(15, ConfigStore.get(HomelabDream.this).pollSeconds) * 1000L);
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        view = new SaverPanel(this);
        setContentView(view);
        if (Monitor.last != null) view.draw(Monitor.last);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        h.post(refresh);
    }

    @Override
    public void onDreamingStopped() {
        h.removeCallbacksAndMessages(null);
        super.onDreamingStopped();
    }
}
