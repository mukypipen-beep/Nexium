package com.example.nicktab;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Deterministic check for the excessive-caps part of chat rule 2.1. */
final class ModerationCapsRule {
    private static final int MIN_WORDS = 2;
    private static final int MIN_UPPERCASE_PERCENT = 80;
    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private ModerationCapsRule() {}

    static boolean isViolation(String message) {
        if (message == null || message.isBlank()) return false;

        int words = 0;
        long letters = 0L;
        long uppercaseLetters = 0L;
        Matcher matcher = WORD.matcher(message);
        while (matcher.find()) {
            words++;
            String word = matcher.group();
            for (int offset = 0; offset < word.length();) {
                int codePoint = word.codePointAt(offset);
                if (Character.isLetter(codePoint)) {
                    letters++;
                    if (Character.isUpperCase(codePoint)) uppercaseLetters++;
                }
                offset += Character.charCount(codePoint);
            }
        }

        return words >= MIN_WORDS
                && letters > 0L
                && uppercaseLetters * 100L >= letters * MIN_UPPERCASE_PERCENT;
    }
}
