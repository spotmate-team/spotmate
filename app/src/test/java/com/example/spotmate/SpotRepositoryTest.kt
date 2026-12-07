package com.example.spotmate

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpotRepositoryTest {

    // 있는 스팟은 불러와짐
    @Test
    fun existingSpot_isLoaded() = runBlocking<Unit> {
        val spot = dummySpot()
        val repo = FakeSpotRepository(mapOf(spot.spotId to spot))

        assertEquals(spot, repo.getSpot(spot.spotId))
    }

    // 없는 스팟은 null
    @Test
    fun unknownSpot_isNull() = runBlocking<Unit> {
        val repo = FakeSpotRepository(emptyMap())

        assertNull(repo.getSpot("no_such_spot"))
    }

    // 기본 임시 저장소에는 더미 스팟이 들어 있음
    @Test
    fun defaultFake_hasDummySpot() = runBlocking<Unit> {
        val repo = FakeSpotRepository()

        assertEquals("dummy_spot_1", repo.getSpot("dummy_spot_1")?.spotId)
    }
}