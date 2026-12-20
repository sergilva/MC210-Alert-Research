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

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Read-only observer for videos exported by the official MERCUSYS app.
 * It never copies, moves, renames, deletes or republishes media.
 */
public final class MercusysMediaImporter {
    private static final String TAG = "MC210ExportObserver";
    private static final String PREFS = "mc210_export_observer";
    private static final String KEY_SEEN = "seen_media_ids";
    private static final String SOURCE_RELATIVE_PATH = "DCIM/Halo/";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private final Context app;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ContentObserver observer;
    private final Runnable scanRunnable;
    // Initialized in the constructor, after the application Context is assigned.
    private boolean registered;
    private static volatile boolean initialScan = true;

    public MercusysMediaImporter(Context context) {
        app = context.getApplicationContext();
        scanRunnable = () -> scanNow(app);
        observer = new ContentObserver(handler) {
            @Override public void onChange(boolean selfChange, Uri uri) {
                handler.removeCallbacks(scanRunnable);
                handler.postDelayed(scanRunnable, 2500L);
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
        Log.i(TAG, "Observação somente de leitura de DCIM/Halo iniciada; não será criada qualquer cópia local.");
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

        Set<String> seen = new HashSet<>(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_SEEN, new HashSet<>()));
        Set<String> current = new HashSet<>();
        int newExports = 0;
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
                if (seen.contains(id)) continue;
                String name = nameCol >= 0 ? cursor.getString(nameCol) : "";
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : "";
                long size = sizeCol >= 0 ? cursor.getLong(sizeCol) : -1L;
                long added = dateCol >= 0 ? cursor.getLong(dateCol) : 0L;
                if (name == null) name = "";
                if (mime == null) mime = "";
                if (initialScan) {
                    Log.i(TAG, "Ficheiro preexistente em DCIM/Halo; registado sem copiar: "
                        + name + ", MIME=" + mime + ", bytes=" + size);
                } else {
                    newExports++;
                    Log.i(TAG, "NOVO FICHEIRO MERCUSYS EM DCIM/Halo: "
                        + name + ", MIME=" + mime + ", bytes=" + size + ", dateAdded=" + added);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Falha ao observar exportações em DCIM/Halo.", e);
            return;
        }
        seen.addAll(current);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_SEEN, seen).apply();
        if (initialScan) {
            initialScan = false;
            Log.i(TAG, "Inventário inicial concluído; apenas novos vídeos serão assinalados.");
        } else if (newExports == 0) {
            Log.d(TAG, "Alteração MediaStore observada, mas sem novo vídeo em DCIM/Halo.");
        }
    }
}
