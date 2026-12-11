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

/**
 * Background audio DSP service driving live ~22 FPS FFT for Cava & Lightning String widgets.
 * - Runs completely on HandlerThread("CavaWorker") with zero Main Thread overhead.
 * - Stops immediately on ACTION_SCREEN_OFF / lock and wakes on ACTION_USER_PRESENT.
 * - Releases Visualizer & enters 0%-CPU sleep if audio is silent >= 2.6s (widgets continue
 *   smooth ambient ViewFlipper animation when awake).
 */
public class CavaService extends Service {

    public static final String ACTION_START = "com.mono.asciiwidgets.ACTION_CAVA_START";
    public static final String ACTION_STOP = "com.mono.asciiwidgets.ACTION_CAVA_STOP";
    private static final String CHANNEL_ID = "cava_live_ch";
    private static final int NOTIF_ID = 771;
    private static final int BAR_COUNT = 28;
    private static final int WAVE_PTS = 40;
    private static final long SILENCE_SLEEP_MS = 2600L;

    private HandlerThread workerThread;
    private Handler workerHandler;
    private AudioManager audioManager;
    private Visualizer visualizer;
    private byte[] fftBuf;
    private byte[] waveRawBuf;

    // Precomputed FFT bin ranges & reusable buffers (zero per-frame allocations)
    private final int[] binStart = new int[BAR_COUNT];
    private final int[] binEnd = new int[BAR_COUNT];
    private int cachedCapSize = -1;
    private final float[] rawBands = new float[BAR_COUNT];
    private final float[] bars = new float[BAR_COUNT];
    private final float[] peakBars = new float[BAR_COUNT];
    private final float[] waveNorm = new float[WAVE_PTS];
    private final float[] scratchLvl = new float[32];
    private final float[] scratchPk = new float[32];
    private final AsciiDraw.ReusableBuffer cavaBuffer = new AsciiDraw.ReusableBuffer();
    private final AsciiDraw.ReusableBuffer lightningBuffer = new AsciiDraw.ReusableBuffer();

    private float agcPeak = 18f;
    private float lastEnergyNorm = 0.5f;
    private long silentSinceMs = 0L;
    private int tickSeq = 0;
    private boolean lastLiveMode = false;
    private boolean running = false;
    private boolean sleeping = false;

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
                if (workerHandler != null) workerHandler.post(() -> enterSleepMode());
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
            int[] cavaIds = mgr.getAppWidgetIds(new ComponentName(CavaService.this, NowPlayingWidgetProvider.class));
            int[] lnIds = mgr.getAppWidgetIds(new ComponentName(CavaService.this, LightningWidgetProvider.class));
            boolean hasCava = cavaIds != null && cavaIds.length > 0;
            boolean hasLn = lnIds != null && lnIds.length > 0;
            if (!hasCava && !hasLn) {
                stopSelf();
                return;
            }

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
                    sampleWaveformIfNeeded(hasLn);
                    long now = System.currentTimeMillis();
                    if (!gotEnergy) {
                        if (silentSinceMs == 0L) silentSinceMs = now;
                        if (now - silentSinceMs >= SILENCE_SLEEP_MS) {
                            enterSleepMode();
                            return;
                        }
                    } else {
                        silentSinceMs = 0L;
                    }
                    tickSeq++;
                    if (hasCava) pushLiveCavaFrame(mgr, cavaIds);
                    if (hasLn) pushLiveLightningFrame(mgr, lnIds);
                    lastLiveMode = true;
                    workerHandler.postDelayed(this, 45); // ~22 FPS on background worker
                    return;
                }
            }

            // Fallback when RECORD_AUDIO is not granted -> let launcher ViewFlipper run at 0% app CPU
            enterSleepMode();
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
            lastLiveMode = false;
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
        if (workerHandler != null) workerHandler.removeCallbacksAndMessages(null);
        releaseVisualizer();
        cavaBuffer.release();
        lightningBuffer.release();
        if (audioManager != null) {
            try { audioManager.unregisterAudioPlaybackCallback(audioCb); } catch (Throwable ignored) {}
        }
        try { unregisterReceiver(screenRx); } catch (Throwable ignored) {}
        if (workerThread != null) workerThread.quitSafely();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void enterSleepMode() {
        sleeping = true;
        if (workerHandler != null) workerHandler.removeCallbacks(tickRunnable);
        releaseVisualizer();
        Arrays.fill(bars, 0f);
        Arrays.fill(peakBars, 0f);
        silentSinceMs = 0L;
        if (lastLiveMode) {
            pushAmbientOrOffState();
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
        nb.setContentTitle("MONO//ASCII · AUDIO")
                .setContentText("CAVA & Lightning sync (auto-sleeps when idle)")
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
            waveRawBuf = new byte[cap];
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
            waveRawBuf = null;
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
            lastEnergyNorm *= 0.7f;
            for (int i = 0; i < BAR_COUNT; i++) {
                bars[i] = Math.max(0f, bars[i] * 0.55f - 0.05f);
                peakBars[i] = Math.max(bars[i], peakBars[i] - 0.025f);
            }
            return false;
        }

        agcPeak = Math.max(2.5f, Math.max(frameMax, agcPeak * 0.96f));
        lastEnergyNorm = Math.max(0.25f, Math.min(1.4f, frameMax / agcPeak + (bars[2] * 0.45f)));

        for (int i = 0; i < BAR_COUNT; i++) {
            float l = rawBands[Math.max(0, i - 1)];
            float c = rawBands[i];
            float r = rawBands[Math.min(BAR_COUNT - 1, i + 1)];
            float smoothed = (0.18f * l + 0.64f * c + 0.18f * r) / agcPeak;
            float target = Math.max(0.06f, Math.min(0.98f, smoothed));
            if (target >= bars[i]) {
                bars[i] = 0.78f * target + 0.22f * bars[i];
            } else {
                bars[i] = Math.max(target, bars[i] * 0.76f - 0.025f);
            }
            if (bars[i] >= peakBars[i]) {
                peakBars[i] = bars[i];
            } else {
                peakBars[i] = Math.max(bars[i], peakBars[i] - 0.024f);
            }
        }
        return true;
    }

    private void sampleWaveformIfNeeded(boolean needWave) {
        if (!needWave || visualizer == null || waveRawBuf == null) return;
        try {
            if (visualizer.getWaveForm(waveRawBuf) != Visualizer.SUCCESS) return;
            int step = Math.max(1, waveRawBuf.length / WAVE_PTS);
            for (int i = 0; i < WAVE_PTS; i++) {
                int raw = (waveRawBuf[Math.min(waveRawBuf.length - 1, i * step)] & 0xFF) - 128;
                float pcm = raw / 128f;
                // Blend audio PCM + energetic harmonic string tension for punchy lightning look
                float env = (float) Math.sin((i / (double) (WAVE_PTS - 1)) * Math.PI);
                waveNorm[i] = env * (pcm * 1.45f + (float) Math.sin(i * 0.75 + tickSeq * 0.85) * 0.35f * lastEnergyNorm);
            }
        } catch (Throwable ignored) {}
    }

    private void pushLiveCavaFrame(AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            int[] dp = NowPlayingWidgetProvider.resolveDp(this, mgr, id);
            Bitmap bmp = NowPlayingWidgetProvider.renderBarsIntoReusable(
                    this, dp[0], dp[1], bars, peakBars, cavaBuffer, scratchLvl, scratchPk);
            RemoteViews rv = new RemoteViews(getPackageName(), R.layout.widget_cava);
            rv.setViewVisibility(R.id.cava_idle, View.GONE);
            rv.setViewVisibility(R.id.cava_flipper, View.GONE);
            rv.setViewVisibility(R.id.cava_live, View.VISIBLE);
            rv.setImageViewBitmap(R.id.cava_live, bmp);
            mgr.partiallyUpdateAppWidget(id, rv);
        }
    }

    private void pushLiveLightningFrame(AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            int[] dp = LightningWidgetProvider.resolveDp(this, mgr, id);
            Bitmap bmp = LightningWidgetProvider.renderLiveIntoReusable(
                    this, dp[0], dp[1], waveNorm, lastEnergyNorm, tickSeq, lightningBuffer);
            RemoteViews rv = new RemoteViews(getPackageName(), R.layout.widget_lightning);
            rv.setViewVisibility(R.id.lightning_idle, View.GONE);
            rv.setViewVisibility(R.id.lightning_flipper, View.GONE);
            rv.setViewVisibility(R.id.lightning_live, View.VISIBLE);
            rv.setImageViewBitmap(R.id.lightning_live, bmp);
            mgr.partiallyUpdateAppWidget(id, rv);
        }
    }

    private void pushAmbientOrOffState() {
        lastLiveMode = false;
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(this);
        int[] cavaIds = mgr.getAppWidgetIds(new ComponentName(this, NowPlayingWidgetProvider.class));
        if (cavaIds != null && cavaIds.length > 0) {
            NowPlayingWidgetProvider.pushState(this, mgr, cavaIds, awake);
        }
        int[] lnIds = mgr.getAppWidgetIds(new ComponentName(this, LightningWidgetProvider.class));
        if (lnIds != null && lnIds.length > 0) {
            LightningWidgetProvider.pushState(this, mgr, lnIds);
        }
    }
}
