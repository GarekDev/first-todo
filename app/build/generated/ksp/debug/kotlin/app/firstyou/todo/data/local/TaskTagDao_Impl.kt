package app.firstyou.todo.`data`.local

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class TaskTagDao_Impl(
  __db: RoomDatabase,
) : TaskTagDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfTaskTagEntity: EntityInsertAdapter<TaskTagEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfTaskTagEntity = object : EntityInsertAdapter<TaskTagEntity>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `task_tags` (`taskId`,`tagId`) VALUES (?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: TaskTagEntity) {
        statement.bindLong(1, entity.taskId)
        statement.bindLong(2, entity.tagId)
      }
    }
  }

  public override suspend fun insert(link: TaskTagEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfTaskTagEntity.insert(_connection, link)
  }

  public override fun observe(): Flow<List<TaskTagEntity>> {
    val _sql: String = "SELECT * FROM task_tags"
    return createFlow(__db, false, arrayOf("task_tags")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfTaskId: Int = getColumnIndexOrThrow(_stmt, "taskId")
        val _columnIndexOfTagId: Int = getColumnIndexOrThrow(_stmt, "tagId")
        val _result: MutableList<TaskTagEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TaskTagEntity
          val _tmpTaskId: Long
          _tmpTaskId = _stmt.getLong(_columnIndexOfTaskId)
          val _tmpTagId: Long
          _tmpTagId = _stmt.getLong(_columnIndexOfTagId)
          _item = TaskTagEntity(_tmpTaskId,_tmpTagId)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun all(): List<TaskTagEntity> {
    val _sql: String = "SELECT * FROM task_tags"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfTaskId: Int = getColumnIndexOrThrow(_stmt, "taskId")
        val _columnIndexOfTagId: Int = getColumnIndexOrThrow(_stmt, "tagId")
        val _result: MutableList<TaskTagEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TaskTagEntity
          val _tmpTaskId: Long
          _tmpTaskId = _stmt.getLong(_columnIndexOfTaskId)
          val _tmpTagId: Long
          _tmpTagId = _stmt.getLong(_columnIndexOfTagId)
          _item = TaskTagEntity(_tmpTaskId,_tmpTagId)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun forTask(taskId: Long): List<TaskTagEntity> {
    val _sql: String = "SELECT * FROM task_tags WHERE taskId = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, taskId)
        val _columnIndexOfTaskId: Int = getColumnIndexOrThrow(_stmt, "taskId")
        val _columnIndexOfTagId: Int = getColumnIndexOrThrow(_stmt, "tagId")
        val _result: MutableList<TaskTagEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TaskTagEntity
          val _tmpTaskId: Long
          _tmpTaskId = _stmt.getLong(_columnIndexOfTaskId)
          val _tmpTagId: Long
          _tmpTagId = _stmt.getLong(_columnIndexOfTagId)
          _item = TaskTagEntity(_tmpTaskId,_tmpTagId)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearTask(taskId: Long) {
    val _sql: String = "DELETE FROM task_tags WHERE taskId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, taskId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAll() {
    val _sql: String = "DELETE FROM task_tags"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
