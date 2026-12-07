package com.example.spotmate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class SpotMapperTest {

    private val createdAt = 1_700_000_000_000L

    private fun fullDoc(): MutableMap<String, Any?> = mutableMapOf(
        SpotFields.AUTHOR_UID to "uid_seeun",
        SpotFields.AUTHOR_NAME to "seeun",
        SpotFields.PLACE_NAME to "숭실대학교",
        SpotFields.LATITUDE to 37.4991,
        SpotFields.LONGITUDE to 126.9583,
        SpotFields.CREATED_AT to createdAt,
        SpotFields.MEDIA_TYPE to "video",
        SpotFields.COMMENT to "카공 중",
        SpotFields.MOOD to "GOOD",
        SpotFields.TAGS to listOf("#카공하기좋은", "카페"),
    )

    // 값이 다 있으면 그대로 변환
    @Test
    fun fullDocument_isConverted() {
        val spot = spotFromMap("spot_1", fullDoc())!!

        assertEquals("spot_1", spot.spotId)
        assertEquals("uid_seeun", spot.authorUid)
        assertEquals("seeun", spot.authorName)
        assertEquals("숭실대학교", spot.placeName)
        assertEquals(37.4991, spot.latitude, 0.0)
        assertEquals(126.9583, spot.longitude, 0.0)
        assertEquals(createdAt, spot.createdAtMillis)
        assertEquals(MediaType.VIDEO, spot.mediaType)
        assertEquals("카공 중", spot.comment)
        assertEquals(Mood.GOOD, spot.mood)
        assertEquals(listOf("카공하기좋은", "카페"), spot.tags)
    }

    // 문서가 없으면 null
    @Test
    fun nullDocument_isNull() {
        assertNull(spotFromMap("spot_1", null))
    }

    // 작성자가 없으면 null
    @Test
    fun missingAuthor_isNull() {
        val doc = fullDoc().apply { remove(SpotFields.AUTHOR_UID) }
        assertNull(spotFromMap("spot_1", doc))
    }

    // 위치가 없으면 null
    @Test
    fun missingLocation_isNull() {
        val doc = fullDoc().apply { remove(SpotFields.LATITUDE) }
        assertNull(spotFromMap("spot_1", doc))
    }

    // 생성 시간이 없거나 이상하면 null
    @Test
    fun invalidCreatedAt_isNull() {
        assertNull(spotFromMap("spot_1", fullDoc().apply { remove(SpotFields.CREATED_AT) }))
        assertNull(spotFromMap("spot_1", fullDoc().apply { put(SpotFields.CREATED_AT, "어제") }))
    }

    // 생성 시간이 Date로 와도 처리
    @Test
    fun createdAt_fromDate() {
        val doc = fullDoc().apply { put(SpotFields.CREATED_AT, Date(createdAt)) }
        assertEquals(createdAt, spotFromMap("spot_1", doc)!!.createdAtMillis)
    }

    // 위치가 정수로 와도 처리
    @Test
    fun location_fromInt() {
        val doc = fullDoc().apply { put(SpotFields.LATITUDE, 37) }
        assertEquals(37.0, spotFromMap("spot_1", doc)!!.latitude, 0.0)
    }

    // 없어도 되는 값은 기본값으로
    @Test
    fun optionalFields_haveDefaults() {
        val doc = mutableMapOf<String, Any?>(
            SpotFields.AUTHOR_UID to "uid_seeun",
            SpotFields.LATITUDE to 37.5,
            SpotFields.LONGITUDE to 127.0,
            SpotFields.CREATED_AT to createdAt,
        )
        val spot = spotFromMap("spot_1", doc)

        assertNotNull(spot)
        assertEquals("알 수 없음", spot!!.authorName)
        assertEquals("", spot.placeName)
        assertEquals(MediaType.PHOTO, spot.mediaType)
        assertEquals("", spot.comment)
        assertEquals(Mood.SOSO, spot.mood)
        assertTrue(spot.tags.isEmpty())
    }

    // 태그에 글자가 아닌 값이 섞여 있으면 빼기
    @Test
    fun tags_nonStringValues_areIgnored() {
        val doc = fullDoc().apply { put(SpotFields.TAGS, listOf("카페", 123, null, "혼밥")) }
        assertEquals(listOf("카페", "혼밥"), spotFromMap("spot_1", doc)!!.tags)
    }

    // 사진/영상 값 변환
    @Test
    fun mediaType_values() {
        assertEquals(MediaType.VIDEO, mediaTypeFromValue("VIDEO"))
        assertEquals(MediaType.PHOTO, mediaTypeFromValue("photo"))
        assertEquals(MediaType.PHOTO, mediaTypeFromValue(null))
        assertEquals("video", mediaTypeToValue(MediaType.VIDEO))
    }

    // 저장 → 불러오기 하면 그대로
    @Test
    fun saveAndLoad_isSame() {
        val original = spotFromMap("spot_1", fullDoc())!!
        val loaded = spotFromMap("spot_1", spotToMap(original))

        assertEquals(original, loaded)
    }
}