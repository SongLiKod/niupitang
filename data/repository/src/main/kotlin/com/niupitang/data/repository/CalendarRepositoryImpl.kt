package com.niupitang.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.niupitang.domain.model.CalendarEvent
import com.niupitang.domain.model.CalendarRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalendarRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : CalendarRepository {

    override suspend fun upcoming(limit: Int, lookAhead: Duration): List<CalendarEvent> =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext emptyList()
            val now = Instant.now()
            query(now, now.plus(lookAhead), limit)
        }

    override suspend fun current(now: Instant): CalendarEvent? = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext null
        // 往回看 12 小时，覆盖已经进行了一段时间的长会议；只看接下来的 5 分钟，避免提前太久静默。
        query(now.minus(Duration.ofHours(12)), now.plus(Duration.ofMinutes(5)), 40)
            .firstOrNull { !it.allDay && !it.begin.isAfter(now) && it.end.isAfter(now) }
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    private fun query(from: Instant, to: Instant, limit: Int): List<CalendarEvent> {
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(from.toEpochMilli().toString())
            .appendPath(to.toEpochMilli().toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
        )
        val events = mutableListOf<CalendarEvent>()
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val calendarIndex = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                while (cursor.moveToNext() && events.size < limit) {
                    val title = cursor.getString(titleIndex)?.trim().orEmpty()
                    if (title.isBlank()) continue
                    val begin = cursor.getLong(beginIndex)
                    val end = cursor.getLong(endIndex)
                    if (end <= begin) continue
                    events += CalendarEvent(
                        id = cursor.getLong(idIndex),
                        title = title,
                        begin = Instant.ofEpochMilli(begin),
                        end = Instant.ofEpochMilli(end),
                        allDay = cursor.getInt(allDayIndex) != 0,
                        calendarName = if (calendarIndex >= 0) cursor.getString(calendarIndex) else null,
                    )
                }
            }
        }
        return events
    }
}
