package app.firstyou.todo.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoLogicTest {
    private val today = LocalDate.of(2026, 11, 26)

    @Test
    fun quickAddSplitsTitleTagsAndTime() {
        val parsed = parseQuickAdd("Un título de tarea #etiqueta @16:00")
        assertEquals("Un título de tarea", parsed.title)
        assertEquals(listOf("etiqueta"), parsed.tagNames)
        assertEquals(16 * 60, parsed.timeMinutes)
    }

    @Test
    fun quickAddAcceptsHourWithoutMinutes() {
        val parsed = parseQuickAdd("Reunión @9 #trabajo")
        assertEquals("Reunión", parsed.title)
        assertEquals(listOf("trabajo"), parsed.tagNames)
        assertEquals(9 * 60, parsed.timeMinutes)
    }

    @Test
    fun quickAddDropsAnImpossibleHour() {
        val parsed = parseQuickAdd("Noche @25:00")
        assertEquals("Noche", parsed.title)
        assertNull(parsed.timeMinutes)
    }

    @Test
    fun todayIncludesInboxTasksDatedToday() {
        val rows = tasksForDay(
            listOf(
                task(1, "Comprar", day = today, projectId = null),
                task(2, "Llamar", day = today.plusDays(1), projectId = null),
                task(3, "Estudiar", day = today, projectId = 4),
            ),
            today,
        )
        assertEquals(listOf("Comprar", "Estudiar"), rows.map { it.title })
        assertEquals("Bandeja", rows.first().projectName)
    }

    @Test
    fun inboxKeepsUndatedAndDatedTasksWithoutAProject() {
        val rows = inboxTasks(
            listOf(
                task(1, "Suelta", day = null, projectId = null),
                task(2, "Hoy", day = today, projectId = null),
                task(3, "Casa", day = today, projectId = 8),
            ),
        )
        assertEquals(listOf("Suelta", "Hoy"), rows.map { it.title })
    }

    @Test
    fun plannedMinutesIgnoreDoneTasksAndMissingDurations() {
        val rows = listOf(
            task(1, "A", duration = 30),
            task(2, "B", duration = 90, done = true),
            task(3, "C", duration = null),
        )
        assertEquals(30, plannedMinutes(rows))
        assertEquals("Planificado: 30m / Disponible: 8h", loadLabel(30, 8 * 60))
        assertEquals("1h 30m", formatSpan(90))
        assertEquals("0m", formatSpan(0))
        assertEquals("1h", formatSpan(60))
    }

    @Test
    fun widgetGroupsTodayAndTomorrowAndSkipsDone() {
        val lines = widgetLines(
            listOf(
                task(1, "Tarde", day = today, time = 18 * 60, position = 1),
                task(2, "Hecha", day = today, done = true, position = 0),
                task(3, "Temprano", day = today, time = 9 * 60, position = 2),
                task(4, "Mañana", day = today.plusDays(1), position = 0),
                task(5, "Otro día", day = today.plusDays(2), position = 0),
            ),
            today,
        )
        assertEquals(listOf("Hoy", "Temprano  9:00", "Tarde  18:00", "Mañana", "Mañana"), lines.map { it.title })
        assertEquals(listOf(null, 3L, 1L, null, 4L), lines.map { it.taskId })
    }

    @Test
    fun widgetSaysNothingPendingWhenTheDayIsEmpty() {
        val lines = widgetLines(emptyList(), today)
        assertEquals(listOf("Hoy", "Nada pendiente", "Mañana", "Nada pendiente"), lines.map { it.title })
    }

    @Test
    fun overdueTaskShowsOnTodayUntilItIsPlaced() {
        val late = task(1, "Atrasada", day = today.minusDays(1))
        val done = task(2, "Hecha", day = today.minusDays(1), done = true)
        assertEquals(listOf("Atrasada"), tasksForDay(listOf(late, done), today, today).map { it.title })
        assertEquals(listOf("Hecha"), tasksForDay(listOf(late, done), today.minusDays(1), today).map { it.title })
        assertEquals(true, isOverdue(late, today))
        val fresh = task(3, "Nueva", day = today, position = 1)
        val older = late.copy(position = 2)
        assertEquals(listOf("Nueva", "Atrasada"), tasksForDay(listOf(older, fresh), today, today).map { it.title })
        val lines = widgetLines(listOf(late), today)
        assertEquals(listOf("Hoy", "Atrasada", "Mañana", "Nada pendiente"), lines.map { it.title })
    }

    @Test
    fun calendarUsesTheListNameAndAnExactColor() {
        val lavender = eventColors.first { it.key == "1" }
        val tomato = eventColors.first { it.key == "11" }
        assertEquals(lavender.color, snapColor(0xFFD0BCFF.toInt()))
        assertEquals("1", eventColorKey(lavender.color))
        assertEquals("1", eventColorKey(0xFFD0BCFF.toInt()))
        assertEquals("11", eventColorKey(tomato.color))
        val listed = task(
            id = 1,
            title = "Pan",
            projectId = 4,
            projectName = "Casa",
            projectColor = lavender.color,
            notes = "traer",
        )
        assertEquals("Casa\ntraer", calendarText(listed))
        assertEquals("Casa", displayMark(listed)?.name)
        assertEquals(lavender.color, displayMark(listed)?.color)
        val tagged = task(
            id = 2,
            title = "Pan",
            notes = "traer",
            tags = listOf(Tag(1, "casa", lavender.color), Tag(2, "urgente", tomato.color)),
        )
        assertEquals("casa · urgente\ntraer", calendarText(tagged))
        assertEquals("solo nota", calendarText(task(3, "Suelta", notes = "solo nota")))
        val undated = task(4, "Meta", day = null, projectId = 4, projectColor = lavender.color)
        assertTrue(tasksForDay(listOf(undated), today).isEmpty())
        assertFalse(mirrorsToCalendar(false, undated.day, today))
        val dated = undated.copy(day = today, title = "Meta con día")
        assertEquals(listOf("Meta con día"), tasksForDay(listOf(dated), today).map { it.title })
        assertEquals("Casa", visibleLabel(dated))
    }

    @Test
    fun calendarKeepsPendingTasksFromTodayOn() {
        val today = LocalDate.of(2026, 12, 6)
        assertFalse(mirrorsToCalendar(done = false, day = null, today = today))
        assertFalse(mirrorsToCalendar(done = true, day = today, today = today))
        assertFalse(mirrorsToCalendar(done = false, day = today.minusDays(1), today = today))
        assertTrue(mirrorsToCalendar(done = false, day = today, today = today))
        assertTrue(mirrorsToCalendar(done = false, day = today.plusDays(2), today = today))
    }

    @Test
    fun eventWindowIsAllDayWithoutATime() {
        val day = LocalDate.of(2026, 12, 6)
        val window = eventWindow(day, null, 90, ZoneId.of("America/Mexico_City"))
        assertTrue(window.allDay)
        assertEquals(day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), window.startMillis)
        assertEquals(day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), window.endMillis)
    }

    @Test
    fun eventWindowUsesTheDurationOrThirtyMinutes() {
        val zone = ZoneId.of("America/Mexico_City")
        val day = LocalDate.of(2026, 12, 6)
        val timed = eventWindow(day, 16 * 60, 45, zone)
        val start = day.atTime(16, 0).atZone(zone).toInstant().toEpochMilli()
        assertFalse(timed.allDay)
        assertEquals(start, timed.startMillis)
        assertEquals(start + 45 * 60_000L, timed.endMillis)
        val fallback = eventWindow(day, 9 * 60, null, zone)
        val nine = day.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(nine + 30 * 60_000L, fallback.endMillis)
    }

    private fun task(
        id: Long,
        title: String,
        day: LocalDate? = today,
        projectId: Long? = null,
        done: Boolean = false,
        time: Int? = null,
        duration: Int? = null,
        position: Int = id.toInt(),
        projectName: String = if (projectId == null) INBOX_NAME else "Casa",
        projectColor: Int? = null,
        tags: List<Tag> = emptyList(),
        notes: String = "",
    ) = TaskItem(
        id = id,
        title = title,
        done = done,
        day = day,
        timeMinutes = time,
        durationMinutes = duration,
        projectId = projectId,
        projectName = projectName,
        projectColor = projectColor,
        tags = tags,
        position = position,
        notes = notes,
    )
}
