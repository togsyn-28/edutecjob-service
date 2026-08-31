package com.togsyn.tech.validation;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Heuristic detector for phone numbers/emails hidden inside free-text bio
 * fields (About Me, Headline, etc.) — candidates could otherwise paste
 * contact details directly into a field recruiters/students can already see
 * before paying to unlock verified contact info, defeating the paywall.
 *
 * This is deliberately conservative about phone numbers: pure digit-pattern
 * matching can't reliably tell "call me on 987-654-3210" apart from
 * "budget is 20000-30000" — both are just two digit groups joined by a
 * dash. Rather than guess, this only flags patterns with low false-positive
 * risk: an unbroken 10-13 digit run (nobody writes a salary as one
 * unbroken 10+ digit string), an explicit "+countrycode" prefix, or a
 * dash/dot/space-separated run of 3+ groups (a two-group split like a
 * range never trips this).
 */
public final class ContactInfoDetector {

    private static final Pattern EMAIL = Pattern.compile(
            "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");

    private static final Pattern INTERNATIONAL_PHONE = Pattern.compile(
            "\\+\\s*\\d[\\d\\s.()-]{6,14}\\d");

    private static final Pattern UNBROKEN_DIGIT_RUN = Pattern.compile(
            "\\b\\d{10,13}\\b");

    // 3+ groups of digits separated by space/dash/dot/parens, e.g.
    // 987-654-3210 or (415) 555-0132 — a plain two-group range
    // (20000-30000) never matches this.
    private static final Pattern GROUPED_PHONE = Pattern.compile(
            "\\(?\\d{2,5}\\)?[\\s.-]\\(?\\d{2,5}\\)?[\\s.-]\\d{2,5}(?:[\\s.-]\\d{2,5})?");

    private ContactInfoDetector() {
    }

    public static boolean containsContactInfo(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        // Strip HTML tags from rich-text (Quill) content so markup
        // characters can't accidentally break up a number and dodge
        // detection, e.g. "987654<b></b>3210".
        String plain = text.replaceAll("<[^>]+>", " ");

        if (EMAIL.matcher(plain).find()) {
            return true;
        }
        if (INTERNATIONAL_PHONE.matcher(plain).find()) {
            return true;
        }
        if (UNBROKEN_DIGIT_RUN.matcher(plain).find()) {
            return true;
        }
        Matcher grouped = GROUPED_PHONE.matcher(plain);
        while (grouped.find()) {
            long digitCount = grouped.group().chars().filter(Character::isDigit).count();
            if (digitCount >= 9) {
                return true;
            }
        }
        return false;
    }
}
