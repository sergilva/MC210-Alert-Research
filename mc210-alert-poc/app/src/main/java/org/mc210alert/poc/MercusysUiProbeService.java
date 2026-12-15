package org.mc210alert.poc;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.content.SharedPreferences;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional, user-enabled diagnostic probe.
 * It only inspects the MERCUSYS app and stores structural metadata:
 * class names, resource IDs, clickability and bounds. It never reads or stores
 * visible text, descriptions, images, notification content or account data.
 * It performs no gestures and does not click anything.
 */
public final class MercusysUiProbeService extends AccessibilityService {
    private static final String TAG = "MC210UiProbe";
    private static final String TARGET = "com.mercusys.halo";
    private static final String PREFS = "mc210_ui_probe";
    private static final String KEY = "last_structure";
    private static final int MAX_NODES = 100;
    private static final long MIN_INTERVAL_MS = 700L;
    private long lastCapture;

    @Override public void onServiceConnected() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.packageNames = new String[]{TARGET};
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
            info.flags |= AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                    | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            info.notificationTimeout = 400;
            setServiceInfo(info);
        }
        Log.i(TAG, "Probe opcional ligado; filtro exclusivo MERCUSYS.");
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null
                || !TARGET.contentEquals(event.getPackageName())) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastCapture < MIN_INTERVAL_MS) return;
        lastCapture = now;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        List<String> rows = new ArrayList<>();
        collect(root, rows, 0);
        root.recycle();

        StringBuilder out = new StringBuilder();
        for (String row : rows) {
            if (out.length() + row.length() + 1 > 5800) break;
            out.append(row).append('\n');
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY, out.toString()).apply();
        Log.i(TAG, "Estrutura MERCUSYS capturada: " + rows.size() + " nós; sem texto visível.");
    }

    private void collect(AccessibilityNodeInfo node, List<String> rows, int depth) {
        if (node == null || rows.size() >= MAX_NODES || depth > 18) return;
        CharSequence cls = node.getClassName();
        String id = node.getViewIdResourceName();
        android.graphics.Rect bounds = new android.graphics.Rect();
        node.getBoundsInScreen(bounds);
        rows.add("d=" + depth
                + " class=" + safe(cls)
                + " id=" + (id == null ? "-" : id)
                + " clickable=" + node.isClickable()
                + " enabled=" + node.isEnabled()
                + " bounds=" + bounds.flattenToString());
        int count = node.getChildCount();
        for (int i = 0; i < count && rows.size() < MAX_NODES; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collect(child, rows, depth + 1);
                child.recycle();
            }
        }
    }

    private static String safe(CharSequence value) {
        if (value == null) return "-";
        return value.toString().replace('\n', ' ').replace('\r', ' ');
    }

    @Override public void onInterrupt() {
        Log.i(TAG, "Probe interrompido.");
    }

    public static String readLastStructure(android.content.Context context) {
        return context.getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY,
                "Ainda não foi capturada qualquer estrutura da interface MERCUSYS.");
    }

    public static void clearLastStructure(android.content.Context context) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit().remove(KEY).apply();
    }
}
