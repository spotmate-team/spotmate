package com.example.spotmate.social

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeAgoTest {

    @Test
    fun picksTheLargestWholeUnit() {
        val minute = 60_000L
        assertEquals("방금", timeAgo(59_000))
        assertEquals("1분 전", timeAgo(minute))
        assertEquals("59분 전", timeAgo(59 * minute))
        assertEquals("1시간 전", timeAgo(60 * minute))
        assertEquals("23시간 전", timeAgo(24 * 60 * minute - 1))
        assertEquals("어제", timeAgo(24 * 60 * minute))
        assertEquals("2일 전", timeAgo(48 * 60 * minute))
    }
}
