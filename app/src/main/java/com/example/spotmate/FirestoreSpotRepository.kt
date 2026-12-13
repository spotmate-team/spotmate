package com.example.spotmate

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// 팀 users 컬렉션 (users/{uid}.nickname)
private const val USERS_COLLECTION = "users"
private const val USER_NICKNAME = "nickname"

// Firestore spots/{spotId} 문서 불러오기
class FirestoreSpotRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : SpotRepository {

    override suspend fun getSpot(spotId: String): SpotDetail? {
        val doc = db.collection(SPOTS_COLLECTION).document(spotId).get().await()
        if (!doc.exists()) return null
        val spot = spotFromMap(doc.id, convertTimestamps(doc.data)) ?: return null

        // 작성자 닉네임은 users 문서에서 최신 값으로
        val nickname = loadNickname(spot.authorUid)
        return if (nickname != null) spot.copy(authorName = nickname) else spot
    }

    // 못 불러와도 스팟은 보여주도록 실패하면 null
    private suspend fun loadNickname(uid: String): String? = try {
        db.collection(USERS_COLLECTION).document(uid).get().await()
            .getString(USER_NICKNAME)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}

// Firestore Timestamp → Date (spotFromMap이 Date를 처리함)
private fun convertTimestamps(data: Map<String, Any?>?): Map<String, Any?>? =
    data?.mapValues { (_, value) -> if (value is Timestamp) value.toDate() else value }

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}