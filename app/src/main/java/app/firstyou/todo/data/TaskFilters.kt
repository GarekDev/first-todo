package app.firstyou.todo.data

import java.time.LocalDate
import java.time.ZoneId

fun localToday(zone: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zone)

fun pendingFirst(tasks: List<TaskItem>): List<TaskItem> {
    return tasks.sortedWith(
        compareBy<TaskItem> { it.done }
        .thenBy { it.position }
        .thenBy { it.timeMinutes ?: Int.MAX_VALUE }
            .thenBy { it.id },
    )
}

fun homeDay(task: TaskItem, today: LocalDate): LocalDate? {
    val date = task.day ?: return null
    return if (!task.done && date.isBefore(today)) today else date
}

data class EventColor(val key: String, val name: String, val color: Int)

val eventColors = listOf(
    EventColor("1", "Lavanda", 0xFF7986CB.toInt()),
    EventColor("2", "Salvia", 0xFF33B679.toInt()),
    EventColor("3", "Uva", 0xFF8E24AA.toInt()),
    EventColor("4", "Flamingo", 0xFFE67C73.toInt()),
    EventColor("5", "Plátano", 0xFFF6BF26.toInt()),
    EventColor("6", "Mandarina", 0xFFF4511E.toInt()),
    EventColor("7", "Pavo real", 0xFF039BE5.toInt()),
    EventColor("8", "Grafito", 0xFF616161.toInt()),
    EventColor("9", "Arándano", 0xFF3F51B5.toInt()),
    EventColor("10", "Albahaca", 0xFF0B8043.toInt()),
    EventColor("11", "Tomate", 0xFFD50000.toInt()),
)

fun snapColor(color: Int): Int {
    eventColors.find { it.color == color }?.let { return it.color }
    return eventColors.minBy { colorDistance(color, it.color) }.color
}

fun eventColorKey(color: Int): String {
    val snapped = snapColor(color)
    return eventColors.first { it.color == snapped }.key
}

fun displayMark(task: TaskItem): Tag? {
    if (task.projectId != null) {
        val color = task.projectColor ?: return null
        return Tag(0, task.projectName, snapColor(color))
    }
    val tag = task.tags.firstOrNull() ?: return null
    return tag.copy(color = snapColor(tag.color))
}

fun visibleLabel(task: TaskItem): String {
    if (task.projectId != null) return task.projectName
    return task.tags.joinToString(" · ") { it.name }.ifEmpty { task.projectName }
}

fun calendarText(task: TaskItem): String {
    val label = if (task.projectId != null) task.projectName else task.tags.joinToString(" · ") { it.name }
    val note = task.notes.trim()
    return when {
        label.isEmpty() -> note
        note.isEmpty() -> label
        else -> "$label\n$note"
    }
}

private fun colorDistance(left: Int, right: Int): Int {
    fun channel(value: Int, shift: Int) = (value shr shift) and 0xFF
    val red = channel(left, 16) - channel(right, 16)
    val green = channel(left, 8) - channel(right, 8)
    val blue = channel(left, 0) - channel(right, 0)
    return red * red + green * green + blue * blue
}

fun mirrorsToCalendar(done: Boolean, day: LocalDate?, today: LocalDate): Boolean {
    return !done && day != null && !day.isBefore(today)
}

fun isOverdue(task: TaskItem, today: LocalDate): Boolean {
    val date = task.day ?: return false
    return !task.done && date.isBefore(today)
}

fun tasksForDay(tasks: List<TaskItem>, day: LocalDate, today: LocalDate = day): List<TaskItem> {
    return pendingFirst(tasks.filter { homeDay(it, today) == day })
}

fun inboxTasks(tasks: List<TaskItem>): List<TaskItem> {
    return pendingFirst(tasks.filter { it.projectId == null })
}

fun projectTasks(tasks: List<TaskItem>, projectId: Long): List<TaskItem> {
    return pendingFirst(tasks.filter { it.projectId == projectId })
}

fun tagTasks(tasks: List<TaskItem>, tagId: Long): List<TaskItem> {
    return pendingFirst(tasks.filter { task -> task.tags.any { it.id == tagId } })
}

fun searchTasks(tasks: List<TaskItem>, query: String): List<TaskItem> {
    val text = query.trim()
    if (text.isEmpty()) return emptyList()
    return pendingFirst(tasks.filter { it.title.contains(text, ignoreCase = true) })
}

fun plannedMinutes(tasks: List<TaskItem>): Int {
    return tasks.filter { !it.done }.sumOf { it.durationMinutes ?: 0 }
}

fun loadLabel(planned: Int, capacity: Int): String {
    return "Planificado: ${formatSpan(planned)} / Disponible: ${formatSpan(capacity)}"
}

data class WidgetLine(
    val taskId: Long?,
    val title: String,
    val header: Boolean,
)

fun widgetLines(tasks: List<TaskItem>, today: LocalDate): List<WidgetLine> {
    return section(tasks, today, today, "Hoy") + section(tasks, today.plusDays(1), today, "Mañana")
}

private fun section(tasks: List<TaskItem>, day: LocalDate, today: LocalDate, label: String): List<WidgetLine> {
    val pending = tasks
        .filter { homeDay(it, today) == day && !it.done }
        .sortedWith(
            compareBy<TaskItem> { !isOverdue(it, today) }
                .thenBy { it.timeMinutes ?: Int.MAX_VALUE }
                .thenBy { it.position }
                .thenBy { it.id },
        )
    val header = WidgetLine(taskId = null, title = label, header = true)
    if (pending.isEmpty()) {
        return listOf(header, WidgetLine(taskId = null, title = "Nada pendiente", header = false))
    }
    return listOf(header) + pending.map { task ->
        val title = task.timeMinutes?.let { "${task.title}  ${formatTime(it)}" } ?: task.title
        WidgetLine(taskId = task.id, title = title, header = false)
    }
}
