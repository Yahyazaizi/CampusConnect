@file:Suppress("unused")

package com.campusconnect.app.data

import android.graphics.Bitmap
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/*
 * PONT TEMPORAIRE (Lot 2) : les repositories sont désormais en Java (Task + Listener). Les ViewModels Kotlin qui ne
 * sont pas encore convertis continuent d'appeler les anciennes signatures `suspend` / `Flow` : ces extensions les
 * fournissent en s'appuyant sur les méthodes Java (suffixe `Task` ou préfixe `listen`).
 * À SUPPRIMER au Lot 3, quand les ViewModels seront en Java.
 */

/** Convertit une écoute Java ([Listener]) en Flow ; erreur -> fermeture avec exception, comme callbackFlow d'origine. */
fun <T> listenerFlow(register: (Listener<T>) -> ListenerRegistration): Flow<T> = callbackFlow {
    val registration = register(object : Listener<T> {
        @Suppress("UNCHECKED_CAST")
        override fun onValue(value: T?) { trySend(value as T) }
        override fun onError(error: Exception) { close(error) }
        override fun onComplete() { close() }
    })
    awaitClose { registration.remove() }
}

/** Ancienne extension de CampusRepository.kt (plus utilisée ; sera supprimée avec ce fichier). */
inline fun <reified T : Any> Query.asFlow(): Flow<List<T>> =
    listenerFlow { QueryListeners.listenObjects(this, T::class.java, it) }

operator fun <A, B, C> Tuple3<A, B, C>.component1(): A = first
operator fun <A, B, C> Tuple3<A, B, C>.component2(): B = second
operator fun <A, B, C> Tuple3<A, B, C>.component3(): C = third

// --- ProfileRepository ---
fun ProfileRepository.profile(): Flow<UserProfile?> = listenerFlow<UserProfile?> { listenProfile(it) }
suspend fun ProfileRepository.updateProfile(nom: String, prenom: String, filiere: String, anneeEtude: Int, groupe: String) {
    updateProfileTask(nom, prenom, filiere, anneeEtude, groupe).await()
}
suspend fun ProfileRepository.uploadPhoto(jpeg: ByteArray) { uploadPhotoTask(jpeg).await() }
suspend fun ProfileRepository.loadPhoto(url: String): Bitmap? = loadPhotoTask(url).await()

// --- ScheduleRepository ---
fun ScheduleRepository.courses(): Flow<Loaded<ScheduleItem>> = listenerFlow { listenCourses(it) }
fun ScheduleRepository.exams(): Flow<Loaded<ExamItem>> = listenerFlow { listenExams(it) }
suspend fun ScheduleRepository.saveCourse(item: ScheduleItem) { saveCourseTask(item).await() }
suspend fun ScheduleRepository.deleteCourse(id: String) { deleteCourseTask(id).await() }
suspend fun ScheduleRepository.saveExam(item: ExamItem) { saveExamTask(item).await() }
suspend fun ScheduleRepository.deleteExam(id: String) { deleteExamTask(id).await() }


// --- AdminRepository ---
suspend fun AdminRepository.dashboard(): Dashboard = dashboardTask().await()
suspend fun AdminRepository.listUsers(search: String, after: String?, pageSize: Int = 20): UsersPage = listUsersTask(search, after, pageSize).await()
suspend fun AdminRepository.setRole(uid: String, role: Role) { setRoleTask(uid, role).await() }
suspend fun AdminRepository.delete(collection: String, id: String) { deleteTask(collection, id).await() }
suspend fun AdminRepository.save(kind: String, id: String?, data: Map<String, Any?>) { saveTask(kind, id, data).await() }
suspend fun AdminRepository.rideOverview(rideId: String): RideOverview = rideOverviewTask(rideId).await()
suspend fun AdminRepository.eventAttendance(eventId: String): Attendance = eventAttendanceTask(eventId).await()
suspend fun AdminRepository.auditPage(cursor: Timestamp?, size: Long = 25): AuditPage = auditPageTask(cursor, size).await()
fun AdminRepository.rows(section: AdminSection): Flow<List<AdminRow>> = listenerFlow { listenRows(section, it) }
fun AdminRepository.contentRows(kind: String): Flow<List<AdminRow>> = listenerFlow { listenContentRows(kind, it) }

// --- AuthRepository ---
fun AuthRepository.authState(): Flow<String?> = listenerFlow<String?> { listenAuthState(it) }
suspend fun AuthRepository.login(email: String, password: String) { loginTask(email, password).await() }
suspend fun AuthRepository.register(nom: String, prenom: String, email: String, password: String, filiere: String) {
    registerTask(nom, prenom, email, password, filiere).await()
}
suspend fun AuthRepository.sendPasswordReset(email: String) { sendPasswordResetTask(email).await() }
suspend fun AuthRepository.sendEmailVerification() { sendEmailVerificationTask().await() }
suspend fun AuthRepository.reloadUser(): Boolean = reloadUserTask().await()
suspend fun AuthRepository.roleFromClaims(forceRefresh: Boolean): Role = roleFromClaimsTask(forceRefresh).await()
suspend fun AuthRepository.onSessionStarted() { onSessionStartedTask().await() }
suspend fun AuthRepository.ensureProfile() { ensureProfileTask().await() }
suspend fun AuthRepository.logout() { logoutTask().await() }

// --- AnnouncementRepository ---
suspend fun AnnouncementRepository.firstPage(pageSize: Int): AnnouncementPage = firstPageTask(pageSize).await()
suspend fun AnnouncementRepository.nextPage(cursor: com.google.firebase.firestore.DocumentSnapshot, pageSize: Int): AnnouncementPage =
    nextPageTask(cursor, pageSize).await()
suspend fun AnnouncementRepository.urgent(): List<Announcement> = urgentTask().await()
suspend fun AnnouncementRepository.get(id: String): Announcement? = getTask(id).await()
fun AnnouncementRepository.states(): Flow<Map<String, AnnouncementState>> = listenerFlow { listenStates(it) }
suspend fun AnnouncementRepository.setRead(id: String, read: Boolean) { setReadTask(id, read).await() }
suspend fun AnnouncementRepository.setFavorite(id: String, favorite: Boolean) { setFavoriteTask(id, favorite).await() }
suspend fun AnnouncementRepository.markAllRead(ids: List<String>) { markAllReadTask(ids).await() }
suspend fun AnnouncementRepository.publish(form: AnnouncementForm, expiresAtMillis: Long?) { publishTask(form, expiresAtMillis).await() }
suspend fun AnnouncementRepository.update(existing: Announcement, form: AnnouncementForm, expiresAtMillis: Long?) {
    updateTask(existing, form, expiresAtMillis).await()
}
suspend fun AnnouncementRepository.delete(id: String) { deleteTask(id).await() }


// --- EventsRepository ---
fun EventsRepository.events(): Flow<List<Event>> = listenerFlow { listenEvents(it) }
fun EventsRepository.myRegistrations(): Flow<List<EventRegistration>> = listenerFlow { listenMyRegistrations(it) }
fun EventsRepository.participants(eventId: String): Flow<List<EventParticipant>> = listenerFlow { listenParticipants(eventId, it) }
suspend fun EventsRepository.register(eventId: String) { registerTask(eventId).await() }
suspend fun EventsRepository.cancelRegistration(eventId: String) { cancelRegistrationTask(eventId).await() }
suspend fun EventsRepository.issueQr(eventId: String): QrTicket = issueQrTask(eventId).await()
suspend fun EventsRepository.checkIn(eventId: String, token: String): CheckInResult = checkInTask(eventId, token).await()
suspend fun EventsRepository.createEvent(draft: EventDraft) { createEventTask(draft).await() }

// --- ChatRepository ---
fun ChatRepository.conversations(): Flow<Loaded<Conversation>> = listenerFlow { listenConversations(it) }
fun ChatRepository.conversation(id: String): Flow<Conversation?> = listenerFlow<Conversation?> { listenConversation(id, it) }
fun ChatRepository.latestMessages(id: String, limit: Int = ChatLimits.PAGE_SIZE): Flow<Loaded<PrivateMessage>> =
    listenerFlow { listenLatestMessages(id, limit, it) }
suspend fun ChatRepository.olderMessages(id: String, before: PrivateMessage, limit: Int = ChatLimits.PAGE_SIZE): MessagePage =
    olderMessagesTask(id, before, limit).await()
suspend fun ChatRepository.markRead(conversationId: String) { markReadTask(conversationId).await() }
suspend fun ChatRepository.openConversation(otherUid: String): String = openConversationTask(otherUid).await()
suspend fun ChatRepository.searchDirectory(prefix: String, limit: Int = 20): List<DirectoryEntry> = searchDirectoryTask(prefix, limit).await()

// --- AiRepository ---
suspend fun AiRepository.ask(question: String, lang: AssistantLang, chatId: String?, topic: String? = null): AssistantReply =
    askTask(question, lang, chatId, topic).await()
fun AiRepository.chats(): Flow<List<ChatSummary>> = listenerFlow { listenChats(it) }
suspend fun AiRepository.loadChat(chatId: String): List<AssistantMessage> = loadChatTask(chatId).await()
