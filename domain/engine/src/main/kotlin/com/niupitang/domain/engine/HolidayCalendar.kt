package com.niupitang.domain.engine

import com.niupitang.domain.model.HolidayData
import com.niupitang.domain.model.HolidayType
import java.time.DayOfWeek
import java.time.LocalDate

/** 节假日日历抽象；domain 层不依赖 Android 资源。 */
interface HolidayCalendar {
    fun isRestDay(date: LocalDate): Boolean
    fun hasYear(year: Int): Boolean
}

/** 内置/落库数据驱动的中国节假日日历。调休上班日优先于周末。 */
class TableHolidayCalendar(private val data: HolidayData) : HolidayCalendar {
    override fun isRestDay(date: LocalDate): Boolean {
        val entry = data.byDate[date.toString()]
        if (entry != null) {
            return when (entry.type) {
                HolidayType.HOLIDAY -> true
                HolidayType.WORKDAY -> false
            }
        }
        return date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    }

    override fun hasYear(year: Int): Boolean = data.hasYear(year)
}

/** 无数据时降级：只按周末判断，绝不因为缺数据把用户的工作日跳过。 */
object WeekendOnlyHolidayCalendar : HolidayCalendar {
    override fun isRestDay(date: LocalDate): Boolean =
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

    override fun hasYear(year: Int): Boolean = false
}
