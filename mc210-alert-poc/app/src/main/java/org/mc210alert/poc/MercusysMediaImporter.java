package org.mc210alert.poc;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MercusysMediaImporter {
    private static final String TAG = "MC210MediaImport";
    private static final String PREFS = "mc210_media_import";
    private static final String KEY_IMPORTED = "source_uris";
    private static final String SOURCE_RELATIVE_PATH = "DCIM/Halo/";
    private static final String DEST_RELATIVE_PATH = "DCIM/MC210/";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final Map<String, String> STABILITY_SAMPLES = new HashMap<>();

    private final Context app;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ContentObserver observer;
    private boolean registered;

    public MercusysMediaImporter(Context context) {
        app = context.getApplicationContext();
        observer = new ContentObserver(handler) {
            @Override public void onChange(boolean selfChange, Uri uri) {
                scheduleScan();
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
        scheduleScan();
        Log.i(TAG, "Observação da pasta de exportação MERCUSYS iniciada.");
    }

    public void stop() {
        if (!registered) return;
        try {
            app.getContentResolver().unregisterContentObserver(observer);
        } catch (RuntimeException ignored) {
        }
        registered = false;
    }

    public static void scanNow(Context context) {
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> scanAndImport(app));
    }

    private void scheduleScan() {
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(() -> scanNow(app), 5000L);
    }

    private static synchronized void scanAndImport(Context context) {
        if (!hasPermission(context)) {
            Log.i(TAG, "Acesso a vídeos não autorizado; importação suspensa.");
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        String[] projection;
        String selection;
        String[] selectionArgs;
        if (Build.VERSION.SDK_INT >= 29) {
            projection = new String[] {
                MediaStore.Video.Media._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.DATE_MODIFIED
            };
            selection = MediaStore.MediaColumns.RELATIVE_PATH + "=?";
            selectionArgs = new String[] { SOURCE_RELATIVE_PATH };
        } else {
            projection = new String[] {
                MediaStore.Video.Media._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.DATE_MODIFIED
            };
            selection = MediaStore.MediaColumns.DATA + " LIKE ?";
            selectionArgs = new String[] { "%/DCIM/Halo/%" };
        }

        Set<String> imported = new HashSet<>(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_IMPORTED, new HashSet<>()));
        int copied = 0;
        boolean retryPending = false;
        try (Cursor cursor = resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection, selection, selectionArgs,
                MediaStore.MediaColumns.DATE_ADDED + " ASC")) {
            if (cursor == null) return;
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
            int mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE);
            int sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE);
            int modifiedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED);
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                Uri source = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, Long.toString(id));
                String sourceKey = source.toString();
                if (imported.contains(sourceKey)) continue;
                long size = sizeCol >= 0 ? cursor.getLong(sizeCol) : 0L;
                long modified = modifiedCol >= 0 ? cursor.getLong(modifiedCol) : 0L;
                if (size <= 24) continue;
                String sample = size + ":" + modified;
                String previousSample = STABILITY_SAMPLES.put(sourceKey, sample);
                if (!sample.equals(previousSample)) {
                    retryPending = true;
                    continue;
                }
                String name = cursor.getString(nameCol);
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : null;
                if (name == null || name.trim().isEmpty()) name = "MC210_" + id + ".mp4";
                if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".mp4")) continue;
                if (mime == null || !mime.equalsIgnoreCase("video/mp4")) mime = "video/mp4";
                if (copyVideo(context, resolver, source, name, mime, size)) {
                    imported.add(sourceKey);
                    STABILITY_SAMPLES.remove(sourceKey);
                    copied++;
                } else {
                    retryPending = true;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Falha ao consultar exportações MERCUSYS.", e);
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_IMPORTED, imported).apply();
        if (retryPending) MAIN_HANDLER.postDelayed(() -> scanNow(context), 4000L);
        if (copied > 0) Log.i(TAG, "Importações concluídas: " + copied);
    }

    private static boolean copyVideo(Context context, ContentResolver resolver, Uri source,
                                     String displayName, String mime, long expectedSize) {
        Uri destination = null;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, "MC210_" + displayName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, DEST_RELATIVE_PATH);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                destination = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
            } else {
                File folder = new File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "MC210 Alert");
                if (!folder.exists() && !folder.mkdirs()) return false;
                File output = new File(folder, "MC210_" + displayName);
                destination = Uri.fromFile(output);
            }
            if (destination == null) return false;
            try (InputStream input = resolver.openInputStream(source);
                 OutputStream output = Build.VERSION.SDK_INT >= 29
                    ? resolver.openOutputStream(destination, "w")
                    : new java.io.FileOutputStream(new File(destination.getPath()))) {
                if (input == null || output == null) throw new IllegalStateException("Stream indisponível.");
                byte[] buffer = new byte[64 * 1024];
                int read;
                long copied = 0L;
                while ((read = input.read(buffer)) != -1) { output.write(buffer, 0, read); copied += read; }
                output.flush();
                if (copied != expectedSize) throw new IllegalStateException("Tamanho copiado diferente do tamanho publicado.");
            }
            try (InputStream verify = Build.VERSION.SDK_INT >= 29
                    ? resolver.openInputStream(destination)
                    : new java.io.FileInputStream(new File(destination.getPath()))) {
                if (!MercusysMp4Validator.isPlausibleMp4(verify))
                    throw new IllegalStateException("O ficheiro exportado não passou a validação MP4.");
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues ready = new ContentValues();
                ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
                resolver.update(destination, ready, null, null);
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Falha ao copiar uma gravação exportada.", e);
            if (destination != null && Build.VERSION.SDK_INT >= 29) {
                try { resolver.delete(destination, null, null); } catch (RuntimeException ignored) {}
            }
            return false;
        }
    }
}
