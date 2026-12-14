package com.widgetbox.app.poem

import java.time.Duration
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * 「每日」的纯函数定义：自然日、本地时区。
 * 每日任务固定在 0 点后一小段窗口执行；跨天判断用 epochDay。
 */
object DaySchedule {

    private val RUN_TIME = java.time.LocalTime.of(0, 5)

    fun today(now: LocalDateTime = LocalDateTime.now()): Long = now.toLocalDate().toEpochDay()

    fun isStale(storedDay: Long, today: Long): Boolean = storedDay != today

    /**
     * 距离下一次 00:05 的毫秒数；已过今天 00:05 则排到明天。
     * @param jitter 任务抖动上限（避免所有设备同一秒唤醒）；测试可传 ZERO。
     */
    fun nextRunDelayMillis(
        now: LocalDateTime = LocalDateTime.now(),
        jitter: Duration = Duration.ofMinutes(10),
        random: Random = Random.Default,
    ): Long {
        val todayRun = now.toLocalDate().atTime(RUN_TIME)
        val target = if (todayRun.isAfter(now)) todayRun else todayRun.plusDays(1)
        val base = Duration.between(now, target).toMillis()
        val jitterMs = if (jitter.isZero) 0L else random.nextLong(jitter.toMillis() + 1)
        return base + jitterMs
    }
}
