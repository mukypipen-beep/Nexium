package com.example.nicktab;

/** Dependency-free regression tests for the deterministic rule 2.1 caps check. */
public final class ModerationCapsRuleTest {
    private ModerationCapsRuleTest() {}

    public static void main(String[] args) {
        expect("ПРИВЕТ ВСЕМ", true);
        expect("СЕГОДНЯ ХОРОШАЯ ПОГОДА НА УЛИЦЕ", true);
        expect("ПРИВЕТ, ВСЕМ!!! 123", true);
        expect("ABCD e", true);             // exactly 80% uppercase
        expect("ABCD EFGh", true);          // 87.5% uppercase
        expect("ABCd EFgh", false);         // below 80%
        expect("ПРИВЕТ всем", false);
        expect("ПРИВЕТ", false);            // one word
        expect("LOL", false);               // one-word abbreviation
        expect("Сегодня хорошая погода", false);
        expect("123 456", false);           // no letters
        expect("", false);
        System.out.println("ModerationCapsRuleTest: 12 checks passed.");
    }

    private static void expect(String message, boolean expected) {
        boolean actual = ModerationCapsRule.isViolation(message);
        if (actual != expected) {
            throw new AssertionError("Expected " + expected + " for [" + message + "] but got " + actual);
        }
    }
}
