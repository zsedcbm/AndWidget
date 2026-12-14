package com.widgetbox.app.poem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime

class DayScheduleTest {

    private val now = LocalDateTime.of(2026, 12, 14, 23, 0, 0)

    @Test
    fun `23点距下次换诗是1小时5分钟`() {
        val delay = DaySchedule.nextRunDelayMillis(now, jitter = Duration.ZERO)
        assertEquals(Duration.ofMinutes(65).toMillis(), delay)
    }

    @Test
    fun `凌晨零点一分距本次换诗还有4分钟`() {
        val at = LocalDateTime.of(2026, 12, 14, 0, 1, 0)
        val delay = DaySchedule.nextRunDelayMillis(at, jitter = Duration.ZERO)
        assertEquals(Duration.ofMinutes(4).toMillis(), delay)
    }

    @Test
    fun `零点六分排到明天`() {
        val at = LocalDateTime.of(2026, 12, 14, 0, 6, 0)
        val delay = DaySchedule.nextRunDelayMillis(at, jitter = Duration.ZERO)
        assertEquals(Duration.ofHours(23).plusMinutes(59).toMillis(), delay)
    }

    @Test
    fun `抖动只向上叠加`() {
        val base = DaySchedule.nextRunDelayMillis(now, jitter = Duration.ZERO)
        val withJitter = DaySchedule.nextRunDelayMillis(now, jitter = Duration.ofMinutes(10))
        assertTrue(withJitter >= base)
        assertTrue(withJitter <= base + Duration.ofMinutes(10).toMillis())
    }

    @Test
    fun `跨天判定`() {
        val today = DaySchedule.today(now)
        assertFalse(DaySchedule.isStale(today, today))
        assertTrue(DaySchedule.isStale(today - 1, today))
        assertTrue(DaySchedule.isStale(-1, today))
    }
}
