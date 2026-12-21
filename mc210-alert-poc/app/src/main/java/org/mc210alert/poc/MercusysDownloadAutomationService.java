package org.mc210alert.poc;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * Narrowly scoped UI bridge for the official MERCUSYS playback screen (0.11.5 gate).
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

        AccessibilityNodeInfo activeRoot = getRootInActiveWindow();
        if (activeRoot != null) {
            try {
                Log.i(TAG, "Diagnóstico UI: janela activa package=" + activeRoot.getPackageName()
                    + ", class=" + activeRoot.getClassName()
                    + ", windowId=" + activeRoot.getWindowId());
                if (scanRoot(activeRoot, prefs)) return;
            } finally {
                activeRoot.recycle();
            }
        } else {
            Log.w(TAG, "Diagnóstico UI: getRootInActiveWindow() devolveu null.");
        }

        // Algumas Activities de reprodução expõem a hierarquia noutra janela
        // interactiva; inspeccioná-las sem alargar o âmbito ao resto do sistema.
        try {
            List<android.view.accessibility.AccessibilityWindowInfo> windows = getWindows();
            Log.i(TAG, "Diagnóstico UI: janelas interactivas=" + (windows == null ? -1 : windows.size()));
            if (windows != null) {
                for (android.view.accessibility.AccessibilityWindowInfo window : windows) {
                    if (window == null) continue;
                    AccessibilityNodeInfo windowRoot = window.getRoot();
                    if (windowRoot == null) continue;
                    try {
                        if (windowRoot.getPackageName() != null
                                && MERCUSYS_PACKAGE.contentEquals(windowRoot.getPackageName())) {
                            Log.i(TAG, "Diagnóstico UI: janela MERCUSYS type=" + window.getType()
                                + ", active=" + window.isActive()
                                + ", focused=" + window.isFocused()
                                + ", class=" + windowRoot.getClassName());
                            if (scanRoot(windowRoot, prefs)) return;
                        }
                    } finally {
                        windowRoot.recycle();
                    }
                }
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "Não foi possível inspeccionar as janelas interactivas.", e);
        }
    }

    private boolean scanRoot(AccessibilityNodeInfo root,
            android.content.SharedPreferences prefs) {
        if (root.getPackageName() == null
                || !MERCUSYS_PACKAGE.contentEquals(root.getPackageName())) {
            Log.i(TAG, "Diagnóstico UI: raiz ignorada por package diferente.");
            return false;
        }

        boolean duration = hasVisibleNode(root, RECORD_DURATION_ID);
        boolean length = hasVisibleNode(root, RECORD_LENGTH_ID);
        boolean toolbar = hasVisibleNode(root, TOOLBAR_ID);
        List<AccessibilityNodeInfo> downloadNodes =
            root.findAccessibilityNodeInfosByViewId(TOOL_CLIP_ID);
        int count = downloadNodes == null ? 0 : downloadNodes.size();
        boolean visible = false;
        boolean enabled = false;
        boolean clickable = false;
        if (downloadNodes != null) {
            for (AccessibilityNodeInfo node : downloadNodes) {
                if (node == null) continue;
                visible |= node.isVisibleToUser();
                enabled |= node.isEnabled();
                clickable |= node.isClickable();
            }
        }
        Log.i(TAG, "Diagnóstico UI: class=" + root.getClassName()
            + ", record_duration=" + duration
            + ", record_length=" + length
            + ", toolbar=" + toolbar
            + ", tool_clip_count=" + count
            + ", tool_clip_visible=" + visible
            + ", tool_clip_enabled=" + enabled
            + ", tool_clip_clickable=" + clickable);

        // O diagnóstico real da 0.11.4 demonstrou que a MERCUSYS não
        // expõe record_duration/record_length na árvore Accessibility desta
        // versão do leitor. O identificador tool_clip é específico da acção
        // "Guardar clip"; exigir a toolbar e um único nó visível, activo e
        // clicável mantém o âmbito limitado ao leitor, sem depender desses
        // dois elementos que não são publicados pela hierarquia acessível.
        if (!toolbar || downloadNodes == null || count != 1
                || !visible || !enabled || !clickable) {
            Log.i(TAG, "Gate tool_clip recusado: exige toolbar e exactamente um botão visível, activo e clicável.");
            return false;
        }

        for (AccessibilityNodeInfo node : downloadNodes) {
            if (node == null || !node.isVisibleToUser() || !node.isEnabled()
                    || !node.isClickable()) continue;
            if (performClick(node)) {
                long epoch = prefs.getLong(MercusysDownloadAutomation.KEY_PENDING_EPOCH, 0L);
                prefs.edit()
                    .putBoolean(MercusysDownloadAutomation.KEY_PENDING, false)
                    .putLong(MercusysDownloadAutomation.KEY_LAST_CLICKED_EPOCH, epoch)
                    .apply();
                Log.i(TAG, "Controlo tool_clip accionado no leitor de evento; pedido enviado ao gestor oficial. Evento="
                    + epoch);
                return true;
            }
        }
        Log.w(TAG, "Leitor de evento reconhecido, mas tool_clip não aceitou ACTION_CLICK.");
        return false;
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
