package org.mc210alert.poc;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Read-only observer for videos exported by the official MERCUSYS app.
 * A new export is only reported as complete after a positive size remains
 * unchanged across several MediaStore observations. It never copies, moves,
 * renames, deletes or republishes media.
 */
public final class MercusysMediaImporter {
    private static final String TAG = "MC210ExportObserver";
    private static final String PREFS = "mc210_export_observer";
    private static final String KEY_SEEN = "seen_media_ids";
    private static final String KEY_INITIALIZED = "inventory_initialized";
    private static final String SOURCE_RELATIVE_PATH = "DCIM/Halo/";
    private static final int REQUIRED_STABLE_READS = 3;
    private static final long POLL_INTERVAL_MS = 2500L;
    private static final long MAX_TRACKING_MS = 120000L;

    private static final ScheduledExecutorService EXECUTOR =
        Executors.newSingleThreadScheduledExecutor();
    private static final AtomicBoolean POLL_SCHEDULED = new AtomicBoolean(false);
    private static final Map<String, Candidate> CANDIDATES = new HashMap<>();

    private final Context app;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ContentObserver observer;
    private final Runnable scanRunnable;
    private boolean registered;

    private static final class Candidate {
        long lastSize;
        int stableReads;
        final long firstSeenAt;
        Candidate(long size, long now) {
            lastSize = size;
            stableReads = size > 0L ? 1 : 0;
            firstSeenAt = now;
        }
    }

    public MercusysMediaImporter(Context context) {
        app = context.getApplicationContext();
        scanRunnable = () -> scanNow(app);
        observer = new ContentObserver(handler) {
            @Override public void onChange(boolean selfChange, Uri uri) {
                handler.removeCallbacks(scanRunnable);
                handler.postDelayed(scanRunnable, 1200L);
            }
        };
    }

    public static boolean hasPermission(Context context) {
        String permission = Build.VERSION.SDK_INT >= 33
            ? Manifest.permission.READ_MEDIA_VIDEO
            : Manifest.permission.READ_EXTERNAL_STORAGE;
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    public void start() {
        if (registered) return;
        app.getContentResolver().registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer);
        registered = true;
        scanNow(app);
        Log.i(TAG, "Observação somente de leitura de DCIM/Halo iniciada; confirmação exige tamanho positivo e estável.");
    }

    public void stop() {
        if (!registered) return;
        try { app.getContentResolver().unregisterContentObserver(observer); }
        catch (RuntimeException ignored) {}
        registered = false;
        handler.removeCallbacks(scanRunnable);
    }

    public static void scanNow(Context context) {
        Context application = context.getApplicationContext();
        EXECUTOR.execute(() -> scanExports(application));
    }

    private static synchronized void scanExports(Context context) {
        if (!hasPermission(context)) {
            Log.i(TAG, "Acesso a vídeos não autorizado; observação de exportações suspensa.");
            return;
        }

        ContentResolver resolver = context.getContentResolver();
        String[] projection;
        String selection;
        String[] args;
        if (Build.VERSION.SDK_INT >= 29) {
            projection = new String[] {
                MediaStore.Video.Media._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.DATE_ADDED
            };
            selection = MediaStore.MediaColumns.RELATIVE_PATH + "=?";
            args = new String[] { SOURCE_RELATIVE_PATH };
        } else {
            projection = new String[] {
                MediaStore.Video.Media._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.DATE_ADDED
            };
            selection = MediaStore.MediaColumns.DATA + " LIKE ?";
            args = new String[] { "%/DCIM/Halo/%" };
        }

        android.content.SharedPreferences preferences =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> seen = new HashSet<>(
            preferences.getStringSet(KEY_SEEN, new HashSet<>()));
        Set<String> current = new HashSet<>();
        Set<String> newlyCompleted = new HashSet<>();
        long now = System.currentTimeMillis();
        boolean inventoryInitialized = preferences.getBoolean(KEY_INITIALIZED, false);
        boolean hasUnstableCandidates = false;

        try (Cursor cursor = resolver.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection, selection, args, MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
            if (cursor == null) {
                Log.w(TAG, "MediaStore não devolveu cursor para DCIM/Halo.");
                return;
            }

            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            int mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE);
            int sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE);
            int dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED);

            while (cursor.moveToNext()) {
                String id = cursor.getString(idCol);
                if (id == null) continue;
                current.add(id);

                String name = nameCol >= 0 ? cursor.getString(nameCol) : "";
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : "";
                long size = sizeCol >= 0 ? cursor.getLong(sizeCol) : -1L;
                long added = dateCol >= 0 ? cursor.getLong(dateCol) : 0L;
                if (name == null) name = "";
                if (mime == null) mime = "";

                // The first inventory is deliberately baselined, not reported as
                // new exports. This preference survives process restarts.
                if (!inventoryInitialized) {
                    seen.add(id);
                    Log.i(TAG, "Ficheiro preexistente em DCIM/Halo; incluído no inventário inicial: "
                        + name + ", MIME=" + mime + ", bytes=" + size);
                    continue;
                }
                if (seen.contains(id)) continue;

                Candidate candidate = CANDIDATES.get(id);
                if (candidate == null) {
                    candidate = new Candidate(size, now);
                    CANDIDATES.put(id, candidate);
                    Log.i(TAG, "NOVO MP4 DETECTADO em DCIM/Halo; a acompanhar conclusão: "
                        + name + ", MIME=" + mime + ", bytes=" + size + ", dateAdded=" + added);
                } else if (size > 0L && size == candidate.lastSize) {
                    candidate.stableReads++;
                } else if (size > 0L) {
                    candidate.lastSize = size;
                    candidate.stableReads = 1;
                    Log.i(TAG, "Progresso da exportação MERCUSYS: " + name
                        + ", bytes=" + size + "; estabilidade reiniciada.");
                } else {
                    candidate.lastSize = size;
                    candidate.stableReads = 0;
                }

                if (size > 0L && candidate.stableReads >= REQUIRED_STABLE_READS) {
                    seen.add(id);
                    newlyCompleted.add(id);
                    CANDIDATES.remove(id);
                    Log.i(TAG, "EXPORTAÇÃO CONCLUÍDA: " + name
                        + ", MIME=" + mime + ", bytes=" + size
                        + ", leituras_estaveis=" + candidate.stableReads
                        + ", dateAdded=" + added
                        + ". Ficheiro mantido intacto em DCIM/Halo.");
                } else {
                    hasUnstableCandidates = true;
                    if (now - candidate.firstSeenAt > MAX_TRACKING_MS) {
                        Log.w(TAG, "Tempo limite de observação atingido sem confirmação de estabilidade: "
                            + name + ", último_tamanho=" + size
                            + ". O ficheiro não foi marcado como exportação concluída.");
                        CANDIDATES.remove(id);
                    } else if (size <= 0L && candidate.stableReads == 0) {
                        Log.i(TAG, "Exportação ainda em curso: " + name
                            + ", bytes=" + size + "; não será marcada como concluída.");
                    } else if (candidate.stableReads < REQUIRED_STABLE_READS) {
                        Log.i(TAG, "A confirmar estabilidade do MP4: " + name
                            + ", bytes=" + size + ", leituras_estaveis="
                            + candidate.stableReads + "/" + REQUIRED_STABLE_READS);
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Falha ao observar exportações em DCIM/Halo.", e);
            return;
        }

        // Remove transient state for rows that disappeared before completion.
        Iterator<String> iterator = CANDIDATES.keySet().iterator();
        while (iterator.hasNext()) {
            if (!current.contains(iterator.next())) iterator.remove();
        }

        android.content.SharedPreferences.Editor editor = preferences.edit()
            .putStringSet(KEY_SEEN, seen);
        if (!inventoryInitialized) {
            editor.putBoolean(KEY_INITIALIZED, true);
            Log.i(TAG, "Inventário inicial concluído; apenas novos vídeos serão acompanhados.");
        }
        editor.apply();

        if (!CANDIDATES.isEmpty()) hasUnstableCandidates = true;
        if (hasUnstableCandidates) scheduleFollowUpScan(context);
        if (inventoryInitialized && newlyCompleted.isEmpty() && CANDIDATES.isEmpty()) {
            Log.d(TAG, "Leitura MediaStore concluída; sem novas exportações pendentes.");
        }
    }

    private static void scheduleFollowUpScan(Context context) {
        if (!POLL_SCHEDULED.compareAndSet(false, true)) return;
        Context application = context.getApplicationContext();
        EXECUTOR.schedule(() -> {
            POLL_SCHEDULED.set(false);
            scanExports(application);
        }, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }
}
