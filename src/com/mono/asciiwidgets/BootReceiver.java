package com.mono.asciiwidgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        WidgetUpdater.refreshAll(context, false);
        if (Prefs.isFocusRunning(context)) {
            FocusWidgetProvider.scheduleTick(context);
        }
    }
}
