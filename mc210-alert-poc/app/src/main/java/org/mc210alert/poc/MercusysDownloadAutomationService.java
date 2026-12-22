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
    private static final String SD_OVERFLOW_ID = MERCUSYS_PACKAGE + ":id/iv_more";
    private static final String SD_DOWNLOAD_ID = MERCUSYS_PACKAGE + ":id/tv_download";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean scanQueued;
    private long lastScanAt;
    private String lastDiagnosticSignature = "";
    private MercusysMediaImporter mediaImporter;

    private final Runnable scanRunnable = () -> {
        scanQueued = false;
        long now = System.currentTimeMillis();
        if (now - lastScanAt < 1800L) return;
        lastScanAt = now;
        scanPlaybackAndClickDownload();
    };

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "Diagnóstico Accessibility SD Download activado (somente leitura; sem cliques).");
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

    /**
     * Read-only diagnostic for the SD row overflow and its Download action.
     * This build deliberately performs no UI click. We first need the Pixel's
     * actual accessibility hierarchy to prove which iv_more belongs to the
     * notification's SnapshotBean and that tv_download is the SD menu item.
     */
    private boolean scanRoot(AccessibilityNodeInfo root,
            android.content.SharedPreferences prefs) {
        if (root.getPackageName() == null
                || !MERCUSYS_PACKAGE.contentEquals(root.getPackageName())) return false;

        List<AccessibilityNodeInfo> overflowNodes =
            root.findAccessibilityNodeInfosByViewId(SD_OVERFLOW_ID);
        List<AccessibilityNodeInfo> downloadNodes =
            root.findAccessibilityNodeInfosByViewId(SD_DOWNLOAD_ID);
        int overflowCount = overflowNodes == null ? 0 : overflowNodes.size();
        int downloadCount = downloadNodes == null ? 0 : downloadNodes.size();

        StringBuilder report = new StringBuilder();
        report.append("SD UI diagnóstico: windowId=").append(root.getWindowId())
            .append(", class=").append(root.getClassName())
            .append(", iv_more_count=").append(overflowCount)
            .append(", tv_download_count=").append(downloadCount);

        if (overflowNodes != null) {
            for (int i = 0; i < overflowNodes.size(); i++) {
                AccessibilityNodeInfo node = overflowNodes.get(i);
                if (node == null) continue;
                report.append("\\nOVERFLOW[").append(i).append("] ");
                appendNodeDescription(report, node);
                AccessibilityNodeInfo parent = node.getParent();
                int depth = 0;
                while (parent != null && depth < 4) {
                    report.append("\\n  PARENT[").append(depth).append("] ");
                    appendNodeDescription(report, parent);
                    if (depth == 0) {
                        appendDescendantText(report, parent, 0, 2, new int[]{16});
                    }
                    parent = parent.getParent();
                    depth++;
                }
            }
        }
        if (downloadNodes != null) {
            for (int i = 0; i < downloadNodes.size(); i++) {
                AccessibilityNodeInfo node = downloadNodes.get(i);
                if (node == null) continue;
                report.append("\\nDOWNLOAD[").append(i).append("] ");
                appendNodeDescription(report, node);
            }
        }

        // Popup/context menus may be exposed as a new Accessibility window.
        // If neither known SD control is present, dump a bounded tree to reveal
        // the actual menu item IDs, labels and clickability on the Pixel.
        if (overflowCount == 0 && downloadCount == 0) {
            report.append("\\nWINDOW_TREE_BEGIN");
            int[] remaining = new int[]{100};
            appendNodeTree(report, root, 0, 7, remaining);
            report.append("\\nWINDOW_TREE_END nodes_remaining=").append(remaining[0]);
        }

        String signature = report.toString();
        if (!signature.equals(lastDiagnosticSignature)) {
            lastDiagnosticSignature = signature;
            Log.i(TAG, signature);
        }
        return false;
    }

    private void appendNodeDescription(StringBuilder out, AccessibilityNodeInfo node) {
        android.graphics.Rect bounds = new android.graphics.Rect();
        node.getBoundsInScreen(bounds);
        out.append("id=").append(node.getViewIdResourceName())
            .append(", class=").append(node.getClassName())
            .append(", text=").append(safeText(node.getText()))
            .append(", desc=").append(safeText(node.getContentDescription()))
            .append(", visible=").append(node.isVisibleToUser())
            .append(", enabled=").append(node.isEnabled())
            .append(", clickable=").append(node.isClickable())
            .append(", bounds=").append(bounds);
    }

    private String safeText(CharSequence value) {
        if (value == null) return "";
        String text = value.toString().replace('\n', ' ').replace('\r', ' ');
        return text.length() > 80 ? text.substring(0, 80) : text;
    }

    private void appendNodeTree(StringBuilder out, AccessibilityNodeInfo node,
            int depth, int maxDepth, int[] remaining) {
        if (node == null || remaining[0] <= 0) return;
        remaining[0]--;
        out.append("\\nTREE[").append(depth).append("] ");
        appendNodeDescription(out, node);
        if (depth >= maxDepth || remaining[0] <= 0) return;
        int count = node.getChildCount();
        for (int i = 0; i < count && remaining[0] > 0; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            try {
                appendNodeTree(out, child, depth + 1, maxDepth, remaining);
            } finally {
                child.recycle();
            }
        }
    }

    private void appendDescendantText(StringBuilder out, AccessibilityNodeInfo node,
            int depth, int maxDepth, int[] remaining) {
        if (node == null || depth >= maxDepth || remaining[0] <= 0) return;
        int count = node.getChildCount();
        for (int i = 0; i < count && remaining[0] > 0; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            remaining[0]--;
            CharSequence text = child.getText();
            CharSequence description = child.getContentDescription();
            if ((text != null && text.length() > 0)
                    || (description != null && description.length() > 0)) {
                out.append("\\n    CHILD[").append(depth).append(':').append(i).append("] ");
                appendNodeDescription(out, child);
            }
            appendDescendantText(out, child, depth + 1, maxDepth, remaining);
        }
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
        Log.w(TAG, "Serviço de diagnóstico Accessibility interrompido pelo Android.");
    }
}
