package com.example.spotmate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotContentTest {

    // ---- 기분 ----

    // 저장된 이름으로 변환
    @Test
    fun mood_fromName() {
        assertEquals(Mood.GOOD, moodFromValue("GOOD"))
        assertEquals(Mood.TIRED, moodFromValue("TIRED"))
    }

    // 소문자, 공백 있어도 변환
    @Test
    fun mood_ignoresCaseAndSpaces() {
        assertEquals(Mood.GREAT, moodFromValue("  great "))
    }

    // 한글 라벨로 와도 변환
    @Test
    fun mood_fromLabel() {
        assertEquals(Mood.GOOD, moodFromValue("기분 좋음"))
    }

    // 없거나 이상한 값이면 기본값
    @Test
    fun mood_unknownValue_isDefault() {
        assertEquals(Mood.SOSO, moodFromValue(null))
        assertEquals(Mood.SOSO, moodFromValue(""))
        assertEquals(Mood.SOSO, moodFromValue("HAPPY??"))
    }

    // 저장 → 불러오기 하면 그대로
    @Test
    fun mood_saveAndLoad_isSame() {
        Mood.entries.forEach { assertEquals(it, moodFromValue(moodToValue(it))) }
    }

    // ---- 한마디 ----

    // 앞뒤 공백 제거
    @Test
    fun comment_isTrimmed() {
        assertEquals("카공 중", normalizeComment("  카공 중  "))
    }

    // 없으면 빈 문자열
    @Test
    fun comment_null_isEmpty() {
        assertEquals("", normalizeComment(null))
    }

    // 150자 넘으면 자르고 … 붙이기
    @Test
    fun comment_tooLong_isCut() {
        val result = normalizeComment("가".repeat(200))

        assertEquals(COMMENT_MAX_LENGTH + 1, result.length)
        assertTrue(result.endsWith("…"))
    }

    // 딱 150자는 그대로
    @Test
    fun comment_maxLength_isKept() {
        val text = "나".repeat(COMMENT_MAX_LENGTH)
        assertEquals(text, normalizeComment(text))
    }

    // ---- 태그 ----

    // # 빼고 공백 제거
    @Test
    fun tags_removeHashAndSpaces() {
        assertEquals(listOf("카페", "혼밥"), normalizeTags(listOf("#카페", "  혼밥 ")))
    }

    // 빈 태그, 중복 제거
    @Test
    fun tags_removeEmptyAndDuplicates() {
        assertEquals(listOf("카페"), normalizeTags(listOf("카페", "#카페", "", "  ", "#")))
    }

    // 최대 5개
    @Test
    fun tags_maxCount() {
        val result = normalizeTags(listOf("a", "b", "c", "d", "e", "f", "g"))
        assertEquals(TAG_MAX_COUNT, result.size)
    }

    // 너무 긴 태그는 자르기
    @Test
    fun tags_tooLong_isCut() {
        val result = normalizeTags(listOf("가".repeat(30)))
        assertEquals(TAG_MAX_LENGTH, result.first().length)
    }

    // 없으면 빈 목록
    @Test
    fun tags_null_isEmpty() {
        assertTrue(normalizeTags(null).isEmpty())
    }
}