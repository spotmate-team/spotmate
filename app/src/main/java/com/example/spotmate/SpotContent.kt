package com.example.spotmate

// Firestore에 저장된 기분/한마디/태그 값을 화면용으로 정리

const val COMMENT_MAX_LENGTH = 150
const val TAG_MAX_COUNT = 5
const val TAG_MAX_LENGTH = 15

// "GOOD" → Mood.GOOD (대소문자 상관없음, 라벨로 와도 처리)
// 값이 없거나 이상하면 SOSO
fun moodFromValue(value: String?): Mood {
    val v = value?.trim().orEmpty()
    if (v.isEmpty()) return Mood.SOSO
    return Mood.entries.firstOrNull { it.name.equals(v, ignoreCase = true) }
        ?: Mood.entries.firstOrNull { it.label == v }
        ?: Mood.SOSO
}

// 저장할 때 쓰는 값
fun moodToValue(mood: Mood): String = mood.name

// 앞뒤 공백 제거, 150자 넘으면 자르고 … 붙이기
fun normalizeComment(raw: String?): String {
    val text = raw?.trim().orEmpty()
    if (text.length <= COMMENT_MAX_LENGTH) return text
    return text.take(COMMENT_MAX_LENGTH) + "…"
}

// "#카페", " 카페 ", "카페" 다 같은 태그로 보고 정리
// 빈 태그 제거, 중복 제거, 최대 5개, 태그 하나당 15자
fun normalizeTags(raw: List<String>?): List<String> =
    raw.orEmpty()
        .map { it.trim().trimStart('#').trim() }
        .filter { it.isNotEmpty() }
        .map { it.take(TAG_MAX_LENGTH) }
        .distinct()
        .take(TAG_MAX_COUNT)