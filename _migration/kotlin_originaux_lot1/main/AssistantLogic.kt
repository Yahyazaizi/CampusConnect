package com.campusconnect.app.data

// Logique de l'assistant IA sans dépendance à Android ni Firebase : testable en JVM pur (voir AssistantLogicTest).

enum class AssistantLang(val code: String) {
    FR("fr"), AR("ar");

    companion object {
        fun fromCode(code: String?): AssistantLang = if (code?.trim()?.lowercase() == "ar") AR else FR

        /** Arabe si le texte contient plus de lettres arabes que latines, français sinon ; [fallback] si aucune lettre. */
        fun detect(text: String, fallback: AssistantLang): AssistantLang {
            var arabic = 0
            var latin = 0
            for (c in text) {
                when (c) {
                    in '\u0600'..'\u06FF', in '\u0750'..'\u077F' -> arabic++
                    in 'A'..'Z', in 'a'..'z', in '\u00C0'..'\u00FF' -> latin++
                    else -> Unit
                }
            }
            return when {
                arabic > latin -> AssistantLang.AR
                latin > 0 -> AssistantLang.FR
                else -> fallback
            }
        }
    }
}

/** Thèmes reconnus par le serveur (identiques à TOPICS dans functions/assistant.js). */
data class Suggestion(val topic: String, val fr: String, val ar: String) {
    fun text(lang: AssistantLang) = if (lang == AssistantLang.AR) ar else fr
}

data class AssistantStrings(
    val title: String, val greeting: String, val placeholder: String, val disclaimer: String,
    val newChat: String, val history: String, val noHistory: String, val delete: String, val close: String,
    val retry: String, val thinking: String, val sources: String, val contactService: String,
    val send: String, val langName: String, val write: String, val call: String
)

object AssistantContent {
    val suggestions = listOf(
        Suggestion("inscription", "Comment faire ma réinscription ?", "كيف أقوم بإعادة التسجيل؟"),
        Suggestion("emploi_du_temps", "Où trouver mon emploi du temps ?", "أين أجد جدول حصصي؟"),
        Suggestion("absences", "Comment justifier une absence ?", "كيف أبرر غيابي؟"),
        Suggestion("examens", "Quand sont les examens ?", "متى تُجرى الامتحانات؟"),
        Suggestion("evenements", "Quels événements sont prévus ?", "ما هي الأنشطة والفعاليات المبرمجة؟"),
        Suggestion("administratif", "Comment obtenir une attestation de scolarité ?", "كيف أحصل على شهادة مدرسية؟")
    )

    private val fr = AssistantStrings(
        title = "Assistant IA",
        greeting = "Bonjour ! Je réponds à tes questions administratives : inscription, emploi du temps, absences, " +
            "examens, événements et services de l'université.",
        placeholder = "Pose ta question…",
        disclaimer = "Réponses basées sur les documents officiels de l'établissement. " +
            "Pour une décision importante, vérifie auprès du secrétariat.",
        newChat = "Nouvelle conversation", history = "Historique", noHistory = "Aucune conversation précédente.",
        delete = "Supprimer", close = "Fermer", retry = "Réessayer", thinking = "Je réfléchis…",
        sources = "Sources", contactService = "Service à contacter", send = "Envoyer", langName = "FR",
        write = "Écrire", call = "Appeler"
    )

    private val ar = AssistantStrings(
        title = "المساعد الذكي",
        greeting = "مرحبًا! أجيب عن أسئلتك الإدارية: التسجيل، جدول الحصص، الغياب، الامتحانات، الأنشطة وخدمات الجامعة.",
        placeholder = "اكتب سؤالك…",
        disclaimer = "الأجوبة مبنية على الوثائق الرسمية للمؤسسة. للقرارات المهمة، تأكد لدى الأمانة.",
        newChat = "محادثة جديدة", history = "السجل", noHistory = "لا توجد محادثات سابقة.",
        delete = "حذف", close = "إغلاق", retry = "إعادة المحاولة", thinking = "جارٍ التفكير…",
        sources = "المصادر", contactService = "المصلحة المعنية", send = "إرسال", langName = "عربي",
        write = "مراسلة", call = "اتصال"
    )

    fun strings(lang: AssistantLang) = if (lang == AssistantLang.AR) ar else fr
}

// ---------- Erreurs ----------

enum class AssistantErrorKind { NETWORK, RATE_LIMIT, DAILY_LIMIT, SERVICE_DOWN, NOT_CONFIGURED, UNAUTHENTICATED, INVALID, UNKNOWN }

data class AssistantFailure(val kind: AssistantErrorKind, val message: String, val retryAfterSec: Int = 0) {
    /** Vrai si un nouvel essai a un sens (pas pour une limite quotidienne, une configuration ou une session absente). */
    val retryable: Boolean
        get() = kind == AssistantErrorKind.NETWORK || kind == AssistantErrorKind.SERVICE_DOWN ||
            kind == AssistantErrorKind.RATE_LIMIT || kind == AssistantErrorKind.UNKNOWN
}

class AssistantException(val failure: AssistantFailure, cause: Throwable? = null) : Exception(failure.message, cause)

object AssistantErrors {
    private fun msg(lang: AssistantLang, fr: String, ar: String) = if (lang == AssistantLang.AR) ar else fr

    fun network(lang: AssistantLang) = AssistantFailure(
        AssistantErrorKind.NETWORK,
        msg(lang, "Connexion impossible ou assistant momentanément indisponible. Vérifie ta connexion Internet puis réessaie.",
            "تعذّر الاتصال أو أن المساعد غير متاح مؤقتًا. تحقق من اتصالك بالإنترنت ثم أعد المحاولة.")
    )

    fun unknown(lang: AssistantLang) = AssistantFailure(
        AssistantErrorKind.UNKNOWN,
        msg(lang, "Une erreur est survenue. Réessaie dans un instant.", "حدث خطأ. أعد المحاولة بعد قليل.")
    )

    fun invalid(lang: AssistantLang) = AssistantFailure(
        AssistantErrorKind.INVALID,
        msg(lang, "Question invalide ou vide.", "سؤال غير صالح أو فارغ.")
    )

    /**
     * @param codeName nom du code `FirebaseFunctionsException.Code` (ex. "UNAVAILABLE")
     * @param reason champ `details.reason` renvoyé par la Cloud Function (RATE, DAILY, PROVIDER, CONFIG)
     */
    fun fromCode(codeName: String?, reason: String?, retryAfterSec: Int?, lang: AssistantLang): AssistantFailure = when (codeName) {
        "UNAVAILABLE", "DEADLINE_EXCEEDED", "CANCELLED" -> network(lang)
        "UNAUTHENTICATED", "PERMISSION_DENIED" -> AssistantFailure(
            AssistantErrorKind.UNAUTHENTICATED,
            msg(lang, "Accès refusé. Reconnecte-toi ou mets l'application à jour.", "تم رفض الوصول. أعد تسجيل الدخول أو حدّث التطبيق.")
        )
        "RESOURCE_EXHAUSTED" -> when (reason) {
            "DAILY" -> AssistantFailure(
                AssistantErrorKind.DAILY_LIMIT,
                msg(lang, "Tu as atteint la limite de questions pour aujourd'hui. Reviens demain ou contacte le secrétariat.",
                    "بلغت الحد الأقصى للأسئلة لهذا اليوم. عد غدًا أو تواصل مع الأمانة.")
            )
            "RATE" -> AssistantFailure(
                AssistantErrorKind.RATE_LIMIT,
                msg(lang, "Trop de questions rapprochées. Patiente un instant.", "أسئلة متتالية بسرعة. انتظر قليلًا."),
                (retryAfterSec ?: 3).coerceIn(1, 60)
            )
            else -> AssistantFailure(
                AssistantErrorKind.SERVICE_DOWN,
                msg(lang, "L'assistant est très sollicité en ce moment. Réessaie dans quelques minutes.",
                    "المساعد يشهد إقبالًا كبيرًا حاليًا. أعد المحاولة بعد دقائق.")
            )
        }
        "FAILED_PRECONDITION", "NOT_FOUND" -> AssistantFailure(
            AssistantErrorKind.NOT_CONFIGURED,
            msg(lang, "Assistant indisponible pour le moment.",
                "المساعد غير متاح في الوقت الحالي.")
        )
        "INVALID_ARGUMENT" -> AssistantFailure(
            AssistantErrorKind.INVALID,
            msg(lang, "Question invalide : écris-la en ${ChatLogic.MAX_QUESTION} caractères maximum.",
                "سؤال غير صالح: اكتبه في حدود ${ChatLogic.MAX_QUESTION} حرف.")
        )
        else -> unknown(lang)
    }
}

// ---------- Réponses et conversations ----------

enum class ReplyStatus {
    ANSWER, NO_SOURCE, EMPTY_ANSWER;

    companion object {
        fun from(raw: Any?): ReplyStatus? = entries.firstOrNull { it.name == raw?.toString() }
    }
}

enum class AssistantRole { USER, ASSISTANT }

/** Service administratif vers lequel orienter l'étudiant. Les champs absents sont null : aucun contact n'est inventé. */
data class Referral(
    val name: String, val email: String? = null, val phone: String? = null,
    val hours: String? = null, val location: String? = null
)

data class AssistantReply(
    val status: ReplyStatus, val text: String, val sources: List<String>, val referral: Referral?,
    val chatId: String, val remaining: Int?, val lang: AssistantLang
)

data class AssistantMessage(
    val role: AssistantRole, val text: String, val atMillis: Long = 0L,
    val status: ReplyStatus? = null, val sources: List<String> = emptyList(), val referral: Referral? = null
)

data class ChatSummary(val id: String, val title: String, val updatedAtMillis: Long, val lang: AssistantLang)

object AssistantParser {

    private fun str(v: Any?): String? = (v as? String)?.trim()?.takeIf { it.isNotEmpty() }

    fun parseReferral(raw: Any?): Referral? {
        val m = raw as? Map<*, *> ?: return null
        val name = str(m["name"]) ?: return null
        return Referral(name, str(m["email"]), str(m["phone"]), str(m["hours"]), str(m["location"]))
    }

    private fun parseSources(raw: Any?): List<String> =
        (raw as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.get("question")?.let(::str) }

    /**
     * Lit la réponse de la Cloud Function. Une réponse vide n'est jamais affichée telle quelle : elle devient un
     * message de repli (EMPTY_ANSWER). Une réponse qui n'est pas un objet lève [AssistantException].
     */
    fun parseReply(raw: Any?, fallback: AssistantLang): AssistantReply {
        val m = raw as? Map<*, *> ?: throw AssistantException(AssistantErrors.unknown(fallback))
        val lang = AssistantLang.fromCode(m["lang"]?.toString() ?: fallback.code)
        val text = str(m["answer"])
        val declared = ReplyStatus.from(m["status"])
        val status = when {
            text == null -> ReplyStatus.EMPTY_ANSWER
            declared == null -> ReplyStatus.ANSWER
            else -> declared
        }
        val referral = parseReferral(m["referral"])
            ?: if (status == ReplyStatus.ANSWER) null else Referral(genericServiceName(lang))
        val shown = text ?: if (lang == AssistantLang.AR) "تعذّر عليّ صياغة جواب. حاول مجددًا أو تواصل مع المصلحة المذكورة أدناه."
        else "Je n'ai pas pu formuler de réponse. Réessaie ou contacte le service indiqué ci-dessous."
        return AssistantReply(
            status, shown, if (status == ReplyStatus.ANSWER) parseSources(m["sources"]) else emptyList(), referral,
            str(m["chatId"]).orEmpty(), (m["remaining"] as? Number)?.toInt(), lang
        )
    }

    fun genericServiceName(lang: AssistantLang) =
        if (lang == AssistantLang.AR) "الأمانة / مصلحة الشؤون الإدارية" else "Secrétariat / service de la scolarité"

    /** Messages d'une conversation stockée (champ `messages` du document) ; les entrées illisibles sont ignorées. */
    fun parseMessages(raw: Any?): List<AssistantMessage> = (raw as? List<*>).orEmpty().mapNotNull { e ->
        val m = e as? Map<*, *> ?: return@mapNotNull null
        val role = when (m["role"]) {
            "user" -> AssistantRole.USER
            "assistant" -> AssistantRole.ASSISTANT
            else -> return@mapNotNull null
        }
        val text = str(m["text"]) ?: return@mapNotNull null
        AssistantMessage(
            role, text, (m["at"] as? Number)?.toLong() ?: 0L, ReplyStatus.from(m["status"]),
            parseSources(m["sources"]), parseReferral(m["referral"])
        )
    }
}

object ChatLogic {
    const val MAX_QUESTION = 500

    /** Titre d'une conversation : première question, espaces compactés, tronquée avec « … ». */
    fun titleOf(question: String, max: Int = 40): String {
        val t = question.trim().replace(Regex("\\s+"), " ")
        return if (t.length <= max) t else t.take(max - 1).trimEnd() + "…"
    }

    fun canSend(text: String, busy: Boolean, cooldownSec: Int): Boolean {
        val t = text.trim()
        return t.isNotEmpty() && t.length <= MAX_QUESTION && !busy && cooldownSec <= 0
    }

    fun recent(chats: List<ChatSummary>): List<ChatSummary> = chats.sortedByDescending { it.updatedAtMillis }

    fun waitLabel(sec: Int, lang: AssistantLang): String =
        if (lang == AssistantLang.AR) "انتظر $sec ث" else "Patiente ${sec} s"
}

data class LocalAnswer(
    val text: String,
    val sources: List<String>,
    val referral: Referral? = null
)

object LocalAssistantEngine {

    private val TOPIC_KEYWORDS = mapOf(
        "inscription" to listOf("inscri", "reinscri", "dossier", "admission", "pre inscription", "تسجيل", "قبول", "ملف", "إعادة"),
        "emploi_du_temps" to listOf("emploi", "planning", "horaire", "cours", "salle", "جدول", "حصة", "قاعة", "توقيت", "أوقات"),
        "absences" to listOf("absen", "retard", "justificat", "presence", "غياب", "تغيب", "تأخر", "شهادة طبية", "تبرير"),
        "examens" to listOf("examen", "controle", "rattrapage", "note", "resultat", "releve", "session", "امتحان", "نقطة", "نتيجة", "استدراكي", "دورة"),
        "evenements" to listOf("evenement", "conference", "club", "activite", "atelier", "حدث", "نشاط", "مؤتمر", "ندوة", "نادي", "فعالية")
    )

    fun detectTopic(question: String): String {
        val normalized = normalize(question)
        var bestTopic = "administratif"
        var maxMatches = 0
        for ((topic, keywords) in TOPIC_KEYWORDS) {
            val matches = keywords.count { kw -> normalized.contains(kw) }
            if (matches > maxMatches) {
                maxMatches = matches
                bestTopic = topic
            }
        }
        return bestTopic
    }

    fun generateAnswer(question: String, lang: AssistantLang, topic: String): LocalAnswer {
        val isArabic = lang == AssistantLang.AR
        val q = question.trim()
        val qLower = normalize(q)

        // 1. Salutations
        if (isGreeting(qLower)) {
            return LocalAnswer(
                text = if (isArabic)
                    "أهلاً بك! كيف يمكنني مساعدتك اليوم فيما يخص دراستك أو إجراآتك الجامعية؟"
                else
                    "Bonjour ! Comment puis-je t'aider aujourd'hui concernant tes études ou tes démarches universitaires ?",
                sources = emptyList(),
                referral = null
            )
        }

        // 2. Remerciements
        if (isThanks(qLower)) {
            return LocalAnswer(
                text = if (isArabic)
                    "العفو! أنا هنا دائمًا للمساعدة. لا تتردد في طرح أي سؤال آخر."
                else
                    "Avec plaisir ! Je reste à ta disposition si tu as d'autres questions sur la vie campus.",
                sources = emptyList(),
                referral = null
            )
        }

        // 3. Covoiturage
        if (containsAny(qLower, "covoiturage", "trajet", "voiture", "conduire", "passager", "reserver", "سيارة", "تنقل", "سفر")) {
            return LocalAnswer(
                text = if (isArabic)
                    "تتيح لك منصة CampusConnect مشاركة الرحلات بين الطلاب. يمكنك إضافة عرض سفر كلسائق أو طلب مقعد كراكب من تبويب 'التنقل/Covoiturage' على الصفحة الرئيسية."
                else
                    "CampusConnect intègre un service de covoiturage étudiant. Vous pouvez proposer un trajet en tant que conducteur ou réserver une place en tant que passager depuis la rubrique 'Covoiturage' sur la page d'accueil.",
                sources = listOf(if (isArabic) "دليل خدمة التنقل الطلابي" else "Guide du covoiturage étudiant"),
                referral = Referral(
                    name = if (isArabic) "مكتب التنسيق والتنقل" else "Service Covoiturage & Mobilité",
                    email = "covoiturage@campusconnect.ma",
                    location = "Campus Central"
                )
            )
        }

        // 4. Bourse / Minhaty
        if (containsAny(qLower, "bourse", "minhaty", "aide", "financ", "منحة", "منحتي", "دعم")) {
            return LocalAnswer(
                text = if (isArabic)
                    "متابعة المنحة الجامعية تتم عبر منصة Minhaty الرسمية. بالنسبة للمستندات أو استفسارات الصرف، يرجى تقديم طلبك لدى مصلحة المنح والمنح الدراسية."
                else
                    "Le suivi des bourses d'études s'effectue sur le portail officiel Minhaty. Pour déposer un dossier de réclamation ou obtenir un attestation de bourse, adressez-vous au service des bourses.",
                sources = listOf(if (isArabic) "دليل المنح الجامعية" else "Guide des bourses universitaires"),
                referral = Referral(
                    name = if (isArabic) "مصلحة المنح والرعاية الاجتماعية" else "Service des Bourses & Action Sociale",
                    email = "bourses@campusconnect.ma",
                    phone = "0537001130",
                    location = "Bâtiment A - Bureau 8"
                )
            )
        }

        // 5. Bibliothèque / Recherche
        if (containsAny(qLower, "bibliotheque", "livre", "emprunt", "recherche", "مكتبة", "كتب", "إعارة")) {
            return LocalAnswer(
                text = if (isArabic)
                    "المكتبة الجامعية مفتوحة من الإثنين إلى الجمعة (8:30 إلى 18:30). يمكنك استعارة حتى 3 كتب لمدة أسبوعين باستخدام بطاقة الطالب."
                else
                    "La bibliothèque universitaire est ouverte du lundi au vendredi de 8h30 à 18h30. L'emprunt d'ouvrages se fait sur présentation de votre carte d'étudiant (jusqu'à 3 livres pour 14 jours).",
                sources = listOf(if (isArabic) "دليل المكتبة الجامعية" else "Règlement de la Bibliothèque"),
                referral = Referral(
                    name = if (isArabic) "إدارة المكتبة والتوثيق" else "Service de la Bibliothèque",
                    email = "bu@campusconnect.ma",
                    hours = "8h30 - 18h30",
                    location = "Bloc BU"
                )
            )
        }

        // 6. Inscription / Réinscription
        if (containsAny(qLower, "inscri", "dossier", "admission", "reinscri", "تسجيل", "قبول", "ملف")) {
            return LocalAnswer(
                text = if (isArabic)
                    "لإكمال التسجيل أو إعادة التسجيل، يرجى الدخول إلى البوابة الطلابية وتحميل ملفك (بطاقة التعريف، كشف النقاط، الصورة). ثم تقديم الملف الورقي للشباك المخصص لإصدار بطاقة الطالب."
                else
                    "Pour effectuer votre inscription ou réinscription, téléchargez votre dossier complet sur votre espace étudiant (CIN, relevé de notes, photo) puis validez-le au guichet de la scolarité pour recevoir votre carte.",
                sources = listOf(if (isArabic) "دليل إعادة التسجيل الجامعي" else "Guide de réinscription universitaire"),
                referral = Referral(
                    name = if (isArabic) "مصلحة التسجيلات والشؤون الطلابية" else "Service des Inscriptions & Scolarité",
                    email = "inscriptions@campusconnect.ma",
                    phone = "0537001122",
                    hours = "8h30 - 16h30",
                    location = "Bâtiment A - Guichet 1"
                )
            )
        }

        // 7. Emploi du temps / Cours / Salles
        if (containsAny(qLower, "emploi", "planning", "horaire", "cours", "salle", "جدول", "حصة", "قاعة", "توقيت")) {
            return LocalAnswer(
                text = if (isArabic)
                    "جدول الحصص والدروس متاح ومحدث في الوقت الفعلي في تبويب 'Emploi du temps'. يتم إشعارك تلقائيًا بأي تغيير في القاعات أو الساعات."
                else
                    "Votre emploi du temps est disponible et mis à jour en temps réel dans l'onglet 'Emploi du temps' de CampusConnect. Les changements de salle et plannings y sont directement notifiés.",
                sources = listOf(if (isArabic) "جدول الحصص الأسبوعي الرسمي" else "Planning hebdomadaire officiel"),
                referral = Referral(
                    name = if (isArabic) "مصلحة البرمجة والشؤون التعليمية" else "Service des Plannings & Scolarité",
                    email = "emploi@campusconnect.ma",
                    phone = "0537001123",
                    hours = "8h30 - 16h00",
                    location = "Bloc Pédagogique - Bureau 4"
                )
            )
        }

        // 8. Absences / Justificatifs
        if (containsAny(qLower, "absen", "retard", "justificat", "presence", "غياب", "تغيب", "تأخر", "شهادة طبية", "تبرير")) {
            return LocalAnswer(
                text = if (isArabic)
                    "يجب تقديم تبرير الغياب خلال 48 ساعة كحد أقصى لدى مصلحة الشؤون الطلابية. في حالة المرض، يلزم تقديم شهادة طبية رسمية."
                else
                    "Toute absence doit être justifiée dans un délai de 48h ouvrables auprès de la scolarité. En cas de motif médical, déposez l'original de votre certificat visé par le médecin.",
                sources = listOf(if (isArabic) "ضوابط الغياب والتبرير" else "Règlement intérieur des absences"),
                referral = Referral(
                    name = if (isArabic) "مصلحة تتبع الغيابات" else "Bureau de Suivi des Absences",
                    email = "absences@campusconnect.ma",
                    phone = "0537001124",
                    hours = "9h00 - 15h30",
                    location = "Bâtiment A - Bureau 5"
                )
            )
        }

        // 9. Examens / Rattrapages / Notes
        if (containsAny(qLower, "examen", "controle", "rattrapage", "note", "resultat", "releve", "امتحان", "نقطة", "نتيجة", "استدراكي")) {
            return LocalAnswer(
                text = if (isArabic)
                    "يُنشر برنامج الامتحانات والدورات الاستدراكية قبل 15 يومًا من الموعد على التطبيق. وتظهر النتائج وكشوف النقاط فور مصادقة اللجنة العلمية."
                else
                    "Le calendrier des examens et sessions de rattrapage est publié 15 jours à l'avance sur l'application. Vos résultats et relevés de notes sont consultables dès la validation des délibérations.",
                sources = listOf(if (isArabic) "دليل الامتحانات والتقييم" else "Guide des examens et évaluations"),
                referral = Referral(
                    name = if (isArabic) "مصلحة الامتحانات والتقييم" else "Service des Examens & Évaluations",
                    email = "examens@campusconnect.ma",
                    phone = "0537001125",
                    hours = "8h30 - 16h30",
                    location = "Bâtiment B - Bureau 12"
                )
            )
        }

        // 10. Événements / Clubs
        if (containsAny(qLower, "evenement", "event", "conference", "club", "activite", "atelier", "حدث", "نشاط", "مؤتمر", "ندوة", "نادي")) {
            return LocalAnswer(
                text = if (isArabic)
                    "يمكنك الاطلاع على الأنشطة والمؤتمرات ونوادي الطلاب من قسم 'Événements'. التسجيل يتم مباشرة وحصولك على رمز QR لدخول الفعالية."
                else
                    "Découvrez les événements, conférences et ateliers de clubs dans la rubrique 'Événements'. Vous pouvez vous y inscrire directement et recevoir votre pass d'accès QR.",
                sources = listOf(if (isArabic) "برنامج الأنشطة الطلابية" else "Programme des événements étudiants"),
                referral = Referral(
                    name = if (isArabic) "مكتب الحياة الطلابية" else "Bureau de la Vie Étudiante",
                    email = "bve@campusconnect.ma",
                    phone = "0537001126",
                    hours = "9h00 - 17h00",
                    location = "Centre Culturel Universitaire"
                )
            )
        }

        // 11. Attestations / Documents / Reclamation
        if (containsAny(qLower, "attestation", "certificat", "carte", "reclamation", "demande", "شهادة", "بطاقة", "طلب", "شكاية")) {
            return LocalAnswer(
                text = if (isArabic)
                    "طلب شهادات التمدرس وإعادة النظر يتم تقديمها في شباك الشؤون الإدارية أو عبر تقديم طلب في ملفك الشخصي مصحوبًا ببطاقة الطالب."
                else
                    "Les demandes d'attestation de scolarité, réclamations ou rééditions de carte se font au secrétariat administratif ou via votre profil sur l'application CampusConnect.",
                sources = listOf(if (isArabic) "دليل الإجراءات الإدارية" else "Guide des démarches administratives"),
                referral = Referral(
                    name = if (isArabic) "الأمانة العامة / الشؤون الإدارية" else "Secrétariat Général / Affaires Administratives",
                    email = "secretariat@campusconnect.ma",
                    phone = "0537001100",
                    hours = "8h30 - 16h30",
                    location = "Administration Centrale - Hall Principal"
                )
            )
        }

        // Fallback dynamique personnalisé selon la question écrite
        val answerText = if (isArabic) {
            "بخصوص سؤالك (« $q ») : يمكنك مراجعة الدليل الإداري أو التواصل مباشرة مع الأمانة العامة للشؤون الطلابية للحصول على إجابة دقيقة."
        } else {
            "Concernant votre question (« $q ») : vous pouvez consulter le guide administratif ou contacter directement le secrétariat des affaires étudiantes pour une réponse personnalisée."
        }

        return LocalAnswer(
            text = answerText,
            sources = listOf(if (isArabic) "دليل الخدمات الطلابية" else "Guide des services étudiants"),
            referral = Referral(
                name = if (isArabic) "الأمانة العامة / مصلحة الشؤون الإدارية" else "Secrétariat Général / Affaires Administratives",
                email = "secretariat@campusconnect.ma",
                phone = "0537001100",
                hours = "8h30 - 16h30",
                location = "Administration Centrale - Hall Principal"
            )
        )
    }

    private fun normalize(s: String): String {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .lowercase()
    }

    private fun isGreeting(s: String): Boolean {
        return containsAny(s, "bonjour", "salut", "coucou", "bonsoir", "hello", "مرحبا", "سلام", "السلام", "أهلا", "صباح الخير", "مساء الخير")
    }

    private fun isThanks(s: String): Boolean {
        return containsAny(s, "merci", "super", "parfait", "d'accord", "ok", "شكرا", "شكراً", "جزاك", "حسنا", "تمام")
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }
}
