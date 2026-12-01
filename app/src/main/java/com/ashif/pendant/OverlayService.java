package com.ashif.pendant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowInsets;
import android.view.WindowManager;

/**
 * Holds the floating pendant window. Runs as a foreground service so the
 * system keeps it alive while the user is in other apps.
 */
public class OverlayService extends Service {

    public static final String ACTION_START = "com.ashif.pendant.START";
    public static final String ACTION_REFRESH = "com.ashif.pendant.REFRESH";
    public static final String ACTION_STOP = "com.ashif.pendant.STOP";

    private static final String CHANNEL_ID = "pendant_overlay";
    private static final int NOTIFICATION_ID = 1101;

    private WindowManager windowManager;
    private PendantView pendantView;
    private WindowManager.LayoutParams params;
    private boolean attached = false;
    private BroadcastReceiver screenReceiver;

    public static void start(Context c) {
        Intent i = new Intent(c, OverlayService.class).setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            c.startForegroundService(i);
        } else {
            c.startService(i);
        }
    }

    public static void refresh(Context c) {
        if (!Prefs.enabled(c)) {
            return;
        }
        Intent i = new Intent(c, OverlayService.class).setAction(ACTION_REFRESH);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            c.startForegroundService(i);
        } else {
            c.startService(i);
        }
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, OverlayService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        createChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
        registerScreenReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();

        if (ACTION_STOP.equals(action)) {
            Prefs.get(this).edit().putBoolean(Prefs.K_ENABLED, false).apply();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!canDraw()) {
            // Permission was taken away; nothing can be shown.
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!attached) {
            attachOverlay();
        } else if (ACTION_REFRESH.equals(action)) {
            applySettings();
        }
        return START_STICKY;
    }

    private boolean canDraw() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    private void attachOverlay() {
        pendantView = new PendantView(this);

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }

        applyOffsets();

        try {
            windowManager.addView(pendantView, params);
            attached = true;
        } catch (Throwable t) {
            pendantView = null;
            stopSelf();
            return;
        }

        // Once the window exists, the screen's cut-out can be measured and used
        // as the starting Y position, unless the user has already set their own.
        pendantView.post(new Runnable() {
            @Override
            public void run() {
                if (Prefs.offY(OverlayService.this) == Prefs.Y_AUTO) {
                    int dpValue = detectCutoutBottomDp();
                    Prefs.get(OverlayService.this).edit()
                            .putInt(Prefs.K_OFF_Y, dpValue).apply();
                    applySettings();
                }
            }
        });
    }

    private int detectCutoutBottomDp() {
        float density = getResources().getDisplayMetrics().density;
        int px = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && pendantView != null) {
            WindowInsets insets = pendantView.getRootWindowInsets();
            if (insets != null && insets.getDisplayCutout() != null) {
                px = insets.getDisplayCutout().getSafeInsetTop();
            }
        }
        if (px <= 0) {
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) {
                px = getResources().getDimensionPixelSize(id);
            }
        }
        if (px <= 0) {
            px = (int) (28f * density);
        }
        int dpValue = Math.round(px / density) + 1;
        if (dpValue < 0) {
            dpValue = 0;
        }
        if (dpValue > 200) {
            dpValue = 200;
        }
        return dpValue;
    }

    private void applyOffsets() {
        float density = getResources().getDisplayMetrics().density;
        int yDp = Prefs.offY(this);
        if (yDp == Prefs.Y_AUTO) {
            yDp = 28;
        }
        params.x = Math.round(Prefs.offX(this) * density);
        params.y = Math.round(yDp * density);
    }

    private void applySettings() {
        if (!attached || pendantView == null) {
            return;
        }
        pendantView.reload();
        applyOffsets();
        try {
            windowManager.updateViewLayout(pendantView, params);
        } catch (Throwable ignored) {
            // The window may already be gone; nothing to update.
        }
    }

    private void registerScreenReceiver() {
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (pendantView == null || intent == null || intent.getAction() == null) {
                    return;
                }
                // No reason to burn battery on movement while the screen is dark.
                boolean off = Intent.ACTION_SCREEN_OFF.equals(intent.getAction());
                pendantView.setPaused(off);
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenReceiver, filter);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_MIN);
        channel.setDescription(getString(R.string.channel_desc));
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), flags);
        PendingIntent off = PendingIntent.getService(this, 1,
                new Intent(this, OverlayService.class).setAction(ACTION_STOP), flags);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(this, CHANNEL_ID);
        } else {
            b = new Notification.Builder(this);
            b.setPriority(Notification.PRIORITY_MIN);
        }
        b.setContentTitle(getString(R.string.notif_title));
        b.setContentText(getString(R.string.notif_text));
        b.setSmallIcon(R.drawable.ic_stat_pendant);
        b.setOngoing(true);
        b.setContentIntent(open);
        b.addAction(new Notification.Action.Builder(
                null, getString(R.string.notif_turn_off), off).build());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            b.setVisibility(Notification.VISIBILITY_SECRET);
        }
        return b.build();
    }

    @Override
    public void onDestroy() {
        if (screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Throwable ignored) {
            }
            screenReceiver = null;
        }
        if (attached && pendantView != null) {
            try {
                windowManager.removeView(pendantView);
            } catch (Throwable ignored) {
            }
        }
        attached = false;
        pendantView = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
