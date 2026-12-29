package id.agendefault.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.util.Base64;

import java.io.File;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;

/**
 * 23.0: provider file native murni (pengganti FileProvider AndroidX yang
 * tidak ada di build tanpa dependensi ini) untuk membuka media unduhan dan
 * memasang APK update OTA. Hanya melayani file di cache/files/external-files
 * aplikasi dan folder Downloads publik; path di luar itu ditolak.
 * Authority: id.agendefault.app.fileprovider (deklarasi di AndroidManifest,
 * daftar path juga di res/xml/file_paths.xml).
 */
public class FileShareProvider extends ContentProvider {

    public static Uri uriFor(Context ctx, File file) {
        String encoded = Base64.encodeToString(
                file.getAbsolutePath().getBytes(StandardCharsets.UTF_8),
                Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        return new Uri.Builder()
                .scheme("content")
                .authority(ctx.getPackageName() + ".fileprovider")
                .appendPath(encoded)
                .build();
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        try {
            String segment = uri.getLastPathSegment();
            if (segment == null) throw new FileNotFoundException("uri kosong");
            String path = new String(Base64.decode(segment,
                    Base64.URL_SAFE | Base64.NO_WRAP), StandardCharsets.UTF_8);
            File file = new File(path).getCanonicalFile();
            Context ctx = getContext();
            if (ctx == null) throw new FileNotFoundException("context kosong");
            File[] roots = new File[]{
                    ctx.getCacheDir(),
                    ctx.getFilesDir(),
                    ctx.getExternalFilesDir(null),
                    Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_DOWNLOADS)};
            for (File root : roots) {
                if (root == null) continue;
                String rootPath = root.getCanonicalPath();
                if (file.getPath().equals(rootPath)
                        || file.getPath().startsWith(rootPath + File.separator))
                    return file;
            }
            throw new FileNotFoundException("path di luar area berbagi");
        } catch (FileNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new FileNotFoundException(String.valueOf(e.getMessage()));
        }
    }

    @Override
    public boolean onCreate() { return true; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        File file = resolve(uri);
        if (!file.isFile()) throw new FileNotFoundException("file tidak ada");
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        try {
            String name = resolve(uri).getName().toLowerCase();
            if (name.endsWith(".apk")) return "application/vnd.android.package-archive";
            if (name.endsWith(".mp4")) return "video/mp4";
            if (name.endsWith(".gif")) return "image/gif";
            if (name.endsWith(".png")) return "image/png";
            if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
            if (name.endsWith(".m4a")) return "audio/mp4";
            return "application/octet-stream";
        } catch (Exception e) {
            return "application/octet-stream";
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        MatrixCursor cursor = new MatrixCursor(
                new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        try {
            File file = resolve(uri);
            cursor.addRow(new Object[]{file.getName(), file.length()});
        } catch (Exception ignored) { }
        return cursor;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) { return 0; }
}
