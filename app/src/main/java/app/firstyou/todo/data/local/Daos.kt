package app.firstyou.todo.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY position ASC, id ASC")
    fun observe(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY position ASC, id ASC")
    suspend fun all(): List<ProjectEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM projects")
    suspend fun maxPosition(): Int

    @Insert
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects")
    suspend fun deleteAll()
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observe(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    suspend fun all(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun byName(name: String): TagEntity?

    @Insert
    suspend fun insert(tag: TagEntity): Long

    @Update
    suspend fun update(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM tags")
    suspend fun deleteAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY position ASC, id ASC")
    fun observe(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY position ASC, id ASC")
    suspend fun all(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): TaskEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM tasks")
    suspend fun maxPosition(): Int

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface TaskTagDao {
    @Query("SELECT * FROM task_tags")
    fun observe(): Flow<List<TaskTagEntity>>

    @Query("SELECT * FROM task_tags")
    suspend fun all(): List<TaskTagEntity>

    @Query("SELECT * FROM task_tags WHERE taskId = :taskId")
    suspend fun forTask(taskId: Long): List<TaskTagEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(link: TaskTagEntity)

    @Query("DELETE FROM task_tags WHERE taskId = :taskId")
    suspend fun clearTask(taskId: Long)

    @Query("DELETE FROM task_tags")
    suspend fun deleteAll()
}
