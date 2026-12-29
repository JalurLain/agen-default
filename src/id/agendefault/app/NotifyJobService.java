package id.agendefault.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Notifikasi proaktif 6.0: JobScheduler berkala (min 15 menit, batas Android)
 * polling GET {backend}/notifications?since=... lalu tampilkan notifikasi.
 * Tanpa FCM/server push pihak ketiga; backend heartbeat membuat itemnya.
 */
public class NotifyJobService extends JobService {
    private static final int JOB_ID = 6001;
    private static final String CHANNEL = "agen-default-notif";

    public static void schedule(Context ctx) {
        try {
            JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            JobInfo info = new JobInfo.Builder(JOB_ID,
                    new ComponentName(ctx, NotifyJobService.class))
                    .setPeriodic(15 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build();
            js.schedule(info);
        } catch (Exception ignored) { }
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(() -> {
            try { poll(); } catch (Exception ignored) { }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }

    private void poll() throws Exception {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String base = prefs.getString("backendUrl", "").trim();
        String token = prefs.getString("backendToken", "").trim();
        if (base.length() == 0 || token.length() == 0) return;
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String since = prefs.getString("notifSince", "");
        String url = base + "/notifications"
                + (since.length() > 0 ? "?since=" + URLEncoder.encode(since, "UTF-8") : "");
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Authorization", "Bearer " + token);
        conn.setRequestProperty("Accept", "application/json");
        if (conn.getResponseCode() != 200) { conn.disconnect(); return; }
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
            if (since.length() == 0) continue; // pertama kali: tandai saja, jangan banjir
            show(n.optString("title", "Agen Default"), n.optString("body", ""), 7000 + i);
        }
        if (latest.length() > 0) prefs.edit().putString("notifSince", latest).apply();
    }

    private void show(String title, String text, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                    "Notifikasi Agen Default", NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true);
        nm.notify(id, b.build());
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
