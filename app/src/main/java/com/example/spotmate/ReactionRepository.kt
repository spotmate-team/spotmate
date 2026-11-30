package com.example.spotmate

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// spots/{spotId}/reactions/{docId}
data class Reaction(
    val spotId: String,
    val fromUid: String, // 누른 사람
    val toUid: String,   // 받은 사람 (스팟 작성자)
    val type: ReactionType,
    val createdAt: Long = System.currentTimeMillis(),
) {
    // uid_type 으로 해서 중복 안 생기게
    val docId: String get() = "${fromUid}_${type.firestoreValue}"
}

enum class ToggleResult {
    ADDED,         // 저장됨
    REMOVED,       // 취소됨
    EXPIRED,       // 만료된 스팟
    MY_SPOT,       // 내 스팟
    NOT_LOGGED_IN, // 로그인 안 됨
}

// Firestore는 저장/조회에 시간이 걸려서 suspend 로
interface ReactionRepository {
    // 있으면 삭제, 없으면 추가
    suspend fun toggle(
        spotId: String,
        fromUid: String?,
        toUid: String,
        type: ReactionType,
        expiresAtMillis: Long,
        now: Long = System.currentTimeMillis(),
    ): ToggleResult

    suspend fun myReactions(spotId: String, fromUid: String?): Set<ReactionType>

    // 내가 받은 반응 (최신순)
    suspend fun receivedReactions(toUid: String): List<Reaction>
}

// TODO Firestore 연결 전까지 임시로 메모리에 저장
// delayMillis: 네트워크처럼 느리게 테스트할 때 사용
class FakeReactionRepository(
    private val delayMillis: Long = 0,
) : ReactionRepository {

    private val store = mutableMapOf<String, Reaction>()
    private val mutex = Mutex() // 동시에 눌러도 하나씩 처리

    override suspend fun toggle(
        spotId: String,
        fromUid: String?,
        toUid: String,
        type: ReactionType,
        expiresAtMillis: Long,
        now: Long,
    ): ToggleResult = mutex.withLock {
        delay(delayMillis)

        if (fromUid.isNullOrBlank()) return@withLock ToggleResult.NOT_LOGGED_IN
        if (fromUid == toUid) return@withLock ToggleResult.MY_SPOT
        if (now >= expiresAtMillis) return@withLock ToggleResult.EXPIRED

        val reaction = Reaction(spotId, fromUid, toUid, type, createdAt = now)
        val key = "$spotId/${reaction.docId}"

        if (store.containsKey(key)) {
            store.remove(key)
            ToggleResult.REMOVED
        } else {
            store[key] = reaction
            ToggleResult.ADDED
        }
    }

    override suspend fun myReactions(spotId: String, fromUid: String?): Set<ReactionType> = mutex.withLock {
        if (fromUid == null) return@withLock emptySet()
        store.values
            .filter { it.spotId == spotId && it.fromUid == fromUid }
            .map { it.type }
            .toSet()
    }

    override suspend fun receivedReactions(toUid: String): List<Reaction> = mutex.withLock {
        store.values
            .filter { it.toUid == toUid }
            .sortedByDescending { it.createdAt }
    }
}