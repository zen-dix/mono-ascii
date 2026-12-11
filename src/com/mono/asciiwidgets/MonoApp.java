package com.mono.asciiwidgets;

import android.app.Application;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import java.util.List;

public class MonoApp extends Application {

    private boolean lastAudioActive = false;
    private HandlerThread cbThread;

    @Override
    public void onCreate() {
        super.onCreate();
        ScreenStateMonitor.register(this);

        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                cbThread = new HandlerThread("MonoAudioWatch", Process.THREAD_PRIORITY_BACKGROUND);
                cbThread.start();
                lastAudioActive = am.isMusicActive();
                am.registerAudioPlaybackCallback(new AudioManager.AudioPlaybackCallback() {
                    @Override
                    public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
                        boolean active = am.isMusicActive() || (configs != null && !configs.isEmpty());
                        if (active != lastAudioActive) {
                            lastAudioActive = active;
                            notifyCavaWidgets(active);
                        }
                    }
                }, new Handler(cbThread.getLooper()));
            }
        } catch (Throwable ignored) {}
    }

    private void notifyCavaWidgets(boolean active) {
        try {
            if (!ScreenStateMonitor.isAwakeAndUnlocked(this)) return;
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, NowPlayingWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                if (active) {
                    NowPlayingWidgetProvider.pokeCavaIfPinned(this);
                } else {
                    Intent i = new Intent(this, NowPlayingWidgetProvider.class);
                    i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                    i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
                    sendBroadcast(i);
                }
            }
        } catch (Throwable ignored) {}
    }
}
