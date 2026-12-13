package com.example.spotmate

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Query;
import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

const val SPOTS_COLLECTION = "spots"
const val REACTIONS_COLLECTION = "reactions"

// spots/{spotId}/reactions/{uid}_{type} 문서 필드
object ReactionFields {
    const val SPOT_ID = "spotId"
    const val FROM_UID = "fromUid"
    const val TO_UID = "toUid"
    const val TYPE = "type"
    const val CREATED_AT = "createdAt"
}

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

// 반응 가능한지 확인 (안 되면 이유, 되면 null)
// Fake / Firestore 둘 다 같은 규칙 쓰도록 분리
fun checkReaction(fromUid: String?, toUid: String, expiresAtMillis: Long, now: Long): ToggleResult? = when {
    fromUid.isNullOrBlank() -> ToggleResult.NOT_LOGGED_IN
    fromUid == toUid -> ToggleResult.MY_SPOT
    now >= expiresAtMillis -> ToggleResult.EXPIRED
    else -> null
}

// "go" → ReactionType.GO
fun reactionTypeFromValue(value: String?): ReactionType? =
    ReactionType.entries.firstOrNull { it.firestoreValue == value }

fun reactionToMap(reaction: Reaction): Map<String, Any> = mapOf(
    ReactionFields.SPOT_ID to reaction.spotId,
    ReactionFields.FROM_UID to reaction.fromUid,
    ReactionFields.TO_UID to reaction.toUid,
    ReactionFields.TYPE to reaction.type.firestoreValue,
    ReactionFields.CREATED_AT to reaction.createdAt,
)

// 값이 빠졌거나 이상하면 null
fun reactionFromMap(data: Map<String, Any?>?): Reaction? {
    if (data == null) return null
    return Reaction(
        spotId = data[ReactionFields.SPOT_ID] as? String ?: return null,
        fromUid = data[ReactionFields.FROM_UID] as? String ?: return null,
        toUid = data[ReactionFields.TO_UID] as? String ?: return null,
        type = reactionTypeFromValue(data[ReactionFields.TYPE] as? String) ?: return null,
        createdAt = (data[ReactionFields.CREATED_AT] as? Number)?.toLong() ?: 0L,
    )
}

// 테스트/미리보기용 메모리 저장소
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

        checkReaction(fromUid, toUid, expiresAtMillis, now)?.let { return@withLock it }
        val uid = fromUid ?: return@withLock ToggleResult.NOT_LOGGED_IN

        val reaction = Reaction(spotId, uid, toUid, type, createdAt = now)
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