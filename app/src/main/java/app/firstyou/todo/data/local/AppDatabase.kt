package app.firstyou.todo.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.LocalDate

class DateConverters {
    @TypeConverter
    fun fromDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
}

@Database(
    entities = [ProjectEntity::class, TagEntity::class, TaskEntity::class, TaskTagEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(DateConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projects(): ProjectDao
    abstract fun tags(): TagDao
    abstract fun tasks(): TaskDao
    abstract fun taskTags(): TaskTagDao
}
