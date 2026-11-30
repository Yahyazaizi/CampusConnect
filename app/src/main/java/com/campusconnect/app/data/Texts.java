package com.campusconnect.app.data;

import androidx.annotation.Nullable;

/**
 * Équivalents Java de fonctions de la bibliothèque standard Kotlin, avec EXACTEMENT la même sémantique
 * (en particulier « espace blanc » = Char.isWhitespace de Kotlin, qui inclut les espaces insécables).
 */
public final class Texts {
    private Texts() {}

    public static boolean isWhitespace(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    /** String.trim() de Kotlin. */
    public static String trim(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && isWhitespace(s.charAt(start))) start++;
        while (end > start && isWhitespace(s.charAt(end - 1))) end--;
        return s.substring(start, end);
    }

    /** String.trimEnd() de Kotlin (espaces blancs). */
    public static String trimEnd(String s) {
        int end = s.length();
        while (end > 0 && isWhitespace(s.charAt(end - 1))) end--;
        return s.substring(0, end);
    }

    /** String.trimEnd(char) de Kotlin. */
    public static String trimEnd(String s, char c) {
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == c) end--;
        return s.substring(0, end);
    }

    /** String.isBlank() de Kotlin. */
    public static boolean isBlank(String s) {
        for (int i = 0; i < s.length(); i++) if (!isWhitespace(s.charAt(i))) return false;
        return true;
    }

    public static boolean isNotBlank(String s) {
        return !isBlank(s);
    }

    /** String.take(n) de Kotlin. */
    public static String take(String s, int n) {
        return s.substring(0, Math.min(n, s.length()));
    }

    /** String.toIntOrNull() de Kotlin. */
    @Nullable
    public static Integer toIntOrNull(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Char.uppercase() sur le premier caractère (replaceFirstChar { it.uppercase() }). */
    public static String uppercaseFirst(String s) {
        if (s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }
}
