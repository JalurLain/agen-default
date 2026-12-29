package id.agendefault.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Environment;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Pengaturan layar penuh Agen Default: backend server (mesin agen: URL +
 * pairing token + tes koneksi /health), tema, warna aksen, ukuran teks,
 * provider/model/temperature, mode agen, system prompt pengguna, pengelola
 * memori persisten. Semua tersimpan lokal di HP.
 */
public class SettingsActivity extends Activity {

    private SharedPreferences prefs;
    private boolean dark = true;
    private int cBg, cSurface, cText, cMuted, cAccent;
    private Typeface fontRegular = Typeface.DEFAULT;
    private Typeface fontSemi = Typeface.DEFAULT_BOLD;

    private Spinner themeSp, accentSp, modelSp, reasoningSp, nvidiaModelSp;
    private EditText baseF, keyF, customF, sysF, backendUrlF, backendTokenF, pairingF, backendKeyF;
    private EditText nvidiaKeyF, youKeyF;
    private TextView nvidiaResult;
    private TextView backendResult;
    private TextView updateResult, pushResult;
    private Button downloadUpdateBtn;
    private String pendingApkUrl = "", pendingVersionName = "";
    private SeekBar tempBar, sizeBar;
    private Switch notifSw, agentSw, ttsSw, ttsAlwaysSw;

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
        cText = dark ? Theme.TEXT_DARK : Theme.TEXT_LIGHT;
        cMuted = dark ? Theme.MUTED_DARK : Theme.MUTED_LIGHT;
        cAccent = MainActivity.ACCENT_COLORS[0];
        String accentName = prefs.getString("accent", "Tanah liat");
        for (int i = 0; i < MainActivity.ACCENTS.length; i++)
            if (MainActivity.ACCENTS[i].equals(accentName)) cAccent = MainActivity.ACCENT_COLORS[i];
        getWindow().setStatusBarColor(cBg);
        getWindow().setNavigationBarColor(cBg);
        setContentView(buildUi());
        // 23.0: backend sudah terhubung -> daftarkan token push placeholder.
        if (prefs.getString("backendUrl", "").trim().length() > 0
                && prefs.getString("backendToken", "").trim().length() > 0)
            registerPushPlaceholder(false);
    }

    private int dialogTheme() {
        return dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String value, float size, int color, boolean semi) {
        TextView t = new TextView(this);
        t.setText(Markdown.render(value));
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(semi ? fontSemi : fontRegular);
        return t;
    }

    private TextView section(String title) {
        TextView t = text(title.toUpperCase(Locale.ROOT), 12, cAccent, true);
        t.setPadding(dp(4), dp(22), 0, dp(8));
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(cSurface, 20));
        c.setPadding(dp(18), dp(14), dp(18), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(4));
        c.setLayoutParams(lp);
        return c;
    }

    private TextView label(String s) {
        TextView t = text(s, 14, cText, true);
        t.setPadding(0, dp(12), 0, dp(4));
        return t;
    }

    private TextView hint(String s) {
        TextView t = text(s, 12, cMuted, false);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private EditText field(String hintText, String value, boolean password, int minLines) {
        EditText e = new EditText(this);
        e.setHint(hintText);
        e.setHintTextColor(cMuted);
        e.setText(value);
        e.setTextColor(cText);
        e.setTextSize(14);
        e.setTypeface(fontRegular);
        e.setBackground(rounded(dark ? Color.rgb(34, 43, 60) : Color.rgb(235, 236, 240), 12));
        e.setPadding(dp(14), dp(11), dp(14), dp(11));
        e.setMinLines(minLines);
        if (password) {
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        } else if (minLines > 1) {
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            e.setGravity(Gravity.TOP | Gravity.START);
        }
        return e;
    }

    private Spinner spinner(String[] items, String current) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item, items) {
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                TextView v = (TextView) super.getView(pos, convert, parent);
                v.setTextColor(cText);
                v.setTypeface(fontRegular);
                return v;
            }
            @Override public View getDropDownView(int pos, View convert, ViewGroup parent) {
                TextView v = (TextView) super.getDropDownView(pos, convert, parent);
                v.setTextColor(cText);
                v.setBackgroundColor(cSurface);
                v.setTypeface(fontRegular);
                v.setPadding(dp(16), dp(14), dp(16), dp(14));
                return v;
            }
        };
        sp.setAdapter(adapter);
        for (int i = 0; i < items.length; i++) if (items[i].equals(current)) sp.setSelection(i);
        sp.setBackground(rounded(dark ? Color.rgb(34, 43, 60) : Color.rgb(235, 236, 240), 12));
        sp.setPadding(dp(10), dp(6), dp(10), dp(6));
        return sp;
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8), dp(10), dp(16), dp(6));
        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_back);
        back.setColorFilter(cText);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setContentDescription("Kembali");
        int pad = dp(10);
        back.setPadding(pad, pad, pad, pad);
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        back.setOnClickListener(v -> { save(); finish(); });
        header.addView(back);
        ImageView headerAvatar = new ImageView(this);
        AvatarStore.apply(this, headerAvatar);
        headerAvatar.setContentDescription("Avatar Agen Default");
        LinearLayout.LayoutParams headerAvatarLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        headerAvatarLp.setMargins(0, 0, dp(10), 0);
        headerAvatar.setLayoutParams(headerAvatarLp);
        header.addView(headerAvatar);
        TextView title = text("Pengaturan", 20, cText, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);
        Button saveBtn = new Button(this);
        saveBtn.setText("Simpan");
        saveBtn.setAllCaps(false);
        saveBtn.setTypeface(fontSemi);
        saveBtn.setTextColor(Color.WHITE);
        saveBtn.setBackground(rounded(cAccent, 14));
        saveBtn.setPadding(dp(20), 0, dp(20), 0);
        saveBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
        saveBtn.setOnClickListener(v -> { save(); finish(); });
        header.addView(saveBtn);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16), dp(4), dp(16), dp(32));

        form.addView(section("Tampilan"));
        LinearLayout lookCard = card();
        lookCard.addView(label("Tema"));
        themeSp = spinner(MainActivity.THEMES, prefs.getString("theme", "Gelap"));
        lookCard.addView(themeSp);
        lookCard.addView(label("Warna aksen"));
        accentSp = spinner(MainActivity.ACCENTS, prefs.getString("accent", "Tanah liat"));
        lookCard.addView(accentSp);
        final float curSize = prefs.getFloat("textSize", 15f);
        final TextView sizeLabel = label("Ukuran teks pesan: " + Math.round(curSize) + " sp");
        lookCard.addView(sizeLabel);
        sizeBar = new SeekBar(this);
        sizeBar.setMax(6);
        sizeBar.setProgress(Math.round(curSize) - 13);
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                sizeLabel.setText("Ukuran teks pesan: " + (progress + 13) + " sp");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        lookCard.addView(sizeBar);
        form.addView(lookCard);

        form.addView(section("Backend server — mesin agen"));
        LinearLayout backendCard = card();
        LinearLayout backendHead = new LinearLayout(this);
        backendHead.setOrientation(LinearLayout.HORIZONTAL);
        backendHead.setGravity(Gravity.CENTER_VERTICAL);
        ImageView backendAvatar = new ImageView(this);
        AvatarStore.apply(this, backendAvatar);
        backendAvatar.setContentDescription("Avatar Agen Default");
        backendAvatar.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        backendHead.addView(backendAvatar);
        LinearLayout backendHeadText = new LinearLayout(this);
        backendHeadText.setOrientation(LinearLayout.VERTICAL);
        backendHeadText.setPadding(dp(12), 0, 0, 0);
        backendHeadText.addView(text("Agen Default di server", 15, cText, true));
        backendHeadText.addView(text("Model via API, tool loop server, konektor, avatar agen. "
                + "Bila terhubung, chat jalan ke backend ini.", 12, cMuted, false));
        backendHead.addView(backendHeadText);
        backendCard.addView(backendHead);
        backendCard.addView(label("URL backend"));
        backendUrlF = field("https://… (backend agen di server)",
                prefs.getString("backendUrl", ""), false, 1);
        backendCard.addView(backendUrlF);
        backendCard.addView(label("Pairing token"));
        backendTokenF = field("Token pairing dari backend server",
                prefs.getString("backendToken", ""), true, 1);
        backendCard.addView(backendTokenF);
        backendCard.addView(hint("Tersimpan lokal di HP ini; dikirim hanya ke backend server "
                + "sebagai Authorization Bearer. Kosongkan URL untuk mode provider/mock lokal."));
        final Button testBtn = new Button(this);
        testBtn.setText("Tes koneksi");
        testBtn.setAllCaps(false);
        testBtn.setTypeface(fontSemi);
        testBtn.setTextColor(Color.WHITE);
        testBtn.setBackground(rounded(cAccent, 14));
        LinearLayout.LayoutParams testLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        testLp.setMargins(0, dp(14), 0, 0);
        testBtn.setLayoutParams(testLp);
        testBtn.setOnClickListener(v -> testBackend(testBtn));
        backendCard.addView(testBtn);
        String storedWarning = prefs.getString("backendWarning", "");
        backendResult = hint(storedWarning.length() > 0 ? storedWarning
                : prefs.getString("backendVersion", "").length() > 0
                ? "Backend " + prefs.getString("backendVersion", "")
                    + " · " + prefs.getString("backendUrl", "")
                    + "\nMedia: " + (prefs.getBoolean("backendMediaConfigured", false)
                        ? prefs.getString("backendMediaProvider", "") + " "
                            + prefs.getString("backendMediaModel", "")
                        : "TIDAK terkonfigurasi")
                    + "\nInstance: " + prefs.getString("backendInstanceId", "-")
                    + " · mulai " + prefs.getString("backendStartedAt", "-")
                : prefs.getString("backendModel", "").length() > 0
                ? "Terakhir terhubung: model " + prefs.getString("backendModel", "")
                : "Belum dites. Isi URL + token, lalu Tes koneksi.");
        if (storedWarning.length() > 0)
            backendResult.setTextColor(Color.rgb(220, 38, 38));
        backendResult.setTextIsSelectable(true);
        backendCard.addView(backendResult);
        backendCard.addView(label("Pairing sekali isi (tempel link dari print-pairing.sh)"));
        pairingF = field("agen-default://pair?url=…&token=…", "", false, 1);
        backendCard.addView(pairingF);
        final Button pairBtn = new Button(this);
        pairBtn.setText("Pasang pairing");
        pairBtn.setAllCaps(false);
        pairBtn.setTypeface(fontSemi);
        pairBtn.setTextColor(cText);
        pairBtn.setBackground(rounded(dark ? Color.rgb(34, 43, 60) : Color.rgb(235, 236, 240), 14));
        LinearLayout.LayoutParams pairLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        pairLp.setMargins(0, dp(10), 0, 0);
        pairBtn.setLayoutParams(pairLp);
        pairBtn.setOnClickListener(v -> {
            String[] pair = AgentCore.parsePairing(pairingF.getText().toString());
            if (pair == null) {
                backendResult.setText("Pairing tidak valid. Tempel link agen-default://pair?… dari server.");
                return;
            }
            backendUrlF.setText(pair[0]);
            backendTokenF.setText(pair[1]);
            prefs.edit().putString("backendUrl", pair[0])
                    .putString("backendToken", pair[1]).apply();
            NotifyJobService.schedule(this);
            backendResult.setText("Pairing terpasang: " + pair[0] + "\nKetuk Tes koneksi untuk verifikasi.");
        });
        backendCard.addView(pairBtn);
        backendCard.addView(label("API key model backend (sekali isi)"));
        backendKeyF = field("Key disimpan di .env server, bukan di HP", "", true, 1);
        backendCard.addView(backendKeyF);
        final Button keyBtn = new Button(this);
        keyBtn.setText("Simpan key ke backend + tes model");
        keyBtn.setAllCaps(false);
        keyBtn.setTypeface(fontSemi);
        keyBtn.setTextColor(Color.WHITE);
        keyBtn.setBackground(rounded(cAccent, 14));
        LinearLayout.LayoutParams keyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        keyLp.setMargins(0, dp(10), 0, 0);
        keyBtn.setLayoutParams(keyLp);
        keyBtn.setOnClickListener(v -> saveBackendKey(keyBtn));
        backendCard.addView(keyBtn);
        form.addView(backendCard);

        form.addView(section("Otak (provider pilihanmu)"));
        LinearLayout brainCard = card();
        brainCard.addView(presetButton("✦ Pakai AI Studio (Gemini) — sekali ketuk",
                "aistudio", "AI Studio", MainActivity.AISTUDIO_BASE, MainActivity.AISTUDIO_MODEL));
        brainCard.addView(presetButton("✦ Pakai Quotum — sekali ketuk",
                "quotum", "Quotum", MainActivity.QUOTUM_BASE, MainActivity.QUOTUM_MODEL));
        brainCard.addView(presetButton("✦ Pakai Inferaft — sekali ketuk",
                "inferaft", "Inferaft", MainActivity.INFERAFT_BASE, MainActivity.INFERAFT_MODEL));
        brainCard.addView(presetButton("✦ Pakai NVIDIA NIM — sekali ketuk",
                "nvidia", "NVIDIA NIM", MainActivity.NVIDIA_BASE, MainActivity.NVIDIA_MODEL));
        brainCard.addView(hint("Endpoint + model preset terisi otomatis (AI Studio: "
                + MainActivity.AISTUDIO_MODEL + "; Quotum: " + MainActivity.QUOTUM_MODEL
                + "; Inferaft: " + MainActivity.INFERAFT_MODEL
                + "; NVIDIA NIM: " + MainActivity.NVIDIA_MODEL
                + "). Kamu cuma tempel API key provider itu di bawah, lalu Simpan. "
                + "Key yang sama juga bisa disimpan ke backend lewat kartu Backend di atas — "
                + "preset yang aktif (base + model) ikut terkirim ke backend."));
        brainCard.addView(label("Base URL (OpenAI-compatible)"));
        baseF = field(MainActivity.DEFAULT_BASE,
                prefs.getString("baseUrl", MainActivity.DEFAULT_BASE), false, 1);
        brainCard.addView(baseF);
        brainCard.addView(hint("Default Vaaya gratis. Ganti ke provider apa pun yang OpenAI-compatible."));
        brainCard.addView(label("API key"));
        keyF = field("Kosong = mode mock offline", prefs.getString("apiKey", ""), true, 1);
        brainCard.addView(keyF);
        brainCard.addView(hint("Tersimpan lokal di HP ini saja, tidak dikirim ke mana pun selain provider pilihanmu."));
        brainCard.addView(label("Model"));
        modelSp = spinner(MainActivity.MODELS, prefs.getString("model", MainActivity.DEFAULT_MODEL));
        brainCard.addView(modelSp);
        brainCard.addView(label("Model custom (menimpa pilihan di atas bila diisi)"));
        customF = field("mis. provider/model-apa-saja", prefs.getString("customModel", ""), false, 1);
        brainCard.addView(customF);
        final float curTemp = prefs.getFloat("temperature", 0.7f);
        final TextView tempLabel = label("Temperature: " + String.format(Locale.ROOT, "%.2f", curTemp));
        brainCard.addView(tempLabel);
        tempBar = new SeekBar(this);
        tempBar.setMax(200);
        tempBar.setProgress(Math.round(curTemp * 100));
        tempBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                tempLabel.setText("Temperature: " + String.format(Locale.ROOT, "%.2f", progress / 100f));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        brainCard.addView(tempBar);
        brainCard.addView(hint("Rendah = jawaban stabil, tinggi = lebih kreatif."));
        brainCard.addView(label("Reasoning effort (seberapa dalam model mikir)"));
        String[] reasoningItems = {"Default backend", "low", "medium", "high", "max"};
        String curReasoning = prefs.getString("reasoningEffort", "");
        reasoningSp = spinner(reasoningItems,
                curReasoning.length() == 0 ? "Default backend" : curReasoning);
        brainCard.addView(reasoningSp);
        brainCard.addView(hint("max = mikir paling dalam, lebih teliti tapi lebih lambat "
                + "dan boros token. Diteruskan ke backend dan provider langsung."));
        form.addView(brainCard);

        // 26.0: NVIDIA NIM fallback ketiga + You.com search_web.
        form.addView(section("Cadangan NVIDIA NIM + Pencarian You.com"));
        LinearLayout nvCard = card();
        nvCard.addView(hint("NVIDIA NIM jadi otak cadangan KETIGA di backend: "
                + "Inferaft (utama) → Quotum (cadangan) → NVIDIA NIM. "
                + "Isi API key NVIDIA di sini, pilih model, lalu simpan ke backend "
                + "(key tersimpan di .env server, tidak ditampilkan lagi). "
                + "You.com dipakai tool search_web bila key-nya terisi; kosong = "
                + "fallback DuckDuckGo berlabel jujur."));
        nvCard.addView(label("API key NVIDIA NIM"));
        nvidiaKeyF = field("Key NVIDIA (nvapi-…), tersimpan aman",
                prefs.getString("nvidiaApiKey", ""), true, 1);
        nvCard.addView(nvidiaKeyF);
        nvCard.addView(label("Model NVIDIA NIM"));
        nvidiaModelSp = spinner(MainActivity.NVIDIA_MODELS,
                prefs.getString("nvidiaModel", MainActivity.NVIDIA_MODEL));
        nvCard.addView(nvidiaModelSp);
        nvCard.addView(label("API key You.com (search_web)"));
        youKeyF = field("Key You.com, tersimpan aman",
                prefs.getString("youApiKey", ""), true, 1);
        nvCard.addView(youKeyF);
        final Button nvBtn = new Button(this);
        nvBtn.setText("Simpan NVIDIA + You.com ke backend");
        nvBtn.setAllCaps(false);
        nvBtn.setTypeface(fontSemi);
        nvBtn.setTextColor(Color.WHITE);
        nvBtn.setBackground(rounded(cAccent, 14));
        LinearLayout.LayoutParams nvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        nvLp.setMargins(0, dp(14), 0, 0);
        nvBtn.setLayoutParams(nvLp);
        nvBtn.setOnClickListener(v -> saveNvidiaYou(nvBtn));
        nvCard.addView(nvBtn);
        nvidiaResult = hint(prefs.getBoolean("backendNvidiaConfigured", false)
                ? "Backend: NVIDIA NIM terkonfigurasi · model "
                    + prefs.getString("backendNvidiaModel", MainActivity.NVIDIA_MODEL)
                : "Belum tersimpan ke backend. Isi key lalu ketuk tombol di atas.");
        nvidiaResult.setTextIsSelectable(true);
        nvCard.addView(nvidiaResult);
        form.addView(nvCard);

        form.addView(section("Agen"));
        LinearLayout agentCard = card();
        agentSw = new Switch(this);
        agentSw.setText("Mode agen (tool loop + memori)");
        agentSw.setTextColor(cText);
        agentSw.setTypeface(fontSemi);
        agentSw.setChecked(prefs.getBoolean("agentMode", true));
        agentCard.addView(agentSw);
        agentCard.addView(hint("Plan→tool→observe maks " + AgentCore.MAX_STEPS
                + " langkah. Shell dan tulis file selalu minta izinmu dulu; perintah berbahaya diblokir."));
        notifSw = new Switch(this);
        notifSw.setText("Notifikasi selesai menjawab");
        notifSw.setTextColor(cText);
        notifSw.setTypeface(fontSemi);
        notifSw.setChecked(prefs.getBoolean("notifyDone", false));
        LinearLayout.LayoutParams notifLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        notifLp.setMargins(0, dp(14), 0, 0);
        notifSw.setLayoutParams(notifLp);
        agentCard.addView(notifSw);
        // 25.0 TTS terkendali.
        ttsSw = new Switch(this);
        ttsSw.setText("Suara balasan (TTS)");
        ttsSw.setTextColor(cText);
        ttsSw.setTypeface(fontSemi);
        ttsSw.setChecked(prefs.getBoolean("ttsOn", true));
        LinearLayout.LayoutParams ttsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ttsLp.setMargins(0, dp(14), 0, 0);
        ttsSw.setLayoutParams(ttsLp);
        agentCard.addView(ttsSw);
        agentCard.addView(hint("Default: hanya balas suara bila kamu input pakai suara. "
                + "Tombol Stop suara muncul saat bicara."));
        ttsAlwaysSw = new Switch(this);
        ttsAlwaysSw.setText("Selalu balas suara (walau input teks)");
        ttsAlwaysSw.setTextColor(cText);
        ttsAlwaysSw.setTypeface(fontSemi);
        ttsAlwaysSw.setChecked(prefs.getBoolean("ttsAlways", false));
        agentCard.addView(ttsAlwaysSw);
        Button memoryBtn = new Button(this);
        memoryBtn.setText("Kelola memori persisten (" + loadMemory().entries.size() + " catatan)");
        memoryBtn.setAllCaps(false);
        memoryBtn.setTypeface(fontSemi);
        memoryBtn.setTextColor(cText);
        memoryBtn.setBackground(rounded(dark ? Color.rgb(34, 43, 60) : Color.rgb(235, 236, 240), 14));
        LinearLayout.LayoutParams memLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        memLp.setMargins(0, dp(16), 0, 0);
        memoryBtn.setLayoutParams(memLp);
        memoryBtn.setOnClickListener(v -> showMemoryManager(memoryBtn));
        agentCard.addView(memoryBtn);
        form.addView(agentCard);

        form.addView(section("Aturan pengguna (system prompt)"));
        LinearLayout sysCard = card();
        sysCard.addView(hint("Ini aturanmu sendiri di slot system. Ubah sesukamu, agen nurut ini."));
        sysF = field("Aturan pengguna…", prefs.getString("systemPrompt", MainActivity.DEFAULT_SYSTEM), false, 8);
        sysCard.addView(sysF);
        Button resetSys = new Button(this);
        resetSys.setText("Kembalikan aturan bawaan");
        resetSys.setAllCaps(false);
        resetSys.setTypeface(fontSemi);
        resetSys.setTextColor(cText);
        resetSys.setBackground(rounded(dark ? Color.rgb(34, 43, 60) : Color.rgb(235, 236, 240), 14));
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        resetLp.setMargins(0, dp(12), 0, 0);
        resetSys.setLayoutParams(resetLp);
        resetSys.setOnClickListener(v -> sysF.setText(MainActivity.DEFAULT_SYSTEM));
        sysCard.addView(resetSys);
        form.addView(sysCard);

        form.addView(section("Pembaruan & push"));
        LinearLayout updateCard = card();
        updateCard.addView(text("Versi terpasang: " + localVersionName()
                + " (versionCode " + localVersionCode() + ")", 14, cText, true));
        updateCard.addView(hint("Cek update OTA ke backend (/api/update/check). "
                + "Bila ada versi baru, APK diunduh ke folder Downloads lalu "
                + "pemasang Android dibuka — kamu yang menekan Pasang."));
        final Button checkUpdateBtn = new Button(this);
        checkUpdateBtn.setText("Cek update");
        checkUpdateBtn.setAllCaps(false);
        checkUpdateBtn.setTypeface(fontSemi);
        checkUpdateBtn.setTextColor(Color.WHITE);
        checkUpdateBtn.setBackground(rounded(cAccent, 14));
        LinearLayout.LayoutParams cuLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        cuLp.setMargins(0, dp(12), 0, 0);
        checkUpdateBtn.setLayoutParams(cuLp);
        checkUpdateBtn.setOnClickListener(v -> checkUpdate(checkUpdateBtn));
        updateCard.addView(checkUpdateBtn);
        updateResult = hint("Belum dicek.");
        updateResult.setTextIsSelectable(true);
        updateCard.addView(updateResult);
        downloadUpdateBtn = new Button(this);
        downloadUpdateBtn.setText("Unduh & pasang update");
        downloadUpdateBtn.setAllCaps(false);
        downloadUpdateBtn.setTypeface(fontSemi);
        downloadUpdateBtn.setTextColor(Color.WHITE);
        downloadUpdateBtn.setBackground(rounded(cAccent, 14));
        LinearLayout.LayoutParams duLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        duLp.setMargins(0, dp(10), 0, 0);
        downloadUpdateBtn.setLayoutParams(duLp);
        downloadUpdateBtn.setVisibility(View.GONE);
        downloadUpdateBtn.setOnClickListener(v -> downloadAndInstallUpdate());
        updateCard.addView(downloadUpdateBtn);
        updateCard.addView(label("Push (placeholder, bukan FCM)"));
        updateCard.addView(hint("Token placeholder stabil (UUID tersimpan di HP ini) "
                + "didaftarkan ke /api/push/register supaya backend kenal perangkat ini. "
                + "Ini BUKAN token FCM — notifikasi nyata tetap lewat long-poll "
                + "PushService bawaan aplikasi."));
        final Button pushBtn = new Button(this);
        pushBtn.setText("Daftarkan push placeholder sekarang");
        pushBtn.setAllCaps(false);
        pushBtn.setTypeface(fontSemi);
        pushBtn.setTextColor(cText);
        pushBtn.setBackground(rounded(dark ? Color.rgb(34, 43, 60) : Color.rgb(235, 236, 240), 14));
        LinearLayout.LayoutParams puLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        puLp.setMargins(0, dp(10), 0, 0);
        pushBtn.setLayoutParams(puLp);
        pushBtn.setOnClickListener(v -> registerPushPlaceholder(true));
        updateCard.addView(pushBtn);
        pushResult = hint("Token placeholder: " + shortPushToken());
        pushResult.setTextIsSelectable(true);
        updateCard.addView(pushResult);
        form.addView(updateCard);

        form.addView(section("Tentang"));
        LinearLayout aboutCard = card();
        LinearLayout aboutRow = new LinearLayout(this);
        aboutRow.setOrientation(LinearLayout.HORIZONTAL);
        aboutRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        AvatarStore.apply(this, logo);
        logo.setContentDescription("Avatar Agen Default");
        logo.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        aboutRow.addView(logo);
        LinearLayout aboutText = new LinearLayout(this);
        aboutText.setOrientation(LinearLayout.VERTICAL);
        aboutText.setPadding(dp(14), 0, 0, 0);
        aboutText.addView(text("Agen Default " + localVersionName(), 16, cText, true));
        aboutText.addView(text("Native Android, mesin agen di backend server,\n"
                + "nama dan aturan milik pengguna. Tanpa aturan/server Muse atau GPT. Font Inter (OFL).", 12, cMuted, false));
        aboutRow.addView(aboutText);
        aboutCard.addView(aboutRow);
        form.addView(aboutCard);

        scroll.addView(form);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(scroll);
        return root;
    }


    /** Tombol preset sekali ketuk: isi base + model, simpan penanda preset. */
    private Button presetButton(String label, final String presetId, final String presetName,
                                final String base, final String model) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(fontSemi);
        b.setTextColor(Color.WHITE);
        b.setBackground(rounded(cAccent, 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        lp.setMargins(0, dp(4), 0, dp(8));
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> {
            // Field dibuat sesudah tombol; saat diketuk semuanya sudah ada.
            if (baseF != null) baseF.setText(base);
            if (customF != null) customF.setText(model);
            if (modelSp != null) for (int i = 0; i < MainActivity.MODELS.length; i++)
                if (model.equals(MainActivity.MODELS[i])) modelSp.setSelection(i);
            prefs.edit().putString("baseUrl", base)
                    .putString("model", model)
                    .putString("customModel", model)
                    .putString("providerPreset", presetId)
                    .putString("presetBase", base)
                    .putString("presetModel", model).apply();
            if (keyF != null) keyF.requestFocus();
            Toast.makeText(this, "Preset " + presetName + " aktif — tempel API key lalu Simpan",
                    Toast.LENGTH_LONG).show();
        });
        return b;
    }

    /** Id preset untuk base yang dikenal; null bila base manual/bukan preset. */
    private static String presetIdForBase(String base) {
        if (base == null) return null;
        String b = base.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        if (MainActivity.AISTUDIO_BASE.equals(b)) return "aistudio";
        if (MainActivity.QUOTUM_BASE.equals(b)) return "quotum";
        if (MainActivity.INFERAFT_BASE.equals(b)) return "inferaft";
        if (MainActivity.NVIDIA_BASE.equals(b)) return "nvidia";
        return null;
    }

    private static String readAllText(InputStream in) {
        if (in == null) return "";
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    private static String jsonText(JSONObject o, String field) {
        Object v = o.opt(field);
        return v == null || JSONObject.NULL.equals(v) ? "" : String.valueOf(v);
    }

    /** Link pairing yang ditempel tapi belum diketuk "Pasang pairing" tetap dipakai. */
    private void applyPastedPairing() {
        if (pairingF == null) return;
        String[] pair = AgentCore.parsePairing(pairingF.getText().toString());
        if (pair == null) return;
        backendUrlF.setText(pair[0]);
        backendTokenF.setText(pair[1]);
    }

    /** GET {backend}/health dan tampilkan hasilnya apa adanya. */
    private void testBackend(final Button testBtn) {
        applyPastedPairing();
        String url = backendUrlF.getText().toString().trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        final String base = url;
        final String token = backendTokenF.getText().toString().trim();
        if (base.length() == 0) {
            backendResult.setText("Isi URL backend server dulu, baru Tes koneksi.");
            return;
        }
        testBtn.setEnabled(false);
        testBtn.setText("Menguji koneksi…");
        backendResult.setText("GET " + base + "/health …");
        new Thread(() -> {
            String result;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(base + "/health").openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Accept", "application/json");
                if (token.length() > 0)
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                int code = conn.getResponseCode();
                String body = readAllText(code >= 200 && code < 300
                        ? conn.getInputStream() : conn.getErrorStream());
                if (code < 200 || code >= 300) {
                    result = "Gagal: HTTP " + code + (body.length() > 0 ? " — " + body : "");
                } else {
                    JSONObject o = new JSONObject(body);
                    StringBuilder sb = new StringBuilder();
                    sb.append(o.optBoolean("ok", false) ? "✅ Terhubung" : "⚠️ Backend menjawab, ok=false");
                    sb.append("\nURL backend aktif: ").append(base);
                    if (jsonText(o, "name").length() > 0) sb.append("\nNama: ").append(jsonText(o, "name"));
                    sb.append("\nVersi backend: ")
                      .append(jsonText(o, "version").length() > 0
                              ? jsonText(o, "version") : "? (backend lama?)");
                    sb.append("\nInstance: ")
                      .append(jsonText(o, "instanceId").length() > 0
                              ? jsonText(o, "instanceId") : "- (backend <25.0)");
                    sb.append("\nMulai: ")
                      .append(jsonText(o, "startedAt").length() > 0
                              ? jsonText(o, "startedAt") : "-");
                    // 25.0 status media provider/model, merah bila kosong.
                    JSONObject media = o.optJSONObject("media");
                    boolean mediaConfigured = media != null
                            ? media.optBoolean("configured", false)
                            : o.optBoolean("mediaProviderConfigured", false);
                    String mediaProvider = media == null ? "" : jsonText(media, "provider");
                    String mediaModel = media == null ? "" : jsonText(media, "videoModel");
                    if (mediaConfigured) {
                        sb.append("\n🎬 Media provider: ")
                          .append(mediaProvider.length() > 0 ? mediaProvider : "?")
                          .append(" · model video ")
                          .append(mediaModel.length() > 0 ? mediaModel : "?");
                        String imgModel = media == null ? "" : jsonText(media, "imageModel");
                        sb.append("\n🖼 Model gambar: ")
                          .append(imgModel.length() > 0 ? imgModel
                                  : "belum (isi MEDIA_IMAGE_MODEL=agnes-image-2.5-flash)");
                    } else {
                        sb.append("\n🔴 Media provider: TIDAK terkonfigurasi")
                          .append(" — video TIDAK akan jadi MP4 Agnes; backend 25.0")
                          .append(" akan error jujur, backend lama bisa mengeluarkan GIF.");
                    }
                    String warning = MainActivity.backendWarningFor(
                            jsonText(o, "version"), mediaConfigured, base);
                    if (warning.length() > 0) sb.append("\n").append(warning);
                    // Simpan identitas untuk banner chat (URL/token hanya
                    // disimpan bila auth terbukti, di bawah).
                    prefs.edit()
                            .putString("backendVersion", jsonText(o, "version"))
                            .putString("backendInstanceId", jsonText(o, "instanceId"))
                            .putString("backendStartedAt", jsonText(o, "startedAt"))
                            .putBoolean("backendMediaConfigured", mediaConfigured)
                            .putString("backendMediaProvider", mediaProvider)
                            .putString("backendMediaModel", mediaModel)
                            .putString("backendWarning", warning)
                            .apply();
                    if (jsonText(o, "model").length() > 0) sb.append("\nModel: ").append(jsonText(o, "model"));
                    sb.append("\nProvider terkonfigurasi: ")
                            .append(o.optBoolean("providerConfigured", false) ? "ya" : "belum");
                    Object tools = o.opt("tools");
                    if (tools instanceof JSONArray) {
                        JSONArray arr = (JSONArray) tools;
                        StringBuilder names = new StringBuilder();
                        for (int i = 0; i < arr.length(); i++) {
                            if (i > 0) names.append(", ");
                            names.append(String.valueOf(arr.opt(i)));
                        }
                        sb.append("\nTools (").append(arr.length()).append("): ").append(names);
                    } else if (tools != null && !JSONObject.NULL.equals(tools)) {
                        sb.append("\nTools: ").append(String.valueOf(tools));
                    }
                    Object fallbacks = o.opt("fallbacks");
                    if (fallbacks != null && !JSONObject.NULL.equals(fallbacks))
                        sb.append("\nFallbacks: ").append(String.valueOf(fallbacks));
                    // /health publik: "Terhubung" saja TIDAK membuktikan token benar.
                    // Verifikasi pairing token ke endpoint ber-auth sebelum menyimpan.
                    boolean authOk = false;
                    String authNote;
                    if (token.length() == 0) {
                        authNote = "\n⚠️ Pairing token kosong — chat backend pasti 401. "
                                + "Tempel link pairing sekali isi di bawah.";
                    } else {
                        HttpURLConnection ac = null;
                        try {
                            ac = (HttpURLConnection) new URL(base + "/auth/check").openConnection();
                            ac.setRequestMethod("GET");
                            ac.setConnectTimeout(15000);
                            ac.setReadTimeout(20000);
                            ac.setRequestProperty("Authorization", "Bearer " + token);
                            int acode = ac.getResponseCode();
                            if (acode >= 200 && acode < 300) {
                                authOk = true;
                                authNote = "\nPairing token: diterima ✅ (chat backend siap)";
                            } else {
                                authNote = "\n❌ Pairing token DITOLAK backend (HTTP " + acode
                                        + "). Backend hidup, tapi token ini bukan token server. "
                                        + "Cetak ulang link pairing di server (print-pairing.sh) "
                                        + "lalu tempel sekali isi di bawah.";
                            }
                        } catch (Exception ae) {
                            authNote = "\n⚠️ Cek token gagal: " + ae.getClass().getSimpleName()
                                    + (ae.getMessage() != null ? " — " + ae.getMessage() : "");
                        } finally {
                            if (ac != null) ac.disconnect();
                        }
                    }
                    result = sb.toString() + authNote;
                    if (authOk) {
                        // Hanya simpan URL/token/model bila token terbukti diterima,
                        // supaya token salah tidak menimpa pairing yang sudah benar.
                        prefs.edit()
                                .putString("backendUrl", base)
                                .putString("backendToken", token)
                                .putString("backendModel", jsonText(o, "model"))
                                .apply();
                        runOnUiThread(() -> registerPushPlaceholder(false));
                    }
                }
            } catch (Exception e) {
                result = "Gagal: " + e.getClass().getSimpleName()
                        + (e.getMessage() != null ? " — " + e.getMessage() : "");
            } finally {
                if (conn != null) conn.disconnect();
            }
            final String shown = result;
            runOnUiThread(() -> {
                backendResult.setText(shown);
                backendResult.setTextColor(
                        prefs.getString("backendWarning", "").length() > 0
                                && shown.contains("🔴")
                        ? Color.rgb(220, 38, 38) : cMuted);
                testBtn.setEnabled(true);
                testBtn.setText("Tes koneksi");
            });
        }).start();
    }

    /** 26.0 POST /config/model {nvidiaApiKey,nvidiaModel,youApiKey} ke backend sendiri. */
    private void saveNvidiaYou(final Button btn) {
        final String base = backendBaseFromFields();
        final String token = backendTokenFromFields();
        final String nvKey = nvidiaKeyF.getText().toString().trim();
        final String nvModel = String.valueOf(nvidiaModelSp.getSelectedItem());
        final String youKey = youKeyF.getText().toString().trim();
        // Selalu simpan lokal dulu (prefs privat HP) walau backend belum siap.
        prefs.edit().putString("nvidiaApiKey", nvKey)
                .putString("nvidiaModel", nvModel)
                .putString("youApiKey", youKey).apply();
        if (base.length() == 0 || token.length() == 0) {
            nvidiaResult.setText("Tersimpan lokal di HP. Isi URL backend + pairing "
                    + "token di kartu Backend, lalu ketuk lagi untuk simpan ke server.");
            return;
        }
        if (nvKey.length() == 0 && youKey.length() == 0) {
            nvidiaResult.setText("Isi API key NVIDIA dan/atau You.com dulu.");
            return;
        }
        btn.setEnabled(false);
        btn.setText("Menyimpan ke backend…");
        new Thread(() -> {
            String result;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(base + "/config/model").openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Content-Type", "application/json");
                JSONObject payload = new JSONObject();
                if (nvKey.length() > 0) payload.put("nvidiaApiKey", nvKey);
                payload.put("nvidiaModel", nvModel);
                payload.put("nvidiaBaseUrl", MainActivity.NVIDIA_BASE);
                if (youKey.length() > 0) payload.put("youApiKey", youKey);
                conn.getOutputStream().write(
                        payload.toString().getBytes(StandardCharsets.UTF_8));
                int code = conn.getResponseCode();
                String body = readAllText(code >= 200 && code < 300
                        ? conn.getInputStream() : conn.getErrorStream());
                if (code < 200 || code >= 300) {
                    result = "Gagal simpan ke backend: HTTP " + code + " — " + body
                            + " (key tetap tersimpan lokal di HP)";
                } else {
                    JSONObject o = new JSONObject(body);
                    JSONObject nv = o.optJSONObject("nvidia");
                    JSONObject search = o.optJSONObject("search");
                    boolean nvOk = nv != null && nv.optBoolean("configured", false);
                    boolean youOk = search != null
                            && search.optBoolean("youConfigured", false);
                    prefs.edit().putBoolean("backendNvidiaConfigured", nvOk)
                            .putString("backendNvidiaModel", nvModel)
                            .putBoolean("backendYouConfigured", youOk).apply();
                    result = "✅ Tersimpan di backend (.env server)."
                            + "\nNVIDIA NIM: " + (nvOk
                                ? "terkonfigurasi, fallback ketiga · " + nvModel
                                : "belum terkonfigurasi")
                            + "\nYou.com search_web: " + (youOk
                                ? "terkonfigurasi" : "belum terkonfigurasi");
                }
            } catch (Exception e) {
                result = "Gagal: " + e.getClass().getSimpleName() + " — "
                        + e.getMessage() + " (key tetap tersimpan lokal di HP)";
            } finally {
                if (conn != null) conn.disconnect();
            }
            final String shown = result;
            runOnUiThread(() -> {
                nvidiaResult.setText(shown);
                btn.setEnabled(true);
                btn.setText("Simpan NVIDIA + You.com ke backend");
            });
        }).start();
    }

    /** POST {backend}/config/model {apiKey, test:true} — key hanya ke backend sendiri. */
    private void saveBackendKey(final Button btn) {
        String url = backendUrlF.getText().toString().trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        final String base = url;
        final String token = backendTokenF.getText().toString().trim();
        final String apiKey = backendKeyF.getText().toString().trim();
        if (base.length() == 0 || token.length() == 0 || apiKey.length() == 0) {
            backendResult.setText("Isi URL + pairing token + API key dulu.");
            return;
        }
        btn.setEnabled(false);
        btn.setText("Menyimpan + menguji model…");
        new Thread(() -> {
            String result;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(base + "/config/model").openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Content-Type", "application/json");
                JSONObject payload = new JSONObject();
                payload.put("apiKey", apiKey);
                // Preset apa pun yang aktif ikut ke backend: base+model otomatis
                // (AI Studio/Quotum/Inferaft, bukan cuma Gemini). Nilai diambil
                // dari field saat ini supaya edit manual sesudah preset tetap ikut.
                String fieldBase = baseF == null ? "" : baseF.getText().toString().trim();
                while (fieldBase.endsWith("/")) fieldBase = fieldBase.substring(0, fieldBase.length() - 1);
                if (fieldBase.length() == 0) fieldBase = prefs.getString("baseUrl", "");
                String fieldModel = customF == null ? "" : customF.getText().toString().trim();
                if (fieldModel.length() == 0 && modelSp != null && modelSp.getSelectedItem() != null)
                    fieldModel = String.valueOf(modelSp.getSelectedItem());
                if (fieldModel.length() == 0) fieldModel = prefs.getString("presetModel", "");
                boolean presetActive = presetIdForBase(fieldBase) != null
                        || (prefs.getString("providerPreset", "").length() > 0
                                && fieldBase.equals(prefs.getString("presetBase", "")));
                if (presetActive && fieldBase.length() > 0 && fieldModel.length() > 0) {
                    payload.put("base", fieldBase);
                    payload.put("model", fieldModel);
                }
                payload.put("test", true);
                byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
                conn.getOutputStream().write(bytes);
                int code = conn.getResponseCode();
                String body = readAllText(code >= 200 && code < 300
                        ? conn.getInputStream() : conn.getErrorStream());
                if (code < 200 || code >= 300) {
                    result = "Gagal: HTTP " + code + " — " + body;
                } else {
                    JSONObject o = new JSONObject(body);
                    JSONObject probe = o.optJSONObject("probe");
                    if (probe != null && probe.optBoolean("ok", false)) {
                        result = "✅ Model menjawab nyata: " + probe.optString("model", "")
                                + "\nBalasan probe: " + probe.optString("reply", "");
                        prefs.edit().putString("backendModel", probe.optString("model", "")).apply();
                    } else {
                        result = "Key tersimpan, probe gagal: "
                                + (probe != null ? probe.optString("error", body) : body);
                    }
                }
            } catch (Exception e) {
                result = "Gagal: " + e.getClass().getSimpleName() + " — " + e.getMessage();
            } finally {
                if (conn != null) conn.disconnect();
            }
            final String shown = result;
            runOnUiThread(() -> {
                backendResult.setText(shown);
                backendKeyF.setText("");
                btn.setEnabled(true);
                btn.setText("Simpan key ke backend + tes model");
            });
        }).start();
    }


    // ---------- 23.0: update OTA + push placeholder ----------

    private int localVersionCode() {
        try {
            android.content.pm.PackageInfo info =
                    getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28
                    ? (int) info.getLongVersionCode() : info.versionCode;
        } catch (Exception e) {
            return 30;
        }
    }

    private String localVersionName() {
        try {
            String name = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            return name == null ? "26.0" : name;
        } catch (Exception e) {
            return "26.0";
        }
    }

    private String backendBaseFromFields() {
        applyPastedPairing();
        String url = backendUrlF != null ? backendUrlF.getText().toString().trim()
                : prefs.getString("backendUrl", "").trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return url;
    }

    private String backendTokenFromFields() {
        return backendTokenF != null ? backendTokenF.getText().toString().trim()
                : prefs.getString("backendToken", "").trim();
    }

    /** GET /api/update/check?versionCode=N (auth Bearer). */
    private void checkUpdate(final Button btn) {
        final String base = backendBaseFromFields();
        final String token = backendTokenFromFields();
        if (base.length() == 0) {
            updateResult.setText("Isi URL backend dulu — update dicek ke backendmu sendiri.");
            return;
        }
        btn.setEnabled(false);
        btn.setText("Mengecek update…");
        updateResult.setText("GET " + base + "/api/update/check?versionCode="
                + localVersionCode() + " …");
        downloadUpdateBtn.setVisibility(View.GONE);
        new Thread(() -> {
            String result;
            boolean available = false;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(base
                        + "/api/update/check?versionCode=" + localVersionCode())
                        .openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("Accept", "application/json");
                if (token.length() > 0)
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                int code = conn.getResponseCode();
                String body = readAllText(code >= 200 && code < 300
                        ? conn.getInputStream() : conn.getErrorStream());
                if (code < 200 || code >= 300) {
                    result = "Cek update GAGAL: HTTP " + code
                            + (body.length() > 0 ? " — " + body : "");
                } else {
                    JSONObject o = new JSONObject(body);
                    available = o.optBoolean("updateAvailable", false);
                    pendingVersionName = jsonText(o, "versionName");
                    String apkUrl = jsonText(o, "apkUrl");
                    if (apkUrl.length() > 0 && !apkUrl.startsWith("http://")
                            && !apkUrl.startsWith("https://"))
                        apkUrl = base + (apkUrl.startsWith("/") ? apkUrl : "/" + apkUrl);
                    pendingApkUrl = apkUrl;
                    if (available) {
                        StringBuilder sb = new StringBuilder();
                        sb.append("Ada update: versi ")
                                .append(pendingVersionName.length() > 0
                                        ? pendingVersionName : "?")
                                .append(" (versionCode ").append(o.optInt("versionCode", 0))
                                .append("), terpasang ").append(localVersionName())
                                .append(" (").append(localVersionCode()).append(").");
                        String notes = jsonText(o, "notes");
                        if (notes.length() > 0) sb.append("\nCatatan: ").append(notes);
                        if (pendingApkUrl.length() == 0)
                            sb.append("\n⚠️ Backend tidak memberi apkUrl, belum bisa diunduh.");
                        result = sb.toString();
                    } else {
                        result = "Sudah terbaru — versi " + localVersionName()
                                + " (versionCode " + localVersionCode()
                                + ") adalah yang paling baru dari backend.";
                    }
                }
            } catch (Exception e) {
                result = "Cek update GAGAL: " + e.getClass().getSimpleName()
                        + (e.getMessage() != null ? " — " + e.getMessage() : "");
            } finally {
                if (conn != null) conn.disconnect();
            }
            final String shown = result;
            final boolean showDownload = available && pendingApkUrl.length() > 0;
            runOnUiThread(() -> {
                updateResult.setText(shown);
                downloadUpdateBtn.setVisibility(showDownload ? View.VISIBLE : View.GONE);
                btn.setEnabled(true);
                btn.setText("Cek update");
            });
        }).start();
    }

    /** Unduh APK update via DownloadManager ke Downloads, lalu buka pemasang. */
    private void downloadAndInstallUpdate() {
        if (pendingApkUrl.length() == 0) {
            updateResult.setText("Belum ada apkUrl — ketuk Cek update dulu.");
            return;
        }
        final String token = backendTokenFromFields();
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            String fileName = "AgenDefault-"
                    + (pendingVersionName.length() > 0 ? pendingVersionName : "update")
                    + ".apk";
            DownloadManager.Request request =
                    new DownloadManager.Request(Uri.parse(pendingApkUrl));
            request.setTitle("Update Agen Default " + pendingVersionName);
            request.setDescription("Mengunduh APK update ke Downloads");
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS, fileName);
            if (token.length() > 0 && pendingApkUrl.startsWith(backendBaseFromFields()))
                request.addRequestHeader("Authorization", "Bearer " + token);
            final long downloadId = dm.enqueue(request);
            downloadUpdateBtn.setEnabled(false);
            downloadUpdateBtn.setText("Mengunduh…");
            updateResult.setText("Mengunduh " + fileName + " ke folder Downloads…");
            new Thread(() -> pollDownloadAndInstall(downloadId, fileName)).start();
        } catch (Exception e) {
            updateResult.setText("Unduh update GAGAL mulai: " + e.getMessage());
        }
    }

    private void pollDownloadAndInstall(final long downloadId, final String fileName) {
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        long deadline = System.currentTimeMillis() + 10 * 60 * 1000L;
        while (System.currentTimeMillis() < deadline) {
            Cursor cursor = null;
            try {
                cursor = dm.query(new DownloadManager.Query().setFilterById(downloadId));
                if (cursor != null && cursor.moveToFirst()) {
                    int status = cursor.getInt(cursor.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_STATUS));
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        String localUri = cursor.getString(cursor.getColumnIndexOrThrow(
                                DownloadManager.COLUMN_LOCAL_URI));
                        runOnUiThread(() -> {
                            downloadUpdateBtn.setEnabled(true);
                            downloadUpdateBtn.setText("Unduh & pasang update");
                            installDownloadedApk(localUri, fileName);
                        });
                        return;
                    }
                    if (status == DownloadManager.STATUS_FAILED) {
                        int reason = cursor.getInt(cursor.getColumnIndexOrThrow(
                                DownloadManager.COLUMN_REASON));
                        runOnUiThread(() -> {
                            downloadUpdateBtn.setEnabled(true);
                            downloadUpdateBtn.setText("Unduh & pasang update");
                            updateResult.setText("Unduh update GAGAL (DownloadManager reason "
                                    + reason + "). Cek koneksi lalu coba lagi.");
                        });
                        return;
                    }
                }
            } catch (Exception ignored) { }
            finally { if (cursor != null) cursor.close(); }
            try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
        }
        runOnUiThread(() -> {
            downloadUpdateBtn.setEnabled(true);
            downloadUpdateBtn.setText("Unduh & pasang update");
            updateResult.setText("Unduhan belum selesai dalam 10 menit — "
                    + "cek folder Downloads, pasang " + fileName + " manual bila sudah ada.");
        });
    }

    private void installDownloadedApk(String localUri, String fileName) {
        try {
            File apk = null;
            if (localUri != null && localUri.startsWith("file://"))
                apk = new File(Uri.parse(localUri).getPath());
            if (apk == null || !apk.isFile()) {
                File pub = new File(Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS), fileName);
                if (pub.isFile()) apk = pub;
            }
            Intent install = new Intent(Intent.ACTION_VIEW);
            if (apk != null && apk.isFile()) {
                install.setDataAndType(FileShareProvider.uriFor(this, apk),
                        "application/vnd.android.package-archive");
            } else if (localUri != null && localUri.length() > 0) {
                install.setDataAndType(Uri.parse(localUri),
                        "application/vnd.android.package-archive");
            } else {
                updateResult.setText("APK terunduh tapi lokasinya tidak terbaca — "
                        + "buka folder Downloads dan ketuk " + fileName + ".");
                return;
            }
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            updateResult.setText("APK terunduh ke Downloads — pemasang Android dibuka. "
                    + "Bila diminta izin pasang dari aplikasi ini, izinkan dulu.");
            startActivity(install);
        } catch (Exception e) {
            updateResult.setText("Buka pemasang GAGAL: " + e.getMessage()
                    + " — pasang manual dari folder Downloads: " + fileName);
        }
    }

    private String pushPlaceholderToken() {
        String token = prefs.getString("pushPlaceholderToken", "");
        if (token.length() == 0) {
            token = UUID.randomUUID().toString();
            prefs.edit().putString("pushPlaceholderToken", token).apply();
        }
        return token;
    }

    private String shortPushToken() {
        String token = pushPlaceholderToken();
        return token.length() > 13 ? token.substring(0, 13) + "…" : token;
    }

    /** POST /api/push/register {token, platform} — placeholder jujur, bukan FCM. */
    private void registerPushPlaceholder(final boolean loud) {
        final String base = backendBaseFromFields();
        final String token = backendTokenFromFields();
        if (base.length() == 0 || token.length() == 0) {
            if (loud && pushResult != null)
                pushResult.setText("Backend belum terisi — isi URL + pairing token dulu. "
                        + "Token placeholder: " + shortPushToken());
            return;
        }
        new Thread(() -> {
            String result;
            HttpURLConnection conn = null;
            try {
                JSONObject payload = new JSONObject();
                payload.put("token", pushPlaceholderToken());
                payload.put("platform", "android");
                payload.put("kind", "placeholder-not-fcm");
                conn = (HttpURLConnection) new URL(base + "/api/push/register")
                        .openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = conn.getResponseCode();
                String body = readAllText(code >= 200 && code < 300
                        ? conn.getInputStream() : conn.getErrorStream());
                result = code >= 200 && code < 300
                        ? "Push placeholder terdaftar di backend (bukan FCM). Token: "
                                + shortPushToken()
                        : "Daftar push placeholder GAGAL HTTP " + code
                                + (body.length() > 0 ? " — " + body : "");
            } catch (Exception e) {
                result = "Daftar push placeholder GAGAL: " + e.getClass().getSimpleName()
                        + (e.getMessage() != null ? " — " + e.getMessage() : "");
            } finally {
                if (conn != null) conn.disconnect();
            }
            final String shown = result;
            runOnUiThread(() -> {
                if (pushResult != null) pushResult.setText(shown);
                if (loud) Toast.makeText(this, shown, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private AgentCore.Memory loadMemory() {
        try {
            File f = new File(getFilesDir(), "memory.txt");
            if (!f.exists()) return new AgentCore.Memory();
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) baos.write(buf, 0, n);
            in.close();
            return AgentCore.Memory.deserialize(new String(baos.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new AgentCore.Memory();
        }
    }

    private void saveMemory(AgentCore.Memory mem) {
        try {
            FileOutputStream out = new FileOutputStream(new File(getFilesDir(), "memory.txt"));
            out.write(mem.serialize().getBytes(StandardCharsets.UTF_8));
            out.close();
        } catch (Exception ignored) { }
    }

    private void showMemoryManager(final Button memoryBtn) {
        final AgentCore.Memory mem = loadMemory();
        if (mem.entries.isEmpty()) {
            new AlertDialog.Builder(this, dialogTheme())
                    .setTitle("Memori persisten")
                    .setMessage("Belum ada catatan. Di chat, tulis \"ingat …\" atau biarkan agen menyimpan lewat tool memory_save.")
                    .setPositiveButton("Tutup", null)
                    .show();
            return;
        }
        final List<String> entries = mem.entries;
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Memori persisten — ketuk untuk hapus")
                .setItems(entries.toArray(new String[0]), (d, w) -> {
                    entries.remove(w);
                    saveMemory(mem);
                    memoryBtn.setText("Kelola memori persisten (" + entries.size() + " catatan)");
                    Toast.makeText(this, "Catatan dihapus", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Hapus semua", (d, w) -> {
                    entries.clear();
                    saveMemory(mem);
                    memoryBtn.setText("Kelola memori persisten (0 catatan)");
                    Toast.makeText(this, "Semua memori dihapus", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void save() {
        applyPastedPairing();
        String base = baseF.getText().toString().trim();
        if (base.length() == 0) base = MainActivity.DEFAULT_BASE;
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String backendUrl = backendUrlF.getText().toString().trim();
        while (backendUrl.endsWith("/")) backendUrl = backendUrl.substring(0, backendUrl.length() - 1);
        String effectiveModel = customF.getText().toString().trim();
        if (effectiveModel.length() == 0)
            effectiveModel = String.valueOf(modelSp.getSelectedItem());
        String presetId = presetIdForBase(base);
        SharedPreferences.Editor editor = prefs.edit();
        if (presetId != null) {
            editor.putString("providerPreset", presetId)
                    .putString("presetBase", base)
                    .putString("presetModel", effectiveModel);
        } else {
            editor.remove("providerPreset").remove("presetBase").remove("presetModel");
        }
        editor
                .putString("theme", String.valueOf(themeSp.getSelectedItem()))
                .putString("accent", String.valueOf(accentSp.getSelectedItem()))
                .putFloat("textSize", sizeBar.getProgress() + 13f)
                .putString("backendUrl", backendUrl)
                .putString("backendToken", backendTokenF.getText().toString().trim())
                .putString("baseUrl", base)
                .putString("apiKey", keyF.getText().toString().trim())
                .putString("model", String.valueOf(modelSp.getSelectedItem()))
                .putString("customModel", customF.getText().toString().trim())
                .putFloat("temperature", tempBar.getProgress() / 100f)
                .putString("reasoningEffort",
                        "Default backend".equals(String.valueOf(reasoningSp.getSelectedItem()))
                                ? "" : String.valueOf(reasoningSp.getSelectedItem()))
                .putBoolean("notifyDone", notifSw.isChecked())
                .putBoolean("agentMode", agentSw.isChecked())
                .putBoolean("ttsOn", ttsSw == null || ttsSw.isChecked())
                .putBoolean("ttsAlways", ttsAlwaysSw != null && ttsAlwaysSw.isChecked())
                .putString("systemPrompt", sysF.getText().toString())
                .putString("nvidiaApiKey",
                        nvidiaKeyF == null ? prefs.getString("nvidiaApiKey", "")
                                : nvidiaKeyF.getText().toString().trim())
                .putString("nvidiaModel",
                        nvidiaModelSp == null ? MainActivity.NVIDIA_MODEL
                                : String.valueOf(nvidiaModelSp.getSelectedItem()))
                .putString("youApiKey",
                        youKeyF == null ? prefs.getString("youApiKey", "")
                                : youKeyF.getText().toString().trim())
                .apply();
        if (notifSw.isChecked() && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 43);
        }
        Toast.makeText(this, "Pengaturan tersimpan", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        save();
        super.onBackPressed();
    }
}
