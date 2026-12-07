package app.firstyou.todo.data

import androidx.room.withTransaction
import app.firstyou.todo.data.local.AppDatabase
import app.firstyou.todo.data.local.ProjectEntity
import app.firstyou.todo.data.local.TagEntity
import app.firstyou.todo.data.local.TaskEntity
import app.firstyou.todo.data.local.TaskTagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class TaskRepository(
    private val database: AppDatabase,
    private val onChanged: suspend () -> Unit = {},
) {
    private val projects = database.projects()
    private val tags = database.tags()
    private val tasks = database.tasks()
    private val links = database.taskTags()

    fun observe(): Flow<BoardData> {
        return combine(projects.observe(), tags.observe(), tasks.observe(), links.observe()) { projectRows, tagRows, taskRows, linkRows ->
            val projectById = projectRows.associateBy { it.id }
            val tagById = tagRows.associateBy { it.id }
            val tagsOf = linkRows.groupBy({ it.taskId }, { tagById[it.tagId] })
            BoardData(
                projects = projectRows.map { Project(it.id, it.name, snapColor(it.color), it.position) },
                tags = tagRows.map { Tag(it.id, it.name, snapColor(it.color)) },
                tasks = taskRows.map { task ->
                    val project = task.projectId?.let(projectById::get)
                    TaskItem(
                        id = task.id,
                        title = task.title,
                        done = task.done,
                        day = task.day,
                        timeMinutes = task.timeMinutes,
                        durationMinutes = task.durationMinutes,
                        projectId = task.projectId,
                        projectName = project?.name ?: INBOX_NAME,
                        projectColor = project?.color?.let(::snapColor),
                        tags = tagsOf[task.id].orEmpty().filterNotNull().map { Tag(it.id, it.name, snapColor(it.color)) },
                        position = task.position,
                        notes = task.notes,
                        calendarEventId = task.calendarEventId,
                    )
                },
            )
        }
    }

    suspend fun addTask(
        parsed: ParsedTask,
        day: java.time.LocalDate?,
        projectId: Long?,
        notes: String = "",
        extraTagIds: Set<Long> = emptySet(),
    ): Long {
        if (parsed.title.isBlank()) return 0
        val tagIds = parsed.tagNames.map { findOrCreateTag(it) }
        val id = tasks.insert(
            TaskEntity(
                title = parsed.title,
                day = day,
                timeMinutes = parsed.timeMinutes,
                projectId = projectId,
                position = tasks.maxPosition() + 1,
                notes = notes.take(NOTE_LIMIT),
            ),
        )
        (tagIds + extraTagIds).distinct().forEach { links.insert(TaskTagEntity(id, it)) }
        changed()
        return id
    }

    suspend fun one(id: Long): TaskItem? {
        val task = tasks.get(id) ?: return null
        val project = task.projectId?.let { projectId -> projects.all().find { it.id == projectId } }
        val byId = tags.all().associateBy { it.id }
        val taskTags = links.forTask(id).mapNotNull { byId[it.tagId] }.map { Tag(it.id, it.name, snapColor(it.color)) }
        return TaskItem(
            id = task.id,
            title = task.title,
            done = task.done,
            day = task.day,
            timeMinutes = task.timeMinutes,
            durationMinutes = task.durationMinutes,
            projectId = task.projectId,
            projectName = project?.name ?: INBOX_NAME,
            projectColor = project?.color?.let(::snapColor),
            tags = taskTags,
            position = task.position,
            notes = task.notes,
            calendarEventId = task.calendarEventId,
        )
    }

    suspend fun setCalendarEvent(id: Long, eventId: String?) {
        val current = tasks.get(id) ?: return
        if (current.calendarEventId == eventId) return
        tasks.update(current.copy(calendarEventId = eventId))
        changed()
    }

    suspend fun update(task: TaskItem) {
        val current = tasks.get(task.id) ?: return
        tasks.update(
            current.copy(
                title = task.title.trim(),
                done = task.done,
                day = task.day,
                timeMinutes = task.timeMinutes,
                durationMinutes = task.durationMinutes,
                projectId = task.projectId,
                notes = task.notes.take(NOTE_LIMIT),
                calendarEventId = task.calendarEventId,
            ),
        )
        links.clearTask(task.id)
        task.tags.forEach { links.insert(TaskTagEntity(task.id, it.id)) }
        changed()
    }

    suspend fun setDone(id: Long, done: Boolean) {
        val current = tasks.get(id) ?: return
        if (current.done == done) return
        tasks.update(current.copy(done = done))
        changed()
    }

    suspend fun toggle(id: Long) {
        val current = tasks.get(id) ?: return
        tasks.update(current.copy(done = !current.done))
        changed()
    }

    suspend fun place(id: Long, day: java.time.LocalDate) {
        val current = tasks.get(id) ?: return
        if (current.day == day) return
        tasks.update(current.copy(day = day))
        changed()
    }

    suspend fun delete(id: Long) {
        tasks.delete(id)
        changed()
    }

    suspend fun reorder(ids: List<Long>) {
        if (ids.size < 2) return
        val rows = ids.mapNotNull { tasks.get(it) }
        if (rows.size < 2) return
        val slots = rows.map { it.position }.sorted()
        database.withTransaction {
            ids.forEachIndexed { index, id ->
                val row = tasks.get(id) ?: return@forEachIndexed
                val slot = slots.getOrNull(index) ?: return@forEachIndexed
                if (row.position != slot) tasks.update(row.copy(position = slot))
            }
        }
        changed()
    }

    suspend fun addProject(name: String, color: Int): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return 0
        val id = projects.insert(
            ProjectEntity(
                name = clean,
                color = snapColor(color),
                position = projects.maxPosition() + 1,
            ),
        )
        changed()
        return id
    }

    suspend fun updateProject(id: Long, name: String, color: Int) {
        val current = projects.all().find { it.id == id } ?: return
        val clean = name.trim()
        if (clean.isEmpty()) return
        val next = snapColor(color)
        if (current.name == clean && current.color == next) return
        projects.update(current.copy(name = clean, color = next))
        changed()
    }

    suspend fun createTag(name: String, color: Int): Tag? {
        val clean = name.trim().removePrefix("#")
        if (clean.isEmpty()) return null
        val next = snapColor(color)
        val existing = tags.byName(clean)
        if (existing != null) {
            if (existing.color != next) tags.update(existing.copy(color = next))
            changed()
            return Tag(existing.id, existing.name, next)
        }
        val id = tags.insert(TagEntity(name = clean, color = next))
        changed()
        return Tag(id, clean, next)
    }

    suspend fun recolorTag(id: Long, color: Int) {
        val current = tags.all().find { it.id == id } ?: return
        val next = snapColor(color)
        if (current.color == next) return
        tags.update(current.copy(color = next))
        changed()
    }

    suspend fun deleteTag(id: Long) {
        tags.delete(id)
        changed()
    }

    suspend fun snapshot(): BackupFile {
        val projectRows = projects.all()
        val tagRows = tags.all()
        val taskRows = tasks.all()
        val linkRows = links.all()
        return BackupFile(
            projects = projectRows.map { BackupProject(it.id, it.name, it.color, it.position) },
            tags = tagRows.map { BackupTag(it.id, it.name, it.color) },
            tasks = taskRows.map {
                BackupTask(
                    id = it.id,
                    title = it.title,
                    done = it.done,
                    day = it.day?.toString(),
                    timeMinutes = it.timeMinutes,
                    durationMinutes = it.durationMinutes,
                    projectId = it.projectId,
                    position = it.position,
                    notes = it.notes,
                    calendarEventId = it.calendarEventId,
                )
            },
            links = linkRows.map { BackupLink(it.taskId, it.tagId) },
        )
    }

    suspend fun replace(file: BackupFile) {
        database.withTransaction {
            links.deleteAll()
            tasks.deleteAll()
            tags.deleteAll()
            projects.deleteAll()
            file.projects.forEach {
                projects.insert(ProjectEntity(it.id, it.name, it.color, it.position))
            }
            file.tags.forEach { tags.insert(TagEntity(it.id, it.name, it.color)) }
            file.tasks.forEach {
                tasks.insert(
                    TaskEntity(
                        id = it.id,
                        title = it.title,
                        done = it.done,
                        day = it.day?.let(java.time.LocalDate::parse),
                        timeMinutes = it.timeMinutes,
                        durationMinutes = it.durationMinutes,
                        projectId = it.projectId,
                        position = it.position,
                        notes = it.notes,
                        calendarEventId = it.calendarEventId,
                    ),
                )
            }
            file.links.forEach { links.insert(TaskTagEntity(it.taskId, it.tagId)) }
        }
        changed()
    }

    private suspend fun findOrCreateTag(name: String): Long {
        val clean = name.trim().removePrefix("#")
        if (clean.isEmpty()) return 0
        tags.byName(clean)?.let { return it.id }
        val color = eventColors[tags.all().size % eventColors.size].color
        return tags.insert(TagEntity(name = clean, color = color))
    }

    private suspend fun changed() {
        onChanged()
    }
}

data class BoardData(
    val projects: List<Project>,
    val tags: List<Tag>,
    val tasks: List<TaskItem>,
)
