package com.example.spotmate

import java.util.Date

// Firestore 스팟 문서 <-> SpotDetail 변환
// TODO 필드 이름은 스팟 등록 담당이랑 맞추기
object SpotFields {
    const val AUTHOR_UID = "authorUid"
    const val AUTHOR_NAME = "authorName"
    const val PLACE_NAME = "placeName"
    const val LATITUDE = "latitude"
    const val LONGITUDE = "longitude"
    const val CREATED_AT = "createdAt"
    const val MEDIA_TYPE = "mediaType" // "photo" / "video"
    const val MEDIA_URL = "mediaUrl"   // Storage 다운로드 주소
    const val COMMENT = "comment"
    const val MOOD = "mood"            // "GOOD" 등
    const val TAGS = "tags"
}

// 문서 → SpotDetail
// 꼭 필요한 값(작성자, 위치, 생성 시간)이 없으면 null
fun spotFromMap(spotId: String, data: Map<String, Any?>?): SpotDetail? {
    if (data == null) return null

    val authorUid = (data[SpotFields.AUTHOR_UID] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val latitude = (data[SpotFields.LATITUDE] as? Number)?.toDouble() ?: return null
    val longitude = (data[SpotFields.LONGITUDE] as? Number)?.toDouble() ?: return null
    val createdAt = toMillis(data[SpotFields.CREATED_AT]) ?: return null

    return SpotDetail(
        spotId = spotId,
        authorUid = authorUid,
        authorName = (data[SpotFields.AUTHOR_NAME] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: "알 수 없음",
        placeName = (data[SpotFields.PLACE_NAME] as? String)?.trim().orEmpty(),
        latitude = latitude,
        longitude = longitude,
        createdAtMillis = createdAt,
        mediaType = mediaTypeFromValue(data[SpotFields.MEDIA_TYPE] as? String),
        mediaUrl = (data[SpotFields.MEDIA_URL] as? String)?.trim().orEmpty(),
        comment = normalizeComment(data[SpotFields.COMMENT] as? String),
        mood = moodFromValue(data[SpotFields.MOOD] as? String),
        tags = normalizeTags((data[SpotFields.TAGS] as? List<*>)?.filterIsInstance<String>()),
    )
}

// SpotDetail → 문서 (스팟 등록할 때 같은 형식으로 쓰도록)
fun spotToMap(spot: SpotDetail): Map<String, Any> = mapOf(
    SpotFields.AUTHOR_UID to spot.authorUid,
    SpotFields.AUTHOR_NAME to spot.authorName,
    SpotFields.PLACE_NAME to spot.placeName,
    SpotFields.LATITUDE to spot.latitude,
    SpotFields.LONGITUDE to spot.longitude,
    SpotFields.CREATED_AT to spot.createdAtMillis,
    SpotFields.MEDIA_TYPE to mediaTypeToValue(spot.mediaType),
    SpotFields.MEDIA_URL to spot.mediaUrl,
    SpotFields.COMMENT to spot.comment,
    SpotFields.MOOD to moodToValue(spot.mood),
    SpotFields.TAGS to spot.tags,
)

fun mediaTypeFromValue(value: String?): MediaType =
    if (value?.trim().equals("video", ignoreCase = true)) MediaType.VIDEO else MediaType.PHOTO

fun mediaTypeToValue(type: MediaType): String = type.name.lowercase()

// 숫자(밀리초)나 Date로 와도 밀리초로
private fun toMillis(value: Any?): Long? = when (value) {
    is Number -> value.toLong()
    is Date -> value.time
    else -> null
}