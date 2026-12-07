package com.example.spotmate

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Firestore spots/{spotId} 문서 불러오기
class FirestoreSpotRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : SpotRepository {

    override suspend fun getSpot(spotId: String): SpotDetail? {
        val doc = db.collection(SPOTS_COLLECTION).document(spotId).get().await()
        if (!doc.exists()) return null
        return spotFromMap(doc.id, convertTimestamps(doc.data))
    }
}

// Firestore Timestamp → Date (spotFromMap이 Date를 처리함)
private fun convertTimestamps(data: Map<String, Any?>?): Map<String, Any?>? =
    data?.mapValues { (_, value) -> if (value is Timestamp) value.toDate() else value }

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}