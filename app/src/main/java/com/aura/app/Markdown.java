package com.aura.app;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.TypefaceSpan;
import java.util.regex.*;

/** Turns the model's simple markdown into headings, lists and bold text. */
final class Markdown {
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern LIST = Pattern.compile("^([-*•]|\\d{1,2}[.)])\\s+(.*)$");

    /** Important text: full-strength colour, medium weight and a little larger. */
    private static void mark(SpannableStringBuilder out, int from, int color, float size) {
        for (Object span : new Object[]{new TypefaceSpan("sans-serif-medium"), new ForegroundColorSpan(color), new RelativeSizeSpan(size)})
            out.setSpan(span, from, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    static CharSequence format(String text, int indent, int strong) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        boolean gap = false, wasList = false;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) { gap = out.length() > 0; continue; }
            boolean heading = line.startsWith("#");
            if (heading) line = line.replaceFirst("^#+\\s*", "");
            Matcher list = LIST.matcher(line);
            boolean item = !heading && list.matches();
            if (item) {
                String mark = list.group(1);
                line = (Character.isDigit(mark.charAt(0)) ? mark : "•") + "  " + list.group(2);
            }
            if (out.length() > 0) out.append(gap || heading || item != wasList ? "\n\n" : "\n");
            // a short half-height line lets list items breathe
            if (item && wasList && !gap) {
                out.append("\n");
                out.setSpan(new RelativeSizeSpan(.4f), out.length() - 1, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int start = out.length();
            int from = 0;
            Matcher bold = BOLD.matcher(line);
            while (bold.find()) {
                out.append(line.substring(from, bold.start()));
                int at = out.length();
                out.append(bold.group(1));
                mark(out, at, strong, 1.08f);
                from = bold.end();
            }
            out.append(line.substring(from));
            Matcher number = Pattern.compile("\\b\\d[\\d,.]*\\s?(?:kg|g|ml|l|kcal|cal|%|minutes?|hours?|days?|cups?)?\\b").matcher(out.subSequence(start, out.length()));
            while (number.find()) {
                out.setSpan(new ForegroundColorSpan(strong), start + number.start(), start + number.end(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new TypefaceSpan("sans-serif-medium"), start + number.start(), start + number.end(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (heading) {
                mark(out, start, strong, 1.22f);
            }
            if (item) out.setSpan(new LeadingMarginSpan.Standard(0, indent), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            wasList = item;
            gap = false;
        }
        return out;
    }
}
