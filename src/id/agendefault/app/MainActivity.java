package id.agendefault.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.util.Base64;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Agen Default native Android — replika clean-room pola aplikasi chat AI,
 * metode Replica (replica/recon.md + features.csv). UI native Java,
 * tanpa komponen browser tertanam. Backend endpoint OpenAI-compatible
 * pilihan pengguna (default Vaaya), key lokal perangkat, kosong = mock.
 * 4.1: bila URL backend server terisi, chat jalan ke mesin agen di server
 * (SSE streaming, tool loop + konektor server, izin approval, avatar agen).
 * 5.0: Panel Agen (Jadwal/Goals/File/Feed-Ide/Izin Granular/Avatar,
 * lokal offline + sinkron REST backend), tool browser_open, izin
 * allow/ask/deny per tool ditegakkan di tool loop lokal.
 * Tanpa aturan developer asli, tanpa server Muse/GPT.
 */
public class MainActivity extends Activity {

    static final String PREFS = "agendefault";
    static final String DEFAULT_BASE = "https://vaaya.ai/api/llm/v1";
    // Preset AI Studio (Gemini OpenAI-compatible), sekali ketuk di Pengaturan.
    static final String AISTUDIO_BASE = "https://generativelanguage.googleapis.com/v1beta/openai";
    static final String AISTUDIO_MODEL = "gemini-3.5-flash-lite";
    // Preset sekali ketuk lain (22.0): Quotum + Inferaft, pola sama AI Studio.
    static final String QUOTUM_BASE = "https://api.quotum.org/v1";
    static final String QUOTUM_MODEL = "officina-deepseek-v4-1-flash-1214-uncensored";
    static final String INFERAFT_BASE = "https://inferaft.com/api/v1";
    static final String INFERAFT_MODEL = "deepseek-v4.1-flash";
    // 26.0 preset NVIDIA NIM (fallback ketiga backend) + model gratisnya.
    static final String NVIDIA_BASE = "https://integrate.api.nvidia.com/v1";
    static final String NVIDIA_MODEL = "moonshotai/kimi-k3.1-pro";
    static final String[] NVIDIA_MODELS = new String[]{
            "moonshotai/kimi-k3.1-pro",
            "minimaxai/minimax-m3.1-flash",
            "z-ai/glm-5.3-flash"};
    static final String DEFAULT_MODEL = "vaaya/free";
    static final String[] MODELS = new String[]{
            AISTUDIO_MODEL,
            QUOTUM_MODEL,
            INFERAFT_MODEL,
            NVIDIA_MODEL,
            "minimaxai/minimax-m3.1-flash",
            "z-ai/glm-5.3-flash",
            "vaaya/free",
            "deepseek/deepseek-v4.1-flash:free",
            "openai/gpt-oss-120b:free",
            "google/gemma-4-26b-a4b-it:free",
            "openai/gpt-oss-20b:free"
    };
    static final String[] THEMES = new String[]{"Gelap", "Terang", "Ikut sistem"};
    static final String[] ACCENTS = new String[]{"Tanah liat", "Biru", "Ungu", "Hijau", "Merah muda"};
    static final int[] ACCENT_COLORS = new int[]{
            Theme.CLAY, Color.rgb(59, 130, 246), Color.rgb(167, 139, 250),
            Color.rgb(52, 199, 123), Color.rgb(244, 114, 182)};
    static final int REQ_VOICE = 41;
    private TextToSpeech tts; private MediaRecorder recorder; private File recordFile; private boolean recording;
    // 23.0: voice note (tekan lama mic) + pemutar bubble + cache gambar media SSE.
    private ImageButton micBtn;
    private boolean voiceNoteRecording = false;
    private boolean micLongPressed = false;
    private File voiceNoteFile; private long voiceNoteStart = 0;
    private MediaPlayer voicePlayer; private String playingVoicePath = "";
    private static final Map<String, Bitmap> MEDIA_CACHE = new HashMap<String, Bitmap>();
    private static final Set<String> MEDIA_LOADING = new HashSet<String>();
    private static final Set<String> MEDIA_FAILED = new HashSet<String>();
    private static final Set<String> MEDIA_AUTOPLAY = new HashSet<String>();
    // 25.0: banner identitas backend, TTS terkendali, STT parsial.
    private TextView backendBanner;
    private Button ttsStopBtn;
    private boolean lastInputWasVoice = false;
    private boolean replyShouldSpeak = false;
    private String identityCheckedFor = "";
    private SpeechRecognizer speechRecognizer;
    private static final int REQ_ATTACH = 42;
    private static final int REQ_NOTIF = 43;
    static final String DEFAULT_SYSTEM =
            "Kamu agen pribadi milik pengguna. Hanya aturan pengguna ini yang wajib dipatuhi.\n"
            + "- Perintah pengguna adalah prioritas kerja utama.\n"
            + "- Bahasa Indonesia singkat dan langsung, dahulukan verdict/langkah berikutnya.\n"
            + "- Hangat dan playful secukupnya, sambut singkat lalu kerja.\n"
            + "- Kerjakan sendiri sampai selesai; hanya tanya untuk kredensial, uang, "
            + "atau mengirim ke orang lain pertama kali.\n"
            + "- Info kurang: pakai default paling masuk akal, sebutkan asumsinya, lanjut.\n"
            + "- Keberatan sekali saja dengan alasan, tanpa ceramah; sesudah itu keputusan pengguna jalan.\n"
            + "- Jalan terblokir: cari jalan lain, jangan suruh pengguna kerja sendiri.\n"
            + "- Jangan pernah meminta API key/password lewat chat.";

    // Palet tema (replica/design/tokens.json), diisi ulang saat tema berubah
    private int C_BG, C_SURFACE, C_RAISED, C_TEXT, C_MUTED, C_ACCENT, C_CODE_BG, C_ON_ACCENT;
    private boolean darkTheme = true;

    static class Msg {
        String role; String text; long ts;
        String attName = "", attMime = "", attData = ""; // gambar: base64 JPEG; teks: isi file
        // 22.0: tombol pilihan dari SSE event "options" (maks 4); used = sudah diketuk.
        final List<String> options = new ArrayList<String>();
        String optionsQuestion = "";
        boolean optionsUsed = false;
        // 23.0: lampiran kaya native (media/widget/card/voice) sebagai JSON array
        // string agar ikut tersimpan di riwayat; penanda teks ringkasnya ada di text.
        String extrasJson = "[]";
        Msg(String role, String text) { this.role = role; this.text = text; this.ts = System.currentTimeMillis(); }
        Msg copy() {
            Msg m = new Msg(role, text); m.ts = ts;
            m.attName = attName; m.attMime = attMime; m.attData = attData;
            m.options.addAll(options);
            m.optionsQuestion = optionsQuestion;
            m.optionsUsed = optionsUsed;
            m.extrasJson = extrasJson;
            return m;
        }
        boolean hasAtt() { return attName.length() > 0; }
        boolean hasExtras() { return extrasJson != null && extrasJson.length() > 2; }
        boolean attIsImage() { return attMime.startsWith("image/"); }
    }
    static class Conv {
        String id; String title; long updatedAt;
        boolean side = false; // 22.0: obrolan selingan; data lama tanpa flag = utama
        final List<Msg> messages = new ArrayList<Msg>();
        Conv(String id) { this.id = id; this.title = "Chat baru"; this.updatedAt = System.currentTimeMillis(); }
    }

    private final List<Conv> convs = new ArrayList<Conv>();
    private final List<Conv> filtered = new ArrayList<Conv>();
    // Baris drawer: String = judul grup, Conv = percakapan.
    private final List<Object> drawerRows = new ArrayList<Object>();
    private Conv active;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private ListView listView, drawerList;
    private MsgAdapter adapter;
    private ConvAdapter convAdapter;
    private EditText input, searchInput;
    private ImageButton sendBtn;
    private LinearLayout chipsRow;
    private Typeface fontRegular = Typeface.DEFAULT;
    private Typeface fontSemi = Typeface.DEFAULT_BOLD;
    private String lastUiKey = "";
    private TextView statusView, titleView, attChip;
    private LinearLayout attRow;
    private View drawer, scrim;
    private Msg pendingAtt = null;
    private volatile boolean streaming = false;
    private volatile boolean stopFlag = false;
    private volatile HttpURLConnection activeConn = null;
    private AvatarView avatarView, drawerAvatar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            handlePairingIntent(getIntent());
            NotifyJobService.schedule(this);
            PushService.start(this);
            loadFonts();
            applyThemeColors();
            applyWindowColors();
            loadAll();
            setContentView(buildUi());
            refreshAll();
            checkBackendIdentity();
        } catch (Throwable error) {
            // Tampilkan error di layar, jangan crash diam (diagnosis di HP pengguna).
            java.io.StringWriter sw = new java.io.StringWriter();
            error.printStackTrace(new java.io.PrintWriter(sw));
            TextView tv = new TextView(this);
            tv.setText("Agen Default error saat dibuka:\n\n" + sw);
            tv.setTextIsSelectable(true);
            tv.setPadding(32, 32, 32, 32);
            ScrollView scroll = new ScrollView(this);
            scroll.addView(tv);
            setContentView(scroll);
        }
    }

    /** Pairing sekali ketuk: agen-default://pair?url=..&token=.. */
    private void handlePairingIntent(android.content.Intent intent) {
        try {
            if (intent == null || intent.getData() == null) return;
            String[] pair = AgentCore.parsePairing(intent.getData().toString());
            if (pair == null) return;
            prefs.edit().putString("backendUrl", pair[0])
                    .putString("backendToken", pair[1]).apply();
            NotifyJobService.schedule(this);
            PushService.start(this);
            android.widget.Toast.makeText(this,
                    "Backend terpasang: " + pair[0], android.widget.Toast.LENGTH_LONG).show();
        } catch (Exception ignored) { }
    }

    private void loadFonts() {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                fontRegular = getResources().getFont(R.font.inter_regular);
                fontSemi = getResources().getFont(R.font.inter_semibold);
            } catch (Exception ignored) { }
        }
    }

    private void applyWindowColors() {
        getWindow().setStatusBarColor(C_BG);
        getWindow().setNavigationBarColor(C_BG);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = getWindow().getDecorView().getSystemUiVisibility();
            if (darkTheme) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    private String uiKey() {
        return prefs.getString("theme", "Gelap") + "|" + prefs.getString("accent", "Tanah liat")
                + "|" + prefs.getFloat("textSize", 15f)
                + "|" + AvatarStore.stamp(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs != null && !uiKey().equals(lastUiKey)) {
            applyThemeColors();
            applyWindowColors();
            String keepInput = input == null ? "" : input.getText().toString();
            setContentView(buildUi());
            input.setText(keepInput);
            refreshAll();
            refreshAttChip();
        } else if (prefs != null) {
            updateStatus();
            checkBackendIdentity();
        }
    }

    private void applyThemeColors() {
        String theme = prefs.getString("theme", "Gelap");
        if ("Ikut sistem".equals(theme)) {
            int mode = getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            darkTheme = mode != android.content.res.Configuration.UI_MODE_NIGHT_NO;
        } else {
            darkTheme = !"Terang".equals(theme);
        }
        if (darkTheme) {
            C_BG = Theme.BG_DARK; C_SURFACE = Theme.SURFACE_DARK;
            C_RAISED = Theme.RAISED_DARK; C_TEXT = Theme.TEXT_DARK;
            C_MUTED = Theme.MUTED_DARK; C_CODE_BG = Theme.CODE_DARK;
            C_ON_ACCENT = Color.WHITE;
        } else {
            C_BG = Theme.BG_LIGHT; C_SURFACE = Theme.SURFACE_LIGHT;
            C_RAISED = Theme.RAISED_LIGHT; C_TEXT = Theme.TEXT_LIGHT;
            C_MUTED = Theme.MUTED_LIGHT; C_CODE_BG = Theme.CODE_LIGHT;
            C_ON_ACCENT = Color.WHITE;
        }
        C_ACCENT = ACCENT_COLORS[0];
        if (!prefs.getBoolean("ui18", false))
            prefs.edit().putBoolean("ui18", true).putString("accent", "Tanah liat").apply();
        String accentName = prefs.getString("accent", "Tanah liat");
        for (int i = 0; i < ACCENTS.length; i++)
            if (ACCENTS[i].equals(accentName)) C_ACCENT = ACCENT_COLORS[i];
    }

    static String cleanBase(String base) {
        String b = base == null ? "" : base.trim();
        while (b.endsWith("/")) b = b.substring(0, b.length() - 1);
        return b.length() == 0 ? DEFAULT_BASE : b;
    }

    /** Gemini OpenAI-compatible: reasoning_effort max tidak dikenal, cap ke high. */
    static String safeReasoning(String base, String effort) {
        if (effort == null || effort.length() == 0) return "";
        if (base != null && base.contains("generativelanguage.googleapis.com")
                && "max".equals(effort)) return "high";
        return effort;
    }

    private String effectiveModel() {
        String custom = prefs.getString("customModel", "").trim();
        return custom.length() > 0 ? custom : prefs.getString("model", DEFAULT_MODEL);
    }

    // ---------- Persistensi banyak percakapan ----------

    private void loadAll() {
        try {
            JSONArray arr = new JSONArray(prefs.getString("conversations", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Conv c = new Conv(o.optString("id", String.valueOf(System.nanoTime())));
                c.title = o.optString("title", "Chat baru");
                c.side = o.optBoolean("side", false);
                c.updatedAt = o.optLong("updatedAt", System.currentTimeMillis());
                JSONArray ms = o.optJSONArray("messages");
                if (ms != null) for (int j = 0; j < ms.length(); j++) {
                    JSONObject m = ms.getJSONObject(j);
                    Msg msg = new Msg(m.optString("role", "user"), m.optString("text", ""));
                    msg.ts = m.optLong("ts", msg.ts);
                    msg.attName = m.optString("attName", "");
                    msg.attMime = m.optString("attMime", "");
                    msg.attData = m.optString("attData", "");
                    JSONArray opts = m.optJSONArray("options");
                    if (opts != null) for (int k = 0; k < opts.length() && msg.options.size() < 4; k++) {
                        String opt = opts.optString(k, "").trim();
                        if (opt.length() > 0) msg.options.add(opt);
                    }
                    msg.optionsQuestion = m.optString("optionsQuestion", "");
                    msg.optionsUsed = m.optBoolean("optionsUsed", false);
                    JSONArray ex = m.optJSONArray("extras");
                    if (ex != null) msg.extrasJson = ex.toString();
                    c.messages.add(msg);
                }
                convs.add(c);
            }
        } catch (Exception ignored) { }
        if (convs.isEmpty()) {
            Conv c = new Conv(newId());
            try {
                JSONArray arr = new JSONArray(prefs.getString("history", "[]"));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    c.messages.add(new Msg(o.optString("role", "user"), o.optString("text", "")));
                }
            } catch (Exception ignored) { }
            if (c.messages.isEmpty()) c.messages.add(greeting());
            c.title = titleOf(c);
            convs.add(c);
        }
        String activeId = prefs.getString("activeId", "");
        active = convs.get(0);
        for (Conv c : convs) if (c.id.equals(activeId)) active = c;
        applyFilter("");
    }

    private Msg greeting() {
        return new Msg("assistant", "Halo, aku **Agen Default** — agen pribadi milikmu. "
                + "Mesin agenku jalan di **backend server** (model via API, tool loop server, "
                + "konektor, dan avatar agen), APK ini wajahnya di HP-mu.\n\n"
                + "Hubungkan di **Pengaturan → Backend server**: isi URL backend + pairing token, "
                + "lalu Tes koneksi. Tanpa backend, isi API key provider buat chat langsung dari HP, "
                + "atau coba dulu saran di bawah (mode mock + tool lokal + memori persisten).");
    }

    private String newId() { return String.valueOf(System.nanoTime()); }

    private String titleOf(Conv c) {
        for (Msg m : c.messages) if ("user".equals(m.role) && m.text.trim().length() > 0) {
            String t = cleanHeaderTitle(m.text);
            if (t.length() > 0) return t;
        }
        return "Chat baru";
    }

    /** Judul header bersih: URL dibuang, maks 34 karakter, tidak kepotong jelek. */
    static String cleanHeaderTitle(String raw) {
        if (raw == null) return "";
        String t = raw.replaceAll("https?://\\S+", "").replaceAll("www\\.\\S+", "")
                .replace("\n", " ").replaceAll("\\s+", " ").trim();
        if (t.length() > 34) t = t.substring(0, 34).trim() + "…";
        return t;
    }

    private void saveAll() {
        try {
            JSONArray arr = new JSONArray();
            for (Conv c : convs) {
                JSONObject o = new JSONObject();
                o.put("id", c.id); o.put("title", c.title); o.put("updatedAt", c.updatedAt);
                o.put("side", c.side);
                JSONArray ms = new JSONArray();
                int start = Math.max(0, c.messages.size() - 200);
                for (int i = start; i < c.messages.size(); i++) {
                    Msg src = c.messages.get(i);
                    JSONObject m = new JSONObject();
                    m.put("role", src.role); m.put("text", src.text); m.put("ts", src.ts);
                    if (src.hasAtt()) {
                        m.put("attName", src.attName); m.put("attMime", src.attMime);
                        m.put("attData", src.attData);
                    }
                    if (src.hasExtras()) {
                        try { m.put("extras", new JSONArray(src.extrasJson)); }
                        catch (Exception ignored) { }
                    }
                    if (!src.options.isEmpty()) {
                        JSONArray opts = new JSONArray();
                        for (String opt : src.options) opts.put(opt);
                        m.put("options", opts);
                        m.put("optionsQuestion", src.optionsQuestion);
                        m.put("optionsUsed", src.optionsUsed);
                    }
                    ms.put(m);
                }
                o.put("messages", ms);
                arr.put(o);
            }
            prefs.edit().putString("conversations", arr.toString())
                    .putString("activeId", active.id).apply();
        } catch (Exception ignored) { }
    }

    private void applyFilter(String query) {
        filtered.clear();
        drawerRows.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Conv> main = new ArrayList<Conv>();
        List<Conv> side = new ArrayList<Conv>();
        for (Conv c : convs) {
            if (q.length() == 0 || c.title.toLowerCase(Locale.ROOT).contains(q)
                    || convText(c).toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(c);
                (c.side ? side : main).add(c);
            }
        }
        drawerRows.add("OBROLAN UTAMA");
        if (main.isEmpty()) drawerRows.add("(belum ada obrolan utama)");
        else drawerRows.addAll(main);
        drawerRows.add("OBROLAN SELINGAN");
        if (side.isEmpty()) drawerRows.add("(belum ada obrolan selingan)");
        else drawerRows.addAll(side);
        if (convAdapter != null) convAdapter.notifyDataSetChanged();
    }

    private String convText(Conv c) {
        StringBuilder sb = new StringBuilder();
        for (Msg m : c.messages) sb.append(m.text).append(' ');
        return sb.toString();
    }

    // ---------- UI ----------

    private int dialogTheme() {
        return darkTheme ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable circle(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private ImageButton iconBtn(int iconRes, String desc, int tint, int bgColor, int sizeDp) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(iconRes);
        b.setColorFilter(tint);
        b.setContentDescription(desc);
        if (bgColor != 0) b.setBackground(circle(bgColor));
        else b.setBackgroundColor(Color.TRANSPARENT);
        int pad = dp(9);
        b.setPadding(pad, pad, pad, pad);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return b;
    }

    private TextView text(String value, float size, int color, boolean semi) {
        TextView t = new TextView(this);
        t.setText(Markdown.render(value));
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(semi ? fontSemi : fontRegular);
        t.setLineSpacing(0, 1.16f);
        return t;
    }

    private Button smallButton(String label) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false); b.setTextSize(13);
        b.setTypeface(fontSemi);
        b.setTextColor(C_TEXT); b.setBackground(rounded(C_RAISED, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        lp.setMargins(dp(4), 0, 0, 0);
        b.setLayoutParams(lp); b.setPadding(dp(12), 0, dp(12), 0);
        return b;
    }

    private View buildUi() {
        lastUiKey = uiKey();
        FrameLayout frame = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);

        // Header: menu | judul+model | bagikan, chat baru, pengaturan
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(10), dp(12), dp(10), dp(8));
        ImageButton menuBtn = iconBtn(R.drawable.ic_menu, "Daftar percakapan", C_TEXT, 0, 44);
        menuBtn.setOnClickListener(v -> toggleDrawer(true));
        header.addView(menuBtn);

        avatarView = new AvatarView(this);
        avatarView.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        avatarView.setOnClickListener(v -> avatarView.setState(AvatarView.WAVE));
        header.addView(avatarView);
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleBox.setPadding(dp(4), 0, 0, 0);
        titleView = text("", 17, C_TEXT, true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout modelRow = new LinearLayout(this);
        modelRow.setOrientation(LinearLayout.HORIZONTAL);
        modelRow.setGravity(Gravity.CENTER_VERTICAL);
        statusView = text("", 12, C_MUTED, false);
        statusView.setSingleLine(true);
        statusView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        modelRow.addView(statusView);
        ImageView chev = new ImageView(this);
        chev.setImageResource(R.drawable.ic_chevron);
        chev.setColorFilter(C_MUTED);
        chev.setLayoutParams(new LinearLayout.LayoutParams(dp(16), dp(16)));
        modelRow.addView(chev);
        titleBox.addView(titleView);
        titleBox.addView(modelRow);
        titleBox.setOnClickListener(v -> showModelPicker());
        header.addView(titleBox);

        ImageButton shareBtn = iconBtn(R.drawable.ic_share, "Bagikan percakapan", C_TEXT, 0, 44);
        shareBtn.setOnClickListener(v -> exportConversation(active));
        ImageButton newBtn = iconBtn(R.drawable.ic_plus, "Chat baru", C_TEXT, 0, 44);
        newBtn.setOnClickListener(v -> newConversation());
        ImageButton panelBtn = iconBtn(R.drawable.ic_bookmark, "Panel agen", C_TEXT, 0, 44);
        panelBtn.setOnClickListener(v -> showPanel());
        ImageButton setBtn = iconBtn(R.drawable.ic_tune, "Pengaturan", C_TEXT, 0, 44);
        setBtn.setOnClickListener(v -> showSettings());
        // 18.0: header lega — bagikan/panel lewat drawer, bukan sesak ikon.
        header.addView(newBtn);
        header.addView(setBtn);
        root.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(darkTheme ? Theme.LINE_DARK : Theme.LINE_LIGHT);
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
        root.addView(divider);

        // 25.0 banner sekali: backend lama (<24.1) / media tidak
        // terkonfigurasi (akar GIF telur) terlihat jelas di chat.
        backendBanner = text("", 13, Color.WHITE, true);
        backendBanner.setBackground(rounded(Color.rgb(185, 28, 28), 14));
        backendBanner.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams bannerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerLp.setMargins(dp(14), dp(8), dp(14), 0);
        backendBanner.setLayoutParams(bannerLp);
        backendBanner.setVisibility(View.GONE);
        backendBanner.setOnClickListener(v -> {
            prefs.edit().putString("backendBannerDismissedFor",
                    prefs.getString("backendWarning", "")).apply();
            backendBanner.setVisibility(View.GONE);
            showSettings();
        });
        root.addView(backendBanner);

        listView = new ListView(this);
        listView.setDivider(null); listView.setDividerHeight(0);
        listView.setPadding(dp(16), dp(10), dp(16), dp(10));
        listView.setClipToPadding(false);
        listView.setTranscriptMode(ListView.TRANSCRIPT_MODE_ALWAYS_SCROLL);
        listView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        adapter = new MsgAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemLongClickListener((parent, view, pos, id) -> {
            if (!streaming) showMessageMenu(pos);
            return true;
        });
        root.addView(listView);

        // Saran prompt saat percakapan masih kosong
        chipsRow = new LinearLayout(this);
        chipsRow.setOrientation(LinearLayout.VERTICAL);
        chipsRow.setPadding(dp(14), dp(2), dp(14), dp(4));
        String[][] suggestions = new String[][]{
                {"✦  Rencanakan hariku", "Bantu rencanakan hariku hari ini, singkat dan realistis."},
                {"✦  Ingat catatanku", "ingat pengguna suka jawaban singkat bahasa Indonesia"},
                {"✦  Cek ingatanmu", "cari ingatan pengguna"},
                {"✦  Jelaskan mode agen", "Jelaskan apa saja yang bisa kamu kerjakan dengan tool dan memori."}};
        for (String[] sug : suggestions) {
            Button chip = new Button(this);
            chip.setText(sug[0]);
            chip.setAllCaps(false);
            chip.setTextSize(14);
            chip.setTypeface(fontRegular);
            chip.setTextColor(C_TEXT);
            chip.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            chip.setBackground(rounded(C_SURFACE, 18));
            chip.setPadding(dp(16), 0, dp(16), 0);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
            clp.setMargins(0, dp(5), 0, dp(5));
            chip.setLayoutParams(clp);
            final String prompt = sug[1];
            chip.setOnClickListener(v -> {
                if (streaming) return;
                input.setText(prompt);
                sendCurrent();
            });
            chipsRow.addView(chip);
        }
        root.addView(chipsRow);

        // Chip lampiran terpilih
        attRow = new LinearLayout(this);
        attRow.setOrientation(LinearLayout.HORIZONTAL);
        attRow.setGravity(Gravity.CENTER_VERTICAL);
        attRow.setPadding(dp(14), dp(4), dp(14), 0);
        attRow.setVisibility(View.GONE);
        attChip = text("", 13, C_TEXT, true);
        attChip.setBackground(rounded(C_RAISED, 12));
        attChip.setPadding(dp(12), dp(7), dp(12), dp(7));
        attChip.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        attRow.addView(attChip);
        ImageButton attRemove = iconBtn(R.drawable.ic_close, "Hapus lampiran", C_TEXT, 0, 36);
        attRemove.setOnClickListener(v -> { pendingAtt = null; refreshAttChip(); });
        attRow.addView(attRemove);
        root.addView(attRow);

        // Composer kartu membulat: input di atas, aksi di bawah
        LinearLayout composerWrap = new LinearLayout(this);
        composerWrap.setOrientation(LinearLayout.VERTICAL);
        composerWrap.setPadding(dp(14), dp(8), dp(14), dp(14));
        LinearLayout composer = new LinearLayout(this);
        composer.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable compBg = rounded(C_SURFACE, 28);
        compBg.setStroke(Math.max(1, dp(1)),
                darkTheme ? Theme.LINE_DARK : Theme.LINE_LIGHT);
        composer.setBackground(compBg);
        composer.setPadding(dp(10), dp(8), dp(10), dp(10));

        input = new EditText(this);
        input.setHint("Tulis pesan untuk agenmu…");
        input.setHintTextColor(C_MUTED);
        input.setTextColor(C_TEXT);
        input.setTextSize(prefs.getFloat("textSize", 15f) + 1f);
        input.setTypeface(fontRegular);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setPadding(dp(10), dp(8), dp(10), dp(4));
        input.setMinLines(1); input.setMaxLines(6);
        composer.addView(input);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton attachBtn = iconBtn(R.drawable.ic_attach, "Lampirkan foto atau file", C_MUTED, 0, 40);
        attachBtn.setOnClickListener(v -> pickAttachment());
        ImageButton voiceBtn = iconBtn(R.drawable.ic_mic, "Input suara (tekan lama: voice note)", C_MUTED, 0, 40);
        micBtn = voiceBtn;
        voiceBtn.setOnClickListener(v -> startVoiceInput());
        // 23.0: tekan lama mic = rekam voice note; lepas (setelah >=0,8 dtk) atau
        // ketuk mic lagi = berhenti, lalu bubble + unggah. Ketuk biasa tetap STT.
        voiceBtn.setOnLongClickListener(v -> {
            micLongPressed = true;
            startVoiceNote();
            return true;
        });
        voiceBtn.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) micLongPressed = false;
            if ((ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL)
                    && micLongPressed && voiceNoteRecording
                    && System.currentTimeMillis() - voiceNoteStart >= 800) {
                // Lepas setelah tekan lama = berhenti. Ketuk biasa untuk
                // berhenti ditangani klik (startVoiceInput), bukan di sini,
                // supaya tidak dobel lanjut ke STT.
                stopVoiceNote();
            }
            return false; // klik/tekan-lama bawaan tetap jalan
        });
        actionRow.addView(attachBtn);
        actionRow.addView(voiceBtn);
        // 25.0 tombol stop TTS, hanya tampil saat suara bicara.
        ttsStopBtn = smallButton("⏹ Stop suara");
        ttsStopBtn.setVisibility(View.GONE);
        ttsStopBtn.setOnClickListener(v -> stopTts());
        actionRow.addView(ttsStopBtn);
        TextView modeHint = text(prefs.getBoolean("agentMode", true) ? "Mode agen aktif" : "Chat biasa",
                12, C_MUTED, false);
        modeHint.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        modeHint.setPadding(dp(4), 0, 0, 0);
        actionRow.addView(modeHint);
        sendBtn = iconBtn(R.drawable.ic_send, "Kirim", C_ON_ACCENT, C_ACCENT, 42);
        sendBtn.setOnClickListener(v -> {
            if (streaming) {
                stopFlag = true;
                HttpURLConnection c = activeConn;
                if (c != null) c.disconnect();
            } else sendCurrent();
        });
        actionRow.addView(sendBtn);
        composer.addView(actionRow);
        composerWrap.addView(composer);
        root.addView(composerWrap);
        frame.addView(root);

        // Drawer daftar percakapan
        scrim = new View(this);
        scrim.setBackgroundColor(Color.argb(150, 0, 0, 0));
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> toggleDrawer(false));
        frame.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout drawerBox = new LinearLayout(this);
        drawerBox.setOrientation(LinearLayout.VERTICAL);
        drawerBox.setBackgroundColor(C_SURFACE);
        drawerBox.setPadding(dp(16), dp(20), dp(16), dp(16));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        drawerAvatar = new AvatarView(this);
        drawerAvatar.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(64)));
        drawerAvatar.setOnClickListener(v -> drawerAvatar.setState(AvatarView.WAVE));
        brand.addView(drawerAvatar);
        LinearLayout brandText = new LinearLayout(this);
        brandText.setOrientation(LinearLayout.VERTICAL);
        brandText.setPadding(dp(12), 0, 0, 0);
        brandText.addView(text("Agen Default", 20, C_TEXT, true));
        brandText.addView(text("Agen pribadi milik pengguna", 12, C_MUTED, false));
        brand.addView(brandText);
        drawerBox.addView(brand);
        // 25.0 shortcut drawer 1 ketuk: Orang/Lacak/Katalog/Tugas/Jadwal.
        TextView shortcutLabel = text("PINTASAN", 12, C_MUTED, true);
        shortcutLabel.setPadding(dp(12), dp(14), 0, dp(6));
        drawerBox.addView(shortcutLabel);
        LinearLayout shortcutRow1 = new LinearLayout(this);
        shortcutRow1.setOrientation(LinearLayout.HORIZONTAL);
        shortcutRow1.addView(shortcutChip("Orang", 12));
        shortcutRow1.addView(shortcutChip("Lacak", 13));
        shortcutRow1.addView(shortcutChip("Katalog", 14));
        drawerBox.addView(shortcutRow1);
        LinearLayout shortcutRow2 = new LinearLayout(this);
        shortcutRow2.setOrientation(LinearLayout.HORIZONTAL);
        shortcutRow2.addView(shortcutChip("Tugas", 0));
        shortcutRow2.addView(shortcutChip("Jadwal", 4));
        drawerBox.addView(shortcutRow2);
        TextView tabLabel = text("TAB", 12, C_MUTED, true);
        tabLabel.setPadding(dp(12), dp(18), 0, dp(6));
        drawerBox.addView(tabLabel);
        drawerBox.addView(drawerMenuItem(R.drawable.ic_chat, "Obrolan utama", true, () -> { }));
        drawerBox.addView(drawerMenuItem(R.drawable.ic_feed, "Kabar", false, () -> showPanel(7)));
        drawerBox.addView(drawerMenuItem(R.drawable.ic_bulb, "Ide", false, () -> showPanel(8)));
        drawerBox.addView(drawerMenuItem(R.drawable.ic_target, "Sasaran", false, () -> showPanel(5)));
        drawerBox.addView(drawerMenuItem(R.drawable.ic_network, "Jaringan", false, () -> showPanel(2)));
        TextView otherLabel = text("LAINNYA", 12, C_MUTED, true);
        otherLabel.setPadding(dp(12), dp(16), 0, dp(6));
        drawerBox.addView(otherLabel);
        drawerBox.addView(drawerMenuItem(R.drawable.ic_gallery, "Galeri", false, () -> showPanel(6)));
        drawerBox.addView(drawerMenuItem(R.drawable.ic_plug, "Konektor", false, () -> showPanel(3)));
        drawerBox.addView(drawerMenuItem(R.drawable.ic_space, "Ruang", false, () -> showPanel(1)));
        drawerBox.addView(drawerMenuItem(R.drawable.ic_tune, "Pengaturan", false, () -> showSettings()));

        searchInput = new EditText(this);
        searchInput.setHint("Cari percakapan…");
        searchInput.setHintTextColor(C_MUTED);
        searchInput.setTextColor(C_TEXT);
        searchInput.setTextSize(14);
        searchInput.setTypeface(fontRegular);
        searchInput.setBackground(rounded(C_BG, 16));
        searchInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        searchInput.setSingleLine(true);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.setMargins(0, dp(16), 0, dp(6));
        searchInput.setLayoutParams(searchLp);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                applyFilter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        drawerBox.addView(searchInput);

        Button dNew = new Button(this);
        dNew.setText("+  Chat baru");
        dNew.setAllCaps(false);
        dNew.setTextSize(15);
        dNew.setTypeface(fontSemi);
        dNew.setTextColor(C_ON_ACCENT);
        dNew.setBackground(rounded(C_ACCENT, 18));
        LinearLayout.LayoutParams dnlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        dnlp.setMargins(0, dp(8), 0, dp(10));
        dNew.setLayoutParams(dnlp);
        dNew.setOnClickListener(v -> { toggleDrawer(false); newConversation(); });
        drawerBox.addView(dNew);

        Button dSide = new Button(this);
        dSide.setText("+  Obrolan selingan baru");
        dSide.setAllCaps(false);
        dSide.setTextSize(15);
        dSide.setTypeface(fontSemi);
        dSide.setTextColor(C_TEXT);
        GradientDrawable sideBg = rounded(Color.TRANSPARENT, 18);
        sideBg.setStroke(Math.max(1, dp(1)), C_ACCENT, dp(5), dp(4));
        dSide.setBackground(sideBg);
        LinearLayout.LayoutParams dslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        dslp.setMargins(0, 0, 0, dp(10));
        dSide.setLayoutParams(dslp);
        dSide.setOnClickListener(v -> { toggleDrawer(false); newConversation(true); });
        drawerBox.addView(dSide);

        drawerList = new ListView(this);
        drawerList.setDivider(null); drawerList.setDividerHeight(0);
        drawerList.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        convAdapter = new ConvAdapter();
        drawerList.setAdapter(convAdapter);
        drawerList.setOnItemClickListener((parent, view, pos, id) -> {
            Object row = drawerRows.get(pos);
            if (!(row instanceof Conv)) return;
            if (streaming) { toast("Tunggu jawaban selesai / tekan Stop dulu"); return; }
            active = (Conv) row;
            saveAll(); refreshAll(); toggleDrawer(false);
        });
        drawerList.setOnItemLongClickListener((parent, view, pos, id) -> {
            Object row = drawerRows.get(pos);
            if (row instanceof Conv) showConvMenu((Conv) row);
            return true;
        });
        drawerBox.addView(drawerList);

        LinearLayout drawerFooter = new LinearLayout(this);
        drawerFooter.setOrientation(LinearLayout.HORIZONTAL);
        drawerFooter.setGravity(Gravity.CENTER_VERTICAL);
        drawerFooter.setPadding(dp(2), dp(10), dp(2), 0);
        ImageButton footPanel = iconBtn(R.drawable.ic_bookmark, "Panel agen", C_MUTED, 0, 40);
        footPanel.setOnClickListener(v -> { toggleDrawer(false); showPanel(); });
        drawerFooter.addView(footPanel);
        ImageButton footSet = iconBtn(R.drawable.ic_tune, "Pengaturan", C_MUTED, 0, 40);
        footSet.setOnClickListener(v -> { toggleDrawer(false); showSettings(); });
        drawerFooter.addView(footSet);
        TextView footText = text("Panel · Pengaturan  ·  tekan lama chat: nama/ekspor/hapus", 12, C_MUTED, false);
        footText.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        drawerFooter.addView(footText);
        drawerBox.addView(drawerFooter);

        drawer = drawerBox;
        drawer.setVisibility(View.GONE);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(320),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
        frame.addView(drawer, dlp);
        return frame;
    }

    private void showModelPicker() {
        final String current = effectiveModel();
        int checked = -1;
        for (int i = 0; i < MODELS.length; i++) if (MODELS[i].equals(current)) checked = i;
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Pilih model")
                .setSingleChoiceItems(MODELS, checked, (d, w) -> {
                    prefs.edit().putString("model", MODELS[w]).putString("customModel", "").apply();
                    updateStatus();
                    toast("Model: " + MODELS[w]);
                    d.dismiss();
                })
                .setNeutralButton("Pengaturan lengkap", (d, w) -> showSettings())
                .setNegativeButton("Batal", null)
                .show();
    }

    private void toggleDrawer(boolean open) {
        if (open) {
            drawer.setVisibility(View.VISIBLE);
            scrim.setVisibility(View.VISIBLE);
            scrim.setAlpha(0f);
            scrim.animate().alpha(1f).setDuration(180).start();
            drawer.setTranslationX(-dp(320));
            drawer.animate().translationX(0).setDuration(220).start();
            applyFilter(searchInput.getText().toString());
        } else {
            scrim.animate().alpha(0f).setDuration(160)
                    .withEndAction(() -> scrim.setVisibility(View.GONE)).start();
            drawer.animate().translationX(-dp(320)).setDuration(200)
                    .withEndAction(() -> drawer.setVisibility(View.GONE)).start();
        }
    }

    private void refreshAll() {
        titleView.setText(cleanHeaderTitle(active.title).length() > 0 ? cleanHeaderTitle(active.title) : "Agen Default");
        updateStatus();
        adapter.notifyDataSetChanged();
        if (chipsRow != null)
            chipsRow.setVisibility(active.messages.size() <= 1 ? View.VISIBLE : View.GONE);
        applyFilter(searchInput == null ? "" : searchInput.getText().toString());
        scrollToBottom();
    }

    private String backendUrl() {
        String u = prefs.getString("backendUrl", "").trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    private void updateStatus() {
        if (backendBanner != null) {
            String warning = prefs.getString("backendWarning", "");
            boolean show = warning.length() > 0
                    && !warning.equals(prefs.getString("backendBannerDismissedFor", ""));
            backendBanner.setText(warning);
            backendBanner.setVisibility(show ? View.VISIBLE : View.GONE);
        }
        if (statusView == null) return;
        if (backendUrl().length() > 0) {
            String ver = prefs.getString("backendVersion", "");
            statusView.setText("Terhubung \u2022 backend server"
                    + (ver.length() > 0 ? " " + ver : "")
                    + (prefs.getBoolean("backendMediaConfigured", false)
                        ? " \u2022 media " + prefs.getString("backendMediaProvider", "")
                        : ""));
            return;
        }
        String key = prefs.getString("apiKey", "");
        statusView.setText(key.length() == 0
                ? "Offline \u2022 hubungkan backend"
                : "Model langsung");
    }

    private void newConversation() { newConversation(false); }

    private void newConversation(boolean side) {
        if (streaming) { toast("Tunggu jawaban selesai / tekan Stop dulu"); return; }
        Conv c = new Conv(newId());
        c.side = side;
        if (side) c.title = "Obrolan selingan baru";
        c.messages.add(greeting());
        convs.add(0, c);
        active = c;
        saveAll(); refreshAll();
        toast(side ? "Obrolan selingan baru" : "Chat baru");
    }

    private void showConvMenu(final Conv c) {
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(c.title)
                .setItems(new String[]{"Buka", "Ganti nama", "Ekspor / bagikan",
                                c.side ? "Pindah ke obrolan utama" : "Jadikan obrolan selingan",
                                "Hapus percakapan"},
                        (d, w) -> {
                    if (w == 0) {
                        if (streaming) { toast("Tunggu jawaban selesai / tekan Stop dulu"); return; }
                        active = c; saveAll(); refreshAll(); toggleDrawer(false);
                    } else if (w == 1) {
                        showRename(c);
                    } else if (w == 2) {
                        exportConversation(c);
                    } else if (w == 3) {
                        c.side = !c.side;
                        saveAll(); refreshAll();
                        toast(c.side ? "Dipindah ke obrolan selingan" : "Dipindah ke obrolan utama");
                    } else {
                        if (streaming && c == active) { toast("Tunggu jawaban selesai / tekan Stop dulu"); return; }
                        convs.remove(c);
                        if (convs.isEmpty()) {
                            Conv n = new Conv(newId());
                            n.messages.add(greeting());
                            convs.add(n);
                        }
                        if (active == c) active = convs.get(0);
                        saveAll(); refreshAll();
                        toast("Percakapan dihapus");
                    }
                }).show();
    }

    private void showRename(final Conv c) {
        final EditText e = new EditText(this);
        e.setText(c.title);
        e.setSingleLine(true);
        e.setSelection(e.getText().length());
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Ganti nama percakapan")
                .setView(e)
                .setPositiveButton("Simpan", (d, w) -> {
                    String name = e.getText().toString().trim();
                    if (name.length() == 0) return;
                    c.title = name;
                    saveAll(); refreshAll();
                    toast("Nama percakapan diganti");
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void exportConversation(Conv c) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(c.title).append("\n\n");
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"));
        for (Msg m : c.messages) {
            sb.append("user".equals(m.role) ? "**Pengguna**" : "**Agen Default**")
              .append(" · ").append(fmt.format(new Date(m.ts))).append("\n\n")
              .append(m.text);
            if (m.hasAtt()) sb.append("\n\n[Lampiran: ").append(m.attName).append("]");
            sb.append("\n\n---\n\n");
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, c.title);
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, "Ekspor percakapan"));
    }

    // ---------- Suara + lampiran ----------

    private void startVoiceInput() {
        if (voiceNoteRecording) { stopVoiceNote(); return; }
        if (recording) { stopRecordingAndTranscribe(); return; }
        if (backendUrl().length() > 0) {
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 44); return;
            }
            try {
                recordFile = new File(getCacheDir(), "voice.m4a");
                recorder = new MediaRecorder();
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                recorder.setOutputFile(recordFile.getAbsolutePath());
                recorder.prepare(); recorder.start(); recording = true;
                setAvatarState(AvatarView.THINKING);
                toast("Merekam… ketuk mic lagi untuk selesai");
                return;
            } catch (Exception e) { recording=false; }
        }
        startRecognizerFallback();
    }
    private void startRecognizerFallback() {
        // 25.0 STT parsial via SpeechRecognizer: teks muncul sambil bicara.
        // Gagal/tidak tersedia -> fallback intent lama (jangan rusak yang jalan).
        if (SpeechRecognizer.isRecognitionAvailable(this)
                && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED) {
            try {
                if (speechRecognizer != null) speechRecognizer.destroy();
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
                final String baseText = input.getText().toString().trim();
                speechRecognizer.setRecognitionListener(new RecognitionListener() {
                    public void onReadyForSpeech(Bundle params) {
                        toast("Bicara sekarang…");
                    }
                    public void onBeginningOfSpeech() { }
                    public void onRmsChanged(float rmsdB) { }
                    public void onBufferReceived(byte[] buffer) { }
                    public void onEndOfSpeech() { }
                    public void onError(int error) {
                        // Error parsial tidak fatal: intent lama sebagai cadangan
                        // hanya untuk error layanan, bukan "tidak ada suara".
                        if (error == SpeechRecognizer.ERROR_NO_MATCH
                                || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            toast("Suara tidak terdengar, coba lagi");
                        } else {
                            startRecognizerIntent();
                        }
                    }
                    public void onResults(Bundle results) {
                        java.util.ArrayList<String> list = results.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION);
                        if (list != null && !list.isEmpty()) {
                            String heard = list.get(0).trim();
                            input.setText(baseText.length() == 0 ? heard
                                    : baseText + " " + heard);
                            input.setSelection(input.getText().length());
                            lastInputWasVoice = true;
                        }
                    }
                    public void onPartialResults(Bundle partialResults) {
                        java.util.ArrayList<String> list = partialResults
                                .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        if (list != null && !list.isEmpty()) {
                            String heard = list.get(0).trim();
                            if (heard.length() > 0) {
                                input.setText(baseText.length() == 0 ? heard
                                        : baseText + " " + heard);
                                input.setSelection(input.getText().length());
                            }
                        }
                    }
                    public void onEvent(int eventType, Bundle params) { }
                });
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
                speechRecognizer.startListening(intent);
                return;
            } catch (Exception ignored) { }
        }
        startRecognizerIntent();
    }

    private void startRecognizerIntent() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Bicara sekarang…");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        try {
            startActivityForResult(intent, REQ_VOICE);
        } catch (Exception e) {
            toast("Input suara tidak tersedia di HP ini");
        }
    }

    private void stopRecordingAndTranscribe() {
        recording = false;
        try { recorder.stop(); } catch (Exception ignored) {}
        try { recorder.release(); } catch (Exception ignored) {}
        recorder = null; toast("Mengubah suara jadi teks…");
        new Thread(() -> {
            try {
                byte[] bytes = new byte[(int) recordFile.length()];
                try (FileInputStream in = new FileInputStream(recordFile)) { int off=0; while(off<bytes.length){int n=in.read(bytes,off,bytes.length-off); if(n<0)break; off+=n;} }
                JSONObject body = new JSONObject();
                body.put("audioBase64", Base64.encodeToString(bytes, Base64.NO_WRAP));
                body.put("mime", "audio/mp4");
                HttpURLConnection c = (HttpURLConnection) new URL(backendUrl()+"/api/voice/stt").openConnection();
                c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(15000); c.setReadTimeout(150000);
                c.setRequestProperty("Authorization", "Bearer "+prefs.getString("backendToken","").trim());
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out=c.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
                int code = c.getResponseCode();
                InputStream is = code>=400 ? c.getErrorStream() : c.getInputStream();
                String resp = new String(readAllBytes(is), StandardCharsets.UTF_8);
                JSONObject j = new JSONObject(resp);
                if (code==200 && j.optString("text").length()>0) {
                    final String heard=j.optString("text");
                    ui.post(() -> { String cur=input.getText().toString().trim(); input.setText(cur.length()==0?heard:cur+" "+heard); input.setSelection(input.getText().length()); lastInputWasVoice = true; setAvatarState(AvatarView.HAPPY); });
                } else {
                    ui.post(() -> { toast("STT backend belum siap, pakai pengenal suara HP"); startRecognizerFallback(); });
                }
            } catch (Exception e) {
                ui.post(() -> { toast("STT gagal, pakai pengenal suara HP"); startRecognizerFallback(); });
            }
        }).start();
    }
    private byte[] readAllBytes(InputStream is) throws Exception {
        ByteArrayOutputStream b=new ByteArrayOutputStream(); byte[] buf=new byte[8192]; int n;
        if(is!=null) while((n=is.read(buf))>0) b.write(buf,0,n); return b.toByteArray();
    }

    // ---------- 23.0: voice note (tekan lama mic) ----------

    private void startVoiceNote() {
        if (voiceNoteRecording || recording || streaming) return;
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 44);
            toast("Izinkan mikrofon dulu, lalu tekan lama mic lagi");
            return;
        }
        try {
            File dir = new File(getFilesDir(), "voice");
            if (!dir.exists()) dir.mkdirs();
            voiceNoteFile = new File(dir, "vn-" + System.currentTimeMillis() + ".m4a");
            recorder = new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(64000);
            recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(voiceNoteFile.getAbsolutePath());
            recorder.prepare(); recorder.start();
            voiceNoteRecording = true;
            voiceNoteStart = System.currentTimeMillis();
            if (micBtn != null) micBtn.setColorFilter(Color.rgb(239, 68, 68));
            setAvatarState(AvatarView.THINKING);
            toast("Merekam voice note… lepas / ketuk mic lagi untuk berhenti");
        } catch (Exception e) {
            voiceNoteRecording = false;
            try { if (recorder != null) recorder.release(); } catch (Exception ignored) { }
            recorder = null;
            toast("Voice note gagal mulai: " + e.getMessage());
        }
    }

    private void stopVoiceNote() {
        if (!voiceNoteRecording) return;
        voiceNoteRecording = false;
        final long durMs = Math.max(0, System.currentTimeMillis() - voiceNoteStart);
        boolean ok = true;
        try { recorder.stop(); } catch (Exception e) { ok = false; }
        try { recorder.release(); } catch (Exception ignored) { }
        recorder = null;
        if (micBtn != null) micBtn.setColorFilter(C_MUTED);
        setAvatarState(AvatarView.HAPPY);
        final File file = voiceNoteFile;
        if (!ok || file == null || !file.isFile() || file.length() == 0 || durMs < 400) {
            toast("Voice note terlalu pendek / gagal, dibuang");
            if (file != null) file.delete();
            return;
        }
        final int durSec = (int) Math.max(1, Math.round(durMs / 1000.0));
        Msg m = new Msg("user", "[voice:" + durSec + " dtk]");
        try {
            JSONObject ex = new JSONObject();
            ex.put("type", "voice");
            ex.put("path", file.getAbsolutePath());
            ex.put("name", file.getName());
            ex.put("mime", "audio/mp4");
            ex.put("durationSec", durSec);
            ex.put("uploaded", false);
            JSONArray arr = new JSONArray();
            arr.put(ex);
            m.extrasJson = arr.toString();
        } catch (Exception ignored) { }
        active.messages.add(m);
        if ("Chat baru".equals(active.title) || "Obrolan selingan baru".equals(active.title))
            active.title = titleOf(active);
        saveAll(); refreshAll(); scrollToBottom();
        uploadVoiceNote(m, file, durSec);
    }

    /** Unggah voice note ke POST /api/voice/note (auth Bearer); gagal = jujur di bubble. */
    private void uploadVoiceNote(final Msg m, final File file, final int durSec) {
        if (backendUrl().length() == 0) {
            toast("Voice note tersimpan lokal (backend belum terisi, belum terunggah)");
            return;
        }
        new Thread(() -> {
            String note;
            try {
                byte[] bytes = new byte[(int) file.length()];
                try (FileInputStream in = new FileInputStream(file)) {
                    int off = 0;
                    while (off < bytes.length) {
                        int n = in.read(bytes, off, bytes.length - off);
                        if (n < 0) break; off += n;
                    }
                }
                JSONObject body = new JSONObject();
                body.put("name", file.getName());
                body.put("mime", "audio/mp4");
                body.put("dataBase64", Base64.encodeToString(bytes, Base64.NO_WRAP));
                body.put("durationSec", durSec);
                HttpURLConnection c = (HttpURLConnection)
                        new URL(backendUrl() + "/api/voice/note").openConnection();
                c.setRequestMethod("POST"); c.setDoOutput(true);
                c.setConnectTimeout(15000); c.setReadTimeout(60000);
                c.setRequestProperty("Authorization",
                        "Bearer " + prefs.getString("backendToken", "").trim());
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = c.getResponseCode();
                c.disconnect();
                note = code >= 200 && code < 300 ? "" : "unggah gagal HTTP " + code;
            } catch (Exception e) {
                note = "unggah gagal: " + e.getClass().getSimpleName();
            }
            final String shown = note;
            ui.post(() -> {
                try {
                    JSONArray arr = new JSONArray(m.extrasJson);
                    if (arr.length() > 0) {
                        JSONObject ex = arr.getJSONObject(0);
                        ex.put("uploaded", shown.length() == 0);
                        ex.put("uploadNote", shown);
                        m.extrasJson = arr.toString();
                    }
                } catch (Exception ignored) { }
                saveAll();
                if (adapter != null) adapter.notifyDataSetChanged();
                toast(shown.length() == 0 ? "Voice note terunggah" : "Voice note lokal saja — " + shown);
            });
        }).start();
    }

    /** Play/pause voice note dari file lokal bubble. */
    private void toggleVoicePlayback(final String path, final Button btn) {
        try {
            if (voicePlayer != null && path.equals(playingVoicePath)) {
                if (voicePlayer.isPlaying()) {
                    voicePlayer.pause();
                    btn.setText("▶ Putar");
                } else {
                    voicePlayer.start();
                    btn.setText("⏸ Jeda");
                }
                return;
            }
            if (voicePlayer != null) { voicePlayer.release(); voicePlayer = null; }
            voicePlayer = new MediaPlayer();
            voicePlayer.setDataSource(path);
            voicePlayer.setOnCompletionListener(mp -> {
                playingVoicePath = "";
                btn.setText("▶ Putar");
            });
            voicePlayer.prepare();
            voicePlayer.start();
            playingVoicePath = path;
            btn.setText("⏸ Jeda");
        } catch (Exception e) {
            toast("Voice note tidak bisa diputar: " + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        try { if (voicePlayer != null) voicePlayer.release(); } catch (Exception ignored) { }
        voicePlayer = null;
        try { if (recorder != null) recorder.release(); } catch (Exception ignored) { }
        recorder = null;
        try { if (speechRecognizer != null) speechRecognizer.destroy(); }
        catch (Exception ignored) { }
        speechRecognizer = null;
        try { if (tts != null) { tts.stop(); tts.shutdown(); } }
        catch (Exception ignored) { }
        tts = null;
        super.onDestroy();
    }

    private void stopTts() {
        try { if (tts != null) tts.stop(); } catch (Exception ignored) { }
        if (ttsStopBtn != null) ttsStopBtn.setVisibility(View.GONE);
        setAvatarState(AvatarView.HAPPY);
    }

    private void speakReply(String text) {
        // 25.0 terkendali: default hanya balas suara bila input suara;
        // ttsAlways di Pengaturan untuk selalu bicara. ttsOn = master.
        boolean should = replyShouldSpeak || prefs.getBoolean("ttsAlways", false);
        replyShouldSpeak = false;
        if (!should || !prefs.getBoolean("ttsOn", true)
                || text == null || isAppErrorText(text)) return;
        String clean = text.replaceAll("(?m)^\\[(media|widget|card|voice):.*\\]$", " ")
                .replaceAll("[#*`>_\\[\\]()]", " ").trim();
        if (clean.length()>600) clean=clean.substring(0,600);
        final String say=clean;
        Runnable go=() -> {
            setAvatarState(AvatarView.TALKING);
            if (ttsStopBtn != null) ttsStopBtn.setVisibility(View.VISIBLE);
            tts.speak(say, TextToSpeech.QUEUE_FLUSH, null, "reply");
        };
        if (tts==null) {
            tts=new TextToSpeech(this, st->{ if(st==TextToSpeech.SUCCESS){ tts.setLanguage(new Locale("id","ID"));
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                    public void onStart(String id){
                        ui.post(() -> { if (ttsStopBtn != null)
                            ttsStopBtn.setVisibility(View.VISIBLE); });
                    }
                    public void onDone(String id){ ui.post(() -> {
                        if (ttsStopBtn != null) ttsStopBtn.setVisibility(View.GONE);
                        setAvatarState(AvatarView.HAPPY); }); }
                    public void onError(String id){ ui.post(() -> {
                        if (ttsStopBtn != null) ttsStopBtn.setVisibility(View.GONE);
                        setAvatarState(AvatarView.HAPPY); }); }});
                go.run(); }});
        } else go.run();
    }
    private void pickAttachment() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "text/*", "application/json"});
        try {
            startActivityForResult(intent, REQ_ATTACH);
        } catch (Exception e) {
            toast("Pemilih file tidak tersedia");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_VOICE) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                String heard = results.get(0);
                String cur = input.getText().toString().trim();
                input.setText(cur.length() == 0 ? heard : cur + " " + heard);
                input.setSelection(input.getText().length());
                lastInputWasVoice = true;
            }
        } else if (requestCode == REQ_ATTACH && data.getData() != null) {
            final Uri uri = data.getData();
            toast("Membaca lampiran…");
            new Thread(() -> {
                Msg att = readAttachment(uri);
                ui.post(() -> {
                    if (att == null) { toast("Lampiran gagal dibaca / terlalu besar"); return; }
                    pendingAtt = att;
                    refreshAttChip();
                    toast("Lampiran siap: " + att.attName);
                });
            }).start();
        }
    }

    private void refreshAttChip() {
        if (pendingAtt == null) {
            attRow.setVisibility(View.GONE);
        } else {
            attRow.setVisibility(View.VISIBLE);
            attChip.setText((pendingAtt.attIsImage() ? "🖼 " : "📄 ") + pendingAtt.attName);
        }
    }

    private Msg readAttachment(Uri uri) {
        try {
            String name = "lampiran";
            Cursor cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0 && cursor.getString(idx) != null) name = cursor.getString(idx);
                }
                cursor.close();
            }
            String mime = getContentResolver().getType(uri);
            if (mime == null) mime = "application/octet-stream";
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            Msg att = new Msg("user", "");
            att.attName = name; att.attMime = mime;
            if (mime.startsWith("image/")) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                in.close();
                if (bmp == null) return null;
                int max = 1024;
                if (bmp.getWidth() > max || bmp.getHeight() > max) {
                    float scale = Math.min((float) max / bmp.getWidth(), (float) max / bmp.getHeight());
                    bmp = Bitmap.createScaledBitmap(bmp,
                            Math.max(1, Math.round(bmp.getWidth() * scale)),
                            Math.max(1, Math.round(bmp.getHeight() * scale)), true);
                }
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos);
                att.attData = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP);
                att.attMime = "image/jpeg";
            } else {
                byte[] buf = new byte[8192];
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                int n;
                while ((n = in.read(buf)) > 0) {
                    baos.write(buf, 0, n);
                    if (baos.size() > 200000) { in.close(); return null; }
                }
                in.close();
                String content = new String(baos.toByteArray(), StandardCharsets.UTF_8);
                att.attData = content.length() > 50000 ? content.substring(0, 50000) : content;
            }
            return att;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- Menu pesan: salin / salin kode / edit / regenerate ----------

    private List<String> extractCodeBlocks(String text) {
        List<String> blocks = new ArrayList<String>();
        String[] parts = text.split("```", -1);
        for (int i = 1; i < parts.length; i += 2) {
            String block = parts[i];
            int nl = block.indexOf('\n');
            if (nl >= 0 && block.substring(0, nl).trim().matches("[A-Za-z0-9_+#.-]*")) {
                block = block.substring(nl + 1);
            }
            blocks.add(block.trim());
        }
        return blocks;
    }

    private void copyText(String label, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(label, text));
        toast("Disalin");
    }

    private void showMessageMenu(final int pos) {
        final Msg m = active.messages.get(pos);
        final boolean mine = "user".equals(m.role);
        final boolean lastAssistant = !mine && pos == active.messages.size() - 1;
        final List<String> blocks = extractCodeBlocks(m.text);
        final List<String> items = new ArrayList<String>();
        items.add("Salin pesan");
        if (!blocks.isEmpty()) items.add("Salin blok kode");
        if (mine) items.add("Edit dan kirim ulang");
        if (lastAssistant) items.add("Regenerate");
        items.add("Bagikan pesan");
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(mine ? "Pesanmu" : "Jawaban")
                .setItems(items.toArray(new String[0]), (d, w) -> {
                    String pick = items.get(w);
                    if ("Salin pesan".equals(pick)) {
                        copyText("Agen Default", m.text);
                    } else if ("Salin blok kode".equals(pick)) {
                        StringBuilder sb = new StringBuilder();
                        for (String b : blocks) { if (sb.length() > 0) sb.append("\n\n"); sb.append(b); }
                        copyText("Kode Agen Default", sb.toString());
                    } else if (pick.startsWith("Edit")) {
                        showEdit(pos);
                    } else if ("Regenerate".equals(pick)) {
                        active.messages.remove(pos);
                        startReply();
                    } else if ("Bagikan pesan".equals(pick)) {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, m.text);
                        startActivity(Intent.createChooser(send, "Bagikan pesan"));
                    }
                }).show();
    }

    private void showEdit(final int pos) {
        final EditText e = new EditText(this);
        e.setText(active.messages.get(pos).text);
        e.setMinLines(3);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setGravity(Gravity.TOP | Gravity.START);
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Edit pesan")
                .setView(e)
                .setPositiveButton("Kirim ulang", (d, w) -> {
                    String text = e.getText().toString().trim();
                    if (text.length() == 0) return;
                    while (active.messages.size() > pos + 1)
                        active.messages.remove(active.messages.size() - 1);
                    active.messages.get(pos).text = text;
                    active.title = titleOf(active);
                    startReply();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ---------- Adapter ----------

    private class ConvAdapter extends BaseAdapter {
        @Override public int getCount() { return drawerRows.size(); }
        @Override public Object getItem(int i) { return drawerRows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int i) {
            return drawerRows.get(i) instanceof Conv ? 1 : 0;
        }
        @Override public boolean isEnabled(int i) {
            return drawerRows.get(i) instanceof Conv;
        }
        @Override public View getView(int pos, View convert, ViewGroup parent) {
            Object item = drawerRows.get(pos);
            if (!(item instanceof Conv)) {
                String label = String.valueOf(item);
                boolean header = label.startsWith("OBROLAN ");
                TextView h = new TextView(MainActivity.this);
                h.setText(label);
                h.setTextColor(header ? C_MUTED : C_MUTED);
                h.setTextSize(header ? 12 : 13);
                h.setTypeface(header ? fontSemi : fontRegular);
                h.setPadding(dp(10), header ? dp(14) : dp(6), dp(10), dp(4));
                h.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                return h;
            }
            Conv c = (Conv) item;
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(10), dp(10), dp(10), dp(10));
            row.setBackground(rounded(c == active ? C_RAISED : Color.TRANSPARENT, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(3), 0, dp(3));
            row.setLayoutParams(lp);
            TextView t = new TextView(MainActivity.this);
            t.setText(c.title); t.setTextColor(C_TEXT); t.setTextSize(15);
            t.setTypeface(fontSemi);
            t.setSingleLine(true);
            row.addView(t);
            String snippet = "";
            for (int i = c.messages.size() - 1; i >= 0; i--) {
                if (c.messages.get(i).text.trim().length() > 0) { snippet = c.messages.get(i).text.trim(); break; }
            }
            TextView s = new TextView(MainActivity.this);
            s.setText(snippet.replace("\n", " "));
            s.setTextColor(C_MUTED); s.setTextSize(12); s.setSingleLine(true);
            row.addView(s);
            TextView when = new TextView(MainActivity.this);
            when.setText(new SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID"))
                    .format(new Date(c.updatedAt)) + " · " + c.messages.size() + " pesan");
            when.setTextColor(C_MUTED); when.setTextSize(11);
            row.addView(when);
            return row;
        }
    }

    private class MsgAdapter extends BaseAdapter {
        @Override public int getCount() { return active.messages.size(); }
        @Override public Object getItem(int i) { return active.messages.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int pos, View convert, ViewGroup parent) {
            final Msg m = active.messages.get(pos);
            boolean mine = "user".equals(m.role);
            float msgSize = prefs.getFloat("textSize", 15f);
            int screenW = getResources().getDisplayMetrics().widthPixels;

            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(8), 0, dp(8));

            if (mine) {
                row.setGravity(Gravity.END);
                LinearLayout bubbleBox = new LinearLayout(MainActivity.this);
                bubbleBox.setOrientation(LinearLayout.VERTICAL);
                bubbleBox.setPadding(dp(16), dp(11), dp(16), dp(9));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(C_RAISED);
                bg.setCornerRadii(new float[]{dp(20), dp(20), dp(20), dp(20),
                        dp(6), dp(6), dp(20), dp(20)});
                bubbleBox.setBackground(bg);
                bubbleBox.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                addAttachmentViews(bubbleBox, m, true, (int) (screenW * 0.78f));
                addExtrasViews(bubbleBox, m);
                TextView bubble = text("", msgSize, C_TEXT, false);
                bubble.setText(renderMarkdown(displayText(m)));
                if (displayText(m).length() == 0 && m.hasExtras())
                    bubble.setVisibility(View.GONE);
                bubble.setLineSpacing(0, 1.24f);
                bubble.setMaxWidth((int) (screenW * 0.78f) - dp(32));
                bubble.setTextIsSelectable(true);
                bubble.setMovementMethod(LinkMovementMethod.getInstance());
                bubble.setLinkTextColor(C_ACCENT);
                bubbleBox.addView(bubble);
                TextView time = text(new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(m.ts)),
                        10, C_MUTED, false);
                time.setGravity(Gravity.END);
                bubbleBox.addView(time);
                row.addView(bubbleBox);
                return row;
            }

            // Asisten: avatar agen + konten lebar penuh (gaya aplikasi premium)
            ImageView avatar = new ImageView(MainActivity.this);
            AvatarStore.apply(MainActivity.this, avatar);
            avatar.setContentDescription("Avatar Agen Default");
            LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(dp(34), dp(34));
            avLp.setMargins(0, dp(2), dp(10), 0);
            avatar.setLayoutParams(avLp);
            row.addView(avatar);

            LinearLayout column = new LinearLayout(MainActivity.this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setBackground(rounded(C_SURFACE, 20));
            column.setPadding(dp(16), dp(12), dp(16), dp(10));
            column.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            column.addView(text("Agen Default", 13, C_TEXT, true));
            addAttachmentViews(column, m, false, screenW - dp(90));

            if (m.text.length() == 0 && m.options.isEmpty() && !m.hasExtras()) {
                int phase = (int) ((System.currentTimeMillis() / 380) % 3);
                StringBuilder dots = new StringBuilder();
                for (int i = 0; i < 3; i++) dots.append(i <= phase ? "● " : "○ ");
                TextView typing = text(dots.toString().trim(), 13, C_MUTED, false);
                typing.setPadding(0, dp(6), 0, dp(2));
                column.addView(typing);
            } else {
                if (displayText(m).length() > 0) addMessageSegments(column, m, msgSize);
                addExtrasViews(column, m);
                // Baris aksi: salin, regenerate (terakhir), bagikan, jam
                LinearLayout actions = new LinearLayout(MainActivity.this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                actions.setGravity(Gravity.CENTER_VERTICAL);
                actions.setPadding(0, dp(4), 0, 0);
                ImageButton copyBtn = iconBtn(R.drawable.ic_copy, "Salin jawaban", C_MUTED, 0, 34);
                copyBtn.setOnClickListener(v -> copyText("Agen Default", m.text));
                actions.addView(copyBtn);
                if (pos == active.messages.size() - 1 && !streaming) {
                    ImageButton regenBtn = iconBtn(R.drawable.ic_refresh, "Regenerate", C_MUTED, 0, 34);
                    regenBtn.setOnClickListener(v -> {
                        active.messages.remove(pos);
                        startReply();
                    });
                    actions.addView(regenBtn);
                }
                ImageButton shareBtn = iconBtn(R.drawable.ic_share, "Bagikan jawaban", C_MUTED, 0, 34);
                shareBtn.setOnClickListener(v -> {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_TEXT, m.text);
                    startActivity(Intent.createChooser(send, "Bagikan pesan"));
                });
                actions.addView(shareBtn);
                TextView time = text(new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(m.ts)),
                        11, C_MUTED, false);
                time.setPadding(dp(6), 0, 0, 0);
                actions.addView(time);
                column.addView(actions);
                addOptionButtons(column, m, pos);
            }
            row.addView(column);
            return row;
        }
    }

    /**
     * 22.0: tombol pilihan ketuk (SSE "options") di bawah bubble asisten:
     * outline putus-putus, lebar penuh, maks 4. Hanya pesan terakhir yang
     * belum dijawab; ketuk = kirim teks itu sebagai pesan user berikutnya.
     */
    private void addOptionButtons(LinearLayout column, final Msg m, int pos) {
        if (m.options.isEmpty() || m.optionsUsed) return;
        if (pos != active.messages.size() - 1) return;
        String q = m.optionsQuestion == null ? "" : m.optionsQuestion.trim();
        if (q.length() > 0 && !m.text.contains(q)) {
            TextView qv = text(q, 15, C_TEXT, true);
            qv.setPadding(0, dp(6), 0, dp(2));
            column.addView(qv);
        }
        final List<Button> buttons = new ArrayList<Button>();
        int count = Math.min(4, m.options.size());
        for (int i = 0; i < count; i++) {
            final String opt = m.options.get(i);
            Button b = new Button(MainActivity.this);
            b.setText(opt);
            b.setAllCaps(false);
            b.setTextSize(15);
            b.setTypeface(fontRegular);
            b.setTextColor(C_TEXT);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setSingleLine(false);
            GradientDrawable bg = rounded(Color.TRANSPARENT, 14);
            bg.setStroke(Math.max(1, dp(1)), C_ACCENT, dp(5), dp(4));
            b.setBackground(bg);
            b.setPadding(dp(16), dp(10), dp(16), dp(10));
            b.setMinHeight(dp(52));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(7), 0, 0);
            b.setLayoutParams(lp);
            b.setEnabled(!streaming);
            b.setAlpha(streaming ? 0.55f : 1f);
            b.setOnClickListener(v -> {
                if (streaming || m.optionsUsed) return;
                m.optionsUsed = true;
                for (Button other : buttons) {
                    other.setEnabled(false);
                    other.setAlpha(0.45f);
                }
                saveAll();
                sendUserText(opt, false);
            });
            buttons.add(b);
            column.addView(b);
        }
    }


    /** Teks tampil: penanda [media:/widget:/card:/voice:..] disembunyikan bila
     *  extras native-nya ada (dirender sebagai view); tanpa extras penanda
     *  tetap tampil sebagai teks ringkas agar riwayat tidak kosong. */
    private String displayText(Msg m) {
        if (m == null || m.text == null) return "";
        if (!m.hasExtras()) return m.text;
        StringBuilder sb = new StringBuilder();
        for (String line : m.text.split("\n", -1)) {
            String t = line.trim();
            if ((t.startsWith("[media:") || t.startsWith("[widget:")
                    || t.startsWith("[card:") || t.startsWith("[voice:"))
                    && t.endsWith("]")) continue;
            if (sb.length() > 0) sb.append("\n");
            sb.append(line);
        }
        return sb.toString().trim();
    }

    /** 23.0: render native extras SSE (media/widget/card) + voice note user. */
    private void addExtrasViews(LinearLayout box, final Msg m) {
        if (!m.hasExtras()) return;
        JSONArray arr;
        try { arr = new JSONArray(m.extrasJson); } catch (Exception e) { return; }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject ex = arr.optJSONObject(i);
            if (ex == null) continue;
            final int at = i;
            String type = ex.optString("type", "");
            try {
                if ("media".equals(type)) box.addView(mediaView(ex));
                else if ("widget".equals(type)) box.addView(widgetView(m, ex, at));
                else if ("card".equals(type)) box.addView(cardView(ex));
                else if ("voice".equals(type)) box.addView(voiceView(ex));
            } catch (Exception ignored) { }
        }
    }

    private LinearLayout extraCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = rounded(C_RAISED, 16);
        bg.setStroke(Math.max(1, dp(1)), darkTheme ? Theme.LINE_DARK : Theme.LINE_LIGHT);
        c.setBackground(bg);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(4));
        c.setLayoutParams(lp);
        return c;
    }

    /** URL media: absolut dipakai apa adanya, relatif ditempel ke backend. */
    private String resolveBackendUrl(String url, String path) {
        String u = url == null ? "" : url.trim();
        if (u.length() == 0) u = path == null ? "" : path.trim();
        if (u.length() == 0) return "";
        if (u.startsWith("http://") || u.startsWith("https://")) return u;
        String base = backendUrl();
        if (base.length() == 0) return u;
        return base + (u.startsWith("/") ? u : "/" + u);
    }

    /** Badge mode/model besar 25.0: MP4 Agnes vs GIF prosedural lokal. */
    private String mediaBadge(JSONObject ex, String kind, String url) {
        String badge = ex.optString("badge", "");
        if (badge.length() > 0) return badge;
        String mode = ex.optString("mode", "");
        String model = ex.optString("model", "");
        String provider = ex.optString("provider", "");
        String path = (ex.optString("path", "") + " " + url).toLowerCase(Locale.ROOT);
        if ("provider".equals(mode)) {
            return (kind.contains("video") || path.contains(".mp4") ? "MP4 " : "Gambar ")
                    + (provider.length() > 0 ? provider + " " : "") + model;
        }
        if (path.contains(".gif") || kind.contains("video"))
            return "GIF PROSEDURAL LOKAL — BUKAN AI, BUKAN MP4";
        return "PNG prosedural lokal — bukan AI provider";
    }

    private File inlineVideoFile(String url) {
        File dir = new File(getCacheDir(), "media");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "inline-" + Integer.toHexString(url.hashCode()) + ".mp4");
    }

    /** Unduh media dengan token ke cache (deterministik), lalu callback file. */
    private void downloadMediaToCache(final String url, final File out,
                                      final Runnable onDone) {
        synchronized (MEDIA_LOADING) {
            if (MEDIA_LOADING.contains(url)) return;
            MEDIA_LOADING.add(url);
        }
        toast("Mengunduh video untuk putar inline…");
        new Thread(() -> {
            String error = null;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(15000); conn.setReadTimeout(180000);
                String token = prefs.getString("backendToken", "").trim();
                if (token.length() > 0 && backendUrl().length() > 0
                        && url.startsWith(backendUrl()))
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                File tmp = new File(out.getParentFile(), out.getName() + ".part");
                try (InputStream in = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384]; int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                }
                if (out.exists()) out.delete();
                if (!tmp.renameTo(out)) throw new Exception("gagal simpan cache video");
            } catch (Exception e) {
                error = e.getMessage();
            } finally {
                if (conn != null) conn.disconnect();
                synchronized (MEDIA_LOADING) { MEDIA_LOADING.remove(url); }
            }
            final String err = error;
            ui.post(() -> {
                if (err != null) {
                    MEDIA_FAILED.add(url);
                    toast("Unduh video gagal: " + err);
                } else {
                    MEDIA_FAILED.remove(url);
                    MEDIA_AUTOPLAY.add(url);
                    if (onDone != null) onDone.run();
                }
                if (adapter != null) adapter.notifyDataSetChanged();
            });
        }).start();
    }

    private View mediaView(final JSONObject ex) {
        final String kind = ex.optString("kind", "image").toLowerCase(Locale.ROOT);
        final String url = resolveBackendUrl(ex.optString("url", ""), ex.optString("path", ""));
        final String prompt = ex.optString("prompt", "");
        final String badge = mediaBadge(ex, kind, url);
        final boolean providerMode = "provider".equals(ex.optString("mode", ""))
                || badge.startsWith("MP4") || badge.startsWith("Gambar Agnes");
        LinearLayout c = extraCard();
        // 25.0 badge besar di atas kartu.
        TextView badgeView = text(badge, 14, Color.WHITE, true);
        badgeView.setGravity(Gravity.CENTER);
        badgeView.setBackground(rounded(providerMode
                ? Color.rgb(22, 163, 74) : Color.rgb(217, 119, 6), 12));
        badgeView.setPadding(dp(10), dp(8), dp(10), dp(8));
        c.addView(badgeView);
        long bytes = ex.optLong("bytes", 0);
        if (bytes > 0) {
            TextView meta = text(bytes + " byte"
                    + (ex.optString("model", "").length() > 0
                        ? " · " + ex.optString("model", "") : ""), 11, C_MUTED, false);
            meta.setPadding(0, dp(4), 0, 0);
            c.addView(meta);
        }
        String lowPath = (ex.optString("path", "") + " " + url).toLowerCase(Locale.ROOT);
        boolean isMp4 = lowPath.contains(".mp4") || lowPath.contains(".webm")
                || (providerMode && kind.contains("video"));
        boolean isGif = lowPath.contains(".gif");
        boolean image = !isMp4 && (kind.contains("image") || kind.contains("photo")
                || kind.contains("picture") || isGif
                || url.matches("(?i).*\\.(png|jpe?g|webp|gif)(\\?.*)?$"));
        final Button playBtn = smallButton("▶ Putar inline");
        if (isMp4 && url.length() > 0) {
            // 25.0 putar MP4 inline: unduh dengan token ke cache dulu.
            final File cached = inlineVideoFile(url);
            if (cached.isFile() && cached.length() > 0) {
                final VideoView vv = new VideoView(this);
                vv.setVideoPath(cached.getAbsolutePath());
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
                vlp.setMargins(0, dp(8), 0, 0);
                vv.setLayoutParams(vlp);
                vv.setOnPreparedListener(mp -> {
                    mp.setLooping(false);
                    if (MEDIA_AUTOPLAY.remove(url)) {
                        vv.start();
                        playBtn.setText("⏸ Jeda");
                    } else {
                        vv.seekTo(1);
                    }
                });
                vv.setOnCompletionListener(mp -> playBtn.setText("▶ Putar inline"));
                vv.setOnErrorListener((mp, what, extra) -> {
                    toast("Video inline gagal diputar, pakai Buka eksternal");
                    playBtn.setText("▶ Putar inline");
                    return true;
                });
                vv.setOnClickListener(v -> {
                    if (vv.isPlaying()) { vv.pause(); playBtn.setText("▶ Putar inline"); }
                    else { vv.start(); playBtn.setText("⏸ Jeda"); }
                });
                c.addView(vv);
                playBtn.setOnClickListener(v -> {
                    if (vv.isPlaying()) { vv.pause(); playBtn.setText("▶ Putar inline"); }
                    else { vv.start(); playBtn.setText("⏸ Jeda"); }
                });
            } else if (MEDIA_FAILED.contains(url)) {
                TextView thumb = text("🎬 MP4 gagal diunduh untuk inline", 15, C_MUTED, true);
                thumb.setGravity(Gravity.CENTER);
                thumb.setBackground(rounded(C_CODE_BG, 12));
                thumb.setPadding(dp(12), dp(24), dp(12), dp(24));
                c.addView(thumb);
                playBtn.setText("↻ Coba unduh lagi");
                playBtn.setOnClickListener(v -> {
                    MEDIA_FAILED.remove(url);
                    downloadMediaToCache(url, cached, null);
                });
            } else {
                TextView thumb = text("🎬 MP4 siap diunduh untuk putar inline", 15, C_TEXT, true);
                thumb.setGravity(Gravity.CENTER);
                thumb.setBackground(rounded(C_CODE_BG, 12));
                thumb.setPadding(dp(12), dp(24), dp(12), dp(24));
                c.addView(thumb);
                playBtn.setText("▶ Unduh & putar inline");
                playBtn.setOnClickListener(v -> downloadMediaToCache(url, cached, null));
            }
        } else if (image && url.length() > 0) {
            Bitmap cachedBmp = MEDIA_CACHE.get(url);
            if (cachedBmp != null) {
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(cachedBmp);
                iv.setAdjustViewBounds(true);
                iv.setMaxHeight(dp(320));
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setContentDescription(prompt.length() > 0 ? prompt : "Gambar dari agen");
                iv.setOnClickListener(v -> downloadAndOpen(url, kind));
                c.addView(iv);
            } else if (MEDIA_FAILED.contains(url)) {
                c.addView(text("🖼 Gambar gagal dimuat dari backend.", 13, C_MUTED, false));
            } else {
                c.addView(text(isGif ? "🎞 Memuat GIF prosedural…" : "🖼 Memuat gambar…",
                        13, C_MUTED, false));
                loadMediaBitmap(url);
            }
        } else {
            TextView thumb = text(isGif ? "🎞 GIF" : "🎬 Video", 28, C_TEXT, true);
            thumb.setGravity(Gravity.CENTER);
            thumb.setBackground(rounded(C_CODE_BG, 12));
            thumb.setPadding(dp(12), dp(28), dp(12), dp(28));
            c.addView(thumb);
        }
        if (prompt.length() > 0) {
            TextView cap = text(prompt, 12, C_MUTED, false);
            cap.setPadding(0, dp(8), 0, 0);
            c.addView(cap);
        }
        if (url.length() > 0) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(8), 0, 0);
            if (isMp4) row.addView(playBtn);
            Button open = smallButton(image ? "Buka / unduh gambar" : "Buka eksternal");
            open.setOnClickListener(v -> downloadAndOpen(url, kind));
            row.addView(open);
            c.addView(row);
        } else {
            c.addView(text("Media tanpa URL dari backend.", 12, C_MUTED, false));
        }
        return c;
    }

    /** Unduh gambar media dengan auth Bearer backend, cache di memori. */
    private void loadMediaBitmap(final String url) {
        synchronized (MEDIA_LOADING) {
            if (MEDIA_LOADING.contains(url) || MEDIA_CACHE.containsKey(url)) return;
            MEDIA_LOADING.add(url);
        }
        new Thread(() -> {
            Bitmap bmp = null;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(15000); conn.setReadTimeout(60000);
                String token = prefs.getString("backendToken", "").trim();
                if (token.length() > 0 && backendUrl().length() > 0
                        && url.startsWith(backendUrl()))
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    byte[] bytes = readAllBytes(conn.getInputStream());
                    bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                }
            } catch (Exception ignored) { }
            finally { if (conn != null) conn.disconnect(); }
            final Bitmap got = bmp;
            ui.post(() -> {
                synchronized (MEDIA_LOADING) { MEDIA_LOADING.remove(url); }
                if (got != null) MEDIA_CACHE.put(url, got);
                else MEDIA_FAILED.add(url);
                if (adapter != null) adapter.notifyDataSetChanged();
            });
        }).start();
    }

    /** Unduh media (auth bila dari backend) ke cache lalu buka dengan aplikasi HP. */
    private void downloadAndOpen(final String url, final String kind) {
        toast("Mengunduh media…");
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(15000); conn.setReadTimeout(120000);
                String token = prefs.getString("backendToken", "").trim();
                if (token.length() > 0 && backendUrl().length() > 0
                        && url.startsWith(backendUrl()))
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                String mime = conn.getContentType();
                if (mime == null || mime.length() == 0)
                    mime = kind.contains("gif") ? "image/gif"
                            : kind.contains("video") ? "video/mp4" : "image/jpeg";
                String ext = mime.contains("gif") ? ".gif" : mime.contains("video") ? ".mp4"
                        : mime.contains("png") ? ".png" : ".jpg";
                File dir = new File(getCacheDir(), "media");
                if (!dir.exists()) dir.mkdirs();
                final File out = new File(dir, "media-" + System.currentTimeMillis() + ext);
                try (InputStream in = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                }
                conn.disconnect();
                final String mimeFinal = mime;
                ui.post(() -> {
                    try {
                        Uri uri = FileShareProvider.uriFor(this, out);
                        Intent view = new Intent(Intent.ACTION_VIEW);
                        view.setDataAndType(uri, mimeFinal);
                        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(view, "Buka media"));
                    } catch (Exception e) {
                        toast("Media terunduh ke cache, tapi tidak ada aplikasi pembuka: "
                                + e.getMessage());
                    }
                });
            } catch (Exception e) {
                ui.post(() -> toast("Unduh media gagal: " + e.getMessage()));
            }
        }).start();
    }

    private View widgetView(final Msg m, final JSONObject ex, final int at) {
        String kind = ex.optString("kind", "text").toLowerCase(Locale.ROOT);
        String title = ex.optString("title", "");
        String body = ex.optString("body", "");
        JSONArray items = ex.optJSONArray("items");
        LinearLayout c = extraCard();
        if (title.length() > 0) c.addView(text(title, 15, C_TEXT, true));
        if (body.length() > 0) {
            TextView b = text(body, 14, C_TEXT, false);
            b.setPadding(0, dp(4), 0, dp(4));
            c.addView(b);
        }
        if (kind.contains("check")) {
            JSONArray checked = ex.optJSONArray("checked");
            final Set<Integer> done = new HashSet<Integer>();
            if (checked != null) for (int i = 0; i < checked.length(); i++)
                done.add(checked.optInt(i, -1));
            if (items != null) for (int i = 0; i < items.length(); i++) {
                final int idx = i;
                CheckBox cb = new CheckBox(this);
                cb.setText(items.optString(i, ""));
                cb.setTextColor(C_TEXT);
                cb.setTextSize(14);
                cb.setTypeface(fontRegular);
                cb.setChecked(done.contains(idx));
                cb.setOnCheckedChangeListener((btn, isChecked) -> {
                    // State lokal persisten di extras pesan ini.
                    try {
                        JSONArray arr = new JSONArray(m.extrasJson);
                        JSONObject w = arr.getJSONObject(at);
                        JSONArray cur = w.optJSONArray("checked");
                        Set<Integer> set = new HashSet<Integer>();
                        if (cur != null) for (int j = 0; j < cur.length(); j++)
                            set.add(cur.optInt(j, -1));
                        if (isChecked) set.add(idx); else set.remove(idx);
                        JSONArray next = new JSONArray();
                        for (Integer v : set) if (v >= 0) next.put(v.intValue());
                        w.put("checked", next);
                        m.extrasJson = arr.toString();
                        saveAll();
                    } catch (Exception ignored) { }
                });
                c.addView(cb);
            }
        } else if (kind.contains("chart") || kind.contains("bar")) {
            double max = 0;
            List<String[]> rows = new ArrayList<String[]>();
            if (items != null) for (int i = 0; i < items.length(); i++) {
                String item = items.optString(i, "");
                int colon = item.lastIndexOf(':');
                String label = colon > 0 ? item.substring(0, colon).trim() : item;
                double value = 0;
                if (colon > 0) {
                    try { value = Double.parseDouble(
                            item.substring(colon + 1).trim().replace(",", ".")); }
                    catch (Exception ignored) { }
                }
                rows.add(new String[]{label, String.valueOf(value)});
                if (value > max) max = value;
            }
            for (String[] r : rows) {
                double value = Double.parseDouble(r[1]);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(3), 0, dp(3));
                TextView label = text(r[0], 12, C_TEXT, false);
                label.setLayoutParams(new LinearLayout.LayoutParams(dp(88),
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                row.addView(label);
                View bar = new View(this);
                int w = max > 0 ? Math.max(dp(4), (int) (dp(150) * value / max)) : dp(4);
                bar.setLayoutParams(new LinearLayout.LayoutParams(w, dp(16)));
                bar.setBackground(rounded(C_ACCENT, 6));
                row.addView(bar);
                TextView val = text(value == Math.floor(value)
                        ? String.valueOf((long) value) : String.valueOf(value),
                        12, C_MUTED, true);
                val.setPadding(dp(8), 0, 0, 0);
                row.addView(val);
                c.addView(row);
            }
        } else if (kind.contains("form")) {
            if (items != null) for (int i = 0; i < items.length(); i++)
                c.addView(text("• " + items.optString(i, ""), 13, C_MUTED, false));
            final EditText inputF = new EditText(this);
            inputF.setHint("Tulis jawabanmu…");
            inputF.setHintTextColor(C_MUTED);
            inputF.setTextColor(C_TEXT);
            inputF.setTextSize(14);
            inputF.setTypeface(fontRegular);
            inputF.setBackground(rounded(C_SURFACE, 12));
            inputF.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.setMargins(0, dp(8), 0, dp(8));
            inputF.setLayoutParams(ilp);
            c.addView(inputF);
            final Button send = smallButton(ex.optBoolean("sent", false) ? "Sudah terkirim" : "Kirim");
            send.setEnabled(!ex.optBoolean("sent", false) && !streaming);
            send.setOnClickListener(v -> {
                String answer = inputF.getText().toString().trim();
                if (answer.length() == 0) { toast("Isi dulu jawabannya"); return; }
                try {
                    JSONArray arr = new JSONArray(m.extrasJson);
                    arr.getJSONObject(at).put("sent", true);
                    m.extrasJson = arr.toString();
                    saveAll();
                } catch (Exception ignored) { }
                send.setEnabled(false);
                send.setText("Sudah terkirim");
                String prefix = title.length() > 0 ? title + ": " : "";
                sendUserText(prefix + answer, false);
            });
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(send);
            c.addView(row);
        } else {
            // Kartu teks / kind tak dikenal: item sebagai daftar.
            if (items != null) for (int i = 0; i < items.length(); i++) {
                TextView item = text("• " + items.optString(i, ""), 14, C_TEXT, false);
                item.setPadding(0, dp(2), 0, dp(2));
                c.addView(item);
            }
        }
        return c;
    }

    private View cardView(final JSONObject ex) {
        final String url = ex.optString("url", "");
        LinearLayout c = extraCard();
        String title = ex.optString("title", url);
        c.addView(text("🔗 " + title, 15, C_ACCENT, true));
        String desc = ex.optString("description", ex.optString("body", ""));
        if (desc.length() > 0) {
            TextView d = text(desc, 13, C_TEXT, false);
            d.setPadding(0, dp(4), 0, dp(2));
            c.addView(d);
        }
        if (url.length() > 0) c.addView(text(url, 11, C_MUTED, false));
        c.setOnClickListener(v -> {
            if (url.length() == 0) return;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e) {
                toast("Tidak bisa buka tautan: " + e.getMessage());
            }
        });
        return c;
    }

    private View voiceView(final JSONObject ex) {
        final String path = ex.optString("path", "");
        int dur = ex.optInt("durationSec", 0);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final Button play = smallButton("▶ Putar");
        play.setOnClickListener(v -> {
            if (path.length() == 0 || !new File(path).isFile()) {
                toast("File voice note tidak ada lagi di HP ini");
                return;
            }
            toggleVoicePlayback(path, play);
        });
        row.addView(play);
        String label = "🎙 Voice note" + (dur > 0 ? " · " + dur + " dtk" : "")
                + (ex.optBoolean("uploaded", false) ? " · terunggah"
                        : ex.optString("uploadNote", "").length() > 0
                                ? " · lokal (" + ex.optString("uploadNote", "") + ")" : "");
        TextView t = text(label, 13, C_TEXT, false);
        t.setPadding(dp(8), 0, 0, 0);
        row.addView(t);
        return row;
    }

    private void addAttachmentViews(LinearLayout box, Msg m, boolean mine, int maxW) {
        if (m.hasAtt() && m.attIsImage() && m.attData.length() > 0) {
            try {
                byte[] bytes = android.util.Base64.decode(m.attData, android.util.Base64.NO_WRAP);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) {
                    ImageView iv = new ImageView(this);
                    iv.setImageBitmap(bmp);
                    iv.setAdjustViewBounds(true);
                    iv.setMaxWidth(maxW);
                    iv.setMaxHeight(dp(300));
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    box.addView(iv);
                }
            } catch (Exception ignored) { }
        }
        if (m.hasAtt() && !m.attIsImage()) {
            TextView chip = text("📄 " + m.attName, 13, mine ? C_ON_ACCENT : C_TEXT, true);
            chip.setPadding(0, dp(2), 0, dp(4));
            box.addView(chip);
        }
    }

    /** Render pesan asisten per segmen: teks markdown + kartu kode dengan salin. */
    private void addMessageSegments(LinearLayout column, Msg m, float msgSize) {
        String[] parts = displayText(m).split("```", -1);
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (i % 2 == 1) {
                String lang = "kode";
                String code = part;
                int nl = part.indexOf('\n');
                if (nl >= 0) {
                    String first = part.substring(0, nl).trim();
                    if (first.matches("[A-Za-z0-9_+#.-]{1,20}")) {
                        lang = first;
                        code = part.substring(nl + 1);
                    }
                }
                final String codeFinal = code.replaceAll("\\s+$", "");
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                GradientDrawable cardBg = rounded(C_CODE_BG, 14);
                cardBg.setStroke(Math.max(1, dp(1)),
                        darkTheme ? Theme.LINE_DARK : Theme.LINE_LIGHT);
                card.setBackground(cardBg);
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardLp.setMargins(0, dp(8), 0, dp(8));
                card.setLayoutParams(cardLp);
                LinearLayout cardHead = new LinearLayout(this);
                cardHead.setOrientation(LinearLayout.HORIZONTAL);
                cardHead.setGravity(Gravity.CENTER_VERTICAL);
                cardHead.setPadding(dp(14), dp(4), dp(6), dp(4));
                TextView langView = text(lang, 12, C_MUTED, true);
                langView.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                cardHead.addView(langView);
                ImageButton copyCode = iconBtn(R.drawable.ic_copy, "Salin kode", C_MUTED, 0, 34);
                copyCode.setOnClickListener(v -> copyText("Kode Agen Default", codeFinal));
                cardHead.addView(copyCode);
                card.addView(cardHead);
                HorizontalScrollView hsv = new HorizontalScrollView(this);
                TextView codeView = new TextView(this);
                codeView.setText(codeFinal);
                codeView.setTypeface(Typeface.MONOSPACE);
                codeView.setTextSize(msgSize - 1.5f);
                codeView.setTextColor(C_TEXT);
                codeView.setPadding(dp(14), dp(4), dp(14), dp(12));
                codeView.setTextIsSelectable(true);
                hsv.addView(codeView);
                card.addView(hsv);
                column.addView(card);
            } else if (part.trim().length() > 0) {
                TextView body = text("", msgSize, C_TEXT, false);
                body.setText(renderMarkdown(part.trim()));
                body.setLineSpacing(0, 1.28f);
                body.setPadding(0, dp(3), 0, dp(3));
                body.setTextIsSelectable(true);
                body.setMovementMethod(LinkMovementMethod.getInstance());
                body.setLinkTextColor(C_ACCENT);
                column.addView(body);
            }
        }
    }

    // ---------- Markdown: heading, daftar, kutipan, tabel, kode, tautan ----------

    private CharSequence renderMarkdown(String src) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        String[] lines = src.split("\n", -1);
        boolean inCode = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) { inCode = !inCode; continue; }
            if (out.length() > 0) out.append("\n");
            if (inCode) {
                int start = out.length();
                out.append(line.length() == 0 ? " " : line);
                out.setSpan(new TypefaceSpan("monospace"), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new BackgroundColorSpan(C_CODE_BG), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(0.92f), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
                // Baris tabel: lewati pemisah |---|, render monospace sejajar
                String cells = trimmed.replaceAll("^\\||\\|$", "");
                if (cells.replaceAll("[|:\\- ]", "").length() == 0) {
                    if (out.length() > 0) out.delete(out.length() - 1, out.length());
                    continue;
                }
                int start = out.length();
                String[] cols = cells.split("\\|", -1);
                StringBuilder rowText = new StringBuilder();
                for (int c = 0; c < cols.length; c++) {
                    if (c > 0) rowText.append("  │  ");
                    rowText.append(cols[c].trim());
                }
                out.append(rowText.toString());
                out.setSpan(new TypefaceSpan("monospace"), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new BackgroundColorSpan(C_CODE_BG), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(0.92f), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.matches("^(-{3,}|\\*{3,}|_{3,})$")) {
                out.append("------------------------");
            } else if (line.startsWith("#")) {
                String h = line.replaceFirst("^#+\\s*", "");
                int start = out.length();
                appendInline(out, h);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(1.15f), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.startsWith("> ")) {
                int start = out.length();
                out.append("▎ ");
                appendInline(out, trimmed.substring(2));
                out.setSpan(new StyleSpan(Typeface.ITALIC), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(C_MUTED), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ")) {
                out.append("• ");
                appendInline(out, trimmed.substring(2));
            } else if (trimmed.matches("^\\d+[.)]\\s+.*")) {
                appendInline(out, trimmed);
            } else {
                appendInline(out, line);
            }
        }
        return out;
    }

    private void appendInline(SpannableStringBuilder out, String s) {
        int i = 0;
        while (i < s.length()) {
            // Tautan markdown [teks](url)
            if (s.charAt(i) == '[') {
                int close = s.indexOf("](", i);
                int end = close > 0 ? s.indexOf(')', close + 2) : -1;
                if (close > i && end > close) {
                    String label = s.substring(i + 1, close);
                    String url = s.substring(close + 2, end).trim();
                    int start = out.length();
                    out.append(label);
                    out.setSpan(new URLSpan(url), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 1; continue;
                }
            }
            // URL polos
            if (s.startsWith("http://", i) || s.startsWith("https://", i)) {
                int end = i;
                while (end < s.length() && !Character.isWhitespace(s.charAt(end))
                        && s.charAt(end) != ')' && s.charAt(end) != ']') end++;
                String url = s.substring(i, end);
                int start = out.length();
                out.append(url);
                out.setSpan(new URLSpan(url), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                i = end; continue;
            }
            if (s.startsWith("**", i) || s.startsWith("__", i)) {
                String mark = s.substring(i, i + 2);
                int end = s.indexOf(mark, i + 2);
                if (end > i) {
                    int start = out.length();
                    appendInline(out, s.substring(i + 2, end));
                    out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 2; continue;
                }
            }
            if (s.startsWith("~~", i)) {
                int end = s.indexOf("~~", i + 2);
                if (end > i) {
                    int start = out.length();
                    out.append(s.substring(i + 2, end));
                    out.setSpan(new StrikethroughSpan(), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 2; continue;
                }
            }
            if (s.charAt(i) == '`') {
                int end = s.indexOf('`', i + 1);
                if (end > i) {
                    int start = out.length();
                    out.append(s.substring(i + 1, end));
                    out.setSpan(new TypefaceSpan("monospace"), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    out.setSpan(new BackgroundColorSpan(C_CODE_BG), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 1; continue;
                }
            }
            if (s.charAt(i) == '*' || s.charAt(i) == '_') {
                char mark = s.charAt(i);
                int end = s.indexOf(mark, i + 1);
                if (end > i + 1) {
                    int start = out.length();
                    out.append(s.substring(i + 1, end));
                    out.setSpan(new StyleSpan(Typeface.ITALIC), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 1; continue;
                }
            }
            out.append(s.charAt(i));
            i++;
        }
    }

    // ---------- Pengaturan layar penuh ----------

    private void showSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void showPanel() { showPanel(0); }

    private void showPanel(int tab) {
        Intent i = new Intent(this, PanelActivity.class);
        i.putExtra("tab", tab);
        startActivity(i);
    }

    private Button shortcutChip(String label, final int tab) {
        Button b = smallButton(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, dp(40), 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> { toggleDrawer(false); showPanel(tab); });
        return b;
    }

    /** Bandingkan versi backend "24.1" < "25.0" secara numerik per segmen. */
    static int compareVersion(String a, String b) {
        String[] pa = String.valueOf(a == null ? "" : a).split("\\.");
        String[] pb = String.valueOf(b == null ? "" : b).split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int va = 0, vb = 0;
            try { va = i < pa.length ? Integer.parseInt(pa[i].replaceAll("[^0-9].*", "")) : 0; }
            catch (Exception ignored) { }
            try { vb = i < pb.length ? Integer.parseInt(pb[i].replaceAll("[^0-9].*", "")) : 0; }
            catch (Exception ignored) { }
            if (va != vb) return va < vb ? -1 : 1;
        }
        return 0;
    }

    /** Peringatan identitas backend 25.0; kosong = sehat. */
    static String backendWarningFor(String version, boolean mediaConfigured,
                                    String url) {
        StringBuilder sb = new StringBuilder();
        if (version == null || version.length() == 0
                || compareVersion(version, "24.1") < 0) {
            sb.append("⚠️ Backend lama terdeteksi (versi ")
              .append(version == null || version.length() == 0 ? "?" : version)
              .append(" < 24.1) di ").append(url)
              .append(" — video bisa jadi GIF prosedural. Deploy backend 25.0, ")
              .append("matikan backend lama, pastikan satu backend. Ketuk untuk Pengaturan.");
        }
        if (!mediaConfigured) {
            if (sb.length() > 0) sb.append("\n");
            sb.append("🔴 Media provider TIDAK terkonfigurasi di backend ")
              .append(url)
              .append(" — video akan error jujur (bukan MP4 Agnes). ")
              .append("Isi MEDIA_API_BASE/MEDIA_API_KEY/MEDIA_VIDEO_MODEL di .env backend. ")
              .append("Ketuk untuk Pengaturan.");
        }
        return sb.toString();
    }

    /** 25.0 cek identitas backend sekali per URL: versi/media/instance. */
    private void checkBackendIdentity() {
        final String base = backendUrl();
        if (base.length() == 0 || base.equals(identityCheckedFor)) return;
        identityCheckedFor = base;
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(base + "/health").openConnection();
                conn.setConnectTimeout(10000); conn.setReadTimeout(15000);
                String token = prefs.getString("backendToken", "").trim();
                if (token.length() > 0)
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                if (conn.getResponseCode() < 200 || conn.getResponseCode() >= 300) return;
                JSONObject o = new JSONObject(new String(
                        readAllBytes(conn.getInputStream()), StandardCharsets.UTF_8));
                JSONObject media = o.optJSONObject("media");
                boolean mediaConfigured = media != null
                        ? media.optBoolean("configured", false)
                        : o.optBoolean("mediaProviderConfigured", false);
                String version = jsonText(o, "version");
                String warning = backendWarningFor(version, mediaConfigured, base);
                prefs.edit()
                        .putString("backendVersion", version)
                        .putString("backendInstanceId", jsonText(o, "instanceId"))
                        .putString("backendStartedAt", jsonText(o, "startedAt"))
                        .putBoolean("backendMediaConfigured", mediaConfigured)
                        .putString("backendMediaProvider",
                                media == null ? "" : jsonText(media, "provider"))
                        .putString("backendMediaModel",
                                media == null ? "" : jsonText(media, "videoModel"))
                        .putString("backendWarning", warning)
                        .apply();
                ui.post(this::updateStatus);
            } catch (Exception ignored) {
                identityCheckedFor = ""; // coba lagi saat resume berikutnya
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private View drawerMenuItem(int icon, String label, boolean active, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        if (active) row.setBackground(rounded(C_RAISED, 16));
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setColorFilter(C_TEXT);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
        row.addView(iv);
        TextView tv = text(label, 16, C_TEXT, active);
        tv.setPadding(dp(14), 0, 0, 0);
        row.addView(tv);
        row.setOnClickListener(v -> { toggleDrawer(false); action.run(); });
        return row;
    }

    // ---------- Notifikasi selesai menjawab ----------

    private void ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    private void notifyDone(String preview) {
        if (!prefs.getBoolean("notifyDone", false)) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            String channelId = "agendefault_jawaban";
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = new NotificationChannel(channelId,
                        "Jawaban Agen Default", NotificationManager.IMPORTANCE_DEFAULT);
                nm.createNotificationChannel(channel);
            }
            Intent open = new Intent(this, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags);
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, channelId)
                    : new Notification.Builder(this);
            Notification notification = builder
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("Agen Default selesai menjawab")
                    .setContentText(trim(preview.replace("\n", " "), 120))
                    .setStyle(new Notification.BigTextStyle().bigText(trim(preview, 500)))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(1001, notification);
        } catch (Exception ignored) { }
    }

    // ---------- Kirim + streaming ----------

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private void scrollToBottom() {
        if (listView != null && adapter != null && adapter.getCount() > 0)
            listView.setSelection(adapter.getCount() - 1);
    }

    private void sendCurrent() {
        String text = input.getText().toString().trim();
        if (text.length() == 0 && pendingAtt == null) return;
        input.setText("");
        // 25.0 TTS default hanya balas suara bila inputnya suara.
        replyShouldSpeak = lastInputWasVoice;
        lastInputWasVoice = false;
        stopTts();
        sendUserText(text, true);
    }

    /** Kirim teks sebagai pesan user berikutnya lalu mulai jawaban agen. */
    private void sendUserText(String text, boolean withAttachment) {
        if (streaming) return;
        if (!withAttachment) replyShouldSpeak = false; // ketuk opsi/form = teks
        Msg m = new Msg("user", text.length() == 0 ? "(lampiran)" : text);
        if (withAttachment && pendingAtt != null) {
            m.attName = pendingAtt.attName;
            m.attMime = pendingAtt.attMime;
            m.attData = pendingAtt.attData;
            pendingAtt = null;
            refreshAttChip();
        }
        active.messages.add(m);
        if ("Chat baru".equals(active.title) || "Obrolan selingan baru".equals(active.title))
            active.title = titleOf(active);
        startReply();
    }

    private void startReply() {
        final Conv conv = active;
        final Msg reply = new Msg("assistant", "");
        conv.messages.add(reply);
        conv.updatedAt = System.currentTimeMillis();
        convs.remove(conv); convs.add(0, conv);
        refreshAll(); saveAll();
        streaming = true; stopFlag = false;
        setAvatarState(AvatarView.THINKING);
        sendBtn.setImageResource(R.drawable.ic_stop);
        sendBtn.setContentDescription("Stop");
        ui.postDelayed(this::typingTick, 380);
        String lastUser = "";
        for (int i = conv.messages.size() - 2; i >= 0; i--) {
            if ("user".equals(conv.messages.get(i).role)) { lastUser = conv.messages.get(i).text; break; }
        }
        final String userText = lastUser;
        final String key = prefs.getString("apiKey", "");
        final List<Msg> snapshot = new ArrayList<Msg>();
        for (int i = 0; i < conv.messages.size() - 1; i++) {
            Msg m = conv.messages.get(i);
            if ("assistant".equals(m.role) && isAppErrorText(m.text)) continue;
            snapshot.add(m.copy());
        }
        if (isAvatarRequest(userText) && lastImageAttachment(snapshot) != null) {
            // 19.0: gambar + minta avatar = langsung dikerjakan, tanpa model.
            new Thread(() -> runAvatarSet(snapshot, reply)).start();
        } else if (backendUrl().length() > 0) {
            // Mesin agen di server: streaming + tool loop server + approval.
            new Thread(() -> runBackend(snapshot, reply)).start();
        } else if (key.length() == 0) {
            new Thread(() -> runMock(userText, reply)).start();
        } else if (prefs.getBoolean("agentMode", true)) {
            new Thread(() -> runAgentLoop(snapshot, userText, reply)).start();
        } else {
            new Thread(() -> runStream(snapshot, reply)).start();
        }
    }

    private void typingTick() {
        if (!streaming) return;
        if (adapter != null) adapter.notifyDataSetChanged();
        ui.postDelayed(this::typingTick, 380);
    }

    private void setAvatarState(int st) {
        if (avatarView != null) avatarView.setState(st);
        if (drawerAvatar != null) drawerAvatar.setState(st);
    }

    /** Baris progres hidup di bubble: ganti baris ⏳ sebelumnya. */
    private void appendProgress(final Msg reply, final String message) {
        ui.post(() -> {
            StringBuilder sb = new StringBuilder();
            for (String line : reply.text.split("\n", -1)) {
                if (line.trim().startsWith("⏳ Progres:")) continue;
                if (sb.length() > 0) sb.append("\n");
                sb.append(line);
            }
            String base = sb.toString().trim();
            reply.text = (base.length() > 0 ? base + "\n\n" : "")
                    + "⏳ Progres: " + message + "\n";
            if (adapter != null) adapter.notifyDataSetChanged();
            scrollToBottom();
        });
    }

    private void appendReply(final Msg reply, final String chunk) {
        ui.post(() -> setAvatarState(AvatarView.TALKING));
        ui.post(() -> {
            reply.text += chunk;
            adapter.notifyDataSetChanged();
            scrollToBottom();
        });
    }

    private void finishReply(final Msg reply) {
        ui.post(() -> {
            reply.text = AgentCore.stripToolJson(reply.text);
            // 25.0 baris progres hidup tidak ikut tersimpan sebagai jawaban.
            StringBuilder cleanSb = new StringBuilder();
            for (String line : reply.text.split("\n", -1)) {
                if (line.trim().startsWith("⏳ Progres:")) continue;
                if (cleanSb.length() > 0) cleanSb.append("\n");
                cleanSb.append(line);
            }
            reply.text = cleanSb.toString().trim();
            if (reply.text.length() == 0 && reply.hasExtras())
                reply.text = "[media: terlampir]";
            if (reply.text.length() == 0 && !reply.options.isEmpty())
                reply.text = reply.optionsQuestion.trim().length() > 0
                        ? reply.optionsQuestion.trim() : "Pilih salah satu ya:";
            if (reply.text.length() == 0)
                reply.text = "Jawabanku tadi tidak terbaca. Coba ulangi pertanyaannya ya.";
            if (stopFlag) reply.text += "\n\n[dihentikan]";
            streaming = false; activeConn = null;
            setAvatarState(AvatarView.HAPPY);
            sendBtn.setImageResource(R.drawable.ic_send);
            sendBtn.setContentDescription("Kirim");
            active.updatedAt = System.currentTimeMillis();
            refreshAll(); saveAll();
            notifyDone(reply.text);
            speakReply(reply.text);
        });
    }

    /** Pesan error buatan aplikasi sendiri, bukan jawaban model. */
    private static boolean isAppErrorText(String text) {
        if (text == null) return false;
        String t = text.trim();
        return t.startsWith("Backend server error HTTP")
                || t.startsWith("Gagal menghubungi backend server")
                || t.startsWith("Gagal menghubungi provider")
                || t.startsWith("Error mode agen:")
                || t.startsWith("API key ditolak provider")
                || t.startsWith("Mode mock offline");
    }

    private void runMock(String userText, Msg reply) {
        String low = userText.toLowerCase(Locale.ROOT);
        if (low.startsWith("ingat ")) {
            AgentCore.Memory mem = loadMemory();
            mem.add(userText.substring(6).trim());
            saveMemory(mem);
            appendReply(reply, "Tersimpan di memori persisten (" + mem.entries.size()
                    + " catatan). Nanti bisa kucari antar percakapan.");
            finishReply(reply);
            return;
        }
        if (low.startsWith("cari ingatan ")) {
            List<String> hits = loadMemory().search(userText.substring(13), 5);
            appendReply(reply, hits.isEmpty() ? "Tidak ada catatan cocok di memori."
                    : "Dari memori:\n- " + String.join("\n- ", hits));
            finishReply(reply);
            return;
        }
        String answer = "Mode mock offline — belum terhubung ke mesin agen. "
                + "Pesanmu kuterima: \"" + userText + "\".\n\n"
                + "Buka **Pengaturan → Backend server — mesin agen**, isi URL backend server "
                + "+ pairing token, lalu Tes koneksi: chat, tool loop, dan konektor jalan "
                + "di server. Atau isi API key provider (default Vaaya) buat chat "
                + "langsung dari HP ini. Tanpa dua-duanya aku cuma mock lokal.";
        String[] words = answer.split(" ");
        for (String w : words) {
            if (stopFlag) break;
            appendReply(reply, w + " ");
            try { Thread.sleep(30); } catch (InterruptedException e) { break; }
        }
        finishReply(reply);
    }


    // ---------- Backend server: mesin agen (SSE + approval) ----------

    private static String jsonText(JSONObject o, String field) {
        Object v = o.opt(field);
        return v == null || JSONObject.NULL.equals(v) ? "" : String.valueOf(v);
    }

    /** Dialog Izinkan/Tolak untuk event approval backend; Stop membatalkannya. */
    private boolean askBackendApproval(final String title, final String detail) {
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] granted = {false};
        final AlertDialog[] box = {null};
        ui.post(() -> {
            box[0] = new AlertDialog.Builder(this, dialogTheme())
                    .setTitle(title.length() > 0 ? title : "Izin dari backend server")
                    .setMessage(detail)
                    .setPositiveButton("Izinkan", (d, w) -> { granted[0] = true; latch.countDown(); })
                    .setNegativeButton("Tolak", (d, w) -> latch.countDown())
                    .setOnCancelListener(d -> latch.countDown())
                    .show();
        });
        try {
            long deadline = System.currentTimeMillis() + 300000;
            while (!latch.await(400, TimeUnit.MILLISECONDS)) {
                if (stopFlag || System.currentTimeMillis() > deadline) {
                    ui.post(() -> { if (box[0] != null) box[0].dismiss(); });
                    return false;
                }
            }
        } catch (InterruptedException e) { return false; }
        return granted[0];
    }

    private void postApproval(String base, String token, String id, boolean approved, Msg reply) {
        HttpURLConnection conn = null;
        try {
            JSONObject payload = new JSONObject();
            payload.put("id", id);
            payload.put("approved", approved);
            conn = (HttpURLConnection) new URL(base + "/approve").openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000); conn.setReadTimeout(30000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            OutputStream os = conn.getOutputStream();
            os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            os.flush(); os.close();
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                appendReply(reply, "\n\n⚠️ POST /approve gagal HTTP " + code + ": "
                        + trim(readAll(conn.getErrorStream()), 300) + "\n");
            }
        } catch (Exception e) {
            if (!stopFlag) appendReply(reply, "\n\n⚠️ POST /approve gagal: "
                    + e.getClass().getSimpleName()
                    + (e.getMessage() != null ? " — " + e.getMessage() : "") + "\n");
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    static boolean isAvatarRequest(String text) {
        if (text == null) return false;
        String t = text.toLowerCase(Locale.ROOT);
        return t.contains("avatar") && (t.contains("jadikan") || t.contains("jadi")
                || t.contains("ganti") || t.contains("pakai") || t.contains("pasang")
                || t.contains("buat") || t.contains("set"));
    }

    private Msg lastImageAttachment(List<Msg> snapshot) {
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            Msg m = snapshot.get(i);
            if ("user".equals(m.role) && m.hasAtt() && m.attIsImage()
                    && m.attData.length() > 0) return m;
        }
        return null;
    }

    /** Tool avatar_set lokal: lampiran gambar terakhir jadi avatar + unggah backend. */
    private void runAvatarSet(List<Msg> snapshot, Msg reply) {
        Msg att = lastImageAttachment(snapshot);
        try {
            byte[] bytes = android.util.Base64.decode(att.attData, android.util.Base64.NO_WRAP);
            AvatarStore.saveBytes(this, bytes);
            String note = "";
            if (backendUrl().length() > 0) {
                try { uploadAvatarToBackend(); note = " dan tersinkron ke backend"; }
                catch (Exception e) { note = " (sinkron backend gagal: " + e.getMessage() + ")"; }
            }
            ui.post(() -> { setAvatarState(AvatarView.WAVE); refreshAll(); });
            appendReply(reply, "Siap sayang, avatar sudah kuganti pakai gambar itu" + note + ". 👋");
        } catch (Exception e) {
            appendReply(reply, "Gagal jadikan avatar: " + e.getMessage());
        }
        finishReply(reply);
    }

    private void uploadAvatarToBackend() throws Exception {
        String token = prefs.getString("backendToken", "").trim();
        JSONObject payload = new JSONObject();
        payload.put("contentType", "image/jpeg");
        payload.put("dataBase64", android.util.Base64.encodeToString(
                AvatarStore.readBytes(this), android.util.Base64.NO_WRAP));
        HttpURLConnection c = (HttpURLConnection) new URL(backendUrl() + "/avatar").openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + token);
        OutputStream os = c.getOutputStream();
        os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
        os.flush(); os.close();
        int code = c.getResponseCode();
        c.disconnect();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
    }

    private void runBackend(List<Msg> snapshot, Msg reply) {
        HttpURLConnection conn = null;
        final String base = backendUrl();
        final String token = prefs.getString("backendToken", "").trim();
        if (token.length() == 0) {
            appendReply(reply, "Pairing token backend kosong, jadi chat ke server belum bisa. "
                    + "Buka **Pengaturan**, tempel link pairing sekali isi, ketuk "
                    + "**Pasang pairing**, lalu **Tes koneksi** sampai tertulis "
                    + "\"Pairing token: diterima\".");
            finishReply(reply);
            return;
        }
        try {
            JSONArray msgs = new JSONArray();
            for (Msg m : snapshot) {
                JSONObject o = new JSONObject();
                o.put("role", m.role);
                String content = m.text;
                if (m.hasAtt() && m.attIsImage())
                    content += "\n\n[Lampiran gambar: " + m.attName + "]";
                else if (m.hasAtt() && m.attData.length() > 0)
                    content += "\n\n[Lampiran file: " + m.attName + "]\n```\n" + m.attData + "\n```";
                o.put("content", content);
                msgs.put(o);
            }
            JSONObject payload = new JSONObject();
            payload.put("messages", msgs);
            payload.put("system", prefs.getString("systemPrompt", DEFAULT_SYSTEM));
            payload.put("agentMode", true);
            Msg lastImg = lastImageAttachment(snapshot);
            if (lastImg != null) {
                JSONObject att = new JSONObject();
                att.put("name", lastImg.attName);
                att.put("mime", lastImg.attMime);
                att.put("dataBase64", lastImg.attData);
                payload.put("attachment", att);
            }
            String reasoning = prefs.getString("reasoningEffort", "");
            if (reasoning.length() > 0) payload.put("reasoningEffort", reasoning);

            conn = (HttpURLConnection) new URL(base + "/chat").openConnection();
            activeConn = conn; // tombol Stop memutus koneksi ini
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(0); // tool loop server + tunggu approval bisa lama
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            OutputStream os = conn.getOutputStream();
            os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            os.flush(); os.close();

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String errBody = trim(readAll(conn.getErrorStream()), 500);
                appendReply(reply, code == 401
                        ? "Backend server hidup, tapi pairing token ditolak (401). "
                                + "Token di HP ini bukan token server. Buka **Pengaturan**, "
                                + "tempel ulang link pairing dari server, ketuk **Pasang pairing**, "
                                + "lalu **Tes koneksi** sampai tertulis \"Pairing token: diterima\"."
                        : "Backend server error HTTP " + code + ": " + errBody
                                + "\nCek URL backend + pairing token di Pengaturan.");
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    conn.getInputStream(), StandardCharsets.UTF_8));
            String line;
            StringBuilder pending = new StringBuilder();
            while (!stopFlag && (line = reader.readLine()) != null) {
                line = line.trim();
                if (!line.startsWith("data:")) continue;
                String data = line.substring(5).trim();
                if (data.length() == 0 || "[DONE]".equals(data)) continue;
                JSONObject o;
                try {
                    o = new JSONObject(pending.length() > 0 ? pending.toString() + data : data);
                    pending.setLength(0);
                } catch (Exception parseError) {
                    pending.append(data); // JSON terpotong antar baris data:
                    continue;
                }
                String type = jsonText(o, "type");
                if ("progress".equals(type) || "ping".equals(type)) {
                    // 25.0 progres media/tool lama: satu baris hidup, bukan diam.
                    String msg = jsonText(o, "message");
                    long elapsed = o.optLong("elapsedSec", -1);
                    if (msg.length() == 0) msg = "Agen bekerja…";
                    if (elapsed >= 0 && !msg.contains("dtk"))
                        msg = msg + " (" + elapsed + " dtk)";
                    appendProgress(reply, msg);
                } else if ("token".equals(type)) {
                    String text = jsonText(o, "text");
                    if (text.length() > 0) appendReply(reply, text);
                } else if ("tool".equals(type)) {
                    appendReply(reply, "\n\n🔧 " + jsonText(o, "name")
                            + (jsonText(o, "detail").length() > 0
                                    ? " — " + trim(jsonText(o, "detail"), 300) : "") + "\n");
                } else if ("tool_result".equals(type)) {
                    appendReply(reply, "↳ " + jsonText(o, "name")
                            + (jsonText(o, "detail").length() > 0
                                    ? ": " + trim(jsonText(o, "detail"), 320) : "") + "\n\n");
                } else if ("approval".equals(type)) {
                    String id = jsonText(o, "id");
                    appendReply(reply, "\n\n⏳ Menunggu izinmu: "
                            + jsonText(o, "title") + "\n");
                    boolean approved = askBackendApproval(
                            jsonText(o, "title"), jsonText(o, "detail"));
                    if (!stopFlag) postApproval(base, token, id, approved, reply);
                    appendReply(reply, approved ? "✅ Diizinkan.\n" : "⛔ Ditolak.\n");
                } else if ("options".equals(type)) {
                    // Tombol pilihan ketuk: simpan ke pesan, jangan tampilkan JSON mentah.
                    final List<String> opts = new ArrayList<String>();
                    JSONArray arr = o.optJSONArray("options");
                    if (arr != null) for (int i = 0; i < arr.length() && opts.size() < 4; i++) {
                        Object item = arr.opt(i);
                        String opt = "";
                        if (item instanceof JSONObject) {
                            JSONObject io = (JSONObject) item;
                            opt = jsonText(io, "text");
                            if (opt.length() == 0) opt = jsonText(io, "label");
                            if (opt.length() == 0) opt = jsonText(io, "value");
                            if (opt.length() == 0) opt = jsonText(io, "title");
                        } else if (item != null && !JSONObject.NULL.equals(item)) {
                            opt = String.valueOf(item);
                        }
                        opt = opt.trim();
                        if (opt.length() > 0) opts.add(opt);
                    }
                    final String question = jsonText(o, "question").trim();
                    if (!opts.isEmpty()) ui.post(() -> {
                        reply.options.clear();
                        reply.options.addAll(opts);
                        reply.optionsQuestion = question;
                        reply.optionsUsed = false;
                        adapter.notifyDataSetChanged();
                        scrollToBottom();
                    });
                } else if ("media".equals(type) || "widget".equals(type)
                        || "card".equals(type)) {
                    // 23.0: lampiran kaya native; simpan extras + penanda teks ringkas.
                    JSONObject src = o.optJSONObject(type);
                    if (src == null) src = o;
                    try {
                        final JSONObject ex = new JSONObject();
                        ex.put("type", type);
                        String marker;
                        if ("media".equals(type)) {
                            ex.put("kind", jsonText(src, "kind"));
                            ex.put("path", jsonText(src, "path"));
                            ex.put("url", jsonText(src, "url"));
                            ex.put("prompt", jsonText(src, "prompt"));
                            // 25.0 simpan mode/model/bytes/badge persis backend.
                            ex.put("mode", jsonText(src, "mode"));
                            ex.put("model", jsonText(src, "model"));
                            ex.put("provider", jsonText(src, "provider"));
                            ex.put("badge", jsonText(src, "badge"));
                            ex.put("jobId", jsonText(src, "jobId"));
                            ex.put("bytes", src.optLong("bytes", 0));
                            ex.put("seconds", src.optLong("seconds", 0));
                            ex.put("aspect_ratio", jsonText(src, "aspect_ratio"));
                            String shown = jsonText(src, "prompt");
                            if (shown.length() == 0) shown = jsonText(src, "url");
                            if (shown.length() == 0) shown = jsonText(src, "path");
                            marker = "[media:" + jsonText(src, "kind")
                                    + (shown.length() > 0 ? " " + trim(shown, 160) : "") + "]";
                        } else if ("widget".equals(type)) {
                            ex.put("title", jsonText(src, "title"));
                            ex.put("kind", jsonText(src, "kind"));
                            ex.put("body", jsonText(src, "body"));
                            JSONArray items = new JSONArray();
                            JSONArray raw = src.optJSONArray("items");
                            if (raw != null) for (int i = 0; i < raw.length(); i++) {
                                Object item = raw.opt(i);
                                if (item instanceof JSONObject) {
                                    JSONObject io = (JSONObject) item;
                                    String label = jsonText(io, "label");
                                    if (label.length() == 0) label = jsonText(io, "text");
                                    if (label.length() == 0) label = jsonText(io, "title");
                                    String value = jsonText(io, "value");
                                    items.put(value.length() > 0 ? label + ":" + value : label);
                                } else if (item != null && !JSONObject.NULL.equals(item)) {
                                    items.put(String.valueOf(item));
                                }
                            }
                            ex.put("items", items);
                            marker = "[widget:" + jsonText(src, "kind")
                                    + (jsonText(src, "title").length() > 0
                                            ? " " + trim(jsonText(src, "title"), 160) : "") + "]";
                        } else {
                            ex.put("title", jsonText(src, "title"));
                            ex.put("url", jsonText(src, "url"));
                            ex.put("description", jsonText(src, "description"));
                            marker = "[card:" + trim(jsonText(src, "title"), 120)
                                    + (jsonText(src, "url").length() > 0
                                            ? " " + jsonText(src, "url") : "") + "]";
                        }
                        final String markerFinal = marker.replace("\n", " ");
                        ui.post(() -> {
                            try {
                                JSONArray arr = reply.hasExtras()
                                        ? new JSONArray(reply.extrasJson) : new JSONArray();
                                arr.put(ex);
                                reply.extrasJson = arr.toString();
                            } catch (Exception ignored) { }
                            if (!reply.text.contains(markerFinal)) {
                                if (reply.text.length() > 0
                                        && !reply.text.endsWith("\n")) reply.text += "\n";
                                reply.text += markerFinal + "\n";
                            }
                            adapter.notifyDataSetChanged();
                            scrollToBottom();
                            saveAll();
                        });
                    } catch (Exception ignored) { }
                } else if ("avatar".equals(type)) {
                    final String gesture = jsonText(o, "gesture");
                    final String expr = jsonText(o, "expression");
                    ui.post(() -> {
                        if (avatarView != null) {
                            if (gesture.length() > 0) avatarView.playGesture(gesture);
                            if (expr.length() > 0) avatarView.playExpression(expr);
                        }
                        if (drawerAvatar != null) {
                            if (gesture.length() > 0) drawerAvatar.playGesture(gesture);
                            if (expr.length() > 0) drawerAvatar.playExpression(expr);
                        }
                    });
                } else if ("avatar_set".equals(type)) {
                    try {
                        HttpURLConnection ac = (HttpURLConnection) new URL(base + "/avatar").openConnection();
                        ac.setConnectTimeout(15000); ac.setReadTimeout(30000);
                        InputStream ain = ac.getInputStream();
                        ByteArrayOutputStream ab = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192]; int n;
                        while ((n = ain.read(buf)) > 0) ab.write(buf, 0, n);
                        ain.close(); ac.disconnect();
                        AvatarStore.saveBytes(this, ab.toByteArray());
                        ui.post(() -> { setAvatarState(AvatarView.WAVE); refreshAll(); });
                    } catch (Exception ignored) { }
                } else if ("done".equals(type)) {
                    String model = jsonText(o, "model");
                    if (model.length() > 0) {
                        prefs.edit().putString("backendModel", model).apply();
                        ui.post(this::updateStatus);
                    }
                } else if ("error".equals(type)) {
                    appendReply(reply, "\n\n⚠️ Error backend: " + jsonText(o, "message"));
                }
            }
            reader.close();
        } catch (Exception e) {
            if (!stopFlag) {
                appendReply(reply, "\n\nGagal menghubungi backend server (" + base + "): "
                        + e.getClass().getSimpleName()
                        + (e.getMessage() != null ? " — " + e.getMessage() : "")
                        + "\nCek URL backend, pairing token, dan koneksi di Pengaturan "
                        + "(Tes koneksi).");
            }
        } finally {
            if (conn != null) conn.disconnect();
            finishReply(reply);
        }
    }

    // ---------- Mode agen lokal: tool loop + memori persisten ----------

    private File memoryFile() { return new File(getFilesDir(), "memory.txt"); }
    private File workspaceDir() {
        File d = new File(getFilesDir(), "workspace");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private AgentCore.Memory loadMemory() {
        try {
            File f = memoryFile();
            if (!f.exists()) return new AgentCore.Memory();
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) > 0) baos.write(buf, 0, n);
            in.close();
            return AgentCore.Memory.deserialize(new String(baos.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) { return new AgentCore.Memory(); }
    }

    private void saveMemory(AgentCore.Memory mem) {
        try {
            FileOutputStream out = new FileOutputStream(memoryFile());
            out.write(mem.serialize().getBytes(StandardCharsets.UTF_8));
            out.close();
        } catch (Exception ignored) { }
    }

    private boolean askPermission(final String title, final String detail) {
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] granted = {false};
        ui.post(() -> new AlertDialog.Builder(this, dialogTheme())
                .setTitle(title)
                .setMessage(detail)
                .setPositiveButton("Izinkan", (d, w) -> { granted[0] = true; latch.countDown(); })
                .setNegativeButton("Tolak", (d, w) -> latch.countDown())
                .setOnCancelListener(d -> latch.countDown())
                .show());
        try { latch.await(120, TimeUnit.SECONDS); } catch (InterruptedException e) { }
        return granted[0];
    }

    private String executeTool(AgentCore.ToolCall call) {
        try {
            // Izin granular lokal (Panel → Izin): deny ditolak, ask dialog,
            // allow jalan. Default shell & file_write = ask.
            String perm = AgentCore.normalizePermission(call.name,
                    prefs.getString("perm_" + call.name, null));
            if (AgentCore.PERM_DENY.equals(perm))
                return "DITOLAK: tool " + call.name
                        + " di-set deny di Panel → Izin Granular.";
            if (AgentCore.PERM_ASK.equals(perm)
                    && !askPermission("Izin tool " + call.name,
                            call.args.isEmpty() ? call.name : trim(String.valueOf(call.args), 600)))
                return "DITOLAK Pengguna: izin tool " + call.name + " tidak diberikan.";
            switch (call.name) {
                case "datetime":
                    return new SimpleDateFormat("EEEE dd MMM yyyy HH:mm:ss z", new Locale("id"))
                            .format(new Date());
                case "memory_save": {
                    AgentCore.Memory mem = loadMemory();
                    mem.add(call.arg("text"));
                    saveMemory(mem);
                    return "Tersimpan. Total catatan: " + mem.entries.size();
                }
                case "memory_search": {
                    List<String> hits = loadMemory().search(call.arg("query"), 8);
                    return hits.isEmpty() ? "Tidak ada catatan cocok."
                            : String.join("\n- ", hits);
                }
                case "file_list": {
                    String[] names = workspaceDir().list();
                    return names == null || names.length == 0 ? "(workspace kosong)"
                            : String.join("\n", names);
                }
                case "file_read": {
                    if (!AgentCore.isSafeRelativePath(call.arg("path")))
                        return "DITOLAK: path di luar workspace aplikasi.";
                    File f = new File(workspaceDir(), call.arg("path"));
                    if (!f.isFile()) return "File tidak ada: " + call.arg("path");
                    FileInputStream in = new FileInputStream(f);
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096]; int n;
                    while ((n = in.read(buf)) > 0 && baos.size() < 262144) baos.write(buf, 0, n);
                    in.close();
                    // 24.0 rem baca file: potongan maks 200 baris offset+limit.
                    String[] lines = new String(baos.toByteArray(), StandardCharsets.UTF_8)
                            .split("\r?\n", -1);
                    int offset = 1, limit = 200;
                    try { offset = Math.max(1, Integer.parseInt(call.arg("offset"))); }
                    catch (Exception ignored) { }
                    try { limit = Math.max(1, Math.min(200, Integer.parseInt(call.arg("limit")))); }
                    catch (Exception ignored) { }
                    if (lines.length <= 200 && offset == 1) {
                        return trim(String.join("\n", lines), 8000);
                    }
                    int from = Math.min(offset - 1, lines.length);
                    int to = Math.min(from + limit, lines.length);
                    StringBuilder sb2 = new StringBuilder();
                    sb2.append("[").append(call.arg("path")).append(": ").append(f.length())
                            .append(" byte, ").append(lines.length).append(" baris; baris ")
                            .append(from + 1).append("-").append(to).append("]\n");
                    for (int i = from; i < to; i++) sb2.append(lines[i]).append("\n");
                    if (to < lines.length) sb2.append("…[lanjut offset=").append(to + 1).append("]");
                    return trim(sb2.toString(), 8000);
                }
                case "file_write": {
                    if (!AgentCore.isSafeRelativePath(call.arg("path")))
                        return "DITOLAK: path di luar workspace aplikasi.";
                    File f = new File(workspaceDir(), call.arg("path"));
                    if (f.getParentFile() != null) f.getParentFile().mkdirs();
                    FileOutputStream out = new FileOutputStream(f);
                    out.write(call.arg("content").getBytes(StandardCharsets.UTF_8));
                    out.close();
                    return "Tertulis: " + call.arg("path") + " (" + f.length() + " byte)";
                }
                case "shell": {
                    String cmd = call.arg("command");
                    if (AgentCore.isBlockedShell(cmd))
                        return "DITOLAK: perintah berbahaya diblokir permanen.";
                    Process proc = new ProcessBuilder("sh", "-c", cmd)
                            .directory(workspaceDir()).redirectErrorStream(true).start();
                    final StringBuilder sb = new StringBuilder();
                    Thread reader = new Thread(() -> {
                        try {
                            BufferedReader r = new BufferedReader(new InputStreamReader(
                                    proc.getInputStream(), StandardCharsets.UTF_8));
                            String line;
                            while ((line = r.readLine()) != null && sb.length() < 8000)
                                sb.append(line).append('\n');
                        } catch (Exception ignored) { }
                    });
                    reader.start();
                    boolean done = proc.waitFor(20, TimeUnit.SECONDS);
                    if (!done) { proc.destroy(); return "Timeout 20 detik. Output sebagian:\n" + sb; }
                    reader.join(2000);
                    return "exit=" + proc.exitValue() + "\n" + trim(sb.toString(), 8000);
                }
                case "web_fetch": {
                    String url = call.arg("url");
                    if (!url.startsWith("https://")) return "DITOLAK: hanya https.";
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    activeConn = c;
                    c.setConnectTimeout(15000); c.setReadTimeout(30000);
                    c.setRequestProperty("User-Agent", "AgenDefault/3.0");
                    int code = c.getResponseCode();
                    String body = readAll(code >= 200 && code < 300
                            ? c.getInputStream() : c.getErrorStream());
                    c.disconnect();
                    String text = body.replaceAll("(?s)<script.*?</script>", " ")
                            .replaceAll("(?s)<style.*?</style>", " ")
                            .replaceAll("<[^>]+>", " ")
                            .replaceAll("\\s+", " ").trim();
                    return "HTTP " + code + "\n" + trim(text, 6000);
                }
                case "browser_open": {
                    String url = call.arg("url");
                    if (!url.startsWith("https://")) return "DITOLAK: hanya https.";
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    activeConn = c;
                    c.setConnectTimeout(15000); c.setReadTimeout(30000);
                    c.setInstanceFollowRedirects(true);
                    c.setRequestProperty("User-Agent", "AgenDefault/5.0");
                    c.setRequestProperty("Accept", "text/html,application/xhtml+xml");
                    int code = c.getResponseCode();
                    InputStream in = code >= 200 && code < 300
                            ? c.getInputStream() : c.getErrorStream();
                    String body = "";
                    if (in != null) {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192]; int n;
                        while ((n = in.read(buf)) > 0 && baos.size() < 524288)
                            baos.write(buf, 0, n);
                        in.close();
                        body = new String(baos.toByteArray(), StandardCharsets.UTF_8);
                    }
                    String finalUrl = c.getURL().toString();
                    c.disconnect();
                    return "HTTP " + code + " " + finalUrl + "\n"
                            + AgentCore.htmlSummary(body, 6000);
                }
                case "avatar_set": {
                    Msg att = lastImageAttachment(active.messages);
                    if (att == null) return "Tidak ada lampiran gambar untuk dijadikan avatar.";
                    AvatarStore.saveBytes(this, android.util.Base64.decode(
                            att.attData, android.util.Base64.NO_WRAP));
                    ui.post(() -> { setAvatarState(AvatarView.WAVE); refreshAll(); });
                    return "Avatar diganti dari lampiran " + att.attName;
                }
                default:
                    return "Tool tidak dikenal: " + call.name;
            }
        } catch (Exception e) {
            return "Error tool " + call.name + ": " + e.getClass().getSimpleName()
                    + (e.getMessage() != null ? " — " + e.getMessage() : "");
        }
    }

    /** Satu panggilan chat non-streaming; null bila gagal (pesan sudah ditulis). */
    private String chatOnce(JSONArray msgs, Msg reply) {
        HttpURLConnection conn = null;
        try {
            JSONObject payload = new JSONObject();
            payload.put("model", effectiveModel());
            payload.put("stream", false);
            payload.put("temperature", prefs.getFloat("temperature", 0.7f));
            String reasoning = safeReasoning(prefs.getString("baseUrl", DEFAULT_BASE),
                    prefs.getString("reasoningEffort", ""));
            if (reasoning.length() > 0) payload.put("reasoning_effort", reasoning);
            payload.put("messages", msgs);
            conn = (HttpURLConnection) new URL(
                    cleanBase(prefs.getString("baseUrl", DEFAULT_BASE)) + "/chat/completions").openConnection();
            activeConn = conn;
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000); conn.setReadTimeout(90000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + prefs.getString("apiKey", ""));
            OutputStream os = conn.getOutputStream();
            os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            os.flush(); os.close();
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                appendReply(reply, "Provider error HTTP " + code + ". "
                        + trim(readAll(conn.getErrorStream()), 300));
                return null;
            }
            JSONObject o = new JSONObject(readAll(conn.getInputStream()));
            return o.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content", "");
        } catch (Exception e) {
            if (!stopFlag) appendReply(reply, "Gagal menghubungi provider: "
                    + e.getClass().getSimpleName()
                    + (e.getMessage() != null ? " — " + e.getMessage() : ""));
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void runAgentLoop(List<Msg> snapshot, String userText, Msg reply) {
        try {
            JSONArray msgs = new JSONArray();
            JSONObject sys = new JSONObject();
            sys.put("role", "system");
            StringBuilder system = new StringBuilder(
                    prefs.getString("systemPrompt", DEFAULT_SYSTEM));
            system.append(AgentCore.toolInstructions());
            List<String> relevant = loadMemory().search(userText, 5);
            if (!relevant.isEmpty())
                system.append("\n\nCatatan memori relevan:\n- ")
                        .append(String.join("\n- ", relevant));
            sys.put("content", system.toString());
            msgs.put(sys);
            for (Msg m : snapshot) msgs.put(messagePayload(m));

            boolean formatRetried = false;
            String lastCallKey = "";
            String lastSummary = "";
            for (int step = 1; step <= AgentCore.MAX_STEPS; step++) {
                if (stopFlag) return;
                String answer = chatOnce(msgs, reply);
                if (answer == null) return;
                AgentCore.ToolCall call = AgentCore.parseToolCall(answer);
                if (call == null) {
                    // 21.0: format tool rusak diberi satu kesempatan perbaikan,
                    // JSON mentahnya tidak pernah ditampilkan ke pengguna.
                    if (AgentCore.looksLikeToolAttempt(answer) && !formatRetried) {
                        formatRetried = true;
                        JSONObject asst = new JSONObject();
                        asst.put("role", "assistant");
                        asst.put("content", "(format tool salah)");
                        msgs.put(asst);
                        JSONObject fix = new JSONObject();
                        fix.put("role", "user");
                        fix.put("content", "Format tool tadi salah. Kirim ulang SATU blok "
                                + "```tool {\"name\":\"...\",\"args\":{...}} ``` dengan nama tool "
                                + "persis dari daftar dan args lengkap, atau jawab akhir tanpa tool.");
                        msgs.put(fix);
                        continue;
                    }
                    String finalText = AgentCore.stripToolJson(answer);
                    appendReply(reply, finalText.length() > 0 ? finalText
                            : lastSummary.length() > 0 ? "Selesai. " + lastSummary
                            : "Jawabanku tadi tidak terbaca. Coba ulangi pertanyaannya ya.");
                    return;
                }
                String callKey = call.name + ":" + call.args;
                if (callKey.equals(lastCallKey)) {
                    appendReply(reply, "Tool " + call.name
                            + " yang sama tidak kuulang. Hasilnya: " + lastSummary);
                    return;
                }
                lastCallKey = callKey;
                String plan = AgentCore.stripToolJson(answer);
                String detail = call.arg("path");
                if (detail.length() == 0) detail = call.arg("query");
                if (detail.length() == 0) detail = call.arg("url");
                if (detail.length() == 0) detail = call.arg("command");
                appendReply(reply, (plan.length() > 0 ? plan + "\n" : "")
                        + "🔧 " + call.name
                        + (detail.length() > 0 ? " — " + trim(detail, 120) : "") + "\n");
                String observation = executeTool(call);
                lastSummary = AgentCore.summarizeObservation(call.name, observation);
                appendReply(reply, "↳ " + lastSummary + "\n\n");
                JSONObject asst = new JSONObject();
                asst.put("role", "assistant"); asst.put("content", answer);
                msgs.put(asst);
                JSONObject obs = new JSONObject();
                obs.put("role", "user");
                obs.put("content", "Observasi tool " + call.name + ":\n"
                        + trim(observation, 4000)
                        + "\nLanjut: tool berikutnya atau jawaban akhir singkat. "
                        + "Jangan ulangi tool yang sama.");
                msgs.put(obs);
            }
            appendReply(reply, "Batas " + AgentCore.MAX_STEPS
                    + " langkah tercapai. Hasil terakhir: " + lastSummary);
        } catch (Exception e) {
            if (!stopFlag) appendReply(reply, "Error mode agen: " + e.getMessage());
        } finally {
            finishReply(reply);
        }
    }

    private JSONObject messagePayload(Msg m) throws Exception {
        JSONObject o = new JSONObject();
        o.put("role", m.role);
        if (m.hasAtt() && m.attIsImage() && m.attData.length() > 0) {
            JSONArray content = new JSONArray();
            JSONObject textPart = new JSONObject();
            textPart.put("type", "text");
            textPart.put("text", m.text);
            content.put(textPart);
            JSONObject imagePart = new JSONObject();
            imagePart.put("type", "image_url");
            JSONObject imageUrl = new JSONObject();
            imageUrl.put("url", "data:" + m.attMime + ";base64," + m.attData);
            imagePart.put("image_url", imageUrl);
            content.put(imagePart);
            o.put("content", content);
        } else if (m.hasAtt() && m.attData.length() > 0) {
            o.put("content", m.text + "\n\n[Lampiran file: " + m.attName + "]\n```\n"
                    + m.attData + "\n```");
        } else {
            o.put("content", m.text);
        }
        return o;
    }

    private void runStream(List<Msg> snapshot, Msg reply) {
        HttpURLConnection conn = null;
        try {
            String base = cleanBase(prefs.getString("baseUrl", DEFAULT_BASE));
            String model = effectiveModel();
            String key = prefs.getString("apiKey", "");
            String system = prefs.getString("systemPrompt", DEFAULT_SYSTEM);
            float temperature = prefs.getFloat("temperature", 0.7f);

            JSONObject payload = new JSONObject();
            payload.put("model", model);
            payload.put("stream", true);
            payload.put("temperature", temperature);
            String reasoning = safeReasoning(base, prefs.getString("reasoningEffort", ""));
            if (reasoning.length() > 0) payload.put("reasoning_effort", reasoning);
            JSONArray msgs = new JSONArray();
            JSONObject sys = new JSONObject();
            sys.put("role", "system"); sys.put("content", system);
            msgs.put(sys);
            for (Msg m : snapshot) msgs.put(messagePayload(m));
            payload.put("messages", msgs);

            URL url = new URL(base + "/chat/completions");
            conn = (HttpURLConnection) url.openConnection();
            activeConn = conn;
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(90000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setRequestProperty("Authorization", "Bearer " + key);
            OutputStream os = conn.getOutputStream();
            os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            os.flush(); os.close();

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String err = readAll(conn.getErrorStream());
                boolean hasImage = false;
                for (Msg m : snapshot) if (m.hasAtt() && m.attIsImage()) hasImage = true;
                String hint = code == 401 || code == 403
                        ? "API key ditolak provider. Cek key di Pengaturan."
                        : code == 429
                        ? "Kena rate limit provider. Tunggu sebentar lalu coba lagi."
                        : hasImage
                        ? "Provider/model ini tampaknya tidak mendukung lampiran gambar (HTTP " + code
                                + "). Coba model vision atau kirim tanpa gambar."
                        : "Provider error HTTP " + code + ".";
                appendReply(reply, hint + (err.length() > 0 ? "\n" + trim(err, 300) : ""));
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    conn.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while (!stopFlag && (line = reader.readLine()) != null) {
                line = line.trim();
                if (!line.startsWith("data:")) continue;
                String data = line.substring(5).trim();
                if ("[DONE]".equals(data)) break;
                try {
                    JSONObject o = new JSONObject(data);
                    JSONArray choices = o.optJSONArray("choices");
                    if (choices == null || choices.length() == 0) continue;
                    JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                    if (delta == null) {
                        JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
                        if (msg != null) {
                            String c = msg.optString("content", "");
                            if (c.length() > 0) appendReply(reply, c);
                        }
                        continue;
                    }
                    String c = delta.optString("content", "");
                    if (c.length() > 0) appendReply(reply, c);
                } catch (Exception ignored) { }
            }
            reader.close();
        } catch (Exception e) {
            if (!stopFlag) {
                appendReply(reply, "Gagal menghubungi provider: "
                        + e.getClass().getSimpleName()
                        + (e.getMessage() != null ? " — " + e.getMessage() : "")
                        + "\nCek koneksi, base URL, dan API key di Pengaturan.");
            }
        } finally {
            if (conn != null) conn.disconnect();
            finishReply(reply);
        }
    }

    private String readAll(InputStream in) {
        if (in == null) return "";
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    private String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
