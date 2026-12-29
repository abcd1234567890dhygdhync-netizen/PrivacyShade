package com.privacyshade.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ToggleReceiver extends BroadcastReceiver {
    public static final String ACTION_TOGGLE_PAUSE = "com.privacyshade.app.ACTION_TOGGLE_PAUSE";
    public static final String ACTION_STOP = "com.privacyshade.app.ACTION_STOP";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (ACTION_TOGGLE_PAUSE.equals(action)) {
            PrivacyService.sendCommand(context, PrivacyService.CMD_TOGGLE_PAUSE);
        } else if (ACTION_STOP.equals(action)) {
            PrivacyService.sendCommand(context, PrivacyService.CMD_STOP);
        }
    }
}
