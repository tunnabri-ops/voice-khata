package com.voicekhata.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Map;

/**
 * Fires once a day (and re-arms after reboot). Stays quiet when nobody
 * owes anything, when the reminder is off, or when notifications are
 * not allowed.
 */
public class DueReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "due_reminder";
    private static final int NOTIFICATION_ID = 7;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            if (DueReminder.isEnabled(context)) DueReminder.schedule(context);
            return;
        }
        if (!DueReminder.isEnabled(context)) return;

        Map<String, Double> dues = Report.dues(new EntryStore(context).all());
        if (dues.isEmpty()) return;

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    context.getString(R.string.reminder_channel),
                    NotificationManager.IMPORTANCE_DEFAULT);
            manager.createNotificationChannel(channel);
        }

        StringBuilder body = new StringBuilder();
        double total = 0;
        for (Map.Entry<String, Double> due : dues.entrySet()) {
            if (body.length() > 0) body.append('\n');
            body.append(due.getKey()).append(" — ").append(Money.taka(due.getValue()));
            total += due.getValue();
        }
        String title = context.getString(R.string.reminder_title, Money.taka(total));

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        Notification notification = builder
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body.toString().replace('\n', ' '))
                .setStyle(new Notification.BigTextStyle().bigText(body.toString()))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
        manager.notify(NOTIFICATION_ID, notification);
    }
}
