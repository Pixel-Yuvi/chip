package com.deskbuddy.chip;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.IBinder;

/** Keeps Chip's local server (and so the face) alive, with a notification that can open the laptop setting. */
public final class ChipService extends Service {

    static final String CHANNEL = "chip";

    @Override
    public void onCreate() {
        super.onCreate();
        channel();
        try {
            startForeground(1, notification());
        } catch (Exception ignored) {
            // Android refused the foreground promotion; the activity still runs the server
        }
        ChipApp.get().startServer();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void channel() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager == null) return;
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Chip",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Keeps Chip's face running");
            channel.setShowBadge(false);
            manager.createNotificationChannel(channel);
        } catch (Exception ignored) {
        }
    }

    private Notification notification() {
        Intent open = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openIntent = PendingIntent.getActivity(this, 1, open, flags());
        Intent settings = new Intent(this, SettingsActivity.class);
        PendingIntent settingsIntent = PendingIntent.getActivity(this, 2, settings, flags());

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_stat_chip)
                .setContentTitle("Chip")
                .setContentText("Your desk buddy is running")
                .setOngoing(true)
                .setShowWhen(false)
                .setContentIntent(openIntent)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_stat_chip),
                        "Laptop address", settingsIntent).build());
        return builder.build();
    }

    private static int flags() {
        int base = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) base |= PendingIntent.FLAG_IMMUTABLE;
        return base;
    }
}
