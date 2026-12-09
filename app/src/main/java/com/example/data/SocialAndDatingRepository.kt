package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DatingMessage
import com.example.model.DatingProfile
import com.example.model.DatingRequest
import com.example.model.Order
import com.example.model.RelationshipGoal
import com.example.model.StyleComment
import com.example.model.StylePost
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SocialAndDatingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Connexion Google requise.")

    private fun <T> safeFlow(path: String, provider: (String) -> Flow<T>): Flow<T> = flow {
        val uid = requireUserId()
        emitAll(
            provider(uid).catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    // --- MON STYLE DIASPORA ---

    fun observeStylePosts(): Flow<List<StylePost>> =
        safeFlow("stylePosts") {
            db.collection("stylePosts")
                .whereEqualTo("moderationStatus", "VISIBLE")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StylePost::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAllStylePostsForAdmin(): Flow<List<StylePost>> =
        safeFlow("stylePosts") {
            db.collection("stylePosts").snapshots().map { snap ->
                snap.toObjects(StylePost::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeComments(postId: String): Flow<List<StyleComment>> =
        safeFlow("stylePosts/$postId/comments") {
            db.collection("stylePosts").document(postId).collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StyleComment::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
        }

    suspend fun publishStylePost(
        authorName: String,
        caption: String,
        categoryTag: String,
        mediaType: String,
        mediaUri: String,
        linkedOrder: Order?
    ): Result<Unit> {
        val postId = "post_${UUID.randomUUID().toString().take(12)}"
        val path = "stylePosts/$postId"
        return try {
            val uid = requireUserId()
            require(caption.trim().length in 2..400) { "Légende entre 2 et 400 caractères requise." }
            val hasVerifiedOrder = linkedOrder != null && linkedOrder.buyerId == uid
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Membre Diaspora" }.take(80),
                "caption" to caption.trim(),
                "categoryTag" to categoryTag.take(40),
                "verifiedPurchase" to hasVerifiedOrder,
                "mediaType" to mediaType,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "moderationStatus" to "VISIBLE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (linkedOrder != null && linkedOrder.buyerId == uid) {
                payload["productId"] = linkedOrder.productId
                payload["productTitle"] = linkedOrder.productTitle
                payload["orderId"] = linkedOrder.id
            }
            if (mediaUri.isNotBlank()) {
                payload["mediaUri"] = mediaUri.take(500)
            }
            db.collection("stylePosts").document(postId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun likeStylePost(post: StylePost): Result<Unit> {
        val path = "stylePosts/${post.id}"
        return try {
            requireUserId()
            db.collection("stylePosts").document(post.id).update(
                mapOf(
                    "likesCount" to post.likesCount + 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addStyleComment(post: StylePost, authorName: String, text: String): Result<Unit> {
        val commentId = "cmt_${UUID.randomUUID().toString().take(10)}"
        val path = "stylePosts/${post.id}/comments/$commentId"
        return try {
            val uid = requireUserId()
            require(text.trim().length in 1..300)
            val batch = db.batch()
            val postRef = db.collection("stylePosts").document(post.id)
            batch.set(
                postRef.collection("comments").document(commentId),
                mapOf(
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "Membre" }.take(80),
                    "text" to text.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to post.commentsCount + 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- DIASPORA RENCONTRES SÉRIEUSES (INDEPENDENT FROM MARKETPLACE) ---

    fun observeVerifiedDatingProfiles(): Flow<List<DatingProfile>> =
        safeFlow("datingProfiles") {
            db.collection("datingProfiles")
                .whereEqualTo("verificationStatus", "VERIFIED")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DatingProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAllDatingProfilesForAdmin(): Flow<List<DatingProfile>> =
        safeFlow("datingProfiles") {
            db.collection("datingProfiles").snapshots().map { snap ->
                snap.toObjects(DatingProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeMyDatingProfile(uid: String): Flow<DatingProfile?> =
        safeFlow("datingProfiles/$uid") {
            db.collection("datingProfiles").document(uid).snapshots().map {
                it.toObject(DatingProfile::class.java, ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeMyDatingRequests(uid: String): Flow<List<DatingRequest>> =
        safeFlow("datingRequests") {
            db.collection("datingRequests")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DatingRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
        }

    fun observeDatingMessages(requestId: String, uid: String): Flow<List<DatingMessage>> =
        safeFlow("datingRequests/$requestId/messages") {
            db.collection("datingRequests").document(requestId).collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DatingMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
        }

    suspend fun upsertDatingProfile(
        existing: DatingProfile?,
        displayName: String,
        age: Long,
        country: String,
        city: String,
        profession: String,
        languages: List<String>,
        interests: List<String>,
        goal: RelationshipGoal,
        bio: String,
        photoKey: String,
        adultConfirmed: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "datingProfiles/$uid"
        return try {
            val currentUid = requireUserId()
            require(adultConfirmed && age in 18L..99L) {
                "L'espace Rencontres Sérieuses est strictement réservé aux personnes majeures (18+)."
            }
            require(bio.trim().length in 10..500) { "Présentation personnelle de 10 à 500 caractères requise." }
            require(languages.isNotEmpty() && interests.isNotEmpty()) { "Indiquez au moins une langue et un centre d'intérêt." }

            if (existing == null) {
                val payload = mapOf(
                    "userId" to currentUid,
                    "displayName" to displayName.trim().take(60),
                    "age" to age,
                    "country" to country.trim().take(60),
                    "city" to city.trim().take(60),
                    "profession" to profession.trim().take(80),
                    "languages" to languages.take(8),
                    "interests" to interests.take(10),
                    "relationshipGoal" to goal.name,
                    "bio" to bio.trim(),
                    "photoKey" to photoKey.take(500),
                    "adultConfirmed" to true,
                    "verificationStatus" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("datingProfiles").document(currentUid).set(payload).await()
            } else {
                db.collection("datingProfiles").document(currentUid).update(
                    mapOf(
                        "displayName" to displayName.trim().take(60),
                        "age" to age,
                        "country" to country.trim().take(60),
                        "city" to city.trim().take(60),
                        "profession" to profession.trim().take(80),
                        "languages" to languages.take(8),
                        "interests" to interests.take(10),
                        "relationshipGoal" to goal.name,
                        "bio" to bio.trim(),
                        "photoKey" to photoKey.take(500),
                        "adultConfirmed" to true,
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

    suspend fun sendDatingRequest(
        senderName: String,
        targetProfile: DatingProfile,
        introMessage: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val pairId = listOf(uid, targetProfile.userId).sorted().joinToString("_")
        val reqId = "dreq_${pairId.take(64)}"
        val path = "datingRequests/$reqId"
        return try {
            val currentUid = requireUserId()
            check(currentUid != targetProfile.userId)
            require(introMessage.trim().length in 2..400)
            val payload = mapOf(
                "senderId" to currentUid,
                "senderName" to senderName.trim().take(60),
                "receiverId" to targetProfile.userId,
                "receiverName" to targetProfile.displayName,
                "participantIds" to listOf(currentUid, targetProfile.userId),
                "status" to "PENDING",
                "introMessage" to introMessage.trim(),
                "reportReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("datingRequests").document(reqId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDatingRequestStatus(
        requestId: String,
        newStatus: String,
        reportReason: String = ""
    ): Result<Unit> {
        val path = "datingRequests/$requestId"
        return try {
            requireUserId()
            require(newStatus in listOf("ACCEPTED", "DECLINED", "BLOCKED", "REPORTED"))
            db.collection("datingRequests").document(requestId).update(
                mapOf(
                    "status" to newStatus,
                    "reportReason" to reportReason.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendDatingMessage(
        request: DatingRequest,
        senderName: String,
        text: String
    ): Result<Unit> {
        val msgId = "msg_${UUID.randomUUID().toString().take(12)}"
        val path = "datingRequests/${request.id}/messages/$msgId"
        return try {
            val uid = requireUserId()
            check(uid in request.participantIds && request.status == "ACCEPTED") {
                "La messagerie sécurisée nécessite une demande de contact acceptée."
            }
            require(text.trim().length in 1..500)
            db.collection("datingRequests").document(request.id)
                .collection("messages").document(msgId)
                .set(
                    mapOf(
                        "senderId" to uid,
                        "senderName" to senderName.trim().take(60),
                        "participantIds" to request.participantIds,
                        "text" to text.trim(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
