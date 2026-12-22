package org.mc210alert.poc;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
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
    static final long PENDING_TIMEOUT_MS = 15L * 60L * 1000L;
    static final long SCHEDULE_TIMEOUT_MS = 120_000L;
    static final long OFFICIAL_ROUTING_DELAY_MS = 65_000L;
    static final String KEY_SCHEDULED_EPOCH = "scheduled_event_epoch";
    static final String KEY_SCHEDULED_AT = "scheduled_event_at";
    private static final Handler LAUNCH_HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable scheduledLaunch;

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

        Context app = context.getApplicationContext();
        clearExpiredPending(app);
        android.content.SharedPreferences prefs =
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        // A persisted schedule with no in-memory Runnable means the process was
        // recreated before the delay elapsed; the original PendingIntent is gone.
        if (scheduledLaunch == null && prefs.getLong(KEY_SCHEDULED_EPOCH, 0L) != 0L) {
            prefs.edit().remove(KEY_SCHEDULED_EPOCH).remove(KEY_SCHEDULED_AT).apply();
            Log.w(TAG, "Agendamento anterior perdeu-se com o processo; evento não será enviado tardiamente.");
        }
        long lastLaunched = prefs.getLong(KEY_LAST_LAUNCHED_EPOCH, 0L);
        if (lastLaunched == eventEpochSeconds) {
            Log.i(TAG, "Evento já agendado/enviado; duplicado ignorado.");
            return;
        }
        if (scheduledLaunch != null || prefs.getLong(KEY_SCHEDULED_EPOCH, 0L) != 0L
                || prefs.getBoolean(KEY_PENDING, false)) {
            Log.w(TAG, "Já existe um evento em processamento; novo PendingIntent não associado.");
            return;
        }

        prefs.edit().putLong(KEY_SCHEDULED_EPOCH, eventEpochSeconds)
            .putLong(KEY_SCHEDULED_AT, System.currentTimeMillis())
            .putLong(KEY_LAST_LAUNCHED_EPOCH, eventEpochSeconds).apply();

        scheduledLaunch = () -> {
            scheduledLaunch = null;
            android.content.SharedPreferences current =
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (current.getLong(KEY_SCHEDULED_EPOCH, 0L) != eventEpochSeconds) {
                Log.w(TAG, "Agendamento substituído/expirado; PendingIntent não enviado.");
                return;
            }
            current.edit().remove(KEY_SCHEDULED_EPOCH).remove(KEY_SCHEDULED_AT)
                .putLong(KEY_PENDING_EPOCH, eventEpochSeconds)
                .putLong(KEY_PENDING_AT, System.currentTimeMillis())
                .putBoolean(KEY_PENDING, true).apply();
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    ActivityOptions options = ActivityOptions.makeBasic();
                    options.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                    originalAction.send(options.toBundle());
                } else {
                    originalAction.send();
                }
                Log.i(TAG, "PendingIntent oficial enviado após " + OFFICIAL_ROUTING_DELAY_MS
                    + " ms; a navegação final continua a cargo da MERCUSYS/Android.");
            } catch (PendingIntent.CanceledException | RuntimeException e) {
                current.edit().putBoolean(KEY_PENDING, false).apply();
                Log.e(TAG, "Não foi possível enviar a ação original da notificação.", e);
            }
        };
        LAUNCH_HANDLER.postDelayed(scheduledLaunch, OFFICIAL_ROUTING_DELAY_MS);
        Log.i(TAG, "Abertura automática diferida 65 s para ultrapassar os limites temporais "
            + "oficiais de live view/SD; notificação espelhada imediata.");
    }

    static void clearExpiredPending(Context context) {
        android.content.SharedPreferences prefs =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_PENDING, false)) {
            long pendingAt = prefs.getLong(KEY_PENDING_AT, 0L);
            if (pendingAt <= 0L || System.currentTimeMillis() - pendingAt > PENDING_TIMEOUT_MS) {
                prefs.edit().putBoolean(KEY_PENDING, false).apply();
                Log.w(TAG, "Janela persistente de retoma expirada após 15 minutos sem encontrar o ecrã de reprodução.");
            }
        }
        long scheduledAt = prefs.getLong(KEY_SCHEDULED_AT, 0L);
        if (scheduledAt > 0L && System.currentTimeMillis() - scheduledAt > SCHEDULE_TIMEOUT_MS) {
            prefs.edit().remove(KEY_SCHEDULED_EPOCH).remove(KEY_SCHEDULED_AT).apply();
            if (scheduledLaunch != null) {
                LAUNCH_HANDLER.removeCallbacks(scheduledLaunch);
                scheduledLaunch = null;
            }
            Log.w(TAG, "Agendamento diferido expirou; PendingIntent original não será enviado tardiamente.");
        }
    }
}
