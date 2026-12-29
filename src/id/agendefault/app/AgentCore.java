package id.agendefault.app;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Logika agen murni (tanpa dependensi Android) supaya bisa diuji di JVM:
 * parsing panggilan tool dari jawaban model, klasifikasi izin, dan memori.
 *
 * Protokol tool: model mengeluarkan satu blok
 *   ```tool
 *   {"name":"memory_search","args":{"query":"..."}}
 *   ```
 * Aplikasi menjalankan tool, mengembalikan observasi, model lanjut sampai
 * jawaban akhir tanpa blok tool atau batas langkah tercapai.
 */
public final class AgentCore {

    public static final int MAX_STEPS = 8;

    public static final String[] TOOL_NAMES = {
            "memory_save", "memory_search", "file_list", "file_read",
            "file_write", "shell", "web_fetch", "browser_open", "datetime", "avatar_set"
    };

    private AgentCore() { }

    public static final class ToolCall {
        public final String name;
        public final Map<String, String> args;
        ToolCall(String name, Map<String, String> args) { this.name = name; this.args = args; }
        public String arg(String k) { String v = args.get(k); return v == null ? "" : v; }
    }

    /** Buang JSON/blok tool mentah dari teks yang ditampilkan ke user. */
    public static String stripToolJson(String text) {
        if (text == null) return "";
        String out = text.replaceAll("(?s)```(tool|tool_call|function_call).*?(```|$)", "");
        out = out.replaceAll("(?s)<(tool_call|function_call)>.*?(</\\1>|$)", "");
        out = out.replaceAll("(?s)```json\\s*\\{\\s*[\"']?(name|function|tool)[\"']?\\s*:.*?(```|$)", "");
        out = out.replaceAll("(?s)\\{\\s*[\"']?(name|function|tool)[\"']?\\s*:\\s*[\"'][a-z_]+[\"']\\s*,\\s*[\"']?(args|arguments|parameters|input)[\"']?\\s*:.*?\\}\\s*\\}", "");
        out = out.replaceAll("\\{\\s*[\"']?(name|function|tool)[\"']?\\s*:\\s*[\"'](memory_save|memory_search|file_list|file_read|file_write|shell|web_fetch|browser_open|datetime|avatar_set)[\"'][^}]*\\}", "");
        return out.replaceAll("\n{3,}", "\n\n").trim();
    }

    /** Teks ini kelihatan seperti percobaan tool call yang rusak? */
    public static boolean looksLikeToolAttempt(String text) {
        if (text == null) return false;
        return text.contains("```tool") || text.contains("<tool_call>")
                || java.util.regex.Pattern.compile(
                        "\\{\\s*[\"']?(name|function|tool)[\"']?\\s*:\\s*[\"'][a-z_]+[\"']\\s*,\\s*[\"']?(args|arguments|parameters|input)[\"']?\\s*:")
                        .matcher(text).find();
    }

    private static String normalizeToolName(String raw) {
        String n = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT)
                .replaceAll("^(functions?|tools?)[.:/]", "")
                .replaceAll("[\\s-]+", "_").replaceAll("[^a-z0-9_]", "");
        if (n.equals("list_files") || n.equals("list_file")) return "file_list";
        if (n.equals("read_file")) return "file_read";
        if (n.equals("write_file") || n.equals("create_file")) return "file_write";
        if (n.equals("search_memory") || n.equals("recall")) return "memory_search";
        if (n.equals("save_memory") || n.equals("remember")) return "memory_save";
        if (n.equals("get_time") || n.equals("current_time")) return "datetime";
        if (n.equals("fetch_url") || n.equals("get_url")) return "web_fetch";
        if (n.equals("open_url") || n.equals("open_page")) return "browser_open";
        if (n.equals("set_avatar") || n.equals("change_avatar")) return "avatar_set";
        return n;
    }

    /**
     * Ambil blok tool pertama; toleran format model lemah (21.0): fence
     * tool/json, tag tool_call, {"function":...,"parameters":...}, args
     * rata, kutip tunggal, nama alias. Null bila tidak ada / tak dikenal.
     */
    public static ToolCall parseToolCall(String text) {
        if (text == null) return null;
        String body = null;
        java.util.regex.Matcher fence = java.util.regex.Pattern
                .compile("(?s)```(tool|tool_call|function_call|json)?[^\\n]*\\n(.*?)```")
                .matcher(text);
        while (fence.find()) {
            String lang = fence.group(1) == null ? "" : fence.group(1);
            String inner = fence.group(2).trim();
            if (lang.length() > 0 && !"json".equals(lang)) { body = inner; break; }
            if ("json".equals(lang) && looksLikeToolAttempt(inner)) { body = inner; break; }
        }
        if (body == null) {
            java.util.regex.Matcher tag = java.util.regex.Pattern
                    .compile("(?s)<(tool_call|function_call)>(.*?)</\\1>").matcher(text);
            if (tag.find()) body = tag.group(2).trim();
        }
        if (body == null) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("\\{\\s*[\"']?(name|function|tool)[\"']?\\s*:").matcher(text);
            if (!m.find()) return null;
            int depth = 0; char quote = 0; boolean esc = false; int end = -1;
            for (int i = m.start(); i < text.length(); i++) {
                char c = text.charAt(i);
                if (quote != 0) {
                    if (esc) esc = false;
                    else if (c == '\\') esc = true;
                    else if (c == quote) quote = 0;
                    continue;
                }
                if (c == '"' || c == '\'') quote = c;
                else if (c == '{') depth++;
                else if (c == '}' && --depth == 0) { end = i; break; }
            }
            if (end < 0) return null;
            body = text.substring(m.start(), end + 1).trim();
        }
        String name = normalizeToolName(firstJsonString(body, "name", "function", "tool"));
        if (name.length() == 0 || !isKnownTool(name)) return null;
        Map<String, String> args = new LinkedHashMap<String, String>();
        String scope = body;
        for (String wrap : new String[]{"args", "arguments", "parameters", "params", "input"}) {
            int at = Math.max(body.indexOf("\"" + wrap + "\""), body.indexOf("'" + wrap + "'"));
            if (at >= 0) { scope = body.substring(at); break; }
        }
        String[][] keys = {
                {"query", "q"}, {"text", "content"}, {"path", "filepath"},
                {"content", "text"}, {"command", "cmd"}, {"url", "link"}};
        for (String[] pair : keys) {
            String v = jsonString(scope, pair[0]);
            if (v.length() == 0) v = jsonString(scope, pair[1]);
            if (v.length() > 0 && !args.containsKey(pair[0])) args.put(pair[0], v);
        }
        // memory_save: text boleh datang sebagai content; file_write sebaliknya.
        if ("memory_save".equals(name) && !args.containsKey("text") && args.containsKey("content"))
            args.put("text", args.get("content"));
        if ("file_list".equals(name) && !args.containsKey("path")) args.put("path", ".");
        return new ToolCall(name, args);
    }

    private static String firstJsonString(String body, String... keys) {
        for (String k : keys) {
            String v = jsonString(body, k);
            if (v.length() > 0) return v;
        }
        return "";
    }

    /** Ringkasan observasi tool untuk layar: pendek, tanpa dump mentah. */
    public static String summarizeObservation(String name, String observation) {
        if (observation == null || observation.trim().length() == 0) return "(tidak ada hasil)";
        String[] lines = observation.trim().split("\n");
        StringBuilder sb = new StringBuilder();
        int taken = 0;
        for (String line : lines) {
            String l = line.trim().replaceFirst("^\\[[^]]+]\\s*", "");
            if (l.length() == 0) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(l);
            if (++taken >= 2 || sb.length() > 260) break;
        }
        String out = sb.toString();
        return out.length() <= 300 ? out : out.substring(0, 300) + "…";
    }

    /** Pairing sekali isi: agen-default://pair?url=<enc>&token=<enc> -> [url, token] atau null. */
    public static String[] parsePairing(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (!t.startsWith("agen-default://pair")) return null;
        String url = queryParam(t, "url");
        String token = queryParam(t, "token");
        if (url == null || token == null) return null;
        url = urlDecode(url); token = urlDecode(token);
        if (!url.startsWith("https://") || token.length() == 0) return null;
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return new String[]{url, token};
    }

    private static String queryParam(String text, String key) {
        int q = text.indexOf('?');
        if (q < 0) return null;
        for (String part : text.substring(q + 1).split("&")) {
            int eq = part.indexOf('=');
            if (eq > 0 && part.substring(0, eq).equals(key)) return part.substring(eq + 1);
        }
        return null;
    }

    private static String urlDecode(String s) {
        try { return java.net.URLDecoder.decode(s, "UTF-8"); }
        catch (Exception e) { return s; }
    }

    public static boolean isKnownTool(String name) {
        for (String t : TOOL_NAMES) if (t.equals(name)) return true;
        return false;
    }

    /** Tool yang mengubah keadaan wajib izin pengguna dulu (default). */
    public static boolean needsPermission(ToolCall call) {
        return PERM_ASK.equals(defaultPermission(call.name));
    }

    // ---------- Izin granular per tool: allow / ask / deny ----------
    public static final String PERM_ALLOW = "allow";
    public static final String PERM_ASK = "ask";
    public static final String PERM_DENY = "deny";

    /** Default aman: shell & file_write selalu tanya dulu, sisanya jalan. */
    public static String defaultPermission(String tool) {
        return ("shell".equals(tool) || "file_write".equals(tool)) ? PERM_ASK : PERM_ALLOW;
    }

    /** Nilai tersimpan yang tidak dikenal jatuh ke default tool itu. */
    public static String normalizePermission(String tool, String value) {
        if (value != null) {
            String v = value.trim().toLowerCase(Locale.ROOT);
            if (PERM_ALLOW.equals(v) || PERM_ASK.equals(v) || PERM_DENY.equals(v)) return v;
        }
        return defaultPermission(tool);
    }

    public static boolean isDenied(String tool, String value) {
        return PERM_DENY.equals(normalizePermission(tool, value));
    }

    public static boolean mustAsk(String tool, String value) {
        return PERM_ASK.equals(normalizePermission(tool, value));
    }

    // ---------- Browser tool: ringkasan HTML murni ----------
    /** Judul + teks ringkas dari HTML; script/style dibuang, entitas dasar didekode. */
    public static String htmlSummary(String html, int maxChars) {
        if (html == null) return "(halaman kosong)";
        String title = "";
        java.util.regex.Matcher tm = java.util.regex.Pattern
                .compile("(?is)<title[^>]*>(.*?)</title>").matcher(html);
        if (tm.find()) title = cleanHtmlText(tm.group(1));
        String body = html.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?is)<noscript.*?</noscript>", " ")
                .replaceAll("(?is)<!--.*?-->", " ");
        String text = cleanHtmlText(body);
        if (title.length() > 0 && text.startsWith(title))
            text = text.substring(title.length()).trim();
        String out = (title.length() > 0 ? "Judul: " + title + "\n" : "") + text;
        out = out.trim();
        if (out.length() == 0) return "(tidak ada teks terbaca di halaman)";
        return out.length() <= maxChars ? out : out.substring(0, maxChars) + "…";
    }

    private static String cleanHtmlText(String s) {
        String t = s.replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|li|h[1-6]|tr)>", "\n")
                .replaceAll("<[^>]+>", " ");
        t = t.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&apos;", "'");
        java.util.regex.Matcher nm = java.util.regex.Pattern.compile("&#(\\d+);").matcher(t);
        StringBuffer nb = new StringBuffer();
        while (nm.find()) {
            String rep = " ";
            try { rep = String.valueOf((char) Integer.parseInt(nm.group(1))); }
            catch (Exception ignored) { }
            nm.appendReplacement(nb, java.util.regex.Matcher.quoteReplacement(rep));
        }
        nm.appendTail(nb);
        t = nb.toString();
        return t.replaceAll("[ \\t\\x0B\\f]+", " ")
                .replaceAll("\\n\\s*\\n+", "\n").trim();
    }

    /** Perintah yang ditolak mentah-mentah, izin pun tidak cukup. */
    public static boolean isBlockedShell(String command) {
        String c = " " + command.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ") + " ";
        String[] bad = {" rm -rf /", " rm -rf /*", " mkfs", " dd if=", " :(){", " shutdown",
                " reboot", " chmod -r 777 /", " > /dev/", " curl ", " wget "};
        // curl/wget diblokir di shell: ambil web lewat tool web_fetch yang teramati.
        for (String b : bad) if (c.contains(b)) return true;
        return false;
    }

    /** Path file harus tetap di dalam sandbox aplikasi. */
    public static boolean isSafeRelativePath(String path) {
        if (path == null) return false;
        String p = path.trim();
        if (p.length() == 0 || p.startsWith("/") || p.startsWith("~")) return false;
        for (String part : p.split("/")) if ("..".equals(part)) return false;
        return true;
    }

    public static String toolInstructions() {
        return "\n\nKamu agen dengan tool. Untuk memakai tool, keluarkan TEPAT satu blok:\n"
                + "```tool\n{\"name\":\"NAMA\",\"args\":{...}}\n```\n"
                + "lalu berhenti; aplikasi menjalankan tool dan memberimu observasi. "
                + "Ulangi plan→tool→observe maksimal " + MAX_STEPS + " langkah, "
                + "lalu beri jawaban akhir tanpa blok tool. Nama tool persis dari daftar, "
                + "args lengkap, JSON valid kutip ganda. Jangan tampilkan JSON tool mentah "
                + "di jawaban akhir dan jangan ulangi tool yang sama sesudah hasilnya keluar.\n"
                + "Tool: memory_save{args:{text}} simpan catatan persisten; "
                + "memory_search{args:{query}} cari catatan; "
                + "file_list{} daftar file workspace aplikasi; "
                + "file_read{args:{path,offset,limit}} baca POTONGAN file workspace maks 200 baris; "
                + "file_write{args:{path,content}} tulis file (butuh izin pengguna); "
                + "shell{args:{command}} jalankan shell di workspace (butuh izin pengguna); "
                + "web_fetch{args:{url}} ambil teks halaman https; "
                + "browser_open{args:{url}} buka halaman https, kembalikan judul + teks ringkas; "
                + "datetime{} waktu sekarang. "
                + "Jangan mengarang hasil tool; tunggu observasi. "
                + "REM BACA FILE (hemat token): jangan baca file/folder utuh; tentukan sendiri "
                + "file relevan tanpa tanya balik, mulai dari daftar nama, baca potongan "
                + "offset+limit maks 200 baris, ringkas output panjang, hanya tanya untuk "
                + "keputusan besar/tidak bisa dibatalkan, laporkan ukuran byte bukan isi utuh. "
                + "Kuota token terbatas.";
    }

    // ---------- Memori persisten (logika murni) ----------

    public static final class Memory {
        public final List<String> entries = new ArrayList<String>();

        public void add(String text) {
            String t = text == null ? "" : text.trim();
            if (t.length() == 0) return;
            entries.remove(t);
            entries.add(t);
            while (entries.size() > 500) entries.remove(0);
        }

        /** Cari entri paling relevan: skor tumpang-tindih kata kunci. */
        public List<String> search(String query, int limit) {
            List<String> words = keywords(query);
            List<String[]> scored = new ArrayList<String[]>();
            for (int i = 0; i < entries.size(); i++) {
                String e = entries.get(i);
                String low = e.toLowerCase(Locale.ROOT);
                int score = 0;
                for (String w : words) if (low.contains(w)) score++;
                if (score > 0) scored.add(new String[]{String.valueOf(score * 1000 + i), e});
            }
            scored.sort((a, b) -> Integer.compare(
                    Integer.parseInt(b[0]), Integer.parseInt(a[0])));
            List<String> out = new ArrayList<String>();
            for (String[] s : scored) {
                if (out.size() >= limit) break;
                out.add(s[1]);
            }
            return out;
        }

        public String serialize() {
            StringBuilder sb = new StringBuilder();
            for (String e : entries) sb.append(escape(e)).append('\n');
            return sb.toString();
        }

        public static Memory deserialize(String data) {
            Memory m = new Memory();
            if (data == null) return m;
            for (String line : data.split("\n")) {
                String t = unescape(line).trim();
                if (t.length() > 0) m.entries.add(t);
            }
            return m;
        }

        private static String escape(String s) {
            return s.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "");
        }
        private static String unescape(String s) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '\\' && i + 1 < s.length()) {
                    char n = s.charAt(++i);
                    sb.append(n == 'n' ? '\n' : n);
                } else sb.append(c);
            }
            return sb.toString();
        }
    }

    static List<String> keywords(String query) {
        List<String> out = new ArrayList<String>();
        if (query == null) return out;
        for (String w : query.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (w.length() >= 3) out.add(w);
        }
        return out;
    }

    /** Ambil nilai string JSON sederhana untuk kunci tertentu (tahan escape,
     *  kunci/nilai berkutip tunggal juga diterima — model lemah 21.0). */
    static String jsonString(String body, String key) {
        int at = body.indexOf("\"" + key + "\"");
        int needleLen = key.length() + 2;
        if (at < 0) {
            at = body.indexOf("'" + key + "'");
        }
        if (at < 0) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?:^|[{,]\\s*)" + key + "\\s*:").matcher(body);
            if (!m.find()) return "";
            at = m.start();
            needleLen = m.end() - m.start() - 1;
        }
        int colon = body.indexOf(':', at + needleLen);
        if (colon < 0) return "";
        int i = colon + 1;
        while (i < body.length() && Character.isWhitespace(body.charAt(i))) i++;
        if (i >= body.length() || (body.charAt(i) != '"' && body.charAt(i) != '\'')) return "";
        char quote = body.charAt(i);
        StringBuilder sb = new StringBuilder();
        for (i++; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '\\' && i + 1 < body.length()) {
                char n = body.charAt(++i);
                switch (n) {
                    case 'n': sb.append('\n'); break;
                    case 't': sb.append('\t'); break;
                    case 'r': sb.append('\r'); break;
                    case 'u':
                        if (i + 4 < body.length()) {
                            try {
                                sb.append((char) Integer.parseInt(body.substring(i + 1, i + 5), 16));
                                i += 4;
                            } catch (NumberFormatException e) { sb.append('u'); }
                        }
                        break;
                    default: sb.append(n);
                }
            } else if (c == quote) {
                return sb.toString();
            } else sb.append(c);
        }
        return sb.toString();
    }
}
