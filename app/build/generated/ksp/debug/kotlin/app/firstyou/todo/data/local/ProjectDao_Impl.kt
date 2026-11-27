package app.firstyou.todo.`data`.local

import androidx.room.EntityDeleteOrUpdateAdapter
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
public class ProjectDao_Impl(
  __db: RoomDatabase,
) : ProjectDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfProjectEntity: EntityInsertAdapter<ProjectEntity>

  private val __updateAdapterOfProjectEntity: EntityDeleteOrUpdateAdapter<ProjectEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfProjectEntity = object : EntityInsertAdapter<ProjectEntity>() {
      protected override fun createQuery(): String = "INSERT OR ABORT INTO `projects` (`id`,`name`,`color`,`position`) VALUES (nullif(?, 0),?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ProjectEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.name)
        statement.bindLong(3, entity.color.toLong())
        statement.bindLong(4, entity.position.toLong())
      }
    }
    this.__updateAdapterOfProjectEntity = object : EntityDeleteOrUpdateAdapter<ProjectEntity>() {
      protected override fun createQuery(): String = "UPDATE OR ABORT `projects` SET `id` = ?,`name` = ?,`color` = ?,`position` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: ProjectEntity) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.name)
        statement.bindLong(3, entity.color.toLong())
        statement.bindLong(4, entity.position.toLong())
        statement.bindLong(5, entity.id)
      }
    }
  }

  public override suspend fun insert(project: ProjectEntity): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfProjectEntity.insertAndReturnId(_connection, project)
    _result
  }

  public override suspend fun update(project: ProjectEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfProjectEntity.handle(_connection, project)
  }

  public override fun observe(): Flow<List<ProjectEntity>> {
    val _sql: String = "SELECT * FROM projects ORDER BY position ASC, id ASC"
    return createFlow(__db, false, arrayOf("projects")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfColor: Int = getColumnIndexOrThrow(_stmt, "color")
        val _columnIndexOfPosition: Int = getColumnIndexOrThrow(_stmt, "position")
        val _result: MutableList<ProjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ProjectEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpColor: Int
          _tmpColor = _stmt.getLong(_columnIndexOfColor).toInt()
          val _tmpPosition: Int
          _tmpPosition = _stmt.getLong(_columnIndexOfPosition).toInt()
          _item = ProjectEntity(_tmpId,_tmpName,_tmpColor,_tmpPosition)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun all(): List<ProjectEntity> {
    val _sql: String = "SELECT * FROM projects ORDER BY position ASC, id ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfColor: Int = getColumnIndexOrThrow(_stmt, "color")
        val _columnIndexOfPosition: Int = getColumnIndexOrThrow(_stmt, "position")
        val _result: MutableList<ProjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ProjectEntity
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpColor: Int
          _tmpColor = _stmt.getLong(_columnIndexOfColor).toInt()
          val _tmpPosition: Int
          _tmpPosition = _stmt.getLong(_columnIndexOfPosition).toInt()
          _item = ProjectEntity(_tmpId,_tmpName,_tmpColor,_tmpPosition)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun maxPosition(): Int {
    val _sql: String = "SELECT COALESCE(MAX(position), -1) FROM projects"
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

  public override suspend fun deleteAll() {
    val _sql: String = "DELETE FROM projects"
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
