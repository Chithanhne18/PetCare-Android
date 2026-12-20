package com.example.petcare.util;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chuyển phản hồi Markdown đơn giản từ Gemini AI thành Spannable đẹp mắt:
 * tiêu đề màu xanh ngọc in đậm, đoạn văn cách dòng thoáng, gạch đầu dòng căn lề thẳng,
 * chữ in đậm/nghiêng rõ ràng thay vì một khối chữ dày đặc khó đọc.
 */
public class MarkdownFormatter {

    private static final int COLOR_HEADING = Color.parseColor("#0369A1");
    private static final int COLOR_BOLD = Color.parseColor("#0F172A");
    private static final int COLOR_BULLET = Color.parseColor("#0284C7");
    private static final int COLOR_CODE_BG = Color.parseColor("#E2E8F0");

    private static final Pattern NUMBERED_PATTERN = Pattern.compile("^(\\d+[.)])\\s+(.*)$");
    private static final Pattern HEADING_PATTERN = Pattern.compile("^#{1,4}\\s+(.*)$");
    private static final Pattern BULLET_PATTERN = Pattern.compile("^[-*•]\\s+(.*)$");

    public static CharSequence format(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return "";
        }

        // Chuẩn hóa xuống dòng và tránh nhiều dòng trống liên tiếp
        String normalized = rawText
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replaceAll("\n{3,}", "\n\n")
                .trim();

        String[] lines = normalized.split("\n");
        SpannableStringBuilder out = new SpannableStringBuilder();

        for (int i = 0; i < lines.length; i++) {
            String rawLine = lines[i].trim();

            if (rawLine.isEmpty()) {
                if (out.length() > 0 && !endsWithDoubleNewline(out)) {
                    out.append('\n');
                }
                continue;
            }

            if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
                out.append('\n');
            }

            int lineStart = out.length();

            // Tiêu đề Markdown: ### Tiêu đề
            Matcher headingMatcher = HEADING_PATTERN.matcher(rawLine);
            if (headingMatcher.matches()) {
                if (lineStart > 0 && !endsWithDoubleNewline(out)) {
                    out.append('\n');
                    lineStart = out.length();
                }
                String title = stripStars(headingMatcher.group(1).trim());
                out.append(title);
                int lineEnd = out.length();
                out.setSpan(new StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(COLOR_HEADING), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new RelativeSizeSpan(1.06f), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }

            // Dòng chỉ gồm **Tiêu đề:** -> hiển thị như tiêu đề phụ
            if (isStandaloneBoldHeading(rawLine)) {
                if (lineStart > 0 && !endsWithDoubleNewline(out)) {
                    out.append('\n');
                    lineStart = out.length();
                }
                String title = rawLine.substring(2, rawLine.length() - 2).trim();
                out.append(title);
                int lineEnd = out.length();
                out.setSpan(new StyleSpan(Typeface.BOLD), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(COLOR_HEADING), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }

            // Gạch đầu dòng: - nội dung / * nội dung
            Matcher bulletMatcher = BULLET_PATTERN.matcher(rawLine);
            if (bulletMatcher.matches()) {
                String content = bulletMatcher.group(1);
                out.append("•  ");
                out.setSpan(new StyleSpan(Typeface.BOLD), lineStart, lineStart + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(COLOR_BULLET), lineStart, lineStart + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendInline(out, content);
                int lineEnd = out.length();
                out.setSpan(new LeadingMarginSpan.Standard(10, 42), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }

            // Danh sách đánh số: 1. nội dung
            Matcher numMatcher = NUMBERED_PATTERN.matcher(rawLine);
            if (numMatcher.matches()) {
                String prefix = numMatcher.group(1) + " ";
                String content = numMatcher.group(2);
                out.append(prefix);
                out.setSpan(new StyleSpan(Typeface.BOLD), lineStart, lineStart + prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(COLOR_HEADING), lineStart, lineStart + prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendInline(out, content);
                int lineEnd = out.length();
                out.setSpan(new LeadingMarginSpan.Standard(0, 42), lineStart, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }

            // Đường phân cách ---
            if (rawLine.matches("^-{3,}$")) {
                continue;
            }

            // Đoạn văn thường
            appendInline(out, rawLine);
        }

        return out;
    }

    private static void appendInline(SpannableStringBuilder out, String text) {
        int i = 0;
        int n = text.length();
        while (i < n) {
            // In đậm: **...**
            if (i + 1 < n && text.charAt(i) == '*' && text.charAt(i + 1) == '*') {
                int end = text.indexOf("**", i + 2);
                if (end > i + 2) {
                    int spanStart = out.length();
                    out.append(text.substring(i + 2, end));
                    int spanEnd = out.length();
                    out.setSpan(new StyleSpan(Typeface.BOLD), spanStart, spanEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    out.setSpan(new ForegroundColorSpan(COLOR_BOLD), spanStart, spanEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 2;
                    continue;
                }
            }

            // Inline code: `...`
            if (text.charAt(i) == '`') {
                int end = text.indexOf('`', i + 1);
                if (end > i + 1) {
                    int spanStart = out.length();
                    out.append(text.substring(i + 1, end));
                    int spanEnd = out.length();
                    out.setSpan(new BackgroundColorSpan(COLOR_CODE_BG), spanStart, spanEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 1;
                    continue;
                }
            }

            // In nghiêng: *...*
            if (text.charAt(i) == '*') {
                int end = text.indexOf('*', i + 1);
                if (end > i + 1) {
                    int spanStart = out.length();
                    out.append(text.substring(i + 1, end));
                    int spanEnd = out.length();
                    out.setSpan(new StyleSpan(Typeface.ITALIC), spanStart, spanEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 1;
                    continue;
                }
            }

            out.append(text.charAt(i));
            i++;
        }
    }

    private static boolean isStandaloneBoldHeading(String line) {
        return line.length() > 5
                && line.startsWith("**")
                && line.endsWith("**")
                && line.indexOf("**", 2) == line.length() - 2;
    }

    private static String stripStars(String s) {
        return s.replace("**", "").replace("*", "");
    }

    private static boolean endsWithDoubleNewline(CharSequence cs) {
        int len = cs.length();
        return len >= 2 && cs.charAt(len - 1) == '\n' && cs.charAt(len - 2) == '\n';
    }
}
