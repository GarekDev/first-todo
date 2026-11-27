package app.firstyou.todo.data

import androidx.room.withTransaction
import app.firstyou.todo.data.local.AppDatabase
import app.firstyou.todo.data.local.ProjectEntity
import app.firstyou.todo.data.local.TagEntity
import app.firstyou.todo.data.local.TaskEntity
import app.firstyou.todo.data.local.TaskTagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

val palette = listOf(
    0xFFD0BCFF.toInt(),
    0xFFF48FB1.toInt(),
    0xFF90CAF9.toInt(),
    0xFFA5D6A7.toInt(),
    0xFFFFCC80.toInt(),
    0xFFEF9A9A.toInt(),
    0xFF80DEEA.toInt(),
    0xFFFFAB91.toInt(),
)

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
                projects = projectRows.map { Project(it.id, it.name, it.color, it.position) },
                tags = tagRows.map { Tag(it.id, it.name, it.color) },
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
                        projectColor = project?.color,
                        tags = tagsOf[task.id].orEmpty().filterNotNull().map { Tag(it.id, it.name, it.color) },
                        position = task.position,
                        notes = task.notes,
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
    ) {
        if (parsed.title.isBlank()) return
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

    suspend fun addProject(name: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return 0
        val id = projects.insert(
            ProjectEntity(
                name = clean,
                color = palette[projects.all().size % palette.size],
                position = projects.maxPosition() + 1,
            ),
        )
        changed()
        return id
    }

    suspend fun addTag(name: String): Long = findOrCreateTag(name).also { changed() }

    suspend fun createTag(name: String, color: Int): Tag? {
        val clean = name.trim().removePrefix("#")
        if (clean.isEmpty()) return null
        val existing = tags.byName(clean)
        if (existing != null) {
            if (existing.color != color) tags.update(existing.copy(color = color))
            changed()
            return Tag(existing.id, existing.name, color)
        }
        val id = tags.insert(TagEntity(name = clean, color = color))
        changed()
        return Tag(id, clean, color)
    }

    suspend fun recolorTag(id: Long, color: Int) {
        val current = tags.all().find { it.id == id } ?: return
        if (current.color == color) return
        tags.update(current.copy(color = color))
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
        return tags.insert(TagEntity(name = clean, color = palette[tags.all().size % palette.size]))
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
