package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.ProxyInfo;
import android.widget.RemoteViews;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.Collections;
import java.util.Locale;

public class NetstatWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_PING = "com.mono.asciiwidgets.ACTION_NET_PING";

    @Override protected int getDefaultWidthDp() { return 250; }
    @Override protected int getDefaultHeightDp() { return 138; }
    @Override protected int getLayoutId() { return R.layout.widget_netstat; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        Intent pi = new Intent(ctx, NetstatWidgetProvider.class);
        pi.setAction(ACTION_PING);
        PendingIntent pIntent = PendingIntent.getBroadcast(
                ctx, 601, pi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pIntent);
        rv.setOnClickPendingIntent(R.id.net_ping_zone, pIntent);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_PING.equals(intent.getAction())) {
            final PendingResult pending = goAsync();
            EXEC.execute(() -> {
                try {
                    int rtt = measurePing1111();
                    Prefs.setLastPing(context, rtt);
                    AppWidgetManager mgr = AppWidgetManager.getInstance(context);
                    int[] ids = mgr.getAppWidgetIds(new ComponentName(context, NetstatWidgetProvider.class));
                    if (ids != null && ids.length > 0) {
                        pushRender(context, mgr, ids);
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (pending != null) {
                        try { pending.finish(); } catch (Throwable ignored) {}
                    }
                }
            });
        }
    }

    private static int measurePing1111() {
        long t0 = System.nanoTime();
        try (Socket sock = new Socket()) {
            sock.connect(new InetSocketAddress("1.1.1.1", 443), 2500);
            return Math.max(1, (int) ((System.nanoTime() - t0) / 1_000_000L));
        } catch (Throwable e) {
            return -2; // timeout / unreachable
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return render(ctx, dpW, dpH, frameIdx);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        String netType = "OFFLINE";
        boolean vpnActive = false;
        String proxyStr = "NONE";
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                NetworkCapabilities nc = cm.getNetworkCapabilities(active);
                if (nc != null) {
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) netType = "WI-FI";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) netType = "CELL";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) netType = "ETH";
                    else netType = "ONLINE";
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) vpnActive = true;
                }
                for (Network n : cm.getAllNetworks()) {
                    NetworkCapabilities c2 = cm.getNetworkCapabilities(n);
                    if (c2 != null && c2.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        vpnActive = true;
                        break;
                    }
                }
                ProxyInfo pi = cm.getDefaultProxy();
                if (pi != null && pi.getHost() != null) {
                    proxyStr = AsciiDraw.ellipsize(pi.getHost() + ":" + pi.getPort(), 14);
                }
            }
        } catch (Throwable ignored) {}

        String localIp = "127.0.0.1";
        String ifaceName = "lo";
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback()) continue;
                String nm = nif.getName();
                if (nm.startsWith("tun") || nm.startsWith("wg")) vpnActive = true;
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        localIp = addr.getHostAddress();
                        ifaceName = nm;
                        if (nm.startsWith("wlan")) break;
                    }
                }
                if (ifaceName.startsWith("wlan")) break;
            }
        } catch (Throwable ignored) {}

        int pingMs = Prefs.getLastPingMs(ctx);
        String pingStr = pingMs > 0 ? (pingMs + " ms") : (pingMs == -2 ? "ERR" : "-- ms");

        String[] stream = { ">>>...", ".>>>..", "..>>>.", "...>>>", "....>>", ">....>" };
        int p = frameIdx < 0 ? 0 : (frameIdx % 6);
        String rightTag = frameIdx >= 0
                ? (ifaceName.toUpperCase(Locale.US) + " " + stream[p])
                : ifaceName.toUpperCase(Locale.US);
        AsciiDraw.drawTuiFrame(sf, "NETSTAT // " + netType, rightTag);

        Paint kP = AsciiDraw.monoPaint(8.4f * s, pal.inkSecondary, true);
        Paint vP = AsciiDraw.monoPaint(8.4f * s, pal.inkPrimary, false);
        float vx = padX + 46f * s;

        c.drawText("IPv4", padX, 42f * s, kP);
        c.drawText(localIp, vx, 42f * s, vP);

        boolean blink = frameIdx < 0 || (p & 1) == 0;
        String[] vpnPulse = { "ACTIVE [*]", "ACTIVE [+]", "ACTIVE [:]", "ACTIVE [o]", "ACTIVE [+]", "ACTIVE [*]" };
        c.drawText("VPN", padX, 58f * s, kP);
        vP.setColor(vpnActive && blink ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.inkPrimary);
        c.drawText(vpnActive ? (frameIdx >= 0 ? vpnPulse[p] : "ACTIVE [*]") : (blink ? "DIRECT [-]" : "DIRECT [.]"), vx, 58f * s, vP);

        vP.setColor(pal.inkPrimary);
        c.drawText("PROXY", padX, 74f * s, kP);
        c.drawText(proxyStr, vx, 74f * s, vP);

        // Live 6-phase ASCII traceroute radar pulse next to 1.1.1.1 ping
        String[] trace = { "[>.....]", "[=>....]", "[.=>...]", "[..=>..]", "[...=>.]", "[....=>]" };
        c.drawText("1.1.1.1", padX, sf.h - 15f * s, kP);
        Paint pgP = AsciiDraw.monoPaint(9.8f * s, (blink && pal.hasAccent) ? pal.accent : pal.inkPrimary, true);
        c.drawText(pingStr, vx, sf.h - 15f * s, pgP);
        if (frameIdx >= 0 && sf.w >= 210f * s) {
            Paint trP = AsciiDraw.monoPaint(7.6f * s, pal.inkMuted, false);
            c.drawText(trace[p], vx, sf.h - 27.5f * s, trP);
        }

        // Bottom-right interactive PING button matching widget_netstat.xml
        float btnW = Math.min(110f * s, sf.w * 0.44f);
        float l = sf.w - padX - btnW;
        float t = sf.h - 34f * s;
        float r = sf.w - padX;
        float b = sf.h - 10f * s;
        boolean accentBtn = frameIdx >= 0 && (p == 2 || p == 3) && pal.hasAccent;
        Paint bg = AsciiDraw.fillPaint(accentBtn ? pal.accent : pal.inkPrimary);
        c.drawRoundRect(new RectF(l, t, r, b), 4f * s, 4f * s, bg);

        Paint bp = AsciiDraw.monoPaint(8.2f * s, accentBtn ? pal.accentTextOn : pal.bg, true);
        bp.setTextAlign(Paint.Align.CENTER);
        c.drawText(p % 3 == 0 ? "[PING 1.1.1.1]" : (p % 3 == 1 ? ">PING 1.1.1.1<" : "::PING 1.1.1.1"),
                (l + r) * 0.5f, (t + b) * 0.5f + 3f * s, bp);

        return sf.bitmap;
    }
}
