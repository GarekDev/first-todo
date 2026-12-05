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
