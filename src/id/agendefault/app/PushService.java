package id.agendefault.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Push 12.0 tanpa FCM: foreground service long-poll
 * GET {backend}/notifications/stream?since=..&wait=25000.
 * Server menahan request sampai ada notifikasi baru, jadi terasa instan.
 * Jujur: butuh notifikasi persisten kecil + baterai; bila Android/realme
 * membunuh service, JobScheduler 15 menit tetap jadi cadangan.
 */
public class PushService extends Service {
    private static final String CHANNEL = "agen-default-push";
    private static final String ALERT = "agen-default-notif";
    private volatile boolean running = false;
    private Thread worker;

    public static void start(Context ctx) {
        try {
            Intent i = new Intent(ctx, PushService.class);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Exception ignored) { }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(6002, foregroundNotification());
        if (!running) {
            running = true;
            worker = new Thread(this::loop);
            worker.setDaemon(true);
            worker.start();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        if (worker != null) worker.interrupt();
        super.onDestroy();
    }

    private void loop() {
        while (running) {
            try { pollOnce(); }
            catch (Exception e) {
                try { Thread.sleep(15000); } catch (InterruptedException ie) { return; }
            }
        }
    }

    private void pollOnce() throws Exception {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String base = prefs.getString("backendUrl", "").trim();
        String token = prefs.getString("backendToken", "").trim();
        if (base.length() == 0 || token.length() == 0) { Thread.sleep(30000); return; }
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String since = prefs.getString("notifSince", "");
        String url = base + "/notifications/stream?wait=25000"
                + (since.length() > 0 ? "&since=" + URLEncoder.encode(since, "UTF-8") : "");
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(40000);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        if (conn.getResponseCode() != 200) { conn.disconnect(); Thread.sleep(15000); return; }
        String body = readAll(conn.getInputStream());
        conn.disconnect();
        JSONArray items = new JSONObject(body).optJSONArray("items");
        if (items == null) return;
        String latest = since;
        for (int i = 0; i < items.length(); i++) {
            JSONObject n = items.optJSONObject(i);
            if (n == null) continue;
            String created = n.optString("createdAt", "");
            if (created.compareTo(latest) > 0) latest = created;
            if (since.length() == 0) continue;
            show(n.optString("title", "Agen Default"), n.optString("body", ""),
                    8000 + (int) (created.hashCode() & 0x3ff));
        }
        if (latest.length() > 0) prefs.edit().putString("notifSince", latest).apply();
    }

    private Notification foregroundNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                    "Push Agen Default", NotificationManager.IMPORTANCE_LOW));
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Agen Default siaga")
                .setContentText("Menunggu notifikasi dari backend…")
                .setOngoing(true).build();
    }

    private void show(String title, String text, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(ALERT,
                    "Notifikasi Agen Default", NotificationManager.IMPORTANCE_DEFAULT));
        }
        PendingIntent pi = PendingIntent.getActivity(this, id,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, ALERT) : new Notification.Builder(this);
        nm.notify(id, b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi).setAutoCancel(true).build());
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
