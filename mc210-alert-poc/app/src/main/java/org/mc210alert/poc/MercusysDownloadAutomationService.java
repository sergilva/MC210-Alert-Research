package org.mc210alert.poc;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * Narrowly scoped UI bridge for the official MERCUSYS playback screen.
 * Android's accessibility configuration restricts events to com.mercusys.halo.
 */
public final class MercusysDownloadAutomationService extends AccessibilityService {
    private static final String TAG = "MC210AutoDownload";
    private static final String MERCUSYS_PACKAGE = "com.mercusys.halo";
    private static final String TOOL_CLIP_ID = MERCUSYS_PACKAGE + ":id/tool_clip";
    private static final String RECORD_DURATION_ID = MERCUSYS_PACKAGE + ":id/record_duration";
    private static final String RECORD_LENGTH_ID = MERCUSYS_PACKAGE + ":id/record_length";
    private static final String TOOLBAR_ID = MERCUSYS_PACKAGE + ":id/toolbar_in_bottom";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean scanQueued;
    private MercusysMediaImporter mediaImporter;

    private final Runnable scanRunnable = () -> {
        scanQueued = false;
        scanPlaybackAndClickDownload();
    };

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "Automatização de interface ativada; âmbito limitado à aplicação MERCUSYS.");
        mediaImporter = new MercusysMediaImporter(this);
        mediaImporter.start();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null
                || !MERCUSYS_PACKAGE.contentEquals(event.getPackageName())) return;

        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && type != AccessibilityEvent.TYPE_VIEW_SCROLLED) return;

        MercusysDownloadAutomation.clearExpiredPending(this);
        if (!getSharedPreferences(MercusysDownloadAutomation.PREFS, MODE_PRIVATE)
                .getBoolean(MercusysDownloadAutomation.KEY_PENDING, false)) return;

        if (!scanQueued) {
            scanQueued = true;
            handler.postDelayed(scanRunnable, 650L);
        }
    }

    private void scanPlaybackAndClickDownload() {
        android.content.SharedPreferences prefs =
            getSharedPreferences(MercusysDownloadAutomation.PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(MercusysDownloadAutomation.KEY_PENDING, false)) return;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        try {
            if (root.getPackageName() == null
                    || !MERCUSYS_PACKAGE.contentEquals(root.getPackageName())) return;

            // Do not click the similarly named clipping button in ordinary live view.
            // These IDs belong to the dedicated face/event playback player.
            boolean eventPlayback =
                hasVisibleNode(root, RECORD_DURATION_ID)
                || hasVisibleNode(root, RECORD_LENGTH_ID);
            boolean playbackToolbar = hasVisibleNode(root, TOOLBAR_ID);
            if (!eventPlayback || !playbackToolbar) return;

            List<AccessibilityNodeInfo> downloadNodes =
                root.findAccessibilityNodeInfosByViewId(TOOL_CLIP_ID);
            if (downloadNodes == null || downloadNodes.isEmpty()) return;

            for (AccessibilityNodeInfo node : downloadNodes) {
                if (node == null || !node.isVisibleToUser() || !node.isEnabled()) continue;
                if (performClick(node)) {
                    long epoch = prefs.getLong(MercusysDownloadAutomation.KEY_PENDING_EPOCH, 0L);
                    prefs.edit()
                        .putBoolean(MercusysDownloadAutomation.KEY_PENDING, false)
                        .putLong(MercusysDownloadAutomation.KEY_LAST_CLICKED_EPOCH, epoch)
                        .apply();
                    Log.i(TAG, "Controlo tool_clip acionado no leitor de evento; pedido enviado ao gestor oficial. Evento="
                        + epoch);
                    return;
                }
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "Falha ao localizar ou acionar o controlo de download da MERCUSYS.", e);
        } finally {
            root.recycle();
        }
    }

    private boolean hasVisibleNode(AccessibilityNodeInfo root, String id) {
        List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(id);
        if (nodes == null) return false;
        for (AccessibilityNodeInfo node : nodes) {
            if (node != null && node.isVisibleToUser()) return true;
        }
        return false;
    }

    private boolean performClick(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo current = node;
        for (int depth = 0; current != null && depth < 5; depth++) {
            if (current.isClickable() && current.isEnabled()
                    && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true;
            }
            current = current.getParent();
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    @Override public void onInterrupt() {
        handler.removeCallbacks(scanRunnable);
        scanQueued = false;
        if (mediaImporter != null) mediaImporter.stop();
        Log.w(TAG, "Serviço de automatização interrompido pelo Android.");
    }
}
