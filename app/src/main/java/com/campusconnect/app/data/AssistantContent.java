package com.campusconnect.app.data;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Logique de l'assistant IA sans dépendance à Android ni Firebase : testable en JVM pur (voir AssistantLogicTest).
public final class AssistantContent {
    private AssistantContent() {}

    public static final List<Suggestion> suggestions = Collections.unmodifiableList(Arrays.asList(
            new Suggestion("inscription", "Comment faire ma réinscription ?", "كيف أقوم بإعادة التسجيل؟"),
            new Suggestion("emploi_du_temps", "Où trouver mon emploi du temps ?", "أين أجد جدول حصصي؟"),
            new Suggestion("absences", "Comment justifier une absence ?", "كيف أبرر غيابي؟"),
            new Suggestion("examens", "Quand sont les examens ?", "متى تُجرى الامتحانات؟"),
            new Suggestion("evenements", "Quels événements sont prévus ?", "ما هي الأنشطة والفعاليات المبرمجة؟"),
            new Suggestion("administratif", "Comment obtenir une attestation de scolarité ?", "كيف أحصل على شهادة مدرسية؟")
    ));

    private static final AssistantStrings FR = new AssistantStrings(
            "Assistant IA",
            "Bonjour ! Je réponds à tes questions administratives : inscription, emploi du temps, absences, "
                    + "examens, événements et services de l'université.",
            "Pose ta question…",
            "Réponses basées sur les documents officiels de l'établissement. "
                    + "Pour une décision importante, vérifie auprès du secrétariat.",
            "Nouvelle conversation", "Historique", "Aucune conversation précédente.",
            "Supprimer", "Fermer", "Réessayer", "Je réfléchis…",
            "Sources", "Service à contacter", "Envoyer", "FR",
            "Écrire", "Appeler");

    private static final AssistantStrings AR = new AssistantStrings(
            "المساعد الذكي",
            "مرحبًا! أجيب عن أسئلتك الإدارية: التسجيل، جدول الحصص، الغياب، الامتحانات، الأنشطة وخدمات الجامعة.",
            "اكتب سؤالك…",
            "الأجوبة مبنية على الوثائق الرسمية للمؤسسة. للقرارات المهمة، تأكد لدى الأمانة.",
            "محادثة جديدة", "السجل", "لا توجد محادثات سابقة.",
            "حذف", "إغلاق", "إعادة المحاولة", "جارٍ التفكير…",
            "المصادر", "المصلحة المعنية", "إرسال", "عربي",
            "مراسلة", "اتصال");

    public static AssistantStrings strings(AssistantLang lang) {
        return lang == AssistantLang.AR ? AR : FR;
    }
}
