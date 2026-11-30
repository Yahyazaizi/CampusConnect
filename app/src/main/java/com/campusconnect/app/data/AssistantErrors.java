package com.campusconnect.app.data;

import androidx.annotation.Nullable;

// ---------- Erreurs ----------
public final class AssistantErrors {
    private AssistantErrors() {}

    private static String msg(AssistantLang lang, String fr, String ar) {
        return lang == AssistantLang.AR ? ar : fr;
    }

    public static AssistantFailure network(AssistantLang lang) {
        return new AssistantFailure(AssistantErrorKind.NETWORK,
                msg(lang, "Connexion impossible ou assistant momentanément indisponible. Vérifie ta connexion Internet puis réessaie.",
                        "تعذّر الاتصال أو أن المساعد غير متاح مؤقتًا. تحقق من اتصالك بالإنترنت ثم أعد المحاولة."));
    }

    public static AssistantFailure unknown(AssistantLang lang) {
        return new AssistantFailure(AssistantErrorKind.UNKNOWN,
                msg(lang, "Une erreur est survenue. Réessaie dans un instant.", "حدث خطأ. أعد المحاولة بعد قليل."));
    }

    public static AssistantFailure invalid(AssistantLang lang) {
        return new AssistantFailure(AssistantErrorKind.INVALID,
                msg(lang, "Question invalide ou vide.", "سؤال غير صالح أو فارغ."));
    }

    /**
     * @param codeName nom du code `FirebaseFunctionsException.Code` (ex. "UNAVAILABLE")
     * @param reason champ `details.reason` renvoyé par la Cloud Function (RATE, DAILY, PROVIDER, CONFIG)
     */
    public static AssistantFailure fromCode(@Nullable String codeName, @Nullable String reason,
                                            @Nullable Integer retryAfterSec, AssistantLang lang) {
        if (codeName == null) return unknown(lang);
        switch (codeName) {
            case "UNAVAILABLE":
            case "DEADLINE_EXCEEDED":
            case "CANCELLED":
                return network(lang);
            case "UNAUTHENTICATED":
            case "PERMISSION_DENIED":
                return new AssistantFailure(AssistantErrorKind.UNAUTHENTICATED,
                        msg(lang, "Accès refusé. Reconnecte-toi ou mets l'application à jour.", "تم رفض الوصول. أعد تسجيل الدخول أو حدّث التطبيق."));
            case "RESOURCE_EXHAUSTED":
                if ("DAILY".equals(reason)) {
                    return new AssistantFailure(AssistantErrorKind.DAILY_LIMIT,
                            msg(lang, "Tu as atteint la limite de questions pour aujourd'hui. Reviens demain ou contacte le secrétariat.",
                                    "بلغت الحد الأقصى للأسئلة لهذا اليوم. عد غدًا أو تواصل مع الأمانة."));
                }
                if ("RATE".equals(reason)) {
                    int wait = retryAfterSec != null ? retryAfterSec : 3;
                    return new AssistantFailure(AssistantErrorKind.RATE_LIMIT,
                            msg(lang, "Trop de questions rapprochées. Patiente un instant.", "أسئلة متتالية بسرعة. انتظر قليلًا."),
                            Math.max(1, Math.min(60, wait)));
                }
                return new AssistantFailure(AssistantErrorKind.SERVICE_DOWN,
                        msg(lang, "L'assistant est très sollicité en ce moment. Réessaie dans quelques minutes.",
                                "المساعد يشهد إقبالًا كبيرًا حاليًا. أعد المحاولة بعد دقائق."));
            case "FAILED_PRECONDITION":
            case "NOT_FOUND":
                if ("CONFIG".equals(reason)) {
                    return new AssistantFailure(AssistantErrorKind.NOT_CONFIGURED,
                            msg(lang, "Assistant non configuré sur le serveur (clé API Gemini ou modèle).",
                                    "المساعد غير مهيأ على الخادم (مفتاح API Gemini أو النموذج)."));
                }
                return new AssistantFailure(AssistantErrorKind.NOT_CONFIGURED,
                        msg(lang, "Assistant indisponible pour le moment.", "المساعد غير متاح في الوقت الحالي."));
            case "INVALID_ARGUMENT":
                return new AssistantFailure(AssistantErrorKind.INVALID,
                        msg(lang, "Question invalide : écris-la en " + ChatLogic.MAX_QUESTION + " caractères maximum.",
                                "سؤال غير صالح: اكتبه في حدود " + ChatLogic.MAX_QUESTION + " حرف."));
            default:
                return unknown(lang);
        }
    }
}
