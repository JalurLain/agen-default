package id.agendefault.app;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;

/**
 * Render markdown ringan jadi teks berformat Android (v18.0).
 * Dipakai Panel + chat supaya **bold**, *italic*, `kode`, daftar,
 * heading, tautan tidak tampil mentah.
 */
public final class Markdown {
    private Markdown() { }

    public static CharSequence render(String src) {
        if (src == null) return "";
        // Tanpa penanda markdown: kembalikan apa adanya (cepat, label UI aman).
        if (!src.contains("**") && !src.contains("__") && !src.contains("`")
                && !src.contains("~~") && !src.contains("](")
                && !src.startsWith("#") && !src.contains("\n#")
                && !src.contains("\n- ") && !src.contains("\n* ")
                && !src.startsWith("- ") && !src.startsWith("> ")) {
            // Masih mungkin *italic* tunggal.
            if (!src.contains("*") && !src.contains("_")) return src;
        }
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
                span(out, new TypefaceSpan("monospace"), start);
            } else if (trimmed.matches("^(-{3,}|\\*{3,}|_{3,})$")) {
                out.append("------------------------");
            } else if (trimmed.startsWith("|") && trimmed.endsWith("|")
                    && trimmed.replaceAll("[|:\\- ]", "").length() == 0) {
                if (out.length() > 0) out.delete(out.length() - 1, out.length());
            } else if (line.startsWith("#")) {
                int start = out.length();
                appendInline(out, line.replaceFirst("^#+\\s*", ""));
                span(out, new StyleSpan(Typeface.BOLD), start);
                span(out, new RelativeSizeSpan(1.12f), start);
            } else if (trimmed.startsWith("> ")) {
                int start = out.length();
                out.append("▎ ");
                appendInline(out, trimmed.substring(2));
                span(out, new StyleSpan(Typeface.ITALIC), start);
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")
                    || trimmed.startsWith("+ ")) {
                out.append("• ");
                appendInline(out, trimmed.substring(2));
            } else {
                appendInline(out, line);
            }
        }
        return out;
    }

    private static void span(SpannableStringBuilder out, Object what, int start) {
        if (out.length() > start)
            out.setSpan(what, start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void appendInline(SpannableStringBuilder out, String s) {
        int i = 0;
        while (i < s.length()) {
            if (s.charAt(i) == '[') {
                int close = s.indexOf("](", i);
                int end = close > 0 ? s.indexOf(')', close + 2) : -1;
                if (close > i && end > close) {
                    int start = out.length();
                    appendInline(out, s.substring(i + 1, close));
                    span(out, new URLSpan(s.substring(close + 2, end).trim()), start);
                    i = end + 1; continue;
                }
            }
            if (s.startsWith("**", i) || s.startsWith("__", i)) {
                String mark = s.substring(i, i + 2);
                int end = s.indexOf(mark, i + 2);
                if (end > i + 2) {
                    int start = out.length();
                    appendInline(out, s.substring(i + 2, end));
                    span(out, new StyleSpan(Typeface.BOLD), start);
                    i = end + 2; continue;
                }
            }
            if (s.startsWith("~~", i)) {
                int end = s.indexOf("~~", i + 2);
                if (end > i + 2) {
                    int start = out.length();
                    appendInline(out, s.substring(i + 2, end));
                    span(out, new StrikethroughSpan(), start);
                    i = end + 2; continue;
                }
            }
            if (s.charAt(i) == '`') {
                int end = s.indexOf('`', i + 1);
                if (end > i) {
                    int start = out.length();
                    out.append(s.substring(i + 1, end));
                    span(out, new TypefaceSpan("monospace"), start);
                    i = end + 1; continue;
                }
            }
            if (s.charAt(i) == '*' || s.charAt(i) == '_') {
                char mark = s.charAt(i);
                int end = s.indexOf(mark, i + 1);
                if (end > i + 1) {
                    int start = out.length();
                    appendInline(out, s.substring(i + 1, end));
                    span(out, new StyleSpan(Typeface.ITALIC), start);
                    i = end + 1; continue;
                }
            }
            out.append(s.charAt(i));
            i++;
        }
    }
}
