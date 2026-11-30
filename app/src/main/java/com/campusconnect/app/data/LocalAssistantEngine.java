package com.campusconnect.app.data;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Moteur d'assistant local (réponses prédéfinies par thème et par langue). */
public final class LocalAssistantEngine {
    private LocalAssistantEngine() {}

    private static final Map<String, List<String>> TOPIC_KEYWORDS = new LinkedHashMap<>();
    private static final Pattern MARKS = Pattern.compile("\\p{M}");

    static {
        TOPIC_KEYWORDS.put("inscription", Arrays.asList("inscri", "reinscri", "dossier", "admission", "pre inscription", "تسجيل", "قبول", "ملف", "إعادة"));
        TOPIC_KEYWORDS.put("emploi_du_temps", Arrays.asList("emploi", "planning", "horaire", "cours", "salle", "جدول", "حصة", "قاعة", "توقيت", "أوقات"));
        TOPIC_KEYWORDS.put("absences", Arrays.asList("absen", "retard", "justificat", "presence", "غياب", "تغيب", "تأخر", "شهادة طبية", "تبرير"));
        TOPIC_KEYWORDS.put("examens", Arrays.asList("examen", "controle", "rattrapage", "note", "resultat", "releve", "session", "امتحان", "نقطة", "نتيجة", "استدراكي", "دورة"));
        TOPIC_KEYWORDS.put("evenements", Arrays.asList("evenement", "conference", "club", "activite", "atelier", "حدث", "نشاط", "مؤتمر", "ندوة", "نادي", "فعالية"));
    }

    public static String detectTopic(String question) {
        String normalized = normalize(question);
        String bestTopic = "administratif";
        int maxMatches = 0;
        for (Map.Entry<String, List<String>> e : TOPIC_KEYWORDS.entrySet()) {
            int matches = 0;
            for (String kw : e.getValue()) if (normalized.contains(kw)) matches++;
            if (matches > maxMatches) {
                maxMatches = matches;
                bestTopic = e.getKey();
            }
        }
        return bestTopic;
    }

    public static LocalAnswer generateAnswer(String question, AssistantLang lang, String topic) {
        boolean isArabic = lang == AssistantLang.AR;
        String q = Texts.trim(question);
        String qLower = normalize(q);

        // 1. Salutations
        if (isGreeting(qLower)) {
            return new LocalAnswer(
                    isArabic
                            ? "أهلاً بك! كيف يمكنني مساعدتك اليوم فيما يخص دراستك أو إجراآتك الجامعية؟"
                            : "Bonjour ! Comment puis-je t'aider aujourd'hui concernant tes études ou tes démarches universitaires ?",
                    Collections.<String>emptyList(), null);
        }

        // 2. Remerciements
        if (isThanks(qLower)) {
            return new LocalAnswer(
                    isArabic
                            ? "العفو! أنا هنا دائمًا للمساعدة. لا تتردد في طرح أي سؤال آخر."
                            : "Avec plaisir ! Je reste à ta disposition si tu as d'autres questions sur la vie campus.",
                    Collections.<String>emptyList(), null);
        }

        // 3. Covoiturage
        if (containsAny(qLower, "covoiturage", "trajet", "voiture", "conduire", "passager", "reserver", "سيارة", "تنقل", "سفر")) {
            return new LocalAnswer(
                    isArabic
                            ? "تتيح لك منصة CampusConnect مشاركة الرحلات بين الطلاب. يمكنك إضافة عرض سفر كلسائق أو طلب مقعد كراكب من تبويب 'التنقل/Covoiturage' على الصفحة الرئيسية."
                            : "CampusConnect intègre un service de covoiturage étudiant. Vous pouvez proposer un trajet en tant que conducteur ou réserver une place en tant que passager depuis la rubrique 'Covoiturage' sur la page d'accueil.",
                    Collections.singletonList(isArabic ? "دليل خدمة التنقل الطلابي" : "Guide du covoiturage étudiant"),
                    new Referral(
                            isArabic ? "مكتب التنسيق والتنقل" : "Service Covoiturage & Mobilité",
                            "covoiturage@campusconnect.ma", null, null, "Campus Central"));
        }

        // 4. Bourse / Minhaty
        if (containsAny(qLower, "bourse", "minhaty", "aide", "financ", "منحة", "منحتي", "دعم")) {
            return new LocalAnswer(
                    isArabic
                            ? "متابعة المنحة الجامعية تتم عبر منصة Minhaty الرسمية. بالنسبة للمستندات أو استفسارات الصرف، يرجى تقديم طلبك لدى مصلحة المنح والمنح الدراسية."
                            : "Le suivi des bourses d'études s'effectue sur le portail officiel Minhaty. Pour déposer un dossier de réclamation ou obtenir un attestation de bourse, adressez-vous au service des bourses.",
                    Collections.singletonList(isArabic ? "دليل المنح الجامعية" : "Guide des bourses universitaires"),
                    new Referral(
                            isArabic ? "مصلحة المنح والرعاية الاجتماعية" : "Service des Bourses & Action Sociale",
                            "bourses@campusconnect.ma", "0537001130", null, "Bâtiment A - Bureau 8"));
        }

        // 5. Bibliothèque / Recherche
        if (containsAny(qLower, "bibliotheque", "livre", "emprunt", "recherche", "مكتبة", "كتب", "إعارة")) {
            return new LocalAnswer(
                    isArabic
                            ? "المكتبة الجامعية مفتوحة من الإثنين إلى الجمعة (8:30 إلى 18:30). يمكنك استعارة حتى 3 كتب لمدة أسبوعين باستخدام بطاقة الطالب."
                            : "La bibliothèque universitaire est ouverte du lundi au vendredi de 8h30 à 18h30. L'emprunt d'ouvrages se fait sur présentation de votre carte d'étudiant (jusqu'à 3 livres pour 14 jours).",
                    Collections.singletonList(isArabic ? "دليل المكتبة الجامعية" : "Règlement de la Bibliothèque"),
                    new Referral(
                            isArabic ? "إدارة المكتبة والتوثيق" : "Service de la Bibliothèque",
                            "bu@campusconnect.ma", null, "8h30 - 18h30", "Bloc BU"));
        }

        // 6. Inscription / Réinscription
        if (containsAny(qLower, "inscri", "dossier", "admission", "reinscri", "تسجيل", "قبول", "ملف")) {
            return new LocalAnswer(
                    isArabic
                            ? "لإكمال التسجيل أو إعادة التسجيل، يرجى الدخول إلى البوابة الطلابية وتحميل ملفك (بطاقة التعريف، كشف النقاط، الصورة). ثم تقديم الملف الورقي للشباك المخصص لإصدار بطاقة الطالب."
                            : "Pour effectuer votre inscription ou réinscription, téléchargez votre dossier complet sur votre espace étudiant (CIN, relevé de notes, photo) puis validez-le au guichet de la scolarité pour recevoir votre carte.",
                    Collections.singletonList(isArabic ? "دليل إعادة التسجيل الجامعي" : "Guide de réinscription universitaire"),
                    new Referral(
                            isArabic ? "مصلحة التسجيلات والشؤون الطلابية" : "Service des Inscriptions & Scolarité",
                            "inscriptions@campusconnect.ma", "0537001122", "8h30 - 16h30", "Bâtiment A - Guichet 1"));
        }

        // 7. Emploi du temps / Cours / Salles
        if (containsAny(qLower, "emploi", "planning", "horaire", "cours", "salle", "جدول", "حصة", "قاعة", "توقيت")) {
            return new LocalAnswer(
                    isArabic
                            ? "جدول الحصص والدروس متاح ومحدث في الوقت الفعلي في تبويب 'Emploi du temps'. يتم إشعارك تلقائيًا بأي تغيير في القاعات أو الساعات."
                            : "Votre emploi du temps est disponible et mis à jour en temps réel dans l'onglet 'Emploi du temps' de CampusConnect. Les changements de salle et plannings y sont directement notifiés.",
                    Collections.singletonList(isArabic ? "جدول الحصص الأسبوعي الرسمي" : "Planning hebdomadaire officiel"),
                    new Referral(
                            isArabic ? "مصلحة البرمجة والشؤون التعليمية" : "Service des Plannings & Scolarité",
                            "emploi@campusconnect.ma", "0537001123", "8h30 - 16h00", "Bloc Pédagogique - Bureau 4"));
        }

        // 8. Absences / Justificatifs
        if (containsAny(qLower, "absen", "retard", "justificat", "presence", "غياب", "تغيب", "تأخر", "شهادة طبية", "تبرير")) {
            return new LocalAnswer(
                    isArabic
                            ? "يجب تقديم تبرير الغياب خلال 48 ساعة كحد أقصى لدى مصلحة الشؤون الطلابية. في حالة المرض، يلزم تقديم شهادة طبية رسمية."
                            : "Toute absence doit être justifiée dans un délai de 48h ouvrables auprès de la scolarité. En cas de motif médical, déposez l'original de votre certificat visé par le médecin.",
                    Collections.singletonList(isArabic ? "ضوابط الغياب والتبرير" : "Règlement intérieur des absences"),
                    new Referral(
                            isArabic ? "مصلحة تتبع الغيابات" : "Bureau de Suivi des Absences",
                            "absences@campusconnect.ma", "0537001124", "9h00 - 15h30", "Bâtiment A - Bureau 5"));
        }

        // 9. Examens / Rattrapages / Notes
        if (containsAny(qLower, "examen", "controle", "rattrapage", "note", "resultat", "releve", "امتحان", "نقطة", "نتيجة", "استدراكي")) {
            return new LocalAnswer(
                    isArabic
                            ? "يُنشر برنامج الامتحانات والدورات الاستدراكية قبل 15 يومًا من الموعد على التطبيق. وتظهر النتائج وكشوف النقاط فور مصادقة اللجنة العلمية."
                            : "Le calendrier des examens et sessions de rattrapage est publié 15 jours à l'avance sur l'application. Vos résultats et relevés de notes sont consultables dès la validation des délibérations.",
                    Collections.singletonList(isArabic ? "دليل الامتحانات والتقييم" : "Guide des examens et évaluations"),
                    new Referral(
                            isArabic ? "مصلحة الامتحانات والتقييم" : "Service des Examens & Évaluations",
                            "examens@campusconnect.ma", "0537001125", "8h30 - 16h30", "Bâtiment B - Bureau 12"));
        }

        // 10. Événements / Clubs
        if (containsAny(qLower, "evenement", "event", "conference", "club", "activite", "atelier", "حدث", "نشاط", "مؤتمر", "ندوة", "نادي")) {
            return new LocalAnswer(
                    isArabic
                            ? "يمكنك الاطلاع على الأنشطة والمؤتمرات ونوادي الطلاب من قسم 'Événements'. التسجيل يتم مباشرة وحصولك على رمز QR لدخول الفعالية."
                            : "Découvrez les événements, conférences et ateliers de clubs dans la rubrique 'Événements'. Vous pouvez vous y inscrire directement et recevoir votre pass d'accès QR.",
                    Collections.singletonList(isArabic ? "برنامج الأنشطة الطلابية" : "Programme des événements étudiants"),
                    new Referral(
                            isArabic ? "مكتب الحياة الطلابية" : "Bureau de la Vie Étudiante",
                            "bve@campusconnect.ma", "0537001126", "9h00 - 17h00", "Centre Culturel Universitaire"));
        }

        // 11. Attestations / Documents / Reclamation
        if (containsAny(qLower, "attestation", "certificat", "carte", "reclamation", "demande", "شهادة", "بطاقة", "طلب", "شكاية")) {
            return new LocalAnswer(
                    isArabic
                            ? "طلب شهادات التمدرس وإعادة النظر يتم تقديمها في شباك الشؤون الإدارية أو عبر تقديم طلب في ملفك الشخصي مصحوبًا ببطاقة الطالب."
                            : "Les demandes d'attestation de scolarité, réclamations ou rééditions de carte se font au secrétariat administratif ou via votre profil sur l'application CampusConnect.",
                    Collections.singletonList(isArabic ? "دليل الإجراءات الإدارية" : "Guide des démarches administratives"),
                    new Referral(
                            isArabic ? "الأمانة العامة / الشؤون الإدارية" : "Secrétariat Général / Affaires Administratives",
                            "secretariat@campusconnect.ma", "0537001100", "8h30 - 16h30", "Administration Centrale - Hall Principal"));
        }

        // Fallback dynamique personnalisé selon la question écrite
        String answerText = isArabic
                ? "بخصوص سؤالك (« " + q + " ») : يمكنك مراجعة الدليل الإداري أو التواصل مباشرة مع الأمانة العامة للشؤون الطلابية للحصول على إجابة دقيقة."
                : "Concernant votre question (« " + q + " ») : vous pouvez consulter le guide administratif ou contacter directement le secrétariat des affaires étudiantes pour une réponse personnalisée.";

        return new LocalAnswer(
                answerText,
                Collections.singletonList(isArabic ? "دليل الخدمات الطلابية" : "Guide des services étudiants"),
                new Referral(
                        isArabic ? "الأمانة العامة / مصلحة الشؤون الإدارية" : "Secrétariat Général / Affaires Administratives",
                        "secretariat@campusconnect.ma", "0537001100", "8h30 - 16h30", "Administration Centrale - Hall Principal"));
    }

    private static String normalize(String s) {
        return MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    private static boolean isGreeting(String s) {
        return containsAny(s, "bonjour", "salut", "coucou", "bonsoir", "hello", "مرحبا", "سلام", "السلام", "أهلا", "صباح الخير", "مساء الخير");
    }

    private static boolean isThanks(String s) {
        return containsAny(s, "merci", "super", "parfait", "d'accord", "ok", "شكرا", "شكراً", "جزاك", "حسنا", "تمام");
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String k : keywords) if (text.contains(k)) return true;
        return false;
    }
}
