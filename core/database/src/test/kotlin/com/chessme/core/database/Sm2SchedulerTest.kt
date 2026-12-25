package com.chessme.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2SchedulerTest {

    @Test
    fun sm2IncreasesIntervalOnSuccessAndResetsOnFailure() {
        val r1 = Sm2Scheduler.review(2.5, 1, 0, quality = 4, todayEpochDay = 100)
        assertEquals(1, r1.intervalDays)
        assertEquals(1, r1.repetitions)
        assertEquals(101L, r1.nextDueEpochDay)

        val r2 = Sm2Scheduler.review(r1.easeFactor, r1.intervalDays, r1.repetitions, quality = 5, todayEpochDay = 101)
        assertEquals(6, r2.intervalDays)
        assertEquals(2, r2.repetitions)
        assertTrue(r2.easeFactor > 2.5)

        val r3 = Sm2Scheduler.review(r2.easeFactor, r2.intervalDays, r2.repetitions, quality = 1, todayEpochDay = 107)
        assertEquals(1, r3.intervalDays)
        assertEquals(0, r3.repetitions)
    }
}
