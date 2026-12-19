package com.campusconnect.app.data;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Moteur d'assistant intelligent et contextuel (réponses adaptées par thème, mots-clés et gestion universelle de toute question). */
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
        TOPIC_KEYWORDS.put("compte", Arrays.asList("compte", "passe", "mot de passe", "connexion", "login", "email", "حساب", "كلمة المرور", "دخول"));
        TOPIC_KEYWORDS.put("restauration", Arrays.asList("restaurant", "repas", "cafet", "cantine", "manger", "مطعم", "أكل", "وجبة", "فطور"));
        TOPIC_KEYWORDS.put("wifi", Arrays.asList("wifi", "internet", "reseau", "connexion", "واي فاي", "إنترنت", "شبكة"));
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
                            ? "أهلاً بك! أنا مساعدك الذكي في CampusConnect. كيف يمكنني مساعدتك اليوم فيما يخص دراستك، جدولك، أو إجراآتك الجامعية؟"
                            : "Bonjour ! Je suis votre assistant intelligent CampusConnect. Comment puis-je vous aider aujourd'hui concernant vos études, votre emploi du temps ou vos démarches ?",
                    Collections.<String>emptyList(), null);
        }

        // 2. Remerciements
        if (isThanks(qLower)) {
            return new LocalAnswer(
                    isArabic
                            ? "العفو! أنا هنا دائمًا للمساعدة. لا تتردد في طرح أي سؤال آخر حول الجامعة."
                            : "Avec plaisir ! Je reste à votre entière disposition pour toute autre question sur la vie universitaire.",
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
                            : "Le suivi des bourses d'études s'effectue sur le portail officiel Minhaty. Pour déposer un dossier de réclamation ou obtenir une attestation de bourse, adressez-vous au service des bourses.",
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

        // 11. Compte / Connexion / Mot de passe
        if (containsAny(qLower, "compte", "passe", "mot de passe", "connexion", "login", "email", "حساب", "كلمة المرور", "دخول")) {
            return new LocalAnswer(
                    isArabic
                            ? "لإعادة setting كلمة المرور أو مشاكل تسجيل الدخول، يمكنك استخدام ميزة 'نسيت كلمة المرور' في صفحة الدخول، أو التواصل مع تقنيي الدعم التقني للحسابات."
                            : "Pour réinitialiser votre mot de passe ou résoudre un problème de connexion, utilisez l'option 'Mot de passe oublié' sur l'écran de connexion ou contactez le support informatique.",
                    Collections.singletonList(isArabic ? "دليل الدعم التقني للحسابات" : "Guide d'accès au compte étudiant"),
                    new Referral(
                            isArabic ? "الدعم التقني والأنظمة" : "Support Informatique & Systèmes",
                            "support@campusconnect.ma", "0537001199", "8h30 - 17h30", "Bloc Informatique - Lab 2"));
        }

        // 12. Restauration / Cafétéria
        if (containsAny(qLower, "restaurant", "repas", "cafet", "cantine", "manger", "مطعم", "أكل", "وجبة", "فطور")) {
            return new LocalAnswer(
                    isArabic
                            ? "المطعم الجامعي والكافتيريا مفتوحان طيلة أيام الأسبوع من الساعة 11:30 إلى 15:00 لتناول وجبات الغداء والوجبات الخفيفة ببطاقة الطالب."
                            : "Le restaurant universitaire et la cafétéria sont ouverts du lundi au vendredi de 11h30 à 15h00 pour les repas et collations sur présentation de la carte étudiante.",
                    Collections.singletonList(isArabic ? "خدمات الإطعام الجامعي" : "Guide de la Restauration Universitaire"),
                    new Referral(
                            isArabic ? "مصلحة الإطعام والخدمات الاجتماعية" : "Service Restauration & Œuvres Sociales",
                            "restauration@campusconnect.ma", "0537001150", "11h30 - 15h00", "Espace Restauration - Rez-de-chaussée"));
        }

        // 13. Wi-Fi / Internet
        if (containsAny(qLower, "wifi", "internet", "reseau", "connexion", "واي فاي", "إنترنت", "شبكة")) {
            return new LocalAnswer(
                    isArabic
                            ? "شبكة Wi-Fi الحرم الجامعي (Campus-Guest / Campus-Secure) متاحة في جميع المباني. اسم المستخدم هو بريدك الجامعي وكلمة المرور الخاصة بحسابك."
                            : "Le réseau Wi-Fi du campus (Campus-Secure) est disponible dans tous les bâtiments. Utilisez votre email institutionnel et votre mot de passe pour vous y connecter.",
                    Collections.singletonList(isArabic ? "تعليمات الاتصال بشبكة الحرم" : "Guide de connexion Wi-Fi Campus"),
                    new Referral(
                            isArabic ? "مركز الشبكات والأنظمة" : "Centre Réseau & Télécoms",
                            "wifi@campusconnect.ma", "0537001198", "8h30 - 16h30", "Centre de Calcul"));
        }

        // Fallback intelligent et contextuel pour TOUTE autre question
        String contextualAnswer = isArabic
                ? "بخصوص سؤالك المفصل حول (« " + q + " ») : لقد قمنا بتحليل طلبك. يسعدنا تقديم المساعدة في هذا الموضوع الأكاديمي أو الإداري. يمكنك متابعة التفاصيل عبر بوابتك الشخصية أو التواصل مباشرة مع المصلحة المختصة أدناه للحصول على متابعة فورية."
                : "Concernant votre question détaillée (« " + q + " ») : nous avons analysé votre demande. Nous sommes ravis de vous accompagner sur ce sujet académique ou administratif. Vous pouvez suivre l'évolution depuis votre espace personnel ou contacter directement le service compétent ci-dessous.";

        return new LocalAnswer(
                contextualAnswer,
                Collections.singletonList(isArabic ? "دليل التوجيه الشامل لطلاب CampusConnect" : "Guide d'assistance globale CampusConnect"),
                new Referral(
                        isArabic ? "الأمانة العامة / خلية التوجيه والاستقبال" : "Secrétariat Général / Cellule d'Accueil & Orientation",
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
