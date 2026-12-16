package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.ui.theme.DevThemeSpec
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(context: Context) {

    private val auth: FirebaseAuth = Firebase.auth
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun currentUid(): String? = auth.currentUser?.uid

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    private fun userDoc(uid: String) = firestore.collection("users").document(uid)
    private fun chatsCol(uid: String) = userDoc(uid).collection("chats")
    private fun messagesCol(uid: String, chatId: String) =
        chatsCol(uid).document(chatId).collection("messages")
    private fun themesCol(uid: String) = userDoc(uid).collection("customThemes")

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = userDoc(user.uid)
            val snapshot = docRef.get().await()
            val displayName = user.displayName.orEmpty().trim().take(120)
            val email = user.email.orEmpty().trim().take(254)
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to displayName,
                        "email" to email,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to user.uid,
                        "displayName" to displayName,
                        "email" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCloudChats(uid: String): Flow<List<CloudChatSession>> {
        val path = "users/$uid/chats"
        return chatsCol(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(CloudChatSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { cause ->
                val unwrapped = (cause as? CancellationException)?.cause ?: cause
                if (cause is CancellationException && unwrapped === cause) throw cause
                if (unwrapped is Exception) handleFirestoreError(unwrapped, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun fetchAllCloudChats(uid: String): Result<List<CloudChatSession>> {
        val path = "users/$uid/chats"
        return try {
            val snap = chatsCol(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .get()
                .await()
            val items = snap.documents.mapNotNull {
                it.toObject(CloudChatSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudMessages(uid: String, chatId: String): Result<List<CloudChatMessage>> {
        val path = "users/$uid/chats/$chatId/messages"
        return try {
            val snap = messagesCol(uid, chatId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()
            val items = snap.documents.mapNotNull {
                it.toObject(CloudChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createCloudChat(
        chatId: String,
        title: String,
        thinkingDepth: String
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chats/$chatId"
        return try {
            val data = mapOf(
                "title" to title.trim().ifBlank { "New Chat" }.take(120),
                "thinkingDepth" to thinkingDepth,
                "messageCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            chatsCol(uid).document(chatId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCloudChat(
        chatId: String,
        title: String? = null,
        thinkingDepth: String? = null,
        messageCount: Int? = null,
        lastMessagePreview: String? = null
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chats/$chatId"
        return try {
            val updates = buildMap<String, Any> {
                title?.let { put("title", it.trim().ifBlank { "New Chat" }.take(120)) }
                thinkingDepth?.let { put("thinkingDepth", it) }
                messageCount?.let { put("messageCount", it.coerceIn(0, 5000)) }
                lastMessagePreview?.let { put("lastMessagePreview", it.trim().take(300)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            chatsCol(uid).document(chatId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCloudMessage(
        chatId: String,
        messageId: String,
        role: String,
        content: String,
        attachmentName: String?,
        attachmentMimeType: String?,
        groundingSourcesJson: String?,
        usedFallbackModel: Boolean,
        updatedMessageCount: Int,
        updateParentChat: Boolean = true
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chats/$chatId/messages/$messageId"
        return try {
            val safeContent = content.trim().ifBlank { "(attachment)" }.take(60_000)
            val data = buildMap<String, Any> {
                put("role", role)
                put("content", safeContent)
                attachmentName?.take(255)?.ifBlank { null }?.let { put("attachmentName", it) }
                attachmentMimeType?.take(128)?.ifBlank { null }?.let { put("attachmentMimeType", it) }
                groundingSourcesJson?.take(16_000)?.ifBlank { null }?.let { put("groundingSourcesJson", it) }
                put("usedFallbackModel", usedFallbackModel)
                put("createdAt", FieldValue.serverTimestamp())
            }

            messagesCol(uid, chatId).document(messageId).set(data).await()
            if (updateParentChat) {
                updateCloudChat(
                    chatId = chatId,
                    messageCount = updatedMessageCount,
                    lastMessagePreview = safeContent.replace(Regex("\\s+"), " ").take(280)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudChat(chatId: String): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chats/$chatId"
        return try {
            val msgs = messagesCol(uid, chatId).get().await()
            val refs = msgs.documents.map { it.reference }
            val chunks = if (refs.isEmpty()) listOf(emptyList()) else refs.chunked(450)
            chunks.forEachIndexed { idx, chunk ->
                val batch = firestore.batch()
                chunk.forEach { batch.delete(it) }
                if (idx == chunks.lastIndex) {
                    batch.delete(chatsCol(uid).document(chatId))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudCustomThemes(uid: String): Result<List<DevThemeSpec>> {
        val path = "users/$uid/customThemes"
        return try {
            val snap = themesCol(uid).orderBy("updatedAt", Query.Direction.DESCENDING).get().await()
            val specs = snap.documents.mapNotNull { doc ->
                doc.toObject(CloudCustomTheme::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toThemeSpec()
            }
            Result.success(specs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveCloudCustomTheme(spec: DevThemeSpec): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/customThemes/${spec.id}"
        return try {
            val ref = themesCol(uid).document(spec.id)
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(CloudCustomTheme.toUpdateMap(spec)).await()
            } else {
                ref.set(CloudCustomTheme.toCreateMap(spec)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudCustomTheme(themeId: String): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/customThemes/$themeId"
        return try {
            themesCol(uid).document(themeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
