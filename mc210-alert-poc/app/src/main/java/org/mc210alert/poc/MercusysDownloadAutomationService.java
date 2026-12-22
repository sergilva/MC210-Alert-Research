package org.mc210alert.poc;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Narrowly scoped UI bridge for the official MERCUSYS SD Download menu (0.11.11 polling).
 * Android's accessibility configuration restricts events to com.mercusys.halo.
 */
public final class MercusysDownloadAutomationService extends AccessibilityService {
    private static final String TAG = "MC210AutoDownload";
    private static final String MERCUSYS_PACKAGE = "com.mercusys.halo";
    private static final String SD_OVERFLOW_ID = MERCUSYS_PACKAGE + ":id/iv_more";
    private static final String SD_MENU_ACTION_ID = MERCUSYS_PACKAGE + ":id/tv_action1";
    private static final String SD_MENU_CONTAINER_ID = MERCUSYS_PACKAGE + ":id/design_bottom_sheet";
    private static final String SD_ROW_DURATION_ID = MERCUSYS_PACKAGE + ":id/tv_time_pic";
    private static final Pattern EVENT_TIME_PATTERN = Pattern.compile("Tempo de acionamento do evento:\\s*(\\d{2}:\\d{2}:\\d{2})");
    private static final String KEY_OVERFLOW_CLICKED_EPOCH = "overflow_clicked_event_epoch";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean scanQueued;
    private long lastScanAt;
    private int menuPollAttempts;
    private String lastDiagnosticSignature = "";
    private MercusysMediaImporter mediaImporter;

    private final Runnable scanRunnable = () -> {
        scanQueued = false;
        long now = System.currentTimeMillis();
        if (now - lastScanAt < 1800L) return;
        lastScanAt = now;
        scanPlaybackAndClickDownload();
    };

    // The contextual bottom sheet can appear after the overflow click has
    // returned. Accessibility may not emit another useful content event, so
    // explicitly poll the MERCUSYS window for a short, bounded interval.
    private final Runnable menuPollRunnable = new Runnable() {
        @Override public void run() {
            android.content.SharedPreferences prefs =
                getSharedPreferences(MercusysDownloadAutomation.PREFS, MODE_PRIVATE);
            long eventEpoch = prefs.getLong(MercusysDownloadAutomation.KEY_PENDING_EPOCH, 0L);
            if (!prefs.getBoolean(MercusysDownloadAutomation.KEY_PENDING, false)
                    || eventEpoch <= 0L
                    || prefs.getLong(KEY_OVERFLOW_CLICKED_EPOCH, 0L) != eventEpoch) {
                menuPollAttempts = 0;
                return;
            }

            menuPollAttempts++;
            // Bypass the ordinary scan throttle: this poll exists specifically
            // to catch the popup window created by the just-accepted overflow.
            lastScanAt = 0L;
            scanPlaybackAndClickDownload();

            if (!prefs.getBoolean(MercusysDownloadAutomation.KEY_PENDING, false)
                    || prefs.getLong(KEY_OVERFLOW_CLICKED_EPOCH, 0L) != eventEpoch) {
                menuPollAttempts = 0;
                return;
            }
            if (menuPollAttempts < 20) {
                handler.postDelayed(this, 300L);
            } else {
                Log.w(TAG, "Timeout à espera do menu contextual SD Download após o overflow; "
                    + "evento permanece pendente e nenhum outro item foi accionado.");
                menuPollAttempts = 0;
            }
        }
    };

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "Automatização SD Download activada: correspondência exacta do timestamp FCM antes de abrir o menu.");
        mediaImporter = new MercusysMediaImporter(this);
        mediaImporter.start();

        // The official PendingIntent may be deferred by Android while Keyguard
        // is showing. Keep the persisted event alive for up to 15 minutes and
        // resume inspection as soon as the Accessibility service is connected.
        android.content.SharedPreferences prefs =
            getSharedPreferences(MercusysDownloadAutomation.PREFS, MODE_PRIVATE);
        MercusysDownloadAutomation.clearExpiredPending(this);
        if (prefs.getBoolean(MercusysDownloadAutomation.KEY_PENDING, false)) {
            Log.i(TAG, "Evento SD persistente recuperado ao ligar o serviço; "
                + "a aguardar/inspeccionar a interface MERCUSYS sem desbloquear o dispositivo.");
            handler.postDelayed(() -> {
                lastScanAt = 0L;
                scanPlaybackAndClickDownload();
            }, 1000L);
        }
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
     * Executes only the official SD list-row overflow -> Download action.
     * The pending FCM timestamp must fall inside exactly one SD row interval.
     * The Download item must be the verified tv_action1 inside design_bottom_sheet.
     */
    private boolean scanRoot(AccessibilityNodeInfo root,
            android.content.SharedPreferences prefs) {
        if (root.getPackageName() == null
                || !MERCUSYS_PACKAGE.contentEquals(root.getPackageName())) return false;
        long eventEpoch = prefs.getLong(MercusysDownloadAutomation.KEY_PENDING_EPOCH, 0L);
        if (eventEpoch <= 0L) return false;

        List<AccessibilityNodeInfo> actions = root.findAccessibilityNodeInfosByViewId(SD_MENU_ACTION_ID);
        List<AccessibilityNodeInfo> containers = root.findAccessibilityNodeInfosByViewId(SD_MENU_CONTAINER_ID);
        if (actions != null && containers != null && !actions.isEmpty() && !containers.isEmpty()
                && prefs.getLong(KEY_OVERFLOW_CLICKED_EPOCH, 0L) == eventEpoch
                && containers.get(0) != null && containers.get(0).isVisibleToUser()) {
            for (AccessibilityNodeInfo action : actions) {
                if (action == null) continue;
                try {
                    if (!"Download".contentEquals(action.getText()) || !action.isVisibleToUser()
                            || !action.isEnabled() || !action.isClickable()) continue;
                    Log.i(TAG, "Menu contextual SD confirmado: tv_action1=Download, windowId="
                        + root.getWindowId() + "; a executar Download do evento FCM.");
                    if (action.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        prefs.edit().putLong(MercusysDownloadAutomation.KEY_LAST_CLICKED_EPOCH, eventEpoch)
                            .putBoolean(MercusysDownloadAutomation.KEY_PENDING, false)
                            .remove(KEY_OVERFLOW_CLICKED_EPOCH).apply();
                        Log.i(TAG, "AÇÃO DOWNLOAD SD ACEITE pela Acessibilidade. EventoEpoch="
                            + eventEpoch + "; aguardar confirmação de MP4 novo em DCIM/Halo.");
                        MercusysMediaImporter.scanNow(this);
                        return true;
                    }
                    Log.w(TAG, "ACTION_CLICK recusado no botão Download; evento permanece pendente.");
                } finally { action.recycle(); }
            }
        }

        List<AccessibilityNodeInfo> overflowNodes = root.findAccessibilityNodeInfosByViewId(SD_OVERFLOW_ID);
        int matches = 0;
        AccessibilityNodeInfo matchedOverflow = null;
        String expectedTime = new SimpleDateFormat("HH:mm:ss", Locale.US)
            .format(new Date(eventEpoch * 1000L));
        if (overflowNodes != null) {
            int rowIndex = 0;
            for (AccessibilityNodeInfo node : overflowNodes) {
                if (node == null) continue;
                AccessibilityNodeInfo parent = node.getParent();
                try {
                    StringBuilder rowReport = new StringBuilder("SD ROW CANDIDATE ")
                        .append(rowIndex++).append(": expected=").append(expectedTime);
                    int[] remaining = new int[] { 36 };
                    appendNodeTree(rowReport, node, 0, 5, remaining);
                    if (parent != null) {
                        rowReport.append("\nPARENT TREE");
                        remaining[0] = 36;
                        appendNodeTree(rowReport, parent, 0, 5, remaining);
                    }
                    Log.i(TAG, rowReport.toString());

                    if (parent == null || !parent.isVisibleToUser() || !parent.isEnabled()
                            || !parent.isClickable()) continue;
                    CharSequence description = parent.getContentDescription();
                    if (description == null) continue;
                    Matcher matcher = EVENT_TIME_PATTERN.matcher(description);
                    if (!matcher.find()) continue;
                    long rowStartEpoch = nearestLocalTimeEpoch(matcher.group(1), eventEpoch);
                    int durationSeconds = readRowDurationSeconds(parent);
                    long offsetSeconds = eventEpoch - rowStartEpoch;
                    boolean eventInsideRecording = rowStartEpoch > 0L && durationSeconds > 0
                            && offsetSeconds >= 0L && offsetSeconds <= durationSeconds;
                    Log.i(TAG, "SD interval: row_start=" + matcher.group(1)
                        + ", duration_seconds=" + durationSeconds
                        + ", fcm_offset_seconds=" + offsetSeconds
                        + ", contains_fcm_event=" + eventInsideRecording);
                    if (eventInsideRecording && node.isVisibleToUser()
                            && node.isEnabled() && node.isClickable()) {
                        matches++;
                        if (matchedOverflow != null) matchedOverflow.recycle();
                        matchedOverflow = AccessibilityNodeInfo.obtain(node);
                    }
                } finally {
                    if (parent != null) parent.recycle();
                    node.recycle();
                }
            }
        }

        StringBuilder report = new StringBuilder();
        report.append("SD UI: windowId=").append(root.getWindowId())
            .append(", expected_event_time=").append(expectedTime)
            .append(", matching_rows=").append(matches)
            .append(", iv_more_count=").append(overflowNodes == null ? 0 : overflowNodes.size())
            .append(", tv_action1_count=").append(actions == null ? 0 : actions.size());
        if (matches == 1 && matchedOverflow != null
                && prefs.getLong(KEY_OVERFLOW_CLICKED_EPOCH, 0L) != eventEpoch) {
            try {
                if (matchedOverflow.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    prefs.edit().putLong(KEY_OVERFLOW_CLICKED_EPOCH, eventEpoch).apply();
                    menuPollAttempts = 0;
                    handler.removeCallbacks(menuPollRunnable);
                    handler.postDelayed(menuPollRunnable, 250L);
                    report.append("\nOVERFLOW SD da linha FCM ").append(expectedTime)
                        .append(" accionado; polling explícito do menu Download iniciado.");
                } else { report.append("\nACTION_CLICK do overflow correspondente foi recusado."); }
            } finally { matchedOverflow.recycle(); }
        } else {
            if (matchedOverflow != null) matchedOverflow.recycle();
            if (matches > 1) report.append("\nAmbiguidade: mais de uma linha corresponde; nenhum clique executado.");
        }
        String signature = report.toString();
        if (!signature.equals(lastDiagnosticSignature)) {
            lastDiagnosticSignature = signature;
            Log.i(TAG, signature);
        }
        return false;
    }

    private long nearestLocalTimeEpoch(String timeText, long referenceEpochSeconds) {
        try {
            String[] parts = timeText.split(":");
            if (parts.length != 3) return -1L;
            LocalTime localTime = LocalTime.of(Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
            ZoneId zone = ZoneId.systemDefault();
            LocalDate referenceDate = Instant.ofEpochSecond(referenceEpochSeconds)
                    .atZone(zone).toLocalDate();
            long bestEpoch = -1L;
            long bestDistance = Long.MAX_VALUE;
            for (int dayOffset = -1; dayOffset <= 1; dayOffset++) {
                long candidate = LocalDateTime.of(referenceDate.plusDays(dayOffset), localTime)
                        .atZone(zone).toEpochSecond();
                long distance = Math.abs(candidate - referenceEpochSeconds);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestEpoch = candidate;
                }
            }
            return bestEpoch;
        } catch (RuntimeException e) {
            return -1L;
        }
    }

    private int readRowDurationSeconds(AccessibilityNodeInfo row) {
        List<AccessibilityNodeInfo> durationNodes =
                row.findAccessibilityNodeInfosByViewId(SD_ROW_DURATION_ID);
        if (durationNodes == null || durationNodes.size() != 1) {
            if (durationNodes != null) {
                for (AccessibilityNodeInfo item : durationNodes) if (item != null) item.recycle();
            }
            return -1;
        }
        AccessibilityNodeInfo durationNode = durationNodes.get(0);
        if (durationNode == null) return -1;
        try {
            CharSequence value = durationNode.getText();
            if (value == null) return -1;
            String[] parts = value.toString().trim().split(":");
            if (parts.length == 2) {
                int minutes = Integer.parseInt(parts[0]);
                int seconds = Integer.parseInt(parts[1]);
                if (minutes < 0 || seconds < 0 || seconds > 59) return -1;
                return minutes * 60 + seconds;
            }
            if (parts.length == 3) {
                int hours = Integer.parseInt(parts[0]);
                int minutes = Integer.parseInt(parts[1]);
                int seconds = Integer.parseInt(parts[2]);
                if (hours < 0 || minutes < 0 || minutes > 59 || seconds < 0 || seconds > 59) return -1;
                return hours * 3600 + minutes * 60 + seconds;
            }
            return -1;
        } catch (RuntimeException e) {
            return -1;
        } finally {
            durationNode.recycle();
        }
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
        out.append("\nTREE[").append(depth).append("] ");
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
                out.append("\n    CHILD[").append(depth).append(':').append(i).append("] ");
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
        handler.removeCallbacks(menuPollRunnable);
        scanQueued = false;
        menuPollAttempts = 0;
        if (mediaImporter != null) mediaImporter.stop();
        Log.w(TAG, "Serviço de diagnóstico Accessibility interrompido pelo Android.");
    }
}
