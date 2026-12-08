package org.mc210alert.poc;

import android.app.Notification;
import android.content.Intent;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Bundle;
import android.util.Log;

import java.util.Locale;

public final class MercusysNotificationListener extends NotificationListenerService {
    private static final String TAG = "MC210AlertPoC";
    private static final String MERCUSYS_PACKAGE = "com.mercusys.halo";
    private static final long DEDUP_WINDOW_MS = 1800L;

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !MERCUSYS_PACKAGE.equals(sbn.getPackageName())) return;
        Bundle extras = sbn.getNotification().extras;
        if (extras == null) return;

        CharSequence titleValue = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textValue = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (textValue == null) textValue = extras.getCharSequence(Notification.EXTRA_TEXT);
        String title = titleValue == null ? "" : titleValue.toString().trim();
        String body = textValue == null ? "" : textValue.toString().trim();
        if (title.isEmpty() || body.isEmpty()) return;

        String normalized = title.toLowerCase(Locale.ROOT);
        final String messageType;
        if (normalized.contains("pessoa")) {
            messageType = "Halo.PersonDetected";
        } else if (normalized.contains("movimento")) {
            messageType = "Halo.Motion";
        } else {
            return;
        }

        String id = getSharedPreferences("mc210", MODE_PRIVATE).getString("device_id", "");
        if (id == null || id.trim().isEmpty()) {
            Log.w(TAG, "Evento MERCUSYS ignorado: falta configurar o Device ID.");
            return;
        }

        long eventTime = sbn.getPostTime();
        long previous = getSharedPreferences("mc210", MODE_PRIVATE).getLong("last_event_time", 0L);
        if (Math.abs(eventTime - previous) <= DEDUP_WINDOW_MS) {
            Log.i(TAG, "Notificação duplicada/associada ignorada: " + title);
            return;
        }
        getSharedPreferences("mc210", MODE_PRIVATE).edit().putLong("last_event_time", eventTime).apply();

        try {
            Intent intent = MainActivity.buildMercusysIntent(id.trim(), messageType, Long.toString(eventTime));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            Log.i(TAG, "A encaminhar evento MERCUSYS: " + messageType + " / " + eventTime);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "O Android não permitiu iniciar a Activity MERCUSYS em background.", e);
        }
    }
}
