package app.firstyou.todo.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Colors
import android.provider.CalendarContract.Events
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class DeviceCalendar(
    val id: Long,
    val name: String,
    val account: String = "",
    val google: Boolean = false,
)

data class EventWindow(
    val allDay: Boolean,
    val startMillis: Long,
    val endMillis: Long,
)

const val DEFAULT_EVENT_MINUTES = 30

fun eventWindow(
    day: LocalDate,
    timeMinutes: Int?,
    durationMinutes: Int?,
    zone: ZoneId,
): EventWindow {
    if (timeMinutes == null) {
        val start = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return EventWindow(allDay = true, startMillis = start, endMillis = end)
    }
    val minutes = durationMinutes?.takeIf { it > 0 } ?: DEFAULT_EVENT_MINUTES
    val start = day.atTime(timeMinutes / 60, timeMinutes % 60).atZone(zone).toInstant().toEpochMilli()
    return EventWindow(allDay = false, startMillis = start, endMillis = start + minutes * 60_000L)
}

class PhoneCalendar(private val context: Context) {
    fun writableCalendars(): List<DeviceCalendar> {
        val projection = arrayOf(
            Calendars._ID,
            Calendars.CALENDAR_DISPLAY_NAME,
            Calendars.ACCOUNT_NAME,
            Calendars.ACCOUNT_TYPE,
        )
        val selection = "${Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${Calendars.DELETED} = 0"
        val args = arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString())
        context.contentResolver.query(
            Calendars.CONTENT_URI,
            projection,
            selection,
            args,
            Calendars.CALENDAR_DISPLAY_NAME,
        ).use { cursor ->
            if (cursor == null) return emptyList()
            val rows = ArrayList<DeviceCalendar>(cursor.count)
            val idColumn = cursor.getColumnIndexOrThrow(Calendars._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(Calendars.CALENDAR_DISPLAY_NAME)
            val accountColumn = cursor.getColumnIndexOrThrow(Calendars.ACCOUNT_NAME)
            val typeColumn = cursor.getColumnIndexOrThrow(Calendars.ACCOUNT_TYPE)
            while (cursor.moveToNext()) {
                val account = cursor.getString(accountColumn).orEmpty()
                val google = cursor.getString(typeColumn) == GOOGLE
                val name = cursor.getString(nameColumn)?.takeIf { it.isNotBlank() }
                    ?: account.takeIf { it.isNotBlank() }
                    ?: "Calendario"
                rows += DeviceCalendar(cursor.getLong(idColumn), name, account, google)
            }
            return rows.sortedWith(compareByDescending<DeviceCalendar> { it.google }.thenBy { it.name })
        }
    }

    fun sync(
        calendarId: Long,
        task: TaskItem,
        onCalendar: Boolean,
        create: Boolean = onCalendar,
        zone: ZoneId = ZoneId.systemDefault(),
    ): TaskItem {
        val found = findEvents(calendarId, task)
        if (!onCalendar || task.day == null) {
            found.forEach { remove(it) }
            return task.copy(calendarEventId = null)
        }
        val keep = found.firstOrNull()
        if (keep != null) {
            updateEvent(calendarId, keep, task, zone)
            found.drop(1).forEach { remove(it) }
            return task.copy(calendarEventId = keep.toString())
        }
        if (!create) return task
        val created = insertEvent(calendarId, task, zone) ?: error("calendar")
        return task.copy(calendarEventId = created)
    }

    private fun findEvents(calendarId: Long, task: TaskItem): List<Long> {
        val ids = LinkedHashSet<Long>()
        val marker = taskMarker(task.id)
        try {
            ids += eventIds("${Events.CUSTOM_APP_URI} = ?", arrayOf(marker))
            val stored = task.calendarEventId?.toLongOrNull()
            if (stored != null && eventIds("${Events._ID} = ?", arrayOf(stored.toString())).isNotEmpty()) {
                ids += stored
            }
            if (task.title.isNotBlank()) {
                val selection = if (task.notes.isEmpty()) {
                    "${Events.CALENDAR_ID} = ? AND ${Events.TITLE} = ? AND (${Events.CUSTOM_APP_URI} IS NULL OR ${Events.CUSTOM_APP_URI} = '' OR ${Events.CUSTOM_APP_URI} = ?) AND (${Events.DESCRIPTION} IS NULL OR ${Events.DESCRIPTION} = '')"
                } else {
                    "${Events.CALENDAR_ID} = ? AND ${Events.TITLE} = ? AND (${Events.CUSTOM_APP_URI} IS NULL OR ${Events.CUSTOM_APP_URI} = '' OR ${Events.CUSTOM_APP_URI} = ?) AND ${Events.DESCRIPTION} = ?"
                }
                val args = if (task.notes.isEmpty()) {
                    arrayOf(calendarId.toString(), task.title, marker)
                } else {
                    arrayOf(calendarId.toString(), task.title, marker, task.notes)
                }
                ids += eventIds(selection, args)
            }
        } catch (_: Exception) {
            return ids.toList()
        }
        return ids.toList()
    }

    private fun updateEvent(calendarId: Long, eventId: Long, task: TaskItem, zone: ZoneId): Boolean {
        val day = task.day ?: return false
        val window = eventWindow(day, task.timeMinutes, task.durationMinutes, zone)
        val uri = ContentUris.withAppendedId(Events.CONTENT_URI, eventId)
        val minutes = if (window.allDay) {
            24 * 60
        } else {
            ((window.endMillis - window.startMillis) / 60_000L).toInt().coerceAtLeast(1)
        }
        val duration = if (window.allDay) "P1D" else "PT${minutes}M"
        try {
            context.contentResolver.update(uri, ContentValues().apply { putNull(Events.DURATION) }, null, null)
        } catch (_: Exception) {
        }
        val wrote = update(uri, eventContent(task, window, zone, useEnd = true, duration = duration)) ||
            update(uri, eventContent(task, window, zone, useEnd = false, duration = duration))
        if (wrote) paint(uri, calendarId, task)
        return wrote
    }

    private fun insertEvent(calendarId: Long, task: TaskItem, zone: ZoneId): String? {
        val day = task.day ?: return null
        val window = eventWindow(day, task.timeMinutes, task.durationMinutes, zone)
        val values = eventContent(task, window, zone, useEnd = true, duration = null).apply {
            put(Events.CALENDAR_ID, calendarId)
            put(Events.HAS_ALARM, 0)
            put(Events.STATUS, Events.STATUS_CONFIRMED)
        }
        val id = context.contentResolver.insert(Events.CONTENT_URI, values)?.lastPathSegment ?: return null
        val eventId = id.toLongOrNull()
        if (eventId != null) paint(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), calendarId, task)
        return id
    }

    private fun paint(uri: android.net.Uri, calendarId: Long, task: TaskItem) {
        val color = displayMark(task)?.color
        val values = ContentValues()
        if (color == null) {
            values.putNull(Events.EVENT_COLOR_KEY)
            values.putNull(Events.EVENT_COLOR)
        } else if (hasEventColors(calendarId)) {
            values.put(Events.EVENT_COLOR_KEY, eventColorKey(color))
        } else {
            values.put(Events.EVENT_COLOR, color)
        }
        update(uri, values)
    }

    private fun hasEventColors(calendarId: Long): Boolean {
        return try {
            eventColorRows(calendarId)
        } catch (_: Exception) {
            false
        }
    }

    private fun eventColorRows(calendarId: Long): Boolean {
        val account = context.contentResolver.query(
            Calendars.CONTENT_URI,
            arrayOf(Calendars.ACCOUNT_NAME, Calendars.ACCOUNT_TYPE),
            "${Calendars._ID} = ?",
            arrayOf(calendarId.toString()),
            null,
        ).use { cursor ->
            if (cursor == null || !cursor.moveToFirst()) return false
            val name = cursor.getString(0) ?: return false
            val type = cursor.getString(1) ?: return false
            name to type
        }
        return context.contentResolver.query(
            Colors.CONTENT_URI,
            arrayOf(Colors.COLOR_KEY),
            "${Colors.ACCOUNT_NAME} = ? AND ${Colors.ACCOUNT_TYPE} = ? AND ${Colors.COLOR_TYPE} = ?",
            arrayOf(account.first, account.second, Colors.TYPE_EVENT.toString()),
            null,
        ).use { cursor ->
            cursor != null && cursor.moveToFirst()
        }
    }

    private fun eventContent(
        task: TaskItem,
        window: EventWindow,
        zone: ZoneId,
        useEnd: Boolean,
        duration: String?,
    ): ContentValues {
        return ContentValues().apply {
            put(Events.TITLE, task.title)
            put(Events.DESCRIPTION, calendarText(task))
            put(Events.ALL_DAY, if (window.allDay) 1 else 0)
            put(Events.EVENT_TIMEZONE, if (window.allDay) "UTC" else zone.id)
            put(Events.EVENT_END_TIMEZONE, if (window.allDay) "UTC" else zone.id)
            put(Events.DTSTART, window.startMillis)
            if (useEnd) {
                put(Events.DTEND, window.endMillis)
            } else if (duration != null) {
                put(Events.DURATION, duration)
            }
            put(Events.CUSTOM_APP_PACKAGE, context.packageName)
            put(Events.CUSTOM_APP_URI, taskMarker(task.id))
        }
    }

    private fun update(uri: android.net.Uri, values: ContentValues): Boolean {
        return try {
            context.contentResolver.update(uri, values, null, null) > 0
        } catch (_: Exception) {
            false
        }
    }

    private fun remove(eventId: Long) {
        try {
            context.contentResolver.delete(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), null, null)
        } catch (_: Exception) {
        }
    }

    private fun eventIds(selection: String, args: Array<String>): List<Long> {
        context.contentResolver.query(Events.CONTENT_URI, arrayOf(Events._ID), selection, args, null).use { cursor ->
            if (cursor == null) return emptyList()
            val column = cursor.getColumnIndexOrThrow(Events._ID)
            val ids = ArrayList<Long>(cursor.count)
            while (cursor.moveToNext()) ids += cursor.getLong(column)
            return ids
        }
    }
}

private fun taskMarker(taskId: Long) = "firstyou://task/$taskId"

private const val GOOGLE = "com.google"
