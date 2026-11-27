package app.firstyou.todo.`data`.local

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import java.time.LocalDate
import javax.`annotation`.processing.Generated
import kotlin.Boolean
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
public class TaskDao_Impl(
  __db: RoomDatabase,
) : TaskDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfTaskEntity: EntityInsertAdapter<TaskEntity>

  private val __dateConverters: DateConverters = DateConverters()

  private val __updateAdapterOfTaskEntity: EntityDeleteOrUpdateAdapter<TaskEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfTaskEntity = object : EntityInsertAdapter<TaskEntity>() {
      protected override fun createQuery(): String = "INSERT OR ABORT INTO `tasks` (`id`,`title`,`done`,`day`,`timeMinutes`,`durationMinutes`,`projectId`,`position`) VALUES (nullif(?, 0),?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: TaskEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.title)
        val _tmp: Int = if (entity.done) 1 else 0
        statement.bindLong(3, _tmp.toLong())
        val _tmpDay: LocalDate? = entity.day
        val _tmp_1: String? = __dateConverters.fromDate(_tmpDay)
        if (_tmp_1 == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmp_1)
        }
        val _tmpTimeMinutes: Int? = entity.timeMinutes
        if (_tmpTimeMinutes == null) {
          statement.bindNull(5)
        } else {
          statement.bindLong(5, _tmpTimeMinutes.toLong())
        }
        val _tmpDurationMinutes: Int? = entity.durationMinutes
        if (_tmpDurationMinutes == null) {
          statement.bindNull(6)
        } else {
          statement.bindLong(6, _tmpDurationMinutes.toLong())
        }
        val _tmpProjectId: Long? = entity.projectId
        if (_tmpProjectId == null) {
          statement.bindNull(7)
        } else {
          statement.bindLong(7, _tmpProjectId)
        }
        statement.bindLong(8, entity.position.toLong())
      }
    }
    this.__updateAdapterOfTaskEntity = object : EntityDeleteOrUpdateAdapter<TaskEntity>() {
      protected override fun createQuery(): String = "UPDATE OR ABORT `tasks` SET `id` = ?,`title` = ?,`done` = ?,`day` = ?,`timeMinutes` = ?,`durationMinutes` = ?,`projectId` = ?,`position` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: TaskEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.title)
        val _tmp: Int = if (entity.done) 1 else 0
        statement.bindLong(3, _tmp.toLong())
        val _tmpDay: LocalDate? = entity.day
        val _tmp_1: String? = __dateConverters.fromDate(_tmpDay)
        if (_tmp_1 == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmp_1)
        }
        val _tmpTimeMinutes: Int? = entity.timeMinutes
        if (_tmpTimeMinutes == null) {
          statement.bindNull(5)
        } else {
          statement.bindLong(5, _tmpTimeMinutes.toLong())
        }
        val _tmpDurationMinutes: Int? = entity.durationMinutes
        if (_tmpDurationMinutes == null) {
          statement.bindNull(6)
        } else {
          statement.bindLong(6, _tmpDurationMinutes.toLong())
        }
        val _tmpProjectId: Long? = entity.projectId
        if (_tmpProjectId == null) {
          statement.bindNull(7)
        } else {
          statement.bindLong(7, _tmpProjectId)
        }
        statement.bindLong(8, entity.position.toLong())
        statement.bindLong(9, entity.id)
      }
    }
  }

  public override suspend fun insert(task: TaskEntity): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfTaskEntity.insertAndReturnId(_connection, task)
    _result
  }

  public override suspend fun update(task: TaskEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfTaskEntity.handle(_connection, task)
  }

  public override fun observe(): Flow<List<TaskEntity>> {
    val _sql: String = "SELECT * FROM tasks ORDER BY position ASC, id ASC"
    return createFlow(__db, false, arrayOf("tasks")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfDone: Int = getColumnIndexOrThrow(_stmt, "done")
        val _columnIndexOfDay: Int = getColumnIndexOrThrow(_stmt, "day")
        val _columnIndexOfTimeMinutes: Int = getColumnIndexOrThrow(_stmt, "timeMinutes")
        val _columnIndexOfDurationMinutes: Int = getColumnIndexOrThrow(_stmt, "durationMinutes")
        val _columnIndexOfProjectId: Int = getColumnIndexOrThrow(_stmt, "projectId")
        val _columnIndexOfPosition: Int = getColumnIndexOrThrow(_stmt, "position")
        val _result: MutableList<TaskEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TaskEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpDone: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDone).toInt()
          _tmpDone = _tmp != 0
          val _tmpDay: LocalDate?
          val _tmp_1: String?
          if (_stmt.isNull(_columnIndexOfDay)) {
            _tmp_1 = null
          } else {
            _tmp_1 = _stmt.getText(_columnIndexOfDay)
          }
          _tmpDay = __dateConverters.toDate(_tmp_1)
          val _tmpTimeMinutes: Int?
          if (_stmt.isNull(_columnIndexOfTimeMinutes)) {
            _tmpTimeMinutes = null
          } else {
            _tmpTimeMinutes = _stmt.getLong(_columnIndexOfTimeMinutes).toInt()
          }
          val _tmpDurationMinutes: Int?
          if (_stmt.isNull(_columnIndexOfDurationMinutes)) {
            _tmpDurationMinutes = null
          } else {
            _tmpDurationMinutes = _stmt.getLong(_columnIndexOfDurationMinutes).toInt()
          }
          val _tmpProjectId: Long?
          if (_stmt.isNull(_columnIndexOfProjectId)) {
            _tmpProjectId = null
          } else {
            _tmpProjectId = _stmt.getLong(_columnIndexOfProjectId)
          }
          val _tmpPosition: Int
          _tmpPosition = _stmt.getLong(_columnIndexOfPosition).toInt()
          _item = TaskEntity(_tmpId,_tmpTitle,_tmpDone,_tmpDay,_tmpTimeMinutes,_tmpDurationMinutes,_tmpProjectId,_tmpPosition)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun all(): List<TaskEntity> {
    val _sql: String = "SELECT * FROM tasks ORDER BY position ASC, id ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfDone: Int = getColumnIndexOrThrow(_stmt, "done")
        val _columnIndexOfDay: Int = getColumnIndexOrThrow(_stmt, "day")
        val _columnIndexOfTimeMinutes: Int = getColumnIndexOrThrow(_stmt, "timeMinutes")
        val _columnIndexOfDurationMinutes: Int = getColumnIndexOrThrow(_stmt, "durationMinutes")
        val _columnIndexOfProjectId: Int = getColumnIndexOrThrow(_stmt, "projectId")
        val _columnIndexOfPosition: Int = getColumnIndexOrThrow(_stmt, "position")
        val _result: MutableList<TaskEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TaskEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpDone: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDone).toInt()
          _tmpDone = _tmp != 0
          val _tmpDay: LocalDate?
          val _tmp_1: String?
          if (_stmt.isNull(_columnIndexOfDay)) {
            _tmp_1 = null
          } else {
            _tmp_1 = _stmt.getText(_columnIndexOfDay)
          }
          _tmpDay = __dateConverters.toDate(_tmp_1)
          val _tmpTimeMinutes: Int?
          if (_stmt.isNull(_columnIndexOfTimeMinutes)) {
            _tmpTimeMinutes = null
          } else {
            _tmpTimeMinutes = _stmt.getLong(_columnIndexOfTimeMinutes).toInt()
          }
          val _tmpDurationMinutes: Int?
          if (_stmt.isNull(_columnIndexOfDurationMinutes)) {
            _tmpDurationMinutes = null
          } else {
            _tmpDurationMinutes = _stmt.getLong(_columnIndexOfDurationMinutes).toInt()
          }
          val _tmpProjectId: Long?
          if (_stmt.isNull(_columnIndexOfProjectId)) {
            _tmpProjectId = null
          } else {
            _tmpProjectId = _stmt.getLong(_columnIndexOfProjectId)
          }
          val _tmpPosition: Int
          _tmpPosition = _stmt.getLong(_columnIndexOfPosition).toInt()
          _item = TaskEntity(_tmpId,_tmpTitle,_tmpDone,_tmpDay,_tmpTimeMinutes,_tmpDurationMinutes,_tmpProjectId,_tmpPosition)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun `get`(id: Long): TaskEntity? {
    val _sql: String = "SELECT * FROM tasks WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfDone: Int = getColumnIndexOrThrow(_stmt, "done")
        val _columnIndexOfDay: Int = getColumnIndexOrThrow(_stmt, "day")
        val _columnIndexOfTimeMinutes: Int = getColumnIndexOrThrow(_stmt, "timeMinutes")
        val _columnIndexOfDurationMinutes: Int = getColumnIndexOrThrow(_stmt, "durationMinutes")
        val _columnIndexOfProjectId: Int = getColumnIndexOrThrow(_stmt, "projectId")
        val _columnIndexOfPosition: Int = getColumnIndexOrThrow(_stmt, "position")
        val _result: TaskEntity?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpDone: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfDone).toInt()
          _tmpDone = _tmp != 0
          val _tmpDay: LocalDate?
          val _tmp_1: String?
          if (_stmt.isNull(_columnIndexOfDay)) {
            _tmp_1 = null
          } else {
            _tmp_1 = _stmt.getText(_columnIndexOfDay)
          }
          _tmpDay = __dateConverters.toDate(_tmp_1)
          val _tmpTimeMinutes: Int?
          if (_stmt.isNull(_columnIndexOfTimeMinutes)) {
            _tmpTimeMinutes = null
          } else {
            _tmpTimeMinutes = _stmt.getLong(_columnIndexOfTimeMinutes).toInt()
          }
          val _tmpDurationMinutes: Int?
          if (_stmt.isNull(_columnIndexOfDurationMinutes)) {
            _tmpDurationMinutes = null
          } else {
            _tmpDurationMinutes = _stmt.getLong(_columnIndexOfDurationMinutes).toInt()
          }
          val _tmpProjectId: Long?
          if (_stmt.isNull(_columnIndexOfProjectId)) {
            _tmpProjectId = null
          } else {
            _tmpProjectId = _stmt.getLong(_columnIndexOfProjectId)
          }
          val _tmpPosition: Int
          _tmpPosition = _stmt.getLong(_columnIndexOfPosition).toInt()
          _result = TaskEntity(_tmpId,_tmpTitle,_tmpDone,_tmpDay,_tmpTimeMinutes,_tmpDurationMinutes,_tmpProjectId,_tmpPosition)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun maxPosition(): Int {
    val _sql: String = "SELECT COALESCE(MAX(position), -1) FROM tasks"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun delete(id: Long) {
    val _sql: String = "DELETE FROM tasks WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAll() {
    val _sql: String = "DELETE FROM tasks"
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
