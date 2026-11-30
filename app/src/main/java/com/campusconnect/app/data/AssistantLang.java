package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Locale;

public enum AssistantLang {
    FR("fr"),
    AR("ar");

    private final String code;

    AssistantLang(String code) {
        this.code = code;
    }

    public String getCode() { return code; }

    public static AssistantLang fromCode(@Nullable String code) {
        return code != null && Texts.trim(code).toLowerCase(Locale.ROOT).equals("ar") ? AR : FR;
    }

    /** Arabe si le texte contient plus de lettres arabes que latines, français sinon ; fallback si aucune lettre. */
    public static AssistantLang detect(String text, AssistantLang fallback) {
        int arabic = 0;
        int latin = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '\u0600' && c <= '\u06FF') || (c >= '\u0750' && c <= '\u077F')) arabic++;
            else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '\u00C0' && c <= '\u00FF')) latin++;
        }
        if (arabic > latin) return AR;
        if (latin > 0) return FR;
        return fallback;
    }
}
