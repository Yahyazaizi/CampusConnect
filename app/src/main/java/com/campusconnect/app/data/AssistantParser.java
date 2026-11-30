package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class AssistantParser {
    private AssistantParser() {}

    @Nullable
    private static String str(@Nullable Object v) {
        if (!(v instanceof String)) return null;
        String t = Texts.trim((String) v);
        return t.isEmpty() ? null : t;
    }

    @Nullable
    public static Referral parseReferral(@Nullable Object raw) {
        if (!(raw instanceof Map)) return null;
        Map<?, ?> m = (Map<?, ?>) raw;
        String name = str(m.get("name"));
        if (name == null) return null;
        return new Referral(name, str(m.get("email")), str(m.get("phone")), str(m.get("hours")), str(m.get("location")));
    }

    private static List<String> parseSources(@Nullable Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                if (o instanceof Map) {
                    String s = str(((Map<?, ?>) o).get("question"));
                    if (s != null) out.add(s);
                }
            }
        }
        return out;
    }

    /**
     * Lit la réponse de la Cloud Function. Une réponse vide n'est jamais affichée telle quelle : elle devient un
     * message de repli (EMPTY_ANSWER). Une réponse qui n'est pas un objet lève {@link AssistantException}.
     */
    public static AssistantReply parseReply(@Nullable Object raw, AssistantLang fallback) throws AssistantException {
        if (!(raw instanceof Map)) throw new AssistantException(AssistantErrors.unknown(fallback));
        Map<?, ?> m = (Map<?, ?>) raw;
        Object langRaw = m.get("lang");
        AssistantLang lang = AssistantLang.fromCode(langRaw != null ? langRaw.toString() : fallback.getCode());
        String text = str(m.get("answer"));
        ReplyStatus declared = ReplyStatus.from(m.get("status"));
        ReplyStatus status;
        if (text == null) status = ReplyStatus.EMPTY_ANSWER;
        else if (declared == null) status = ReplyStatus.ANSWER;
        else status = declared;
        Referral referral = parseReferral(m.get("referral"));
        if (referral == null) referral = status == ReplyStatus.ANSWER ? null : new Referral(genericServiceName(lang));
        String shown = text != null ? text
                : (lang == AssistantLang.AR ? "تعذّر عليّ صياغة جواب. حاول مجددًا أو تواصل مع المصلحة المذكورة أدناه."
                : "Je n'ai pas pu formuler de réponse. Réessaie ou contacte le service indiqué ci-dessous.");
        String chatId = str(m.get("chatId"));
        Object remaining = m.get("remaining");
        return new AssistantReply(
                status, shown,
                status == ReplyStatus.ANSWER ? parseSources(m.get("sources")) : Collections.<String>emptyList(),
                referral,
                chatId != null ? chatId : "",
                remaining instanceof Number ? Integer.valueOf(((Number) remaining).intValue()) : null,
                lang);
    }

    public static String genericServiceName(AssistantLang lang) {
        return lang == AssistantLang.AR ? "الأمانة / مصلحة الشؤون الإدارية" : "Secrétariat / service de la scolarité";
    }

    /** Messages d'une conversation stockée (champ `messages` du document) ; les entrées illisibles sont ignorées. */
    public static List<AssistantMessage> parseMessages(@Nullable Object raw) {
        List<AssistantMessage> out = new ArrayList<>();
        if (!(raw instanceof List)) return out;
        for (Object e : (List<?>) raw) {
            if (!(e instanceof Map)) continue;
            Map<?, ?> m = (Map<?, ?>) e;
            AssistantRole role;
            Object r = m.get("role");
            if ("user".equals(r)) role = AssistantRole.USER;
            else if ("assistant".equals(r)) role = AssistantRole.ASSISTANT;
            else continue;
            String text = str(m.get("text"));
            if (text == null) continue;
            Object at = m.get("at");
            out.add(new AssistantMessage(role, text, at instanceof Number ? ((Number) at).longValue() : 0L,
                    ReplyStatus.from(m.get("status")), parseSources(m.get("sources")), parseReferral(m.get("referral"))));
        }
        return out;
    }
}
