package com.example.spotmate

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Firestore에 반응 저장
// spots/{spotId}/reactions/{uid}_{type}
class FirestoreReactionRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : ReactionRepository {

    private fun reactions(spotId: String) =
        db.collection(SPOTS_COLLECTION).document(spotId).collection(REACTIONS_COLLECTION)

    override suspend fun toggle(
        spotId: String,
        fromUid: String?,
        toUid: String,
        type: ReactionType,
        expiresAtMillis: Long,
        now: Long,
    ): ToggleResult {
        checkReaction(fromUid, toUid, expiresAtMillis, now)?.let { return it }
        val uid = fromUid ?: return ToggleResult.NOT_LOGGED_IN

        val reaction = Reaction(spotId, uid, toUid, type, createdAt = now)
        val ref = reactions(spotId).document(reaction.docId)

        // 읽고 쓰기를 한 번에 (동시에 눌러도 꼬이지 않게)
        return db.runTransaction { tx ->
            if (tx.get(ref).exists()) {
                tx.delete(ref)
                ToggleResult.REMOVED
            } else {
                tx.set(ref, reactionToMap(reaction))
                ToggleResult.ADDED
            }
        }.await()
    }

    override suspend fun myReactions(spotId: String, fromUid: String?): Set<ReactionType> {
        if (fromUid == null) return emptySet()
        val snapshot = reactions(spotId)
            .whereEqualTo(ReactionFields.FROM_UID, fromUid)
            .get()
            .await()
        return snapshot.documents
            .mapNotNull { reactionTypeFromValue(it.getString(ReactionFields.TYPE)) }
            .toSet()
    }

    // 모든 스팟의 reactions 중에서 내가 받은 것
    override suspend fun receivedReactions(toUid: String): List<Reaction> {
        val snapshot = db.collectionGroup(REACTIONS_COLLECTION)
            .whereEqualTo(ReactionFields.TO_UID, toUid)
            .get()
            .await()
        return snapshot.documents
            .mapNotNull { reactionFromMap(it.data) }
            .sortedByDescending { it.createdAt }
    }
}

// Firebase Task 결과를 기다리기
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}