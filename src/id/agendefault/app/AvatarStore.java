package id.agendefault.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Avatar agen kustom dari galeri: disimpan lokal (avatar_custom.jpg di
 * filesDir, maks 512px JPEG) agar tampil offline di pesan, drawer, panel,
 * dan Pengaturan. Tanpa file kustom, jatuh ke R.drawable.avatar_agen.
 */
public final class AvatarStore {

    private AvatarStore() { }

    public static File file(Context ctx) {
        return new File(ctx.getFilesDir(), "avatar_custom.jpg");
    }

    public static boolean hasCustom(Context ctx) {
        File f = file(ctx);
        return f.isFile() && f.length() > 0;
    }

    public static long stamp(Context ctx) {
        File f = file(ctx);
        return f.isFile() ? f.lastModified() + f.length() : 0L;
    }

    /** Bitmap avatar kustom (lingkaran) atau null bila belum ada/rusak. */
    public static Bitmap load(Context ctx) {
        try {
            File f = file(ctx);
            if (!f.isFile()) return null;
            Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
            return bmp == null ? null : circleCrop(bmp);
        } catch (Exception e) {
            return null;
        }
    }

    /** Pasang avatar ke ImageView: kustom bila ada, selain itu bawaan. */
    public static void apply(Context ctx, ImageView iv) {
        Bitmap bmp = load(ctx);
        if (bmp != null) {
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            iv.setImageResource(R.drawable.avatar_agen);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        }
    }

    /** Simpan dari Uri galeri; lempar Exception dengan pesan jujur bila gagal. */
    public static void saveFromUri(Context ctx, Uri uri) throws Exception {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("file galeri tidak bisa dibuka");
        try {
            Bitmap bmp = BitmapFactory.decodeStream(in);
            if (bmp == null) throw new Exception("bukan gambar yang terbaca");
            saveBitmap(ctx, bmp);
        } finally {
            in.close();
        }
    }

    /** Simpan bitmap (diperkecil maks 512px, JPEG 88) sebagai avatar lokal. */
    public static void saveBitmap(Context ctx, Bitmap bmp) throws Exception {
        int max = 512;
        Bitmap out = bmp;
        if (bmp.getWidth() > max || bmp.getHeight() > max) {
            float scale = Math.min((float) max / bmp.getWidth(),
                    (float) max / bmp.getHeight());
            out = Bitmap.createScaledBitmap(bmp,
                    Math.max(1, Math.round(bmp.getWidth() * scale)),
                    Math.max(1, Math.round(bmp.getHeight() * scale)), true);
        }
        FileOutputStream fos = new FileOutputStream(file(ctx));
        try {
            if (!out.compress(Bitmap.CompressFormat.JPEG, 88, fos))
                throw new Exception("gagal menulis avatar");
        } finally {
            fos.close();
        }
    }

    /** Simpan byte gambar mentah (mis. hasil unduh /avatar backend). */
    public static void saveBytes(Context ctx, byte[] bytes) throws Exception {
        Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        if (bmp == null) throw new Exception("byte avatar bukan gambar terbaca");
        saveBitmap(ctx, bmp);
    }

    public static byte[] readBytes(Context ctx) throws Exception {
        File f = file(ctx);
        FileInputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) baos.write(buf, 0, n);
            return baos.toByteArray();
        } finally {
            in.close();
        }
    }

    public static boolean reset(Context ctx) {
        File f = file(ctx);
        return !f.exists() || f.delete();
    }

    static Bitmap circleCrop(Bitmap src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        int x = (src.getWidth() - size) / 2;
        int y = (src.getHeight() - size) / 2;
        Bitmap square = Bitmap.createBitmap(src, x, y, size, size);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.drawOval(new RectF(0, 0, size, size), paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(square, new Rect(0, 0, size, size),
                new RectF(0, 0, size, size), paint);
        return out;
    }
}
