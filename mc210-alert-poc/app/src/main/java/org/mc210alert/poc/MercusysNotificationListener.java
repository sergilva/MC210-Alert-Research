package org.mc210alert.poc;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.time.ZoneId;
import java.util.Locale;

/**
 * Notification bridge retained from the 0.6.0 validated baseline.
 * It mirrors the MERCUSYS event and, only when the user has enabled the
 * Accessibility service, attempts the original notification action so the
 * official event player can export the clip. Android retains final control
 * over background Activity launches.
 */
public final class MercusysNotificationListener extends NotificationListenerService {
    private static final String TAG = "MC210Alert";
    private static final String MERCUSYS_PACKAGE = "com.mercusys.halo";
    private static final String CHANNEL_ID = "mc210_original_event";

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !MERCUSYS_PACKAGE.equals(sbn.getPackageName())) return;
        Notification source = sbn.getNotification();
        if (source == null || source.extras == null) return;
        Bundle extras = source.extras;

        CharSequence titleValue = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence bodyValue = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (bodyValue == null) bodyValue = extras.getCharSequence(Notification.EXTRA_TEXT);
        String title = titleValue == null ? "" : titleValue.toString().trim();
        String body = bodyValue == null ? "" : bodyValue.toString().trim();
        if (title.isEmpty() || body.isEmpty()) return;

        String normalized = (title + " " + body).toLowerCase(Locale.ROOT);
        final int type;
        if (normalized.contains("pessoa")) {
            type = MercusysEventStore.TYPE_PERSON;
        } else if (normalized.contains("movimento")) {
            type = MercusysEventStore.TYPE_MOTION;
        } else {
            return;
        }

        long posted = sbn.getPostTime();
        long parsed = MercusysEventTimestamp.parseEpochSeconds(
                body, posted, ZoneId.systemDefault());
        long eventSeconds = parsed > 0 ? parsed : posted / 1000L;
        if (parsed > 0) {
            MercusysEventStore.Result result =
                    MercusysEventStore.record(this, parsed, type);
            if (result == MercusysEventStore.Result.DUPLICATE) {
                Log.i(TAG, "Evento repetido ignorado.");
                return;
            }
        } else {
            Log.w(TAG, "Hora do evento não reconhecida; correlação temporal indisponível.");
        }

        boolean person = type == MercusysEventStore.TYPE_PERSON
                || (parsed > 0 && MercusysEventStore.hasPersonEvent(this, parsed));
        String label = person ? "Pessoa detetada" : "Movimento detetado";
        PendingIntent originalAction = source.contentIntent;
        // Opt-in automation: reuse only the official MERCUSYS action; Android may
        // still reject a background activity launch, in which case no click is faked.
        MercusysDownloadAutomation.launchPlaybackIfEnabled(
                this, originalAction, eventSeconds);
        postMirroredNotification(label, body, eventSeconds * 1000L, eventSeconds, originalAction);
    }

    private void postMirroredNotification(
            String label, String body, long eventMillis, long eventSeconds, PendingIntent action) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) {
            Log.e(TAG, "NotificationManager indisponível.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Eventos da MC210", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Avisos da MC210 com a acção original da notificação MERCUSYS.");
            manager.createNotificationChannel(channel);
        }
        if (!manager.areNotificationsEnabled()) {
            Log.w(TAG, "Notificações da MC210 Alert desactivadas.");
            return;
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("MC210 Alert — " + label)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setWhen(eventMillis)
                .setShowWhen(true)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_EVENT)
                .setPriority(Notification.PRIORITY_HIGH);
        if (action != null) {
            builder.setContentIntent(action);
        } else {
            builder.setContentText(body + " (a notificação original não disponibilizou uma acção clicável)");
        }
        manager.notify((int) (eventSeconds & 0x7fffffff), builder.build());
    }
}
