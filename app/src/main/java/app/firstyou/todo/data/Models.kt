package app.firstyou.todo.data

import java.time.LocalDate

data class Project(
    val id: Long,
    val name: String,
    val color: Int,
    val position: Int,
)

data class Tag(
    val id: Long,
    val name: String,
    val color: Int,
)

data class TaskItem(
    val id: Long,
    val title: String,
    val done: Boolean,
    val day: LocalDate?,
    val timeMinutes: Int?,
    val durationMinutes: Int?,
    val projectId: Long?,
    val projectName: String,
    val projectColor: Int?,
    val tags: List<Tag>,
    val position: Int,
)

const val INBOX_NAME = "Bandeja"

fun TaskItem.listName(): String = projectName
