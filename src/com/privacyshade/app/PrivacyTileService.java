package com.privacyshade.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class PrivacyTileService extends TileService {

    public static void requestTileUpdate(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                TileService.requestListeningState(
                        ctx,
                        new ComponentName(ctx, PrivacyTileService.class)
                );
            } catch (Throwable ignored) {}
        }
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!Settings.canDrawOverlays(this)) {
            Intent openApp = new Intent(this, MainActivity.class);
            openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(android.app.PendingIntent.getActivity(
                        this, 0, openApp, android.app.PendingIntent.FLAG_IMMUTABLE
                ));
            } else {
                startActivityAndCollapse(openApp);
            }
            return;
        }

        if (Prefs.isActive(this) && !Prefs.isPaused(this)) {
            PrivacyService.sendCommand(this, PrivacyService.CMD_STOP);
        } else {
            PrivacyService.sendCommand(this, PrivacyService.CMD_START);
        }
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = Prefs.isActive(this) && !Prefs.isPaused(this);
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(R.string.tile_label));
        tile.updateTile();
    }
}
