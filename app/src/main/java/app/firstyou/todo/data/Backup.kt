package app.firstyou.todo.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

@Serializable
data class BackupFile(
    val version: Int = 1,
    val projects: List<BackupProject> = emptyList(),
    val tags: List<BackupTag> = emptyList(),
    val tasks: List<BackupTask> = emptyList(),
    val links: List<BackupLink> = emptyList(),
)

@Serializable
data class BackupProject(val id: Long, val name: String, val color: Int, val position: Int)

@Serializable
data class BackupTag(val id: Long, val name: String, val color: Int)

@Serializable
data class BackupTask(
    val id: Long,
    val title: String,
    val done: Boolean,
    val day: String? = null,
    val timeMinutes: Int? = null,
    val durationMinutes: Int? = null,
    val projectId: Long? = null,
    val position: Int,
    val notes: String = "",
    val calendarEventId: String? = null,
)

@Serializable
data class BackupLink(val taskId: Long, val tagId: Long)

fun encodeBackup(file: BackupFile): String = json.encodeToString(file)

fun decodeBackup(raw: String): BackupFile? {
    return try {
        val file = json.decodeFromString<BackupFile>(raw)
        if (file.version != 1) null else file
    } catch (_: Exception) {
        null
    }
}
