package com.example.spotmate

import kotlinx.coroutines.delay

// spotId로 스팟 하나 불러오기
interface SpotRepository {
    // 없으면 null
    suspend fun getSpot(spotId: String): SpotDetail?
}

// 테스트/미리보기용
class FakeSpotRepository(
    private val spots: Map<String, SpotDetail> = dummySpot().let { mapOf(it.spotId to it) },
    private val delayMillis: Long = 0,
) : SpotRepository {

    override suspend fun getSpot(spotId: String): SpotDetail? {
        delay(delayMillis)
        return spots[spotId]
    }
}