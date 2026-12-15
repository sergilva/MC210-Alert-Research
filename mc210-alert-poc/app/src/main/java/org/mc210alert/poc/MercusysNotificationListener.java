package org.mc210alert.poc;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import java.util.Locale;

public final class MercusysNotificationListener extends NotificationListenerService {
    private static final String TAG = "MC210AlertPoC";
    private static final String MERCUSYS_PACKAGE = "com.mercusys.halo";
    private static final String CHANNEL_ID = "mc210_original_event";
    private static final long DEDUP_WINDOW_MS = 1800L;

    private long lastEventPostTime;

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        // Android delivers listener callbacks for notifications from multiple packages.
        // Check the source package first; do not inspect notification content for other apps.
        if (sbn == null || !MERCUSYS_PACKAGE.equals(sbn.getPackageName())) return;

        Notification source = sbn.getNotification();
        if (source == null || source.extras == null) return;
        Bundle extras = source.extras;

        CharSequence titleValue = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textValue = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (textValue == null) textValue = extras.getCharSequence(Notification.EXTRA_TEXT);
        String title = titleValue == null ? "" : titleValue.toString().trim();
        String body = textValue == null ? "" : textValue.toString().trim();
        if (title.isEmpty() || body.isEmpty()) return;

        String normalized = (title + " " + body).toLowerCase(Locale.ROOT);
        final String eventLabel;
        if (normalized.contains("pessoa")) {
            eventLabel = "Pessoa detetada";
        } else if (normalized.contains("movimento")) {
            eventLabel = "Movimento detetado";
        } else {
            return;
        }

        long eventPostTime = sbn.getPostTime();
        if (lastEventPostTime != 0L &&
            Math.abs(eventPostTime - lastEventPostTime) <= DEDUP_WINDOW_MS) {
            Log.i(TAG, "Notificação associada/duplicada ignorada: " + eventLabel);
            return;
        }
        lastEventPostTime = eventPostTime;

        PendingIntent originalAction = source.contentIntent;
        if (originalAction == null) {
            Log.w(TAG, "O alerta MERCUSYS não expõe contentIntent; não é possível reutilizar a ação original.");
        } else {
            // Do not log creator package, UID, notification contents, or other metadata.
            Log.i(TAG, "Ação original disponível para reutilização.");
        }

        postMirroredNotification(eventLabel, body, eventPostTime, originalAction);
    }

    private void postMirroredNotification(String eventLabel, String body, long eventPostTime,
                                          PendingIntent originalAction) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) {
            Log.e(TAG, "NotificationManager indisponível.");
            return;
        }

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Eventos da MC210", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Avisos da MC210 com a ação original da notificação MERCUSYS.");
            manager.createNotificationChannel(channel);
        }

        if (!manager.areNotificationsEnabled()) {
            Log.w(TAG, "As notificações da MC210 Alert estão desactivadas no Android.");
            return;
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);

        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("MC210 Alert — " + eventLabel)
            .setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body))
            .setWhen(eventPostTime)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_EVENT)
            .setPriority(Notification.PRIORITY_HIGH);

        if (originalAction != null) {
            // Reuse the PendingIntent issued by MERCUSYS; do not construct an artificial Intent.
            builder.setContentIntent(originalAction);
        } else {
            builder.setContentText(body + " (a notificação original não disponibilizou uma acção clicável)");
        }

        int notificationId = (int) (eventPostTime & 0x7fffffff);
        manager.notify(notificationId, builder.build());
        Log.i(TAG, "Aviso MC210 Alert apresentado; acção original=" + (originalAction != null));
    }
}
