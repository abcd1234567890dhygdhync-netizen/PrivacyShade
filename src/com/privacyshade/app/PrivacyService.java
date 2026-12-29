package com.privacyshade.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.input.InputManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.ImageView;
import android.widget.Toast;

public class PrivacyService extends Service {
    public static final String CMD_START = "CMD_START";
    public static final String CMD_STOP = "CMD_STOP";
    public static final String CMD_UPDATE = "CMD_UPDATE";
    public static final String CMD_TOGGLE_PAUSE = "CMD_TOGGLE_PAUSE";
    public static final String ACTION_STATE_CHANGED = "com.privacyshade.app.STATE_CHANGED";

    private static final String CHANNEL_ID = "privacy_shade_channel";
    private static final int NOTIF_ID = 1001;

    private WindowManager windowManager;
    private PrivacyOverlayView overlayView;
    private WindowManager.LayoutParams overlayParams;

    private ImageView bubbleView;
    private WindowManager.LayoutParams bubbleParams;

    private boolean isOverlayAdded = false;
    private boolean isBubbleAdded = false;

    public static void sendCommand(Context ctx, String cmd) {
        if (CMD_STOP.equals(cmd)) {
            Intent stopIntent = new Intent(ctx, PrivacyService.class);
            stopIntent.setAction(CMD_STOP);
            try {
                ctx.startService(stopIntent);
            } catch (Throwable ignored) {
                ctx.stopService(new Intent(ctx, PrivacyService.class));
            }
            return;
        }

        if (!Settings.canDrawOverlays(ctx)) {
            Prefs.setActive(ctx, false);
            return;
        }

        Intent intent = new Intent(ctx, PrivacyService.class);
        intent.setAction(cmd);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && CMD_START.equals(cmd)) {
                ctx.startForegroundService(intent);
            } else {
                ctx.startService(intent);
            }
        } catch (Throwable t) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(intent);
                }
            } catch (Throwable ignored) {}
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = (intent != null && intent.getAction() != null) ? intent.getAction() : CMD_START;

        if (CMD_STOP.equals(action)) {
            Prefs.setActive(this, false);
            Prefs.setPaused(this, false);
            removeOverlay();
            removeBubble();
            notifyStateChanged();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!Settings.canDrawOverlays(this)) {
            Prefs.setActive(this, false);
            notifyStateChanged();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (CMD_START.equals(action)) {
            Prefs.setActive(this, true);
            Prefs.setPaused(this, false);
        } else if (CMD_TOGGLE_PAUSE.equals(action)) {
            if (!Prefs.isActive(this)) {
                Prefs.setActive(this, true);
                Prefs.setPaused(this, false);
            } else {
                boolean nowPaused = !Prefs.isPaused(this);
                Prefs.setPaused(this, nowPaused);
                Toast.makeText(
                        this,
                        nowPaused ? R.string.bubble_toast_paused : R.string.bubble_toast_active,
                        Toast.LENGTH_SHORT
                ).show();
            }
        } else if (CMD_UPDATE.equals(action)) {
            if (!Prefs.isActive(this)) {
                return START_NOT_STICKY;
            }
        }

        startForegroundCompat(buildNotification(Prefs.isPaused(this)));
        syncViews();
        notifyStateChanged();
        return START_STICKY;
    }

    private void startForegroundCompat(Notification notification) {
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID, notification);
            }
        } catch (Throwable ignored) {
            try {
                startForeground(NOTIF_ID, notification);
            } catch (Throwable ignored2) {}
        }
    }

    private void syncViews() {
        boolean active = Prefs.isActive(this);
        boolean paused = Prefs.isPaused(this);

        if (active && !paused) {
            ensureOverlayAdded();
            updateOverlayLayoutAndDraw();
        } else {
            removeOverlay();
        }

        if (active && Prefs.isBubbleEnabled(this)) {
            ensureBubbleAdded();
            updateBubbleAppearance();
        } else {
            removeBubble();
        }

        updateNotification(paused);
    }

    private int[] getRealScreenSize() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowMetrics metrics = windowManager.getCurrentWindowMetrics();
            Rect bounds = metrics.getBounds();
            return new int[]{bounds.width(), bounds.height()};
        } else {
            DisplayMetrics dm = new DisplayMetrics();
            windowManager.getDefaultDisplay().getRealMetrics(dm);
            return new int[]{dm.widthPixels, dm.heightPixels};
        }
    }

    private float computeWindowAlpha() {
        if (!Prefs.isSafeTouchEnabled(this)) {
            return 1.0f;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                InputManager im = (InputManager) getSystemService(INPUT_SERVICE);
                if (im != null) {
                    float sysMax = im.getMaximumObscuringOpacityForTouch();
                    return Math.max(0.5f, Math.min(0.79f, sysMax));
                }
            } catch (Throwable ignored) {}
            return 0.78f;
        }
        return 1.0f;
    }

    private int getOverlayWindowType() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }
        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    private void ensureOverlayAdded() {
        if (isOverlayAdded) return;
        overlayView = new PrivacyOverlayView(this);
        int[] size = getRealScreenSize();
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

        overlayParams = new WindowManager.LayoutParams(
                size[0],
                size[1],
                getOverlayWindowType(),
                flags,
                PixelFormat.TRANSLUCENT
        );
        overlayParams.gravity = Gravity.TOP | Gravity.START;
        overlayParams.alpha = computeWindowAlpha();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            overlayParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        try {
            windowManager.addView(overlayView, overlayParams);
            isOverlayAdded = true;
        } catch (Throwable ignored) {
            isOverlayAdded = false;
        }
    }

    private void updateOverlayLayoutAndDraw() {
        if (!isOverlayAdded || overlayView == null || overlayParams == null) return;
        int[] size = getRealScreenSize();
        overlayParams.width = size[0];
        overlayParams.height = size[1];
        overlayParams.alpha = computeWindowAlpha();
        overlayView.updateFromPrefs(this, overlayParams.alpha);
        try {
            windowManager.updateViewLayout(overlayView, overlayParams);
        } catch (Throwable ignored) {}
    }

    private void removeOverlay() {
        if (isOverlayAdded && overlayView != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (Throwable ignored) {}
        }
        overlayView = null;
        isOverlayAdded = false;
    }

    private void ensureBubbleAdded() {
        if (isBubbleAdded) return;

        final float density = getResources().getDisplayMetrics().density;
        final int sizePx = Math.round(44 * density);
        final int padPx = Math.round(11 * density);

        bubbleView = new ImageView(this);
        bubbleView.setPadding(padPx, padPx, padPx, padPx);
        bubbleView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bubbleView.setElevation(8 * density);

        int[] screen = getRealScreenSize();
        int defaultY = Math.round(screen[1] * 0.38f);
        int savedY = Prefs.getBubbleY(this, defaultY);
        savedY = Math.max(Math.round(56 * density), Math.min(screen[1] - sizePx - Math.round(56 * density), savedY));
        boolean onLeft = Prefs.isBubbleLeft(this);

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

        bubbleParams = new WindowManager.LayoutParams(
                sizePx,
                sizePx,
                getOverlayWindowType(),
                flags,
                PixelFormat.TRANSLUCENT
        );
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = onLeft ? Math.round(8 * density) : screen[0] - sizePx - Math.round(8 * density);
        bubbleParams.y = savedY;
        bubbleParams.alpha = 0.88f;

        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        bubbleView.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float downRawX, downRawY;
            private boolean moved = false;
            private long downTime = 0;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = bubbleParams.x;
                        startY = bubbleParams.y;
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        downTime = System.currentTimeMillis();
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (Math.hypot(dx, dy) > touchSlop) {
                            moved = true;
                        }
                        if (moved) {
                            int[] sc = getRealScreenSize();
                            int marginTop = Math.round(28 * density);
                            int marginBot = sc[1] - sizePx - Math.round(28 * density);
                            bubbleParams.x = Math.max(0, Math.min(sc[0] - sizePx, Math.round(startX + dx)));
                            bubbleParams.y = Math.max(marginTop, Math.min(marginBot, Math.round(startY + dy)));
                            try {
                                windowManager.updateViewLayout(bubbleView, bubbleParams);
                            } catch (Throwable ignored) {}
                        }
                        return true;
                    }

                    case MotionEvent.ACTION_UP: {
                        long held = System.currentTimeMillis() - downTime;
                        int[] sc = getRealScreenSize();
                        if (!moved) {
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                            if (held >= 550) {
                                // Long press opens app settings
                                Intent openApp = new Intent(PrivacyService.this, MainActivity.class);
                                openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                startActivity(openApp);
                            } else {
                                // Single tap toggles pause/resume
                                boolean nowPaused = !Prefs.isPaused(PrivacyService.this);
                                Prefs.setPaused(PrivacyService.this, nowPaused);
                                syncViews();
                                notifyStateChanged();
                            }
                        } else {
                            // Snap smoothly to nearest side edge
                            boolean snapLeft = (bubbleParams.x + sizePx / 2) < (sc[0] / 2);
                            bubbleParams.x = snapLeft ? Math.round(8 * density) : sc[0] - sizePx - Math.round(8 * density);
                            Prefs.setBubbleLeft(PrivacyService.this, snapLeft);
                            Prefs.setBubbleY(PrivacyService.this, bubbleParams.y);
                            try {
                                windowManager.updateViewLayout(bubbleView, bubbleParams);
                            } catch (Throwable ignored) {}
                        }
                        return true;
                    }
                }
                return false;
            }
        });

        try {
            windowManager.addView(bubbleView, bubbleParams);
            isBubbleAdded = true;
        } catch (Throwable ignored) {
            isBubbleAdded = false;
        }
    }

    private void updateBubbleAppearance() {
        if (!isBubbleAdded || bubbleView == null) return;
        boolean paused = Prefs.isPaused(this);
        bubbleView.setBackgroundResource(paused ? R.drawable.bg_bubble_paused : R.drawable.bg_bubble);
        bubbleView.setImageResource(paused ? R.drawable.ic_eye_off : R.drawable.ic_eye_open);
    }

    private void removeBubble() {
        if (isBubbleAdded && bubbleView != null) {
            try {
                windowManager.removeView(bubbleView);
            } catch (Throwable ignored) {}
        }
        bubbleView = null;
        isBubbleAdded = false;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (isOverlayAdded) {
            updateOverlayLayoutAndDraw();
        }
        if (isBubbleAdded && bubbleView != null && bubbleParams != null) {
            float density = getResources().getDisplayMetrics().density;
            int[] screen = getRealScreenSize();
            int sizePx = bubbleParams.width;
            boolean onLeft = Prefs.isBubbleLeft(this);
            bubbleParams.x = onLeft ? Math.round(8 * density) : screen[0] - sizePx - Math.round(8 * density);
            bubbleParams.y = Math.max(Math.round(32 * density), Math.min(screen[1] - sizePx - Math.round(32 * density), bubbleParams.y));
            try {
                windowManager.updateViewLayout(bubbleView, bubbleParams);
            } catch (Throwable ignored) {}
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.notif_channel_desc));
            channel.setShowBadge(false);
            channel.setSound(null, null);
            nm.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(boolean paused) {
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }

        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPI = PendingIntent.getActivity(this, 0, openIntent, piFlags);

        Intent pauseIntent = new Intent(this, ToggleReceiver.class);
        pauseIntent.setAction(ToggleReceiver.ACTION_TOGGLE_PAUSE);
        PendingIntent pausePI = PendingIntent.getBroadcast(this, 1, pauseIntent, piFlags);

        Intent stopIntent = new Intent(this, ToggleReceiver.class);
        stopIntent.setAction(ToggleReceiver.ACTION_STOP);
        PendingIntent stopPI = PendingIntent.getBroadcast(this, 2, stopIntent, piFlags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        builder.setSmallIcon(R.drawable.ic_tile_privacy)
                .setContentTitle(getString(paused ? R.string.notif_title_paused : R.string.notif_title_active))
                .setContentText(getString(paused ? R.string.notif_text_paused : R.string.notif_text_active))
                .setContentIntent(contentPI)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(0, getString(paused ? R.string.action_resume : R.string.action_pause), pausePI)
                .addAction(0, getString(R.string.action_stop), stopPI);

        return builder.build();
    }

    private void updateNotification(boolean paused) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIF_ID, buildNotification(paused));
            }
        } catch (Throwable ignored) {}
    }

    private void notifyStateChanged() {
        Intent i = new Intent(ACTION_STATE_CHANGED);
        i.setPackage(getPackageName());
        sendBroadcast(i);
        PrivacyTileService.requestTileUpdate(this);
    }

    @Override
    public void onDestroy() {
        removeOverlay();
        removeBubble();
        Prefs.setActive(this, false);
        Prefs.setPaused(this, false);
        notifyStateChanged();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
