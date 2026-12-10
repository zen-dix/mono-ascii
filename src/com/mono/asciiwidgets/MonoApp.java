package com.mono.asciiwidgets;

import android.app.Application;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;
import android.os.Looper;
import java.util.List;

public class MonoApp extends Application {

    private boolean lastAudioActive = false;

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                lastAudioActive = am.isMusicActive();
                am.registerAudioPlaybackCallback(new AudioManager.AudioPlaybackCallback() {
                    @Override
                    public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
                        boolean active = am.isMusicActive() || (configs != null && !configs.isEmpty());
                        if (active != lastAudioActive) {
                            lastAudioActive = active;
                            notifyCavaWidgets();
                        }
                    }
                }, new Handler(Looper.getMainLooper()));
            }
        } catch (Throwable ignored) {}
    }

    private void notifyCavaWidgets() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, NowPlayingWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                Intent i = new Intent(this, NowPlayingWidgetProvider.class);
                i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
                sendBroadcast(i);
            }
        } catch (Throwable ignored) {}
    }
}
