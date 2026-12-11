package com.mono.asciiwidgets;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.media.audiofx.Visualizer;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Process;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Arrays;
import java.util.List;

public class CavaService extends Service {

    public static final String ACTION_START = "com.mono.asciiwidgets.ACTION_CAVA_START";
    public static final String ACTION_STOP = "com.mono.asciiwidgets.ACTION_CAVA_STOP";
    private static final String CHANNEL_ID = "cava_live_ch";
    private static final int NOTIF_ID = 771;
    private static final int BAR_COUNT = 28;
    private static final long SILENCE_SLEEP_MS = 2600L; // enter sleep if zero sound > 2.6s

    private HandlerThread workerThread;
    private Handler workerHandler;
    private AudioManager audioManager;
    private Visualizer visualizer;
    private byte[] fftBuf;

    // Precomputed FFT bin lookup tables & reusable buffers (zero per-frame heap alloc)
    private final int[] binStart = new int[BAR_COUNT];
    private final int[] binEnd = new int[BAR_COUNT];
    private int cachedCapSize = -1;
    private final float[] rawBands = new float[BAR_COUNT];
    private final float[] bars = new float[BAR_COUNT];
    private final float[] resampleScratch = new float[32];
    private final AsciiDraw.ReusableBuffer barBuffer = new AsciiDraw.ReusableBuffer();

    private float agcPeak = 18f;
    private long silentSinceMs = 0L;
    private boolean lastPlayingState = false;
    private boolean running = false;
    private boolean sleeping = false;
    private int cachedWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private int[] cachedWidgetDp = null;

    private final AudioManager.AudioPlaybackCallback audioCb = new AudioManager.AudioPlaybackCallback() {
        @Override
        public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
            boolean active = isAudioActive(configs);
            if (!active) {
                enterSleepMode();
            } else if (ScreenStateMonitor.isAwakeAndUnlocked(CavaService.this)) {
                wakeFromSleep();
            }
        }
    };

    private final BroadcastReceiver screenRx = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String act = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(act)) {
                if (workerHandler != null) {
                    workerHandler.post(() -> enterSleepMode());
                }
            } else if (Intent.ACTION_USER_PRESENT.equals(act)) {
                if (workerHandler != null) {
                    workerHandler.post(() -> {
                        if (ScreenStateMonitor.isAwakeAndUnlocked(CavaService.this) && isAudioActive(null)) {
                            wakeFromSleep();
                        }
                    });
                }
            }
        }
    };

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running || sleeping) return;

            AppWidgetManager mgr = AppWidgetManager.getInstance(CavaService.this);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(CavaService.this, NowPlayingWidgetProvider.class));
            if (ids == null || ids.length == 0) {
                stopSelf();
                return;
            }

            // Guarantee stop when screen is off or keyguard locked
            if (!ScreenStateMonitor.isAwakeAndUnlocked(CavaService.this)) {
                enterSleepMode();
                return;
            }

            if (!isAudioActive(null)) {
                enterSleepMode();
                return;
            }

            boolean hasMicPerm = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
            if (hasMicPerm) {
                ensureVisualizer();
                if (visualizer != null && fftBuf != null) {
                    boolean gotEnergy = sampleFftIntoBars();
                    long now = System.currentTimeMillis();
                    if (!gotEnergy) {
                        if (silentSinceMs == 0L) silentSinceMs = now;
                        if (now - silentSinceMs >= SILENCE_SLEEP_MS) {
                            // Silence exceeded 2.5s -> release Visualizer & sleep with 0% CPU
                            enterSleepMode();
                            return;
                        }
                    } else {
                        silentSinceMs = 0L;
                    }
                    pushLiveFftFrame(mgr, ids);
                    lastPlayingState = true;
                    workerHandler.postDelayed(this, 45); // ~22 FPS on background worker
                    return;
                }
            }

            // Fallback (no RECORD_AUDIO): push ViewFlipper ON state once & stop polling
            if (!lastPlayingState) {
                lastPlayingState = true;
                NowPlayingWidgetProvider.pushState(CavaService.this, mgr, ids, true);
            }
            sleeping = true;
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        workerThread = new HandlerThread("CavaWorker", Process.THREAD_PRIORITY_BACKGROUND);
        workerThread.start();
        workerHandler = new Handler(workerThread.getLooper());
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        startForegroundQuietly();

        if (audioManager != null) {
            try { audioManager.registerAudioPlaybackCallback(audioCb, workerHandler); } catch (Throwable ignored) {}
        }
        IntentFilter sf = new IntentFilter();
        sf.addAction(Intent.ACTION_SCREEN_OFF);
        sf.addAction(Intent.ACTION_USER_PRESENT);
        try { registerReceiver(screenRx, sf); } catch (Throwable ignored) {}

        running = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            workerHandler.post(() -> {
                enterSleepMode();
                stopSelf();
            });
            return START_NOT_STICKY;
        }
        workerHandler.post(() -> {
            cachedWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
            cachedWidgetDp = null;
            lastPlayingState = false;
            silentSinceMs = 0L;
            if (ScreenStateMonitor.isAwakeAndUnlocked(CavaService.this) && isAudioActive(null)) {
                wakeFromSleep();
            } else {
                enterSleepMode();
            }
        });
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        sleeping = true;
        if (workerHandler != null) {
            workerHandler.removeCallbacksAndMessages(null);
        }
        releaseVisualizer();
        barBuffer.release();
        if (audioManager != null) {
            try { audioManager.unregisterAudioPlaybackCallback(audioCb); } catch (Throwable ignored) {}
        }
        try { unregisterReceiver(screenRx); } catch (Throwable ignored) {}
        if (workerThread != null) {
            workerThread.quitSafely();
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void enterSleepMode() {
        sleeping = true;
        if (workerHandler != null) {
            workerHandler.removeCallbacks(tickRunnable);
        }
        releaseVisualizer();
        Arrays.fill(bars, 0f);
        silentSinceMs = 0L;
        if (lastPlayingState) {
            pushIdleState();
        }
    }

    private void wakeFromSleep() {
        if (!running) return;
        sleeping = false;
        silentSinceMs = 0L;
        workerHandler.removeCallbacks(tickRunnable);
        workerHandler.post(tickRunnable);
    }

    private void startForegroundQuietly() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "CAVA Audio Engine", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            ch.setSound(null, null);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Intent stopI = new Intent(this, CavaService.class);
        stopI.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stopI, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder nb = (Build.VERSION.SDK_INT >= 26)
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        nb.setContentTitle("MONO//ASCII · CAVA")
                .setContentText("Audio visualizer (auto-sleeps when idle)")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "STOP", stopPi).build());
        startForeground(NOTIF_ID, nb.build());
    }

    private boolean isAudioActive(List<AudioPlaybackConfiguration> configs) {
        try {
            if (audioManager != null) {
                if (audioManager.isMusicActive()) return true;
                List<AudioPlaybackConfiguration> cfgs = (configs != null) ? configs : audioManager.getActivePlaybackConfigurations();
                if (cfgs != null && !cfgs.isEmpty()) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private void ensureVisualizer() {
        if (visualizer != null) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        try {
            Visualizer v = new Visualizer(0);
            int[] range = Visualizer.getCaptureSizeRange();
            int cap = Math.min(1024, range[1]);
            v.setCaptureSize(cap);
            v.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED);
            v.setEnabled(true);
            visualizer = v;
            fftBuf = new byte[cap];
            precomputeLogBins(cap);
        } catch (Throwable ignored) {
            releaseVisualizer();
        }
    }

    private void precomputeLogBins(int capSize) {
        if (cachedCapSize == capSize) return;
        cachedCapSize = capSize;
        int half = capSize / 2;
        int maxBin = Math.min(half - 1, 340);
        for (int b = 0; b < BAR_COUNT; b++) {
            double f0 = Math.pow(maxBin, b / (double) BAR_COUNT);
            double f1 = Math.pow(maxBin, (b + 1) / (double) BAR_COUNT);
            int k0 = Math.max(1, (int) Math.floor(f0));
            int k1 = Math.max(k0, Math.min(maxBin, (int) Math.ceil(f1)));
            binStart[b] = k0;
            binEnd[b] = k1;
        }
    }

    private void releaseVisualizer() {
        if (visualizer != null) {
            try { visualizer.setEnabled(false); } catch (Throwable ignored) {}
            try { visualizer.release(); } catch (Throwable ignored) {}
            visualizer = null;
            fftBuf = null;
        }
    }

    private boolean sampleFftIntoBars() {
        try {
            if (visualizer.getFft(fftBuf) != Visualizer.SUCCESS) return false;
        } catch (Throwable t) {
            return false;
        }

        float frameMax = 0f;
        float energySum = 0f;
        for (int b = 0; b < BAR_COUNT; b++) {
            int k0 = binStart[b];
            int k1 = binEnd[b];
            float sum = 0f;
            int cnt = 0;
            for (int k = k0; k <= k1; k++) {
                float re = fftBuf[2 * k];
                float im = fftBuf[2 * k + 1];
                sum += (float) Math.hypot(re, im);
                cnt++;
            }
            float avg = cnt > 0 ? (sum / cnt) : 0f;
            float val = (float) Math.log1p(avg) * (1.0f + (b / (float) BAR_COUNT) * 0.55f);
            rawBands[b] = val;
            energySum += avg;
            if (val > frameMax) frameMax = val;
        }

        if (energySum < 1.5f) {
            for (int i = 0; i < BAR_COUNT; i++) {
                bars[i] = Math.max(0f, bars[i] * 0.55f - 0.05f);
            }
            return false;
        }

        agcPeak = Math.max(2.5f, Math.max(frameMax, agcPeak * 0.96f));

        for (int i = 0; i < BAR_COUNT; i++) {
            float l = rawBands[Math.max(0, i - 1)];
            float c = rawBands[i];
            float r = rawBands[Math.min(BAR_COUNT - 1, i + 1)];
            float smoothed = (0.18f * l + 0.64f * c + 0.18f * r) / agcPeak;
            float target = Math.max(0.05f, Math.min(0.98f, smoothed));
            if (target >= bars[i]) {
                bars[i] = 0.78f * target + 0.22f * bars[i];
            } else {
                bars[i] = Math.max(target, bars[i] * 0.76f - 0.025f);
            }
        }
        return true;
    }

    private void pushLiveFftFrame(AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            int[] dp;
            if (id == cachedWidgetId && cachedWidgetDp != null) {
                dp = cachedWidgetDp;
            } else {
                dp = NowPlayingWidgetProvider.resolveDp(this, mgr, id);
                cachedWidgetId = id;
                cachedWidgetDp = dp;
            }
            Bitmap bmp = NowPlayingWidgetProvider.renderBarsIntoReusable(
                    this, dp[0], dp[1], bars, barBuffer, resampleScratch);
            RemoteViews rv = new RemoteViews(getPackageName(), R.layout.widget_cava);
            rv.setViewVisibility(R.id.cava_idle, View.GONE);
            rv.setViewVisibility(R.id.cava_flipper, View.GONE);
            rv.setViewVisibility(R.id.cava_live, View.VISIBLE);
            rv.setImageViewBitmap(R.id.cava_live, bmp);
            mgr.partiallyUpdateAppWidget(id, rv);
        }
    }

    private void pushIdleState() {
        lastPlayingState = false;
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(this, NowPlayingWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            NowPlayingWidgetProvider.pushState(this, mgr, ids, false);
        }
    }
}
