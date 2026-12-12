package com.example.spotmate.spotmap

import com.example.spotmate.*
import android.net.Uri
import androidx.lifecycle.lifecycleScope
import com.example.spotmate.social.FriendRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.cancellation.CancellationException

// Java 지도 화면과 Kotlin 공통 저장소 사이의 연결 계층
class MapSpotGateway(private val activity: SpotMapActivity) {
    fun interface Result<T> { fun done(value: T?, error: String?) }
    private val db = FirebaseFirestore.getInstance()
    private val reactions = FirestoreReactionRepository(db)
    private fun <T> run(callback: Result<T>, work: suspend () -> T) {
        activity.lifecycleScope.launch {
            try { callback.done(work(), null) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { callback.done(null, e.localizedMessage ?: "서버 요청 실패") }
        }
    }
    fun load(callback: Result<List<SpotDetail>>) = run(callback) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: error("로그인이 필요합니다")
        val friends = FriendRepository.list(db, uid).waitResult()
        val authors = (listOf(uid) + friends.map { it.uid }).distinct()
        authors.chunked(10).flatMap { ids ->
            db.collection(SPOTS_COLLECTION).whereIn(SpotFields.AUTHOR_UID, ids).get().waitResult().documents
        }
            .mapNotNull { doc -> spotFromMap(doc.id, doc.data?.mapValues { (_, value) ->
                if (value is Timestamp) value.toDate() else value
            }) }
            .filter { it.expiresAtMillis > System.currentTimeMillis() }
            .sortedByDescending { it.createdAtMillis }
    }
    fun save(uri: Uri, place: String, lat: Double, lng: Double, type: String,
             comment: String, mood: String, tags: List<String>, callback: Result<String>) = run(callback) {
        val user = FirebaseAuth.getInstance().currentUser ?: error("로그인이 필요합니다")
        val doc = db.collection(SPOTS_COLLECTION).document()
        val path = "spots/${user.uid}/${doc.id}/media"
        val ref = FirebaseStorage.getInstance().reference.child(path)
        val mime = activity.contentResolver.getType(uri) ?: error("파일 형식을 확인할 수 없습니다")
        val mediaType = mediaTypeFromValue(type)
        require(if (mediaType == MediaType.VIDEO) mime.startsWith("video/") else mime.startsWith("image/"))
        try {
            ref.putFile(uri, StorageMetadata.Builder().setContentType(mime).build()).waitResult()
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw IllegalStateException("Storage 업로드 실패: ${e.localizedMessage}", e) }
        // 팀 상세 화면은 Storage 경로가 아닌 다운로드 URL을 사용한다.
        val mediaUrl = try { ref.downloadUrl.waitResult().toString() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw IllegalStateException("미디어 URL 조회 실패: ${e.localizedMessage}", e) }
        val nickname = db.collection("users").document(user.uid).get().waitResult().getString("nickname")
        val spot = SpotDetail(spotId = doc.id, authorUid = user.uid,
            authorName = nickname ?: user.displayName ?: "사용자", placeName = place,
            latitude = lat, longitude = lng, createdAtMillis = System.currentTimeMillis(),
            mediaType = mediaType, mediaUrl = mediaUrl, comment = normalizeComment(comment),
            mood = Mood.entries.firstOrNull { mood.endsWith(it.label) } ?: Mood.SOSO,
            tags = normalizeTags(tags))
        // 기존 mapper의 필드 이름 및 타입을 그대로 사용
        try { doc.set(spotToMap(spot)).waitResult() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw IllegalStateException("Firestore 저장 실패: ${e.localizedMessage}", e) }
        doc.id
    }
    fun go(spot: SpotDetail, callback: Result<ToggleResult>) = run(callback) {
        reactions.toggle(spot.spotId, FirebaseAuth.getInstance().currentUser?.uid,
            spot.authorUid, ReactionType.GO, spot.expiresAtMillis)
    }
    fun hasGo(spot: SpotDetail, callback: Result<Boolean>) = run(callback) {
        ReactionType.GO in reactions.myReactions(spot.spotId, FirebaseAuth.getInstance().currentUser?.uid)
    }
}
private suspend fun <T> Task<T>.waitResult(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { if (c.isActive) c.resume(it) }
    addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
