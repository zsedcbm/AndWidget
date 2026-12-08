package com.widgetbox.app.data

import java.time.ZonedDateTime

/**
 * 当前计费周期的起止时间戳（毫秒）。
 *
 * 例：起始日 = 5 号，今天是 12 月 7 日 → 周期 = 12/5 00:00 ~ 1/5 00:00
 *     今天是 12 月 3 日 → 周期 = 11/5 00:00 ~ 12/5 00:00
 */
data class UsagePeriod(
    val startMillis: Long,
    val endMillis: Long,
) {
    companion object {
        /** 起始日限制在 1..28，避开 2 月没有 29/30/31 号的坑 */
        fun current(startDay: Int, now: ZonedDateTime = ZonedDateTime.now()): UsagePeriod {
            val day = startDay.coerceIn(1, 28)
            val zone = now.zone
            var start = now.withDayOfMonth(day).toLocalDate().atStartOfDay(zone)
            if (now.toLocalDate().isBefore(start.toLocalDate())) {
                start = start.minusMonths(1)
            }
            val end = start.plusMonths(1)
            return UsagePeriod(
                startMillis = start.toInstant().toEpochMilli(),
                endMillis = end.toInstant().toEpochMilli(),
            )
        }
    }
}
