package id.agendefault.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Collections;
import java.util.Locale;

/**
 * Panel agen 5.0: Jadwal/Reminder, Goals/Tracking, File Manager,
 * Feed/Ide, Izin Granular per tool, dan Avatar.
 *
 * Semua data jalan offline: item panel di SharedPreferences (JSON),
 * file di workspace aplikasi, izin di SharedPreferences perm_<tool>,
 * avatar di filesDir (AvatarStore). Bila backend URL + token terisi di
 * Pengaturan, tombol/auto sinkron memakai REST backend 5.0
 * (/api/schedules, /api/goals, /api/files, /api/feed, /api/ideas,
 * /api/permissions, /avatar); kegagalan ditampilkan apa adanya,
 * tidak pernah diklaim tersinkron.
 */
public class PanelActivity extends Activity {

    private static final int REQ_AVATAR = 71;
    private static final String[] TABS = {
            "Tugas", "Ruang", "Jaringan", "Konektor", "Jadwal", "Sasaran", "Galeri", "Kabar", "Ide", "Izin", "Avatar", "Aset", "Orang", "Lacak", "Katalog"};

    private SharedPreferences prefs;
    private boolean dark = true;
    private int cBg, cSurface, cRaised, cText, cMuted, cAccent;
    private Typeface fontRegular = Typeface.DEFAULT;
    private Typeface fontSemi = Typeface.DEFAULT_BOLD;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private LinearLayout content;
    private LinearLayout tabRow;
    private TextView syncStatus;
    private ImageView headerAvatar;
    private int tab = 0;
    private String fileRel = ""; // folder aktif file manager, relatif workspace
    private volatile boolean syncing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                fontRegular = getResources().getFont(R.font.inter_regular);
                fontSemi = getResources().getFont(R.font.inter_semibold);
            } catch (Exception ignored) { }
        }
        String theme = prefs.getString("theme", "Gelap");
        if ("Ikut sistem".equals(theme)) {
            int mode = getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            dark = mode != android.content.res.Configuration.UI_MODE_NIGHT_NO;
        } else {
            dark = !"Terang".equals(theme);
        }
        cBg = dark ? Theme.BG_DARK : Theme.BG_LIGHT;
        cSurface = dark ? Theme.SURFACE_DARK : Theme.SURFACE_LIGHT;
        cRaised = dark ? Theme.RAISED_DARK : Theme.RAISED_LIGHT;
        cText = dark ? Theme.TEXT_DARK : Theme.TEXT_LIGHT;
        cMuted = dark ? Theme.MUTED_DARK : Theme.MUTED_LIGHT;
        cAccent = MainActivity.ACCENT_COLORS[0];
        String accentName = prefs.getString("accent", "Tanah liat");
        for (int i = 0; i < MainActivity.ACCENTS.length; i++)
            if (MainActivity.ACCENTS[i].equals(accentName))
                cAccent = MainActivity.ACCENT_COLORS[i];
        getWindow().setStatusBarColor(cBg);
        getWindow().setNavigationBarColor(cBg);
        setContentView(buildUi());
        showTab(Math.max(0, Math.min(TABS.length - 1, getIntent().getIntExtra("tab", 0))));
        if (backendReady()) {
            syncStatus.setText("Backend terisi — sinkron otomatis…");
            syncAll();
        } else {
            syncStatus.setText("Mode lokal offline. Isi URL backend + token di "
                    + "Pengaturan untuk sinkron REST 5.0.");
        }
    }

    // ---------- Kerangka UI ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int dialogTheme() {
        return dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String value, float size, int color, boolean semi) {
        TextView t = new TextView(this);
        // 18.0: markdown dirender, **bold** tidak tampil mentah di panel.
        t.setText(Markdown.render(value));
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(semi ? fontSemi : fontRegular);
        t.setLineSpacing(0, 1.18f);
        return t;
    }

    private Button btn(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTypeface(fontSemi);
        b.setTextColor(primary ? Color.WHITE : cText);
        b.setBackground(rounded(primary ? cAccent : cRaised, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        lp.setMargins(0, dp(4), dp(8), dp(4));
        b.setLayoutParams(lp);
        b.setPadding(dp(16), 0, dp(16), 0);
        return b;
    }

    private EditText field(String hint, boolean multi) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(cMuted);
        e.setTextColor(cText);
        e.setTextSize(14);
        e.setTypeface(fontRegular);
        e.setBackground(rounded(cSurface, 16));
        e.setPadding(dp(16), dp(12), dp(16), dp(12));
        e.setSingleLine(!multi);
        if (multi) e.setMinLines(2);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        e.setLayoutParams(lp);
        return e;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(cSurface, 20));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg);

        LinearLayout header = row();
        header.setPadding(dp(10), dp(14), dp(14), dp(6));
        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_back);
        back.setColorFilter(cText);
        back.setContentDescription("Kembali");
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setPadding(dp(9), dp(9), dp(9), dp(9));
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> finish());
        header.addView(back);
        headerAvatar = new ImageView(this);
        headerAvatar.setContentDescription("Avatar agen");
        headerAvatar.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        AvatarStore.apply(this, headerAvatar);
        header.addView(headerAvatar);
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(10), 0, 0, 0);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleBox.addView(text("Panel Agen", 22, cText, true));
        titleBox.addView(text("Ruang kerja agenmu", 13, cMuted, false));
        header.addView(titleBox);
        Button syncBtn = btn("Sinkron", true);
        syncBtn.setOnClickListener(v -> syncAll());
        header.addView(syncBtn);
        root.addView(header);

        syncStatus = text("", 12, cMuted, false);
        syncStatus.setBackground(rounded(cSurface, 14));
        syncStatus.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ssLp.setMargins(dp(14), dp(4), dp(14), dp(8));
        syncStatus.setLayoutParams(ssLp);
        root.addView(syncStatus);

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabRow = row();
        tabRow.setPadding(dp(14), dp(4), dp(14), dp(8));
        tabScroll.addView(tabRow);
        root.addView(tabScroll);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(6), dp(16), dp(28));
        scroll.addView(content);
        root.addView(scroll);
        return root;
    }

    private void showTab(int index) {
        tab = index;
        tabRow.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int at = i;
            Button b = btn(TABS[i], i == tab);
            b.setOnClickListener(v -> showTab(at));
            tabRow.addView(b);
        }
        content.removeAllViews();
        switch (tab) {
            case 0:
                taskSection();
                break;
            case 1:
                spaceSection();
                break;
            case 2:
                peerSection();
                break;
            case 3:
                connectorSection();
                break;
            case 4:
                itemSection("panel_schedules", "Jadwal / Reminder",
                        "Judul jadwal…", "Waktu / detail (mis. besok 09:00 WIB)…", true);
                heartbeatSection();
                break;
            case 5:
                itemSection("panel_goals", "Goals / Tracking",
                        "Judul goal…", "Target / progres…", true);
                break;
            case 6:
                fileSection();
                break;
            case 7: feedIdeaSection(false); break;
            case 8: feedIdeaSection(true); break;
            case 9:
                permissionSection();
                break;
            case 10:
                avatarSection();
                break;
            case 11:
                assetSection();
                break;
            case 12:
                peopleSection();
                break;
            case 13:
                trackingSection();
                break;
            case 14:
                catalogSection();
                break;
            default:
                assetSection();
                break;
        }
    }


    // ---------- 17.0: aset lokal lengkap bawaan APK ----------
    private void assetSection() {
        content.addView(text("Aset Lokal Bawaan", 16, cText, true));
        content.addView(text("Avatar, font, ikon, skill, template, dokumen offline, contoh Ruang/Kabar/Ide — semua di dalam APK, jalan tanpa internet.", 12, cMuted, false));
        final java.util.ArrayList<String> paths = new java.util.ArrayList<>();
        collectAssets("", paths);
        content.addView(text(paths.size() + " file aset", 13, cMuted, true));
        for (final String path : paths) {
            LinearLayout c = card();
            c.addView(text(path, 13, cText, false));
            c.setOnClickListener(v -> previewAsset(path));
            content.addView(c);
        }
    }
    private void collectAssets(String dir, java.util.ArrayList<String> out) {
        try {
            String[] names = getAssets().list(dir);
            if (names == null) return;
            java.util.Arrays.sort(names);
            for (String n : names) {
                String p = dir.length() == 0 ? n : dir + "/" + n;
                String[] kids = getAssets().list(p);
                if (kids != null && kids.length > 0) collectAssets(p, out);
                else out.add(p);
            }
        } catch (Exception ignored) { }
    }
    private void previewAsset(String path) {
        try {
            String low = path.toLowerCase();
            if (low.endsWith(".png") || low.endsWith(".webp") || low.endsWith(".jpg")) {
                android.widget.ImageView iv = new android.widget.ImageView(this);
                iv.setImageBitmap(android.graphics.BitmapFactory.decodeStream(getAssets().open(path)));
                iv.setAdjustViewBounds(true);
                new android.app.AlertDialog.Builder(this).setTitle(path).setView(iv)
                        .setPositiveButton("Tutup", null).show();
                return;
            }
            java.io.InputStream in = getAssets().open(path);
            byte[] buf = new byte[Math.min(60000, Math.max(1, in.available()))];
            int read = in.read(buf); in.close();
            String body = read > 0 ? new String(buf, 0, read, "UTF-8") : "(kosong/biner)";
            TextView tv = text(body, 12, cText, false);
            ScrollView sv = new ScrollView(this); sv.addView(tv);
            new android.app.AlertDialog.Builder(this).setTitle(path).setView(sv)
                    .setPositiveButton("Tutup", null).show();
        } catch (Exception e) { toast("Gagal buka aset: " + e.getMessage()); }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ---------- Data item lokal (SharedPreferences JSON) ----------

    private JSONArray loadItems(String key) {
        try {
            return new JSONArray(prefs.getString(key, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveItems(String key, JSONArray arr) {
        prefs.edit().putString(key, arr.toString()).apply();
    }

    private void itemSection(final String key, String title,
                             String hintTitle, String hintDetail,
                             final boolean toggleable) {
        content.addView(text(title, 16, cText, true));
        final EditText titleF = field(hintTitle, false);
        final EditText detailF = field(hintDetail, true);
        content.addView(titleF);
        content.addView(detailF);
        Button add = btn("+ Tambah", true);
        add.setOnClickListener(v -> {
            String t = titleF.getText().toString().trim();
            if (t.length() == 0) { toast("Judul kosong"); return; }
            try {
                JSONArray arr = loadItems(key);
                JSONObject o = new JSONObject();
                o.put("id", "loc-" + System.nanoTime());
                o.put("title", t);
                o.put("detail", detailF.getText().toString().trim());
                o.put("done", false);
                o.put("ts", System.currentTimeMillis());
                arr.put(o);
                saveItems(key, arr);
                showTab(tab);
            } catch (Exception e) {
                toast("Gagal simpan: " + e.getMessage());
            }
        });
        content.addView(add);

        JSONArray arr = loadItems(key);
        if (arr.length() == 0) {
            TextView empty = text("Belum ada. Tambah di atas — tersimpan lokal, jalan offline.",
                    13, cMuted, false);
            empty.setPadding(0, dp(8), 0, dp(12));
            content.addView(empty);
            return;
        }
        for (int i = arr.length() - 1; i >= 0; i--) {
            final int at = i;
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            boolean done = o.optBoolean("done", false);
            LinearLayout c = card();
            TextView t = text((done ? "✓ " : "") + o.optString("title", "(tanpa judul)"),
                    15, done ? cMuted : cText, true);
            c.addView(t);
            String detail = o.optString("detail", "");
            if (detail.length() > 0) c.addView(text(detail, 13, cMuted, false));
            LinearLayout actions = row();
            if (toggleable) {
                Button toggle = btn(done ? "Buka lagi" : "Selesai", false);
                toggle.setOnClickListener(v -> {
                    try {
                        JSONArray a = loadItems(key);
                        JSONObject item = a.optJSONObject(at);
                        if (item != null) {
                            item.put("done", !item.optBoolean("done", false));
                            saveItems(key, a);
                        }
                    } catch (Exception ignored) { }
                    showTab(tab);
                });
                actions.addView(toggle);
            }
            Button del = btn("Hapus", false);
            del.setOnClickListener(v -> {
                JSONArray a = loadItems(key);
                JSONArray kept = new JSONArray();
                for (int j = 0; j < a.length(); j++)
                    if (j != at) kept.put(a.opt(j));
                saveItems(key, kept);
                showTab(tab);
            });
            actions.addView(del);
            c.addView(actions);
            content.addView(c);
        }
    }


    // ---------- 16.0: Kabar/Ide kartu backend + generate + jalankan ----------
    private void feedIdeaSection(final boolean ideas) {
        content.addView(text(ideas ? "Ide" : "Kabar", 16, cText, true));
        content.addView(text(ideas ? "Ide dibuat otomatis dari sasaranmu. Ketuk Jalankan untuk delegasi ke agen latar belakang."
                : "Kabar dibuat otomatis berkala dari sasaran, memori, dan tugasmu.", 12, cMuted, false));
        Button gen = btn("Generate sekarang", true);
        gen.setOnClickListener(v -> {
            if (!backendReady()) { toast("Butuh backend"); return; }
            new Thread(() -> { try { Resp r=request("POST","/api/feed/generate",new JSONObject());
                ui.post(()->{ toast(r.code<300?"Kabar/Ide dibuat":"Gagal HTTP "+r.code); showTab(tab); });
            } catch(Exception e){ ui.post(()->toast("Gagal: "+e.getMessage())); } }).start();
        });
        content.addView(gen);
        if (!ideas) feedPromptCard();
        final LinearLayout listBox=new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        if (!backendReady()) { listBox.addView(text("Backend belum terisi.",12,cMuted,false)); return; }
        new Thread(() -> { try {
            Resp r=request("GET", ideas?"/api/ideas":"/api/feed", null);
            JSONArray items=extractArray(r.body);
            ui.post(() -> {
                if (items.length()==0) listBox.addView(text("Belum ada. Ketuk Generate sekarang.",13,cMuted,false));
                for (int i=0;i<items.length();i++) { JSONObject o=items.optJSONObject(i); if(o==null)continue;
                    LinearLayout c=card();
                    c.addView(text(o.optString("title","(tanpa judul)"),15,cText,true));
                    String body=o.optString("body",o.optString("detail",""));
                    if(body.length()>0) c.addView(text(body,13,cMuted,false));
                    if(ideas) { c.addView(text("Status: "+o.optString("status","new"),12,cMuted,false));
                        Button run=btn("▶ Jalankan ide",true); final String id=o.optString("id");
                        run.setOnClickListener(v->new Thread(()->{ try{ Resp rr=request("POST","/api/ideas/"+id+"/run",new JSONObject());
                            ui.post(()->{toast(rr.code<300?"Ide jalan sebagai tugas latar":"Gagal HTTP "+rr.code); showTab(tab);});
                        }catch(Exception e){ui.post(()->toast("Gagal: "+e.getMessage()));}}).start());
                        c.addView(run); }
                    listBox.addView(c);
                }
            });
        } catch(Exception e){ ui.post(()->listBox.addView(text("Gagal muat: "+e.getMessage(),13,cMuted,false))); } }).start();
    }


    // ---------- 23.0: Orang + Grup / Lacak / Katalog / prompt Kabar / heartbeat ----------

    private String strField(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "");
            if (v.length() > 0) return v;
        }
        return "";
    }

    /** Kartu sederhana dari item backend apa pun (judul + detail + status). */
    private LinearLayout simpleCard(JSONObject o) {
        LinearLayout c = card();
        String title = strField(o, "name", "title", "label", "text");
        c.addView(text(title.length() > 0 ? title : "(tanpa nama)", 15, cText, true));
        String detail = strField(o, "detail", "description", "note", "body", "url", "email");
        if (detail.length() > 0) c.addView(text(detail, 13, cMuted, false));
        String status = strField(o, "status", "state");
        if (status.length() > 0 || o.optBoolean("done", false))
            c.addView(text("Status: " + (o.optBoolean("done", false) ? "selesai" : status),
                    12, cMuted, false));
        JSONArray members = o.optJSONArray("members");
        if (members != null && members.length() > 0) {
            StringBuilder sb = new StringBuilder("Anggota: ");
            for (int i = 0; i < members.length(); i++) {
                if (i > 0) sb.append(", ");
                Object mem = members.opt(i);
                sb.append(mem instanceof JSONObject
                        ? strField((JSONObject) mem, "name", "title") : String.valueOf(mem));
            }
            c.addView(text(sb.toString(), 12, cMuted, false));
        }
        return c;
    }

    private void addDialog(final String title, final String path, final boolean group) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText nameF = field(group ? "Nama grup…" : "Nama orang…", false);
        final EditText detailF = field("Detail / catatan…", true);
        form.addView(nameF);
        form.addView(detailF);
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(title)
                .setView(form)
                .setPositiveButton("Tambah", (d, w) -> {
                    final String name = nameF.getText().toString().trim();
                    final String detail = detailF.getText().toString().trim();
                    if (name.length() == 0) { toast("Nama kosong"); return; }
                    if (!backendReady()) { toast("Butuh backend: isi URL + token di Pengaturan"); return; }
                    new Thread(() -> {
                        try {
                            JSONObject payload = new JSONObject();
                            payload.put("name", name);
                            payload.put("title", name);
                            payload.put("detail", detail);
                            payload.put("description", detail);
                            if (group) payload.put("members", new JSONArray());
                            Resp r = request("POST", path, payload);
                            final String msg = r.code >= 200 && r.code < 300
                                    ? "Ditambah: " + name
                                    : "GAGAL POST " + path + " HTTP " + r.code + ": " + r.body;
                            ui.post(() -> { toast(msg); showTab(tab); });
                        } catch (Exception e) {
                            ui.post(() -> toast("GAGAL tambah: " + e.getMessage()));
                        }
                    }).start();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void peopleSection() {
        content.addView(text("Orang & Grup", 16, cText, true));
        content.addView(text("Orang dan grup yang agen kenal, dari backend "
                + "(/api/people + /api/groups).", 12, cMuted, false));
        LinearLayout actions = row();
        Button addPerson = btn("+ Orang", true);
        addPerson.setOnClickListener(v -> addDialog("Tambah orang", "/api/people", false));
        Button addGroup = btn("+ Grup", false);
        addGroup.setOnClickListener(v -> addDialog("Tambah grup", "/api/groups", true));
        Button refresh = btn("Muat ulang", false);
        refresh.setOnClickListener(v -> showTab(tab));
        actions.addView(addPerson); actions.addView(addGroup); actions.addView(refresh);
        content.addView(actions);
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        if (!backendReady()) {
            listBox.addView(text("Backend belum terisi — isi URL + token di Pengaturan.", 12, cMuted, false));
            return;
        }
        listBox.addView(text("Memuat…", 13, cMuted, false));
        new Thread(() -> {
            try {
                Resp rp = request("GET", "/api/people", null);
                Resp rg = request("GET", "/api/groups", null);
                final JSONArray people = rp.code < 300 ? extractArray(rp.body) : new JSONArray();
                final JSONArray groups = rg.code < 300 ? extractArray(rg.body) : new JSONArray();
                final String err = (rp.code >= 300 ? "Orang: HTTP " + rp.code + "  " : "")
                        + (rg.code >= 300 ? "Grup: HTTP " + rg.code : "");
                ui.post(() -> {
                    if (tab != 12) return;
                    listBox.removeAllViews();
                    if (err.length() > 0) listBox.addView(text(err, 12, cMuted, false));
                    listBox.addView(text("Orang (" + people.length() + ")", 14, cText, true));
                    if (people.length() == 0)
                        listBox.addView(text("Belum ada orang. Ketuk + Orang.", 13, cMuted, false));
                    for (int i = 0; i < people.length(); i++) {
                        JSONObject o = people.optJSONObject(i);
                        if (o != null) listBox.addView(simpleCard(o));
                    }
                    TextView gh = text("Grup (" + groups.length() + ")", 14, cText, true);
                    gh.setPadding(0, dp(14), 0, 0);
                    listBox.addView(gh);
                    if (groups.length() == 0)
                        listBox.addView(text("Belum ada grup. Ketuk + Grup.", 13, cMuted, false));
                    for (int i = 0; i < groups.length(); i++) {
                        JSONObject o = groups.optJSONObject(i);
                        if (o != null) listBox.addView(simpleCard(o));
                    }
                });
            } catch (Exception e) {
                ui.post(() -> {
                    listBox.removeAllViews();
                    listBox.addView(text("Gagal muat orang/grup: " + e.getMessage(), 13, cMuted, false));
                });
            }
        }).start();
    }

    private void trackingSection() {
        content.addView(text("Lacak", 16, cText, true));
        content.addView(text("Rencana, kiriman, pengingat, dan proyek yang dilacak "
                + "agen (/api/tracking).", 12, cMuted, false));
        final EditText titleF = field("Judul yang dilacak…", false);
        final EditText detailF = field("Detail / tenggat / status…", true);
        content.addView(titleF);
        content.addView(detailF);
        LinearLayout actions = row();
        Button add = btn("+ Tambah lacak", true);
        add.setOnClickListener(v -> {
            final String title = titleF.getText().toString().trim();
            final String detail = detailF.getText().toString().trim();
            if (title.length() == 0) { toast("Judul kosong"); return; }
            if (!backendReady()) { toast("Butuh backend: isi URL + token di Pengaturan"); return; }
            new Thread(() -> {
                try {
                    JSONObject payload = new JSONObject();
                    payload.put("title", title);
                    payload.put("name", title);
                    payload.put("detail", detail);
                    payload.put("description", detail);
                    payload.put("status", "open");
                    payload.put("done", false);
                    Resp r = request("POST", "/api/tracking", payload);
                    final String msg = r.code >= 200 && r.code < 300
                            ? "Dilacak: " + title
                            : "GAGAL POST /api/tracking HTTP " + r.code + ": " + r.body;
                    ui.post(() -> { toast(msg); showTab(tab); });
                } catch (Exception e) {
                    ui.post(() -> toast("GAGAL tambah lacak: " + e.getMessage()));
                }
            }).start();
        });
        Button refresh = btn("Muat ulang", false);
        refresh.setOnClickListener(v -> showTab(tab));
        actions.addView(add); actions.addView(refresh);
        content.addView(actions);
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        if (!backendReady()) {
            listBox.addView(text("Backend belum terisi — isi URL + token di Pengaturan.", 12, cMuted, false));
            return;
        }
        listBox.addView(text("Memuat…", 13, cMuted, false));
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/tracking", null);
                final JSONArray items = r.code < 300 ? extractArray(r.body) : new JSONArray();
                final int code = r.code;
                ui.post(() -> {
                    if (tab != 13) return;
                    listBox.removeAllViews();
                    if (code >= 300) {
                        listBox.addView(text("GAGAL GET /api/tracking HTTP " + code, 13, cMuted, false));
                        return;
                    }
                    if (items.length() == 0)
                        listBox.addView(text("Belum ada yang dilacak. Tambah di atas.", 13, cMuted, false));
                    for (int i = 0; i < items.length(); i++) {
                        final JSONObject o = items.optJSONObject(i);
                        if (o == null) continue;
                        LinearLayout c = simpleCard(o);
                        boolean done = o.optBoolean("done", false)
                                || "done".equalsIgnoreCase(o.optString("status", ""))
                                || "completed".equalsIgnoreCase(o.optString("status", ""));
                        if (!done) {
                            Button finish = btn("✓ Selesai", true);
                            finish.setOnClickListener(v -> new Thread(() -> {
                                try {
                                    JSONObject payload = new JSONObject(o.toString());
                                    payload.put("status", "done");
                                    payload.put("done", true);
                                    Resp rr = request("POST", "/api/tracking", payload);
                                    final String msg = rr.code >= 200 && rr.code < 300
                                            ? "Ditandai selesai"
                                            : "GAGAL tandai selesai HTTP " + rr.code + ": " + rr.body;
                                    ui.post(() -> { toast(msg); showTab(tab); });
                                } catch (Exception e) {
                                    ui.post(() -> toast("GAGAL tandai selesai: " + e.getMessage()));
                                }
                            }).start());
                            c.addView(finish);
                        }
                        listBox.addView(c);
                    }
                });
            } catch (Exception e) {
                ui.post(() -> {
                    listBox.removeAllViews();
                    listBox.addView(text("Gagal muat lacak: " + e.getMessage(), 13, cMuted, false));
                });
            }
        }).start();
    }

    private void catalogSection() {
        content.addView(text("Katalog Konektor", 16, cText, true));
        content.addView(text("Preset konektor dari backend (/api/connectors/catalog). "
                + "Ketuk preset untuk mengisi form tab Konektor.", 12, cMuted, false));
        Button refresh = btn("Muat ulang katalog", false);
        refresh.setOnClickListener(v -> showTab(tab));
        content.addView(refresh);
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        if (!backendReady()) {
            listBox.addView(text("Backend belum terisi — isi URL + token di Pengaturan.", 12, cMuted, false));
            return;
        }
        listBox.addView(text("Memuat…", 13, cMuted, false));
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/connectors/catalog", null);
                final JSONArray items = r.code < 300 ? extractArray(r.body) : new JSONArray();
                final int code = r.code;
                ui.post(() -> {
                    if (tab != 14) return;
                    listBox.removeAllViews();
                    if (code >= 300) {
                        listBox.addView(text("GAGAL GET /api/connectors/catalog HTTP " + code,
                                13, cMuted, false));
                        return;
                    }
                    if (items.length() == 0)
                        listBox.addView(text("Katalog kosong dari backend.", 13, cMuted, false));
                    for (int i = 0; i < items.length(); i++) {
                        final JSONObject o = items.optJSONObject(i);
                        if (o == null) continue;
                        LinearLayout c = card();
                        final String name = strField(o, "name", "title", "label", "id");
                        final String type = strField(o, "type", "kind", "id");
                        final String url = strField(o, "url", "baseUrl", "endpoint");
                        c.addView(text((name.length() > 0 ? name : "(preset)")
                                + (type.length() > 0 ? "  [" + type + "]" : ""), 15, cText, true));
                        String desc = strField(o, "description", "detail", "note");
                        if (desc.length() > 0) c.addView(text(desc, 13, cMuted, false));
                        if (url.length() > 0) c.addView(text(url, 12, cMuted, false));
                        Button use = btn("Pakai preset ini", true);
                        use.setOnClickListener(v -> {
                            try {
                                JSONObject pre = new JSONObject();
                                pre.put("type", type);
                                pre.put("name", name);
                                pre.put("url", url);
                                prefs.edit().putString("connectorPrefill", pre.toString()).apply();
                            } catch (Exception ignored) { }
                            showTab(3);
                        });
                        c.addView(use);
                        c.setOnClickListener(v -> use.performClick());
                        listBox.addView(c);
                    }
                });
            } catch (Exception e) {
                ui.post(() -> {
                    listBox.removeAllViews();
                    listBox.addView(text("Gagal muat katalog: " + e.getMessage(), 13, cMuted, false));
                });
            }
        }).start();
    }

    /** Prompt Kabar/Feed: GET/POST /api/feed/prompt, di tab Kabar. */
    private void feedPromptCard() {
        LinearLayout c = card();
        c.addView(text("Prompt Kabar", 15, cText, true));
        c.addView(text("Instruksi tetap untuk Kabar otomatis (/api/feed/prompt).",
                12, cMuted, false));
        final EditText promptF = field("Prompt Kabar… (mis. fokus bounty + mint gratis)",
                true);
        promptF.setMinLines(3);
        c.addView(promptF);
        LinearLayout actions = row();
        Button load = btn("Muat prompt", false);
        Button save = btn("Simpan prompt", true);
        load.setOnClickListener(v -> loadFeedPrompt(promptF));
        save.setOnClickListener(v -> {
            if (!backendReady()) { toast("Butuh backend"); return; }
            final String prompt = promptF.getText().toString();
            new Thread(() -> {
                try {
                    JSONObject payload = new JSONObject();
                    payload.put("prompt", prompt);
                    Resp r = request("POST", "/api/feed/prompt", payload);
                    final String msg = r.code >= 200 && r.code < 300
                            ? "Prompt Kabar tersimpan"
                            : "GAGAL POST /api/feed/prompt HTTP " + r.code + ": " + r.body;
                    ui.post(() -> toast(msg));
                } catch (Exception e) {
                    ui.post(() -> toast("GAGAL simpan prompt: " + e.getMessage()));
                }
            }).start();
        });
        actions.addView(load); actions.addView(save);
        c.addView(actions);
        content.addView(c);
        if (backendReady()) loadFeedPrompt(promptF);
    }

    private void loadFeedPrompt(final EditText promptF) {
        if (!backendReady()) { toast("Butuh backend"); return; }
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/feed/prompt", null);
                String prompt = "";
                if (r.code < 300) {
                    String body = r.body == null ? "" : r.body.trim();
                    if (body.startsWith("{")) {
                        JSONObject o = new JSONObject(body);
                        prompt = strField(o, "prompt", "text", "content", "value");
                    } else {
                        prompt = body;
                    }
                }
                final String shown = prompt;
                final int code = r.code;
                ui.post(() -> {
                    if (code >= 300) toast("GAGAL GET /api/feed/prompt HTTP " + code);
                    else promptF.setText(shown);
                });
            } catch (Exception e) {
                ui.post(() -> toast("Gagal muat prompt: " + e.getMessage()));
            }
        }).start();
    }

    /** Checklist heartbeat: GET/POST /api/heartbeat, di tab Jadwal. Satu baris = satu cek. */
    private void heartbeatSection() {
        TextView head = text("Heartbeat — cek berkala", 16, cText, true);
        head.setPadding(0, dp(20), 0, 0);
        content.addView(head);
        content.addView(text("Daftar cek berkala agen (/api/heartbeat). "
                + "Satu baris = satu cek.", 12, cMuted, false));
        final EditText listF = field("mis.\n- Cek bounty baru\n- Cek status entri",
                true);
        listF.setMinLines(4);
        content.addView(listF);
        LinearLayout actions = row();
        Button load = btn("Muat heartbeat", false);
        Button save = btn("Simpan heartbeat", true);
        load.setOnClickListener(v -> loadHeartbeat(listF));
        save.setOnClickListener(v -> {
            if (!backendReady()) { toast("Butuh backend"); return; }
            final String raw = listF.getText().toString();
            new Thread(() -> {
                try {
                    JSONArray items = new JSONArray();
                    StringBuilder joined = new StringBuilder();
                    for (String line : raw.split("\n", -1)) {
                        String t = line.trim().replaceFirst("^-\\s*(\\[[ xX]\\]\\s*)?", "");
                        if (t.length() == 0) continue;
                        items.put(t);
                        if (joined.length() > 0) joined.append("\n");
                        joined.append("- ").append(t);
                    }
                    JSONObject payload = new JSONObject();
                    payload.put("items", items);
                    payload.put("checklist", joined.toString());
                    payload.put("text", joined.toString());
                    Resp r = request("POST", "/api/heartbeat", payload);
                    final String msg = r.code >= 200 && r.code < 300
                            ? "Heartbeat tersimpan (" + items.length() + " cek)"
                            : "GAGAL POST /api/heartbeat HTTP " + r.code + ": " + r.body;
                    ui.post(() -> toast(msg));
                } catch (Exception e) {
                    ui.post(() -> toast("GAGAL simpan heartbeat: " + e.getMessage()));
                }
            }).start();
        });
        actions.addView(load); actions.addView(save);
        content.addView(actions);
        if (backendReady()) loadHeartbeat(listF);
    }

    private void loadHeartbeat(final EditText listF) {
        if (!backendReady()) { toast("Butuh backend"); return; }
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/heartbeat", null);
                String shown = "";
                if (r.code < 300) {
                    String body = r.body == null ? "" : r.body.trim();
                    JSONArray items = null;
                    try { items = extractArray(body); } catch (Exception ignored) { }
                    if (items != null && items.length() > 0) {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < items.length(); i++) {
                            Object item = items.opt(i);
                            String t = item instanceof JSONObject
                                    ? strField((JSONObject) item, "text", "title", "name", "label")
                                    : String.valueOf(item);
                            if (sb.length() > 0) sb.append("\n");
                            sb.append("- ").append(t);
                        }
                        shown = sb.toString();
                    } else if (body.startsWith("{")) {
                        JSONObject o = new JSONObject(body);
                        shown = strField(o, "checklist", "text", "content", "prompt");
                    } else {
                        shown = body;
                    }
                }
                final String text = shown;
                final int code = r.code;
                ui.post(() -> {
                    if (code >= 300) toast("GAGAL GET /api/heartbeat HTTP " + code);
                    else listF.setText(text);
                });
            } catch (Exception e) {
                ui.post(() -> toast("Gagal muat heartbeat: " + e.getMessage()));
            }
        }).start();
    }

    // ---------- 7.0: Tugas latar belakang (subagent/workflow, backend) ----------
    private void taskSection() {
        content.addView(text("Tugas Latar Belakang", 16, cText, true));
        content.addView(text("Delegasikan kerja panjang ke server: jalan sendiri "
                + "walau aplikasi ditutup, hasil masuk notifikasi. "
                + "Satu baris = satu tugas; beberapa baris diawali \"- \" = workflow berurutan.",
                12, cMuted, false));
        final EditText titleF = field("Judul tugas…", false);
        final EditText promptF = field("Perintah tugas… (atau - langkah per baris)", true);
        content.addView(titleF);
        content.addView(promptF);
        Button add = btn("+ Jalankan di latar belakang", true);
        add.setOnClickListener(v -> {
            String prompt = promptF.getText().toString().trim();
            if (prompt.length() == 0) { toast("Perintah kosong"); return; }
            if (!backendReady()) {
                toast("Butuh backend: isi URL + token di Pengaturan");
                return;
            }
            new Thread(() -> {
                try {
                    JSONObject payload = new JSONObject();
                    String t = titleF.getText().toString().trim();
                    if (t.length() > 0) payload.put("title", t);
                    String[] lines = prompt.split("\\n");
                    JSONArray steps = new JSONArray();
                    for (String line : lines) {
                        String l = line.trim();
                        if (l.startsWith("- ")) steps.put(l.substring(2).trim());
                    }
                    if (steps.length() > 1) payload.put("steps", steps);
                    else payload.put("prompt", prompt);
                    Resp r = request("POST", "/api/tasks", payload);
                    final String msg = r.code >= 200 && r.code < 300
                            ? "Tugas masuk antrean server"
                            : "GAGAL buat tugas HTTP " + r.code + ": " + r.body;
                    ui.post(() -> { toast(msg); showTab(tab); });
                } catch (Exception e) {
                    ui.post(() -> toast("GAGAL buat tugas: " + e.getMessage()));
                }
            }).start();
        });
        content.addView(add);
        Button refresh = btn("Muat ulang daftar tugas", false);
        refresh.setOnClickListener(v -> showTab(tab));
        content.addView(refresh);

        // Daftar: cache terakhir langsung tampil, lalu segarkan dari backend.
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        renderTasks(listBox, prefs.getString("panel_tasks_cache", "[]"));
        if (!backendReady()) {
            listBox.addView(text("Backend belum terisi — daftar di atas cache terakhir. "
                    + "Isi URL + token di Pengaturan untuk membuat/memantau tugas.",
                    12, cMuted, false));
            return;
        }
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/tasks", null);
                if (r.code >= 200 && r.code < 300) {
                    JSONArray items = extractArray(r.body);
                    prefs.edit().putString("panel_tasks_cache", items.toString()).apply();
                    ui.post(() -> { if (tab == 0) renderTasks(listBox, items.toString()); });
                } else {
                    ui.post(() -> setStatus("Tugas: GAGAL GET /api/tasks HTTP " + r.code));
                }
            } catch (Exception e) {
                ui.post(() -> setStatus("Tugas: GAGAL hubungi backend (" + e.getMessage() + ")"));
            }
        }).start();
    }

    private void renderTasks(LinearLayout box, String json) {
        box.removeAllViews();
        JSONArray arr;
        try { arr = new JSONArray(json); } catch (Exception e) { arr = new JSONArray(); }
        if (arr.length() == 0) {
            TextView empty = text("Belum ada tugas latar belakang.", 13, cMuted, false);
            empty.setPadding(0, dp(8), 0, dp(12));
            box.addView(empty);
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String id = o.optString("id", "");
            String status = o.optString("status", "?");
            LinearLayout c = card();
            c.addView(text("[" + status + "] " + o.optString("title", "(tanpa judul)"),
                    15, cText, true));
            JSONArray steps = o.optJSONArray("steps");
            int total = steps == null ? 1 : steps.length();
            c.addView(text("Langkah " + o.optInt("stepIndex", 0) + "/" + total
                    + " · " + o.optString("createdAt", ""), 12, cMuted, false));
            String result = o.optString("result", "");
            String error = o.optString("error", "");
            if (result.length() > 0)
                c.addView(text(result.length() > 1200
                        ? result.substring(0, 1200) + "…" : result, 13, cMuted, false));
            else if (error.length() > 0)
                c.addView(text("Error: " + error, 13, cMuted, false));
            LinearLayout actions = row();
            if ("queued".equals(status) || "running".equals(status)) {
                Button cancel = btn("Batalkan", false);
                cancel.setOnClickListener(v -> taskAction("POST", "/api/tasks/" + id + "/cancel"));
                actions.addView(cancel);
            }
            Button del = btn("Hapus", false);
            del.setOnClickListener(v -> taskAction("DELETE", "/api/tasks/" + id));
            actions.addView(del);
            c.addView(actions);
            box.addView(c);
        }
    }

    private void taskAction(final String method, final String path) {
        if (!backendReady()) { toast("Backend belum terisi"); return; }
        new Thread(() -> {
            try {
                Resp r = request(method, path, null);
                final String msg = r.code >= 200 && r.code < 300
                        ? "Berhasil" : "GAGAL HTTP " + r.code + ": " + r.body;
                ui.post(() -> { toast(msg); showTab(tab); });
            } catch (Exception e) {
                ui.post(() -> toast("GAGAL: " + e.getMessage()));
            }
        }).start();
    }




    // ---------- 12.0: Konektor (Gmail/iCal/webhook/API-key/OAuth) ----------
    private void connectorSection() {
        content.addView(text("Konektor", 16, cText, true));
        content.addView(text("Kredensial disimpan terenkripsi di backend, tidak ditampilkan lagi. "
                + "Gmail pakai App Password Google (bukan password utama). "
                + "iCal: alamat rahasia kalender. Webhook/API-key/OAuth: URL + secret/token.",
                12, cMuted, false));
        final EditText typeF = field("Jenis: gmail / ical / webhook / apikey / oauth", false);
        final EditText nameF = field("Nama konektor (mis. Gmail pengguna)…", false);
        final EditText aF = field("Email Gmail / URL iCal-webhook / baseUrl API…", false);
        // 23.0: prefill dari tab Katalog (ketuk preset -> form ini terisi).
        try {
            String pre = prefs.getString("connectorPrefill", "");
            if (pre.length() > 0) {
                JSONObject po = new JSONObject(pre);
                typeF.setText(po.optString("type", ""));
                nameF.setText(po.optString("name", ""));
                aF.setText(po.optString("url", ""));
                prefs.edit().remove("connectorPrefill").apply();
                content.addView(text("Preset katalog terpasang di form — lengkapi secret/token lalu + Tambah konektor.",
                        12, cAccent, true));
            }
        } catch (Exception ignored) { }
        final EditText bF = field("App Password / secret / API key / access token…", false);
        content.addView(typeF); content.addView(nameF); content.addView(aF); content.addView(bF);
        Button add = btn("+ Tambah konektor", true);
        add.setOnClickListener(v -> {
            final String type = typeF.getText().toString().trim().toLowerCase();
            final String name = nameF.getText().toString().trim();
            final String a = aF.getText().toString().trim();
            final String b = bF.getText().toString().trim();
            if (type.length() == 0 || name.length() == 0 || a.length() == 0) {
                toast("Jenis, nama, dan field pertama wajib diisi"); return;
            }
            if (!backendReady()) { toast("Butuh backend: isi URL + token di Pengaturan"); return; }
            new Thread(() -> {
                try {
                    JSONObject payload = new JSONObject();
                    payload.put("type", type); payload.put("name", name);
                    if ("gmail".equals(type)) { payload.put("email", a); payload.put("appPassword", b); }
                    else if ("ical".equals(type) || "webhook".equals(type)) {
                        payload.put("url", a); if (b.length() > 0) payload.put("secret", b);
                    } else if ("oauth".equals(type)) { payload.put("baseUrl", a); payload.put("accessToken", b); }
                    else { payload.put("baseUrl", a); payload.put("apiKey", b); }
                    Resp r = request("POST", "/api/connectors", payload);
                    final String msg = r.code >= 200 && r.code < 300
                            ? "Konektor ditambah" : "GAGAL tambah konektor HTTP " + r.code + ": " + r.body;
                    ui.post(() -> { toast(msg); showTab(tab); });
                } catch (Exception e) {
                    ui.post(() -> toast("GAGAL tambah konektor: " + e.getMessage()));
                }
            }).start();
        });
        content.addView(add);
        Button refresh = btn("Muat ulang konektor", false);
        refresh.setOnClickListener(v -> showTab(tab));
        content.addView(refresh);
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        if (!backendReady()) {
            listBox.addView(text("Backend belum terisi — isi URL + token di Pengaturan.", 12, cMuted, false));
            return;
        }
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/connectors", null);
                if (r.code >= 200 && r.code < 300) {
                    final JSONArray items = extractArray(r.body);
                    ui.post(() -> { if (tab == 3) renderConnectors(listBox, items); });
                } else ui.post(() -> setStatus("Konektor: GAGAL HTTP " + r.code));
            } catch (Exception e) {
                ui.post(() -> setStatus("Konektor: GAGAL hubungi backend (" + e.getMessage() + ")"));
            }
        }).start();
    }

    private void renderConnectors(LinearLayout box, JSONArray arr) {
        box.removeAllViews();
        if (arr.length() == 0) {
            box.addView(text("Belum ada konektor terdaftar.", 13, cMuted, false));
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String id = o.optString("id", "");
            LinearLayout c = card();
            c.addView(text(o.optString("name", "(tanpa nama)") + "  [" + o.optString("type", "") + "]",
                    15, cText, true));
            c.addView(text(o.optString("email", o.optString("url", "")), 12, cMuted, false));
            LinearLayout actions = row();
            Button test = btn("Tes", true);
            test.setOnClickListener(v -> new Thread(() -> {
                try {
                    Resp r = request("POST", "/api/connectors/" + id + "/test", new JSONObject());
                    final String m = r.code >= 200 && r.code < 300 ? "Tes OK: " + r.body
                            : "Tes GAGAL HTTP " + r.code + ": " + r.body;
                    ui.post(() -> toast(m));
                } catch (Exception e) { ui.post(() -> toast("Tes GAGAL: " + e.getMessage())); }
            }).start());
            Button del = btn("Hapus", false);
            del.setOnClickListener(v -> new Thread(() -> {
                try {
                    Resp r = request("DELETE", "/api/connectors/" + id, null);
                    ui.post(() -> { toast(r.code < 300 ? "Konektor dihapus" : "GAGAL hapus HTTP " + r.code); showTab(tab); });
                } catch (Exception e) { ui.post(() -> toast("GAGAL hapus: " + e.getMessage())); }
            }).start());
            actions.addView(test); actions.addView(del);
            c.addView(actions);
            box.addView(c);
        }
    }

    // ---------- 10.0: Peer antar-agen (backend) ----------
    private void peerSection() {
        content.addView(text("Peer Antar-Agen", 16, cText, true));
        content.addView(text("Hubungkan Agen Default ke agen lain: peer menerima "
                + "pesan di POST {url}/peer/inbox dengan token inbox-nya. "
                + "Pesan masuk ke backend ini muncul di inbox bawah + notifikasi. "
                + "Token peer tersimpan di server, tidak ditampilkan lagi.", 12, cMuted, false));
        final EditText nameF = field("Nama peer (mis. agen peer)…", false);
        final EditText urlF = field("URL peer (https://…)…", false);
        final EditText tokenF = field("Token inbox peer…", false);
        content.addView(nameF);
        content.addView(urlF);
        content.addView(tokenF);
        Button add = btn("+ Tambah peer", true);
        add.setOnClickListener(v -> {
            final String name = nameF.getText().toString().trim();
            final String url = urlF.getText().toString().trim();
            final String token = tokenF.getText().toString().trim();
            if (name.length() == 0 || url.length() == 0 || token.length() == 0) {
                toast("Nama, URL, dan token peer wajib diisi"); return;
            }
            if (!backendReady()) { toast("Butuh backend: isi URL + token di Pengaturan"); return; }
            new Thread(() -> {
                try {
                    JSONObject payload = new JSONObject();
                    payload.put("name", name);
                    payload.put("url", url);
                    payload.put("token", token);
                    Resp r = request("POST", "/api/peers", payload);
                    final String msg = r.code >= 200 && r.code < 300
                            ? "Peer ditambah" : "GAGAL tambah peer HTTP " + r.code + ": " + r.body;
                    ui.post(() -> { toast(msg); showTab(tab); });
                } catch (Exception e) {
                    ui.post(() -> toast("GAGAL tambah peer: " + e.getMessage()));
                }
            }).start();
        });
        content.addView(add);
        Button refresh = btn("Muat ulang peer + inbox", false);
        refresh.setOnClickListener(v -> showTab(tab));
        content.addView(refresh);

        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        content.addView(text("Inbox peer", 16, cText, true));
        final LinearLayout inboxBox = new LinearLayout(this);
        inboxBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(inboxBox);
        if (!backendReady()) {
            listBox.addView(text("Backend belum terisi — isi URL + token di Pengaturan.",
                    12, cMuted, false));
            return;
        }
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/peers", null);
                if (r.code >= 200 && r.code < 300) {
                    final JSONArray items = extractArray(r.body);
                    ui.post(() -> { if (tab == 2) renderPeers(listBox, items); });
                } else {
                    ui.post(() -> setStatus("Peer: GAGAL GET /api/peers HTTP " + r.code));
                }
                Resp ri = request("GET", "/api/peer/inbox", null);
                if (ri.code >= 200 && ri.code < 300) {
                    final JSONArray items = extractArray(ri.body);
                    ui.post(() -> { if (tab == 2) renderPeerInbox(inboxBox, items); });
                }
            } catch (Exception e) {
                ui.post(() -> setStatus("Peer: GAGAL hubungi backend (" + e.getMessage() + ")"));
            }
        }).start();
    }

    private void renderPeers(LinearLayout box, JSONArray arr) {
        box.removeAllViews();
        if (arr.length() == 0) {
            TextView empty = text("Belum ada peer terdaftar.", 13, cMuted, false);
            empty.setPadding(0, dp(8), 0, dp(12));
            box.addView(empty);
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String id = o.optString("id", "");
            LinearLayout c = card();
            c.addView(text(o.optString("name", "(tanpa nama)"), 15, cText, true));
            c.addView(text(o.optString("url", ""), 12, cMuted, false));
            final EditText msgF = field("Pesan ke peer ini…", true);
            c.addView(msgF);
            LinearLayout actions = row();
            Button send = btn("Kirim pesan", true);
            send.setOnClickListener(v -> {
                final String msg = msgF.getText().toString().trim();
                if (msg.length() == 0) { toast("Pesan kosong"); return; }
                new Thread(() -> {
                    try {
                        JSONObject payload = new JSONObject();
                        payload.put("message", msg);
                        Resp r = request("POST", "/api/peers/" + id + "/send", payload);
                        final String m = r.code >= 200 && r.code < 300
                                ? "Pesan peer terkirim"
                                : "GAGAL kirim HTTP " + r.code + ": " + r.body;
                        ui.post(() -> toast(m));
                    } catch (Exception e) {
                        ui.post(() -> toast("GAGAL kirim: " + e.getMessage()));
                    }
                }).start();
            });
            actions.addView(send);
            Button del = btn("Hapus peer", false);
            del.setOnClickListener(v -> taskAction("DELETE", "/api/peers/" + id));
            actions.addView(del);
            c.addView(actions);
            box.addView(c);
        }
    }

    private void renderPeerInbox(LinearLayout box, JSONArray arr) {
        box.removeAllViews();
        if (arr.length() == 0) {
            TextView empty = text("Inbox kosong.", 13, cMuted, false);
            empty.setPadding(0, dp(8), 0, dp(12));
            box.addView(empty);
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            LinearLayout c = card();
            c.addView(text(o.optString("from", "peer") + " · "
                    + o.optString("createdAt", ""), 12, cMuted, true));
            c.addView(text(o.optString("message", ""), 14, cText, false));
            box.addView(c);
        }
    }

    // ---------- 8.0: Spaces / artefak (backend) ----------
    private void spaceSection() {
        content.addView(text("Spaces / Artefak", 16, cText, true));
        content.addView(text("Halaman/dokumen buatan agen di server, dibuka lewat "
                + "link bertoken di browser. Minta agen di chat: \"buatkan space ...\" "
                + "atau buat manual di bawah.", 12, cMuted, false));
        final EditText titleF = field("Judul space…", false);
        final EditText contentF = field("Isi: HTML (page) atau markdown (dok)…", true);
        content.addView(titleF);
        content.addView(contentF);
        LinearLayout createRow = row();
        Button addPage = btn("+ Space HTML", true);
        addPage.setOnClickListener(v -> createSpace(titleF, contentF, "page"));
        createRow.addView(addPage);
        Button addDoc = btn("+ Dok markdown", false);
        addDoc.setOnClickListener(v -> createSpace(titleF, contentF, "doc"));
        createRow.addView(addDoc);
        content.addView(createRow);
        Button refresh = btn("Muat ulang daftar spaces", false);
        refresh.setOnClickListener(v -> showTab(tab));
        content.addView(refresh);

        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        renderSpaces(listBox, prefs.getString("panel_spaces_cache", "[]"));
        if (!backendReady()) {
            listBox.addView(text("Backend belum terisi — daftar di atas cache terakhir. "
                    + "Isi URL + token di Pengaturan untuk membuat/membuka spaces.",
                    12, cMuted, false));
            return;
        }
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/spaces", null);
                if (r.code >= 200 && r.code < 300) {
                    JSONArray items = extractArray(r.body);
                    prefs.edit().putString("panel_spaces_cache", items.toString()).apply();
                    ui.post(() -> { if (tab == 1) renderSpaces(listBox, items.toString()); });
                } else {
                    ui.post(() -> setStatus("Spaces: GAGAL GET /api/spaces HTTP " + r.code));
                }
            } catch (Exception e) {
                ui.post(() -> setStatus("Spaces: GAGAL hubungi backend (" + e.getMessage() + ")"));
            }
        }).start();
    }

    private void createSpace(EditText titleF, EditText contentF, final String kind) {
        final String title = titleF.getText().toString().trim();
        final String body = contentF.getText().toString();
        if (title.length() == 0) { toast("Judul kosong"); return; }
        if (!backendReady()) { toast("Butuh backend: isi URL + token di Pengaturan"); return; }
        new Thread(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("title", title);
                payload.put("kind", kind);
                payload.put("content", body);
                Resp r = request("POST", "/api/spaces", payload);
                final String msg = r.code >= 200 && r.code < 300
                        ? "Space dibuat" : "GAGAL buat space HTTP " + r.code + ": " + r.body;
                ui.post(() -> { toast(msg); showTab(tab); });
            } catch (Exception e) {
                ui.post(() -> toast("GAGAL buat space: " + e.getMessage()));
            }
        }).start();
    }

    private String spaceViewUrl(JSONObject o) {
        String viewUrl = o.optString("viewUrl", "");
        if (viewUrl.length() > 0) return viewUrl;
        String viewPath = o.optString("viewPath", "");
        return viewPath.length() > 0 ? backendUrl() + viewPath : "";
    }

    private void renderSpaces(LinearLayout box, String json) {
        box.removeAllViews();
        JSONArray arr;
        try { arr = new JSONArray(json); } catch (Exception e) { arr = new JSONArray(); }
        if (arr.length() == 0) {
            TextView empty = text("Belum ada space.", 13, cMuted, false);
            empty.setPadding(0, dp(8), 0, dp(12));
            box.addView(empty);
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String id = o.optString("id", "");
            final String url = spaceViewUrl(o);
            LinearLayout c = card();
            c.addView(text("[" + o.optString("kind", "page") + "] "
                    + o.optString("title", "(tanpa judul)"), 15, cText, true));
            c.addView(text(o.optInt("bytes", 0) + " byte · diubah "
                    + o.optString("updatedAt", ""), 12, cMuted, false));
            LinearLayout actions = row();
            Button open = btn("Buka", true);
            open.setOnClickListener(v -> {
                if (url.length() == 0) { toast("Link space tidak ada"); return; }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    toast("Gagal buka browser: " + e.getMessage());
                }
            });
            actions.addView(open);
            Button copy = btn("Salin link", false);
            copy.setOnClickListener(v -> {
                android.content.ClipboardManager cm = (android.content.ClipboardManager)
                        getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("space", url));
                    toast("Link space disalin");
                }
            });
            actions.addView(copy);
            Button del = btn("Hapus", false);
            del.setOnClickListener(v -> taskAction("DELETE", "/api/spaces/" + id));
            actions.addView(del);
            c.addView(actions);
            box.addView(c);
        }
    }

    // ---------- File manager (workspace aplikasi) ----------

    private File workspaceDir() {
        File d = new File(getFilesDir(), "workspace");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    // ---------- Galeri File/Media 15.0 (seperti screenshot Muse) ----------
    private static class GalItem {
        String name, path, ext, kind, source;
        long size, modified, opened;
        File local;
    }

    private String galMode() { return prefs.getString("gal_mode", "file"); }
    private String galView() { return prefs.getString("gal_view", "list"); }
    private String galSort() { return prefs.getString("gal_sort", "recent"); }

    private String kindOf(String name) {
        String n = name.toLowerCase(Locale.US);
        int d = n.lastIndexOf('.');
        String e = d >= 0 ? n.substring(d + 1) : "";
        if ("png jpg jpeg gif webp bmp svg heic".contains(e) && e.length() > 0) return "image";
        if ("mp4 mkv mov webm avi 3gp".contains(e) && e.length() > 0) return "video";
        if ("mp3 wav ogg m4a flac aac".contains(e) && e.length() > 0) return "audio";
        if ("pdf".equals(e)) return "pdf";
        if ("zip tar gz rar 7z apk".contains(e) && e.length() > 0) return "archive";
        return "doc";
    }

    private String extOf(String name) {
        int d = name.lastIndexOf('.');
        return d >= 0 ? name.substring(d + 1).toUpperCase(Locale.US) : "FILE";
    }

    private void collectLocal(File dir, String rel, List<GalItem> out) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            String p = rel.length() == 0 ? f.getName() : rel + "/" + f.getName();
            if (f.isDirectory()) { collectLocal(f, p, out); continue; }
            GalItem g = new GalItem();
            g.name = f.getName(); g.path = p; g.ext = extOf(f.getName());
            g.kind = kindOf(f.getName()); g.source = "HP";
            g.size = f.length(); g.modified = f.lastModified();
            g.opened = prefs.getLong("gal_opened_" + p, 0);
            g.local = f;
            out.add(g);
        }
    }

    private void fileSection() {
        // Header: judul + menu titik tiga
        LinearLayout head = row();
        TextView title = text("Galeri", 18, cText, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(title);
        Button dots = btn("⋮", false);
        dots.setContentDescription("Menu Galeri");
        dots.setOnClickListener(v -> galleryMenu());
        head.addView(dots);
        content.addView(head);

        // Segmented File | Media
        LinearLayout seg = row();
        seg.setBackground(rounded(cRaised, 999));
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (final String[] m : new String[][]{{"file", "File"}, {"media", "Media"}}) {
            Button b = btn(m[1], m[0].equals(galMode()));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                prefs.edit().putString("gal_mode", m[0]).apply();
                showTab(tab);
            });
            seg.addView(b);
        }
        content.addView(seg);

        LinearLayout actions = row();
        Button newFile = btn("+ File", true);
        newFile.setOnClickListener(v -> newFileDialog(false));
        actions.addView(newFile);
        Button sys = btn("File HP", false);
        sys.setOnClickListener(v -> openSystemFiles());
        actions.addView(sys);
        Button srv = btn("File Server", false);
        srv.setOnClickListener(v -> openServerFiles("."));
        actions.addView(srv);
        content.addView(actions);
        content.addView(text("File HP = file di HP ini. File Server = workspace "
                + "backend server (ketuk folder untuk masuk, file untuk buka/unduh). "
                + "Label tiap item: HP atau server.", 12, cMuted, false));

        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        content.addView(box);
        renderGallery(box, null);
        if (backendReady()) {
            new Thread(() -> {
                try {
                    Resp r = request("GET", "/api/files/gallery?type=" + galMode()
                            + "&sort=" + galSort(), null);
                    if (r.code >= 200 && r.code < 300) {
                        final JSONArray items = extractArray(r.body);
                        ui.post(() -> { if (tab == 6) renderGallery(box, items); });
                    }
                } catch (Exception ignored) { }
            }).start();
        }
    }

    private void renderGallery(LinearLayout box, JSONArray serverItems) {
        box.removeAllViews();
        List<GalItem> items = new ArrayList<GalItem>();
        collectLocal(workspaceDir(), "", items);
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (GalItem g : items) seen.add(g.source + ":" + g.path);
        if (serverItems != null) {
            for (int i = 0; i < serverItems.length(); i++) {
                JSONObject o = serverItems.optJSONObject(i);
                if (o == null) continue;
                String p = o.optString("path", o.optString("name", ""));
                if (p.length() == 0 || seen.contains("server:" + p)) continue;
                GalItem g = new GalItem();
                g.name = o.optString("name", p); g.path = p;
                g.ext = o.optString("ext", "").toUpperCase(Locale.US);
                if (g.ext.length() == 0) g.ext = extOf(g.name);
                g.kind = o.optString("kind", kindOf(g.name));
                g.source = "server"; g.size = o.optLong("size", 0);
                g.modified = parseIso(o.optString("modifiedAt", ""));
                g.opened = parseIso(o.optString("openedAt", ""));
                items.add(g); seen.add("server:" + p);
            }
        }
        if ("media".equals(galMode())) {
            List<GalItem> f = new ArrayList<GalItem>();
            for (GalItem g : items)
                if ("image".equals(g.kind) || "video".equals(g.kind)
                        || "audio".equals(g.kind)) f.add(g);
            items = f;
        }
        final String sort = galSort();
        Collections.sort(items, new Comparator<GalItem>() {
            @Override public int compare(GalItem a, GalItem b) {
                if ("name".equals(sort)) return a.name.compareToIgnoreCase(b.name);
                if ("opened".equals(sort)) return Long.compare(b.opened, a.opened);
                return Long.compare(b.modified, a.modified);
            }
        });
        box.addView(text(items.size() + " item · " + galMode() + " · urut "
                + sortLabel(sort) + " · " + ("grid".equals(galView()) ? "kisi" : "daftar")
                + (serverItems != null ? " · server tersambung" : ""), 12, cMuted, false));
        if (items.isEmpty()) {
            TextView empty = text("media".equals(galMode())
                    ? "Belum ada media (gambar/video/audio)."
                    : "Belum ada file.", 13, cMuted, false);
            empty.setPadding(0, dp(10), 0, 0);
            box.addView(empty);
            return;
        }
        if ("grid".equals(galView())) {
            LinearLayout gridRow = null;
            for (int i = 0; i < items.size(); i++) {
                if (i % 2 == 0) {
                    gridRow = row();
                    gridRow.setGravity(Gravity.TOP);
                    box.addView(gridRow);
                }
                View c = galleryCard(items.get(i), true);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                c.setLayoutParams(lp);
                gridRow.addView(c);
            }
        } else {
            for (GalItem g : items) box.addView(galleryCard(g, false));
        }
    }

    private long parseIso(String s) {
        try {
            return java.time.Instant.parse(s).toEpochMilli();
        } catch (Exception e) { return 0; }
    }

    private String sortLabel(String s) {
        if ("name".equals(s)) return "nama";
        if ("opened".equals(s)) return "terakhir dibuka";
        return "yang terbaru";
    }

    private View galleryCard(final GalItem g, boolean grid) {
        LinearLayout c = card();
        LinearLayout r = row();
        TextView badge = text(g.ext.length() > 4 ? g.ext.substring(0, 4) : g.ext,
                11, Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(rounded(badgeColor(g.kind), 10));
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(52)));
        r.addView(badge);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(12), 0, 0, 0);
        info.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nm = text(g.name, 15, cText, true);
        nm.setSingleLine(true);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(nm);
        info.addView(text(g.ext + " · " + humanSize(g.size) + " · " + g.source,
                12, cMuted, false));
        r.addView(info);
        Button dots = btn("⋮", false);
        dots.setOnClickListener(v -> galleryItemMenu(g));
        r.addView(dots);
        c.addView(r);
        c.setOnClickListener(v -> openGalItem(g));
        return c;
    }

    private int badgeColor(String kind) {
        if ("image".equals(kind)) return Color.rgb(16, 185, 129);
        if ("video".equals(kind)) return Color.rgb(139, 92, 246);
        if ("audio".equals(kind)) return Color.rgb(236, 72, 153);
        if ("pdf".equals(kind)) return Color.rgb(220, 38, 38);
        if ("archive".equals(kind)) return Color.rgb(217, 119, 6);
        return Color.rgb(37, 99, 235);
    }

    private String humanSize(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return (n / 1024) + " KB";
        return String.format(Locale.US, "%.1f MB", n / 1048576.0);
    }

    private String mimeOf(GalItem g) {
        String e = g.ext == null ? "" : g.ext.toLowerCase(Locale.US);
        if ("mp4".equals(e)) return "video/mp4";
        if ("webm".equals(e)) return "video/webm";
        if ("mkv".equals(e)) return "video/x-matroska";
        if ("mov".equals(e)) return "video/quicktime";
        if ("gif".equals(e)) return "image/gif";
        if ("png".equals(e)) return "image/png";
        if ("jpg".equals(e) || "jpeg".equals(e)) return "image/jpeg";
        if ("webp".equals(e)) return "image/webp";
        if ("mp3".equals(e)) return "audio/mpeg";
        if ("m4a".equals(e)) return "audio/mp4";
        if ("ogg".equals(e)) return "audio/ogg";
        if ("wav".equals(e)) return "audio/wav";
        if ("pdf".equals(e)) return "application/pdf";
        if ("apk".equals(e)) return "application/vnd.android.package-archive";
        return "application/octet-stream";
    }

    private boolean isMediaKind(GalItem g) {
        return "video".equals(g.kind) || "image".equals(g.kind)
                || "audio".equals(g.kind);
    }

    /** Buka file media lokal dengan aplikasi HP (bukan dialog teks). */
    private void openLocalMedia(File f, String mime) {
        try {
            Uri uri = FileShareProvider.uriFor(this, f);
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(uri, mime);
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(view, "Buka media"));
        } catch (Exception e) {
            toast("Tidak ada aplikasi pembuka media: " + e.getMessage());
        }
    }

    /** 25.0 media server: unduh biner dengan token ke cache lalu buka.
     *  Dulu MP4 server dibuka sebagai teks via /api/files/content. */
    private void downloadAndOpenServerMedia(final GalItem g) {
        toast("Mengunduh media dari server…");
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String url = backendUrl() + "/api/files/download?path="
                        + Uri.encode(g.path);
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(15000); conn.setReadTimeout(180000);
                String token = prefs.getString("backendToken", "").trim();
                if (token.length() > 0)
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                String mime = conn.getContentType();
                if (mime == null || mime.length() == 0
                        || mime.contains("octet-stream")) mime = mimeOf(g);
                File dir = new File(getCacheDir(), "media");
                if (!dir.exists()) dir.mkdirs();
                String safeName = g.name.replaceAll("[^A-Za-z0-9._-]", "_");
                final File out = new File(dir,
                        System.currentTimeMillis() + "-" + safeName);
                try (InputStream in = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[16384]; int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                }
                final String mimeFinal = mime;
                ui.post(() -> openLocalMedia(out, mimeFinal));
            } catch (Exception e) {
                ui.post(() -> toast("Unduh media server gagal: " + e.getMessage()));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void openGalItem(GalItem g) {
        prefs.edit().putLong("gal_opened_" + g.path, System.currentTimeMillis()).apply();
        if (g.local != null) {
            if (isMediaKind(g)) openLocalMedia(g.local, mimeOf(g));
            else openFileDialog(g.local);
            return;
        }
        if (!backendReady()) { toast("File server: backend belum terisi"); return; }
        if (isMediaKind(g)) { downloadAndOpenServerMedia(g); return; }
        toast("Mengambil dari server…");
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/files/content?path="
                        + Uri.encode(g.path), null);
                final String body = r.code >= 200 && r.code < 300
                        ? new JSONObject(r.body).optString("content", "") : null;
                final int code = r.code;
                ui.post(() -> {
                    if (body == null) { toast("Gagal ambil HTTP " + code); return; }
                    new AlertDialog.Builder(this, dialogTheme())
                            .setTitle(g.name)
                            .setMessage(body.length() > 4000
                                    ? body.substring(0, 4000) + "\n…" : body)
                            .setPositiveButton("Tutup", null).show();
                });
            } catch (Exception e) {
                ui.post(() -> toast("Gagal: " + e.getMessage()));
            }
        }).start();
    }

    private void galleryItemMenu(final GalItem g) {
        String[] opts = g.local != null
                ? new String[]{"Buka", "Hapus"}
                : new String[]{"Buka"};
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(g.name)
                .setItems(opts, (d, w) -> {
                    if (w == 0) openGalItem(g);
                    else if (g.local != null) {
                        toast(g.local.delete() ? "Terhapus" : "Gagal hapus");
                        showTab(tab);
                    }
                }).show();
    }

    private void galleryMenu() {
        final String view = galView(), sort = galSort();
        String[] opts = {
            ("grid".equals(view) ? "✓ " : "") + "Tampilkan sebagai kisi",
            ("list".equals(view) ? "✓ " : "") + "Tampilkan sebagai Daftar",
            ("recent".equals(sort) ? "✓ " : "") + "Urutkan berdasarkan yang terbaru",
            ("opened".equals(sort) ? "✓ " : "") + "Urutkan berdasarkan terakhir dibuka",
            ("name".equals(sort) ? "✓ " : "") + "Urutkan berdasarkan nama",
            "File HP (file di HP ini)",
            "File Server (workspace backend)"};
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Galeri")
                .setItems(opts, (d, w) -> {
                    SharedPreferences.Editor e = prefs.edit();
                    switch (w) {
                        case 0: e.putString("gal_view", "grid"); break;
                        case 1: e.putString("gal_view", "list"); break;
                        case 2: e.putString("gal_sort", "recent"); break;
                        case 3: e.putString("gal_sort", "opened"); break;
                        case 4: e.putString("gal_sort", "name"); break;
                        case 5: openSystemFiles(); return;
                        default: openServerFiles("."); return;
                    }
                    e.apply();
                    showTab(tab);
                }).show();
    }

    private void openSystemFiles() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, 72);
        } catch (Exception e) {
            toast("File HP tidak tersedia: " + e.getMessage());
        }
    }


    /** 26.0 penjelajah file server: daftar workspace backend, masuk folder,
     *  buka file teks / unduh+buka media. Jelas beda dari File HP. */
    private void openServerFiles(final String path) {
        if (!backendReady()) {
            toast("File Server: isi URL backend + token di Pengaturan dulu");
            return;
        }
        toast("Memuat File Server: " + path + " …");
        new Thread(() -> {
            try {
                Resp r = request("GET", "/api/files?path=" + Uri.encode(path), null);
                if (r.code < 200 || r.code >= 300)
                    throw new Exception("HTTP " + r.code);
                final JSONArray items = extractArray(r.body);
                ui.post(() -> showServerFiles(path, items));
            } catch (Exception e) {
                ui.post(() -> toast("File Server gagal: " + e.getMessage()));
            }
        }).start();
    }

    private void showServerFiles(final String path, JSONArray items) {
        final java.util.List<JSONObject> rows = new ArrayList<JSONObject>();
        java.util.List<String> labels = new ArrayList<String>();
        boolean atRoot = ".".equals(path) || path.length() == 0;
        if (!atRoot) labels.add("⬆ .. (folder atas)");
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            rows.add(o);
            boolean dir = "dir".equals(o.optString("type", ""));
            labels.add((dir ? "📁 " : "📄 ") + o.optString("name", "?")
                    + (dir ? "/" : " · " + humanSize(o.optLong("size", 0)))
                    + " · server");
        }
        if (rows.isEmpty()) labels.add("(folder server kosong)");
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("File Server — " + (atRoot ? "workspace backend" : path))
                .setItems(labels.toArray(new String[0]), (d, w) -> {
                    int idx = atRoot ? w : w - 1;
                    if (!atRoot && w == 0) {
                        int slash = path.lastIndexOf('/');
                        openServerFiles(slash > 0 ? path.substring(0, slash) : ".");
                        return;
                    }
                    if (idx < 0 || idx >= rows.size()) return;
                    JSONObject o = rows.get(idx);
                    String p = o.optString("path", o.optString("name", ""));
                    if ("dir".equals(o.optString("type", ""))) {
                        openServerFiles(p);
                        return;
                    }
                    GalItem g = new GalItem();
                    g.name = o.optString("name", p); g.path = p;
                    g.ext = extOf(g.name);
                    g.kind = o.optString("kind", kindOf(g.name));
                    g.source = "server"; g.size = o.optLong("size", 0);
                    new AlertDialog.Builder(this, dialogTheme())
                            .setTitle(g.name + " (server)")
                            .setItems(new String[]{"Buka", "Unduh ke HP lalu buka"},
                                    (d2, w2) -> {
                                        if (w2 == 0) openGalItem(g);
                                        else downloadAndOpenServerMedia(g);
                                    })
                            .show();
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void newFileDialog(final boolean folder) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText nameF = field(folder ? "Nama folder…" : "Nama file (mis. catatan.txt)…", false);
        box.addView(nameF);
        final EditText bodyF = folder ? null : field("Isi file…", true);
        if (bodyF != null) box.addView(bodyF);
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(folder ? "Folder baru" : "File baru")
                .setView(box)
                .setPositiveButton("Buat", (d, w) -> {
                    String name = nameF.getText().toString().trim();
                    String rel = fileRel.length() == 0 ? name : fileRel + "/" + name;
                    if (!AgentCore.isSafeRelativePath(rel)) {
                        toast("Nama tidak aman");
                        return;
                    }
                    try {
                        File f = new File(workspaceDir(), rel);
                        if (folder) {
                            toast(f.mkdirs() ? "Folder dibuat" : "Gagal buat folder");
                        } else {
                            if (f.getParentFile() != null) f.getParentFile().mkdirs();
                            FileOutputStream out = new FileOutputStream(f);
                            out.write(bodyF.getText().toString()
                                    .getBytes(StandardCharsets.UTF_8));
                            out.close();
                            toast("File dibuat: " + name);
                        }
                    } catch (Exception e) {
                        toast("Gagal: " + e.getMessage());
                    }
                    showTab(tab);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void openFileDialog(final File f) {
        if (f.length() > 65536) {
            new AlertDialog.Builder(this, dialogTheme())
                    .setTitle(f.getName())
                    .setMessage(f.length() + " byte — terlalu besar untuk diedit di panel.")
                    .setPositiveButton("Tutup", null)
                    .show();
            return;
        }
        String body;
        try {
            body = new String(readFileBytes(f), StandardCharsets.UTF_8);
        } catch (Exception e) {
            toast("Gagal baca: " + e.getMessage());
            return;
        }
        EditText editor = field("", true);
        editor.setText(body);
        editor.setMinLines(8);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(editor);
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(f.getName())
                .setView(box)
                .setPositiveButton("Simpan", (d, w) -> {
                    try {
                        FileOutputStream out = new FileOutputStream(f);
                        out.write(editor.getText().toString()
                                .getBytes(StandardCharsets.UTF_8));
                        out.close();
                        toast("Tersimpan: " + f.getName());
                    } catch (Exception e) {
                        toast("Gagal simpan: " + e.getMessage());
                    }
                    showTab(tab);
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private byte[] readFileBytes(File f) throws Exception {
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

    // ---------- Izin granular ----------

    private String toolDesc(String tool) {
        switch (tool) {
            case "memory_save": return "simpan catatan memori";
            case "memory_search": return "cari catatan memori";
            case "file_list": return "daftar file workspace";
            case "file_read": return "baca file workspace";
            case "file_write": return "tulis file workspace";
            case "shell": return "jalankan shell di workspace";
            case "web_fetch": return "ambil teks halaman https";
            case "browser_open": return "buka halaman https (judul + ringkasan)";
            case "datetime": return "waktu sekarang";
            default: return "";
        }
    }

    private void permissionSection() {
        content.addView(text("Izin Granular per Tool", 16, cText, true));
        content.addView(text("Ditegakkan di tool loop lokal: deny = ditolak, "
                + "ask = dialog dulu, allow = langsung jalan. "
                + "Default shell & file_write: ask. Tersimpan lokal persisten.",
                12, cMuted, false));
        String[][] modes = {
                {AgentCore.PERM_ALLOW, "Allow"},
                {AgentCore.PERM_ASK, "Ask"},
                {AgentCore.PERM_DENY, "Deny"}};
        for (final String tool : AgentCore.TOOL_NAMES) {
            String current = AgentCore.normalizePermission(tool,
                    prefs.getString("perm_" + tool, null));
            LinearLayout c = card();
            c.addView(text(tool, 15, cText, true));
            c.addView(text(toolDesc(tool) + "  ·  sekarang: " + current,
                    12, cMuted, false));
            LinearLayout acts = row();
            for (String[] mode : modes) {
                final String value = mode[0];
                Button b = btn(mode[1], value.equals(current));
                b.setOnClickListener(v -> {
                    prefs.edit().putString("perm_" + tool, value).apply();
                    toast(tool + " → " + value);
                    showTab(tab);
                });
                acts.addView(b);
            }
            c.addView(acts);
            content.addView(c);
        }
    }

    // ---------- Avatar ----------

    private void avatarSection() {
        content.addView(text("Avatar Agen", 16, cText, true));
        content.addView(text(AvatarStore.hasCustom(this)
                        ? "Avatar kustom dari galeri aktif (tersimpan lokal)."
                        : "Avatar bawaan aktif. Ganti dari galeri foto bila mau.",
                12, cMuted, false));
        ImageView preview = new ImageView(this);
        preview.setContentDescription("Avatar agen");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(128), dp(128));
        lp.setMargins(0, dp(14), 0, dp(14));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        preview.setLayoutParams(lp);
        AvatarStore.apply(this, preview);
        content.addView(preview);

        Button pick = btn("Ganti dari galeri", true);
        pick.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                startActivityForResult(
                        Intent.createChooser(intent, "Pilih foto avatar"), REQ_AVATAR);
            } catch (Exception e) {
                toast("Galeri tidak tersedia: " + e.getMessage());
            }
        });
        content.addView(pick);
        Button reset = btn("Reset avatar bawaan", false);
        reset.setOnClickListener(v -> {
            toast(AvatarStore.reset(this) ? "Avatar bawaan lagi" : "Gagal reset");
            AvatarStore.apply(this, headerAvatar);
            showTab(tab);
        });
        content.addView(reset);
        Button upload = btn("Unggah avatar ke backend", false);
        upload.setOnClickListener(v -> avatarSync(true));
        content.addView(upload);
        Button download = btn("Unduh avatar dari backend", false);
        download.setOnClickListener(v -> avatarSync(false));
        content.addView(download);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 72 && resultCode == RESULT_OK && data != null
                && data.getData() != null) {
            toast("File HP dipilih: " + data.getData().getLastPathSegment());
            return;
        }
        if (requestCode == REQ_AVATAR && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) { toast("Tidak ada foto terpilih"); return; }
            try {
                AvatarStore.saveFromUri(this, uri);
                toast("Avatar tersimpan — tampil di pesan, drawer, panel");
                AvatarStore.apply(this, headerAvatar);
                showTab(tab);
            } catch (Exception e) {
                toast("Gagal simpan avatar: " + e.getMessage());
            }
        }
    }

    // ---------- Sinkron backend REST 5.0 ----------

    private String backendUrl() {
        String u = prefs.getString("backendUrl", "").trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private boolean backendReady() {
        return backendUrl().length() > 0
                && prefs.getString("backendToken", "").trim().length() > 0;
    }

    private static final class Resp {
        int code;
        String body = "";
        byte[] bytes = new byte[0];
        String contentType = "";
    }

    private Resp request(String method, String path, JSONObject payload) throws Exception {
        HttpURLConnection conn = (HttpURLConnection)
                new URL(backendUrl() + path).openConnection();
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("Accept", "application/json, image/*");
            String token = prefs.getString("backendToken", "").trim();
            if (token.length() > 0)
                conn.setRequestProperty("Authorization", "Bearer " + token);
            if (payload != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                OutputStream os = conn.getOutputStream();
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                os.flush();
                os.close();
            }
            Resp r = new Resp();
            r.code = conn.getResponseCode();
            r.contentType = conn.getContentType() == null ? "" : conn.getContentType();
            InputStream in = r.code >= 200 && r.code < 300
                    ? conn.getInputStream() : conn.getErrorStream();
            if (in != null) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0 && baos.size() < 2097152)
                    baos.write(buf, 0, n);
                in.close();
                r.bytes = baos.toByteArray();
                r.body = new String(r.bytes, StandardCharsets.UTF_8);
            }
            return r;
        } finally {
            conn.disconnect();
        }
    }

    private void setStatus(final String s) {
        ui.post(() -> syncStatus.setText(s));
    }

    private void syncAll() {
        if (!backendReady()) {
            syncStatus.setText("Belum sinkron: isi URL backend + token di Pengaturan dulu. "
                    + "Data lokal tetap jalan offline.");
            return;
        }
        if (syncing) { toast("Sinkron masih jalan…"); return; }
        syncing = true;
        setStatus("Sinkron ke " + backendUrl() + " …");
        new Thread(() -> {
            List<String> lines = new ArrayList<String>();
            lines.add(syncItems("panel_schedules", "/api/schedules", "Jadwal"));
            lines.add(syncItems("panel_goals", "/api/goals", "Goals"));
            lines.add(syncItems("panel_feed", "/api/feed", "Feed"));
            lines.add(syncItems("panel_ideas", "/api/ideas", "Ide"));
            lines.add(syncFiles());
            lines.add(syncPermissions());
            lines.add(AvatarStore.hasCustom(PanelActivity.this)
                    ? avatarUpload() : avatarDownload());
            syncing = false;
            StringBuilder rb = new StringBuilder();
            for (String line : lines) {
                if (rb.length() > 0) rb.append("\n");
                rb.append(line);
            }
            final String report = rb.toString();
            ui.post(() -> {
                syncStatus.setText(report);
                AvatarStore.apply(PanelActivity.this, headerAvatar);
                showTab(tab);
            });
        }).start();
    }

    /** Ambil array dari respons: [...] langsung atau {items|data|...:[...]}. */
    private JSONArray extractArray(String body) throws Exception {
        String t = body == null ? "" : body.trim();
        if (t.startsWith("[")) return new JSONArray(t);
        JSONObject o = new JSONObject(t);
        for (String key : new String[]{"items", "data", "results",
                "schedules", "goals", "feed", "ideas", "files",
                "people", "groups", "tracking", "catalog", "connectors",
                "heartbeat", "checklist", "notes"}) {
            JSONArray a = o.optJSONArray(key);
            if (a != null) return a;
        }
        return new JSONArray();
    }

    private JSONObject normalizeItem(JSONObject o) throws Exception {
        JSONObject n = new JSONObject();
        String id = o.optString("id", "");
        n.put("id", id.length() > 0 ? id : "srv-" + System.nanoTime());
        String title = o.optString("title", "");
        if (title.length() == 0) title = o.optString("name", "");
        if (title.length() == 0) title = o.optString("text", "(tanpa judul)");
        n.put("title", title);
        String detail = o.optString("detail", "");
        if (detail.length() == 0) detail = o.optString("description", "");
        if (detail.length() == 0) detail = o.optString("note", "");
        if (detail.length() == 0) detail = o.optString("when", "");
        if (detail.length() == 0) detail = o.optString("time", "");
        n.put("detail", detail);
        n.put("done", o.optBoolean("done", o.optBoolean("completed", false)));
        n.put("ts", o.optLong("ts", System.currentTimeMillis()));
        return n;
    }

    private String syncItems(String key, String path, String label) {
        try {
            Resp get = request("GET", path, null);
            if (get.code < 200 || get.code >= 300)
                return label + ": GAGAL GET " + path + " HTTP " + get.code
                        + " — data lokal tidak berubah.";
            JSONArray server = extractArray(get.body);
            JSONArray local = loadItems(key);
            int added = 0, pushed = 0, pushFail = 0;
            for (int i = 0; i < server.length(); i++) {
                JSONObject so = server.optJSONObject(i);
                if (so == null) continue;
                JSONObject norm = normalizeItem(so);
                boolean known = false;
                for (int j = 0; j < local.length(); j++) {
                    JSONObject lo = local.optJSONObject(j);
                    if (lo != null && (norm.optString("id").equals(lo.optString("id"))
                            || (norm.optString("title").equals(lo.optString("title"))
                            && norm.optString("detail").equals(lo.optString("detail"))))) {
                        known = true;
                        break;
                    }
                }
                if (!known) { local.put(norm); added++; }
            }
            for (int i = 0; i < local.length(); i++) {
                JSONObject lo = local.optJSONObject(i);
                if (lo == null) continue;
                boolean onServer = false;
                for (int j = 0; j < server.length(); j++) {
                    JSONObject so = server.optJSONObject(j);
                    if (so == null) continue;
                    JSONObject norm = normalizeItem(so);
                    if (norm.optString("id").equals(lo.optString("id"))
                            || (norm.optString("title").equals(lo.optString("title"))
                            && norm.optString("detail").equals(lo.optString("detail")))) {
                        onServer = true;
                        break;
                    }
                }
                if (!onServer) {
                    Resp post = request("POST", path, lo);
                    if (post.code >= 200 && post.code < 300) pushed++;
                    else pushFail++;
                }
            }
            saveItems(key, local);
            return label + ": tersinkron (" + server.length() + " di server, +"
                    + added + " masuk, " + pushed + " terkirim"
                    + (pushFail > 0 ? ", " + pushFail + " GAGAL kirim" : "") + ").";
        } catch (Exception e) {
            return label + ": GAGAL sinkron " + path + " (" + e.getClass().getSimpleName()
                    + (e.getMessage() != null ? ": " + e.getMessage() : "")
                    + ") — data lokal utuh, belum tersinkron.";
        }
    }

    private String syncFiles() {
        try {
            Resp get = request("GET", "/api/files", null);
            if (get.code < 200 || get.code >= 300)
                return "File: GAGAL GET /api/files HTTP " + get.code
                        + " — file lokal tidak berubah.";
            JSONArray server = extractArray(get.body);
            File[] files = workspaceDir().listFiles();
            int pushed = 0, fail = 0, skipped = 0;
            if (files != null) {
                for (File f : files) {
                    if (!f.isFile()) { skipped++; continue; }
                    if (f.length() > 65536) { skipped++; continue; }
                    JSONObject payload = new JSONObject();
                    payload.put("name", f.getName());
                    payload.put("path", f.getName());
                    payload.put("content",
                            new String(readFileBytes(f), StandardCharsets.UTF_8));
                    Resp post = request("POST", "/api/files", payload);
                    if (post.code >= 200 && post.code < 300) pushed++;
                    else fail++;
                }
            }
            return "File: tersinkron (" + server.length() + " di server, "
                    + pushed + " file lokal terkirim"
                    + (fail > 0 ? ", " + fail + " GAGAL" : "")
                    + (skipped > 0 ? ", " + skipped + " dilewati (folder/>64KB)" : "")
                    + ").";
        } catch (Exception e) {
            return "File: GAGAL sinkron /api/files (" + e.getClass().getSimpleName()
                    + ") — file lokal utuh, belum tersinkron.";
        }
    }

    private String syncPermissions() {
        try {
            JSONObject perms = new JSONObject();
            for (String tool : AgentCore.TOOL_NAMES)
                perms.put(tool, AgentCore.normalizePermission(tool,
                        prefs.getString("perm_" + tool, null)));
            JSONObject payload = new JSONObject();
            payload.put("permissions", perms);
            Resp r = request("POST", "/api/permissions", payload);
            if (r.code == 404 || r.code == 405)
                r = request("PUT", "/api/permissions", payload);
            if (r.code >= 200 && r.code < 300)
                return "Izin: terkirim ke /api/permissions (HTTP " + r.code + ").";
            return "Izin: GAGAL kirim /api/permissions HTTP " + r.code
                    + " — izin lokal tetap ditegakkan di HP.";
        } catch (Exception e) {
            return "Izin: GAGAL sinkron /api/permissions ("
                    + e.getClass().getSimpleName()
                    + ") — izin lokal tetap ditegakkan di HP.";
        }
    }

    private void avatarSync(final boolean upload) {
        if (!backendReady()) {
            syncStatus.setText("Belum sinkron avatar: isi URL backend + token di Pengaturan.");
            return;
        }
        setStatus(upload ? "Unggah avatar ke /avatar …" : "Unduh avatar dari /avatar …");
        new Thread(() -> {
            final String result = upload ? avatarUpload() : avatarDownload();
            ui.post(() -> {
                syncStatus.setText(result);
                AvatarStore.apply(PanelActivity.this, headerAvatar);
                showTab(tab);
            });
        }).start();
    }

    private String avatarUpload() {
        try {
            if (!AvatarStore.hasCustom(this))
                return "Avatar: tidak ada avatar kustom untuk diunggah.";
            String b64 = Base64.encodeToString(
                    AvatarStore.readBytes(this), Base64.NO_WRAP);
            JSONObject payload = new JSONObject();
            // 26.0 field yang dibaca backend (akar 400 lama: mime/base64/
            // dataUrl saja tidak dikenal backend 25.0).
            payload.put("contentType", "image/jpeg");
            payload.put("dataBase64", b64);
            payload.put("image", "data:image/jpeg;base64," + b64);
            payload.put("mime", "image/jpeg");
            payload.put("base64", b64);
            payload.put("dataUrl", "data:image/jpeg;base64," + b64);
            Resp r = request("POST", "/avatar", payload);
            if (r.code == 404 || r.code == 405)
                r = request("PUT", "/avatar", payload);
            if (r.code >= 200 && r.code < 300)
                return "Avatar: terunggah ke /avatar (HTTP " + r.code + ").";
            String detail = "";
            try { detail = new JSONObject(r.body).optString("error", ""); }
            catch (Exception ignored) { }
            return "Avatar: GAGAL unggah /avatar HTTP " + r.code
                    + (detail.length() > 0 ? " (" + detail + ")" : "")
                    + " — avatar lokal tetap tersimpan.";
        } catch (Exception e) {
            return "Avatar: GAGAL unggah /avatar (" + e.getClass().getSimpleName()
                    + ") — avatar lokal tetap tersimpan.";
        }
    }

    private String avatarDownload() {
        try {
            Resp r = request("GET", "/avatar", null);
            if (r.code < 200 || r.code >= 300)
                return "Avatar: GAGAL unduh /avatar HTTP " + r.code + ".";
            if (r.contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
                // 18.0: SVG / byte tak terbaca -> fallback avatar lokal bawaan,
                // bukan error. Backend 18.0 kirim PNG valid di /avatar.
                if (r.contentType.toLowerCase(Locale.ROOT).contains("svg"))
                    return "Avatar: server kirim SVG, pakai avatar lokal bawaan.";
                try {
                    AvatarStore.saveBytes(this, r.bytes);
                } catch (Exception bad) {
                    return "Avatar: gambar server tidak terbaca, pakai avatar lokal bawaan.";
                }
                return "Avatar: terunduh dari /avatar dan tersimpan lokal.";
            }
            JSONObject o = new JSONObject(r.body);
            String data = "";
            for (String key : new String[]{"dataUrl", "base64", "avatar", "image", "url"}) {
                data = o.optString(key, "");
                if (data.length() > 0) break;
            }
            if (data.length() == 0)
                return "Avatar: respons /avatar tidak berisi gambar — tidak diubah.";
            int comma = data.indexOf(',');
            if (data.startsWith("data:") && comma >= 0) data = data.substring(comma + 1);
            try {
                AvatarStore.saveBytes(this, Base64.decode(data, Base64.DEFAULT));
            } catch (Exception bad) {
                return "Avatar: gambar server tidak terbaca, pakai avatar lokal bawaan.";
            }
            return "Avatar: terunduh dari /avatar dan tersimpan lokal.";
        } catch (Exception e) {
            return "Avatar: GAGAL unduh /avatar (" + e.getClass().getSimpleName()
                    + (e.getMessage() != null ? ": " + e.getMessage() : "") + ").";
        }
    }
}
