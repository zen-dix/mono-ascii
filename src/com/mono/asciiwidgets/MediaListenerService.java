package com.mono.asciiwidgets;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.List;

public class MediaListenerService extends NotificationListenerService {

    public static boolean isPermissionGranted(Context ctx) {
        String flat = android.provider.Settings.Secure.getString(
                ctx.getContentResolver(), "enabled_notification_listeners");
        if (flat == null) return false;
        ComponentName cn = new ComponentName(ctx, MediaListenerService.class);
        return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString());
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        syncActiveSession(this);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        syncActiveSession(this);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        syncActiveSession(this);
    }

    public static void syncActiveSession(Context ctx) {
        try {
            if (!isPermissionGranted(ctx)) return;
            MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (msm == null) return;
            List<MediaController> list = msm.getActiveSessions(new ComponentName(ctx, MediaListenerService.class));
            if (list == null || list.isEmpty()) {
                Prefs.setNowPlaying(ctx, "", "", false, 0L, 0L);
                broadcastUpdate(ctx);
                return;
            }
            MediaController chosen = list.get(0);
            for (MediaController mc : list) {
                PlaybackState ps = mc.getPlaybackState();
                if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) {
                    chosen = mc;
                    break;
                }
            }
            MediaMetadata md = chosen.getMetadata();
            PlaybackState ps = chosen.getPlaybackState();
            String title = md != null ? md.getString(MediaMetadata.METADATA_KEY_TITLE) : "";
            String artist = md != null ? md.getString(MediaMetadata.METADATA_KEY_ARTIST) : "";
            long dur = md != null ? md.getLong(MediaMetadata.METADATA_KEY_DURATION) : 0L;
            boolean playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
            long pos = ps != null ? ps.getPosition() : 0L;
            Prefs.setNowPlaying(ctx, artist, title, playing, pos, dur);
            broadcastUpdate(ctx);
        } catch (Throwable ignored) {
        }
    }

    private static void broadcastUpdate(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, NowPlayingWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            Intent i = new Intent(ctx, NowPlayingWidgetProvider.class);
            i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            ctx.sendBroadcast(i);
        }
    }
}
