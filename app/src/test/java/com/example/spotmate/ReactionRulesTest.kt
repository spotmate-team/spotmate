package com.example.spotmate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReactionRulesTest {

    private val now = 1_000_000L
    private val expiresAt = now + SPOT_LIFETIME_MILLIS

    // ---- 반응 가능 여부 ----

    // 정상이면 null (반응 가능)
    @Test
    fun check_ok_isNull() {
        assertNull(checkReaction("uid_me", "uid_seeun", expiresAt, now))
    }

    // 로그인 안 함
    @Test
    fun check_notLoggedIn() {
        assertEquals(ToggleResult.NOT_LOGGED_IN, checkReaction(null, "uid_seeun", expiresAt, now))
        assertEquals(ToggleResult.NOT_LOGGED_IN, checkReaction(" ", "uid_seeun", expiresAt, now))
    }

    // 내 스팟
    @Test
    fun check_mySpot() {
        assertEquals(ToggleResult.MY_SPOT, checkReaction("uid_seeun", "uid_seeun", expiresAt, now))
    }

    // 만료된 스팟
    @Test
    fun check_expired() {
        assertEquals(ToggleResult.EXPIRED, checkReaction("uid_me", "uid_seeun", expiresAt, expiresAt))
    }

    // ---- 반응 종류 ----

    @Test
    fun type_fromValue() {
        assertEquals(ReactionType.GO, reactionTypeFromValue("go"))
        assertEquals(ReactionType.POKE, reactionTypeFromValue("poke"))
        assertEquals(ReactionType.CURIOUS, reactionTypeFromValue("curious"))
        assertNull(reactionTypeFromValue("heart"))
        assertNull(reactionTypeFromValue(null))
    }

    // ---- 문서 변환 ----

    // 저장 → 불러오기 하면 그대로
    @Test
    fun map_saveAndLoad_isSame() {
        val reaction = Reaction("spot_1", "uid_me", "uid_seeun", ReactionType.POKE, createdAt = now)
        assertEquals(reaction, reactionFromMap(reactionToMap(reaction)))
    }

    // 문서 ID 형식
    @Test
    fun docId_format() {
        val reaction = Reaction("spot_1", "uid_me", "uid_seeun", ReactionType.CURIOUS)
        assertEquals("uid_me_curious", reaction.docId)
    }

    // 값이 빠지거나 이상하면 null
    @Test
    fun map_invalid_isNull() {
        assertNull(reactionFromMap(null))
        assertNull(reactionFromMap(mapOf(ReactionFields.SPOT_ID to "spot_1")))
        assertNull(
            reactionFromMap(
                mapOf(
                    ReactionFields.SPOT_ID to "spot_1",
                    ReactionFields.FROM_UID to "uid_me",
                    ReactionFields.TO_UID to "uid_seeun",
                    ReactionFields.TYPE to "heart",
                )
            )
        )
    }
}