package org.mc210alert.poc;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.util.Log;
import android.view.accessibility.AccessibilityManager;

public final class MercusysDownloadAutomation {
    private static final String TAG = "MC210AutoDownload";
    static final String PREFS = "mc210_auto_download";
    static final String KEY_PENDING_EPOCH = "pending_event_epoch";
    static final String KEY_PENDING_AT = "pending_event_at";
    static final String KEY_PENDING = "pending";
    static final String KEY_LAST_LAUNCHED_EPOCH = "last_launched_event_epoch";
    static final String KEY_LAST_CLICKED_EPOCH = "last_clicked_event_epoch";
    static final long PENDING_TIMEOUT_MS = 120_000L;

    private MercusysDownloadAutomation() {}

    public static boolean isServiceEnabled(Context context) {
        AccessibilityManager manager =
            (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (manager == null) return false;

        for (AccessibilityServiceInfo info :
                manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            ResolveInfo resolved = info.getResolveInfo();
            if (resolved == null || resolved.serviceInfo == null) continue;
            if (context.getPackageName().equals(resolved.serviceInfo.packageName)
                    && MercusysDownloadAutomationService.class.getName()
                        .equals(resolved.serviceInfo.name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Reuses only the PendingIntent supplied by the official MERCUSYS notification.
     * The automation service then clicks the known playback download control in the
     * MERCUSYS UI. No credentials, account tokens or private app data are read.
     */
    public static void launchPlaybackIfEnabled(
            Context context, PendingIntent originalAction, long eventEpochSeconds) {
        if (originalAction == null || eventEpochSeconds <= 0) return;
        if (!isServiceEnabled(context)) {
            Log.i(TAG, "Automatização não iniciada: serviço de Acessibilidade não está ativado.");
            return;
        }

        android.content.SharedPreferences prefs =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long lastLaunched = prefs.getLong(KEY_LAST_LAUNCHED_EPOCH, 0L);
        if (lastLaunched == eventEpochSeconds) {
            Log.i(TAG, "Evento já enviado para automatização; duplicado ignorado.");
            return;
        }

        prefs.edit()
            .putLong(KEY_PENDING_EPOCH, eventEpochSeconds)
            .putLong(KEY_PENDING_AT, System.currentTimeMillis())
            .putBoolean(KEY_PENDING, true)
            .putLong(KEY_LAST_LAUNCHED_EPOCH, eventEpochSeconds)
            .apply();

        try {
            if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions options = ActivityOptions.makeBasic();
                options.setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                originalAction.send(options.toBundle());
            } else {
                originalAction.send();
            }
            Log.i(TAG, "Pedido para abrir a reprodução oficial enviado; evento="
                + eventEpochSeconds + ". A decisão final de abertura cabe ao Android.");
        } catch (PendingIntent.CanceledException | RuntimeException e) {
            prefs.edit().putBoolean(KEY_PENDING, false).apply();
            Log.e(TAG, "Não foi possível enviar a ação original da notificação.", e);
        }
    }

    static void clearExpiredPending(Context context) {
        android.content.SharedPreferences prefs =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_PENDING, false)) return;
        long pendingAt = prefs.getLong(KEY_PENDING_AT, 0L);
        if (pendingAt <= 0L || System.currentTimeMillis() - pendingAt > PENDING_TIMEOUT_MS) {
            prefs.edit().putBoolean(KEY_PENDING, false).apply();
            Log.w(TAG, "Janela de automatização expirada sem encontrar o ecrã de reprodução.");
        }
    }
}
