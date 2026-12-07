package app.firstyou.todo

import android.app.Application
import androidx.room.Room
import app.firstyou.todo.data.AppSettings
import app.firstyou.todo.data.PhoneCalendar
import app.firstyou.todo.data.TaskRepository
import app.firstyou.todo.data.local.AppDatabase
import app.firstyou.todo.data.local.Migration1To2
import app.firstyou.todo.data.local.Migration2To3
import app.firstyou.todo.widget.refreshPendingWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TodoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(this, AppDatabase::class.java, "first_todo.db")
            .addMigrations(Migration1To2, Migration2To3)
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val repository = TaskRepository(database) {
            scope.launch { refreshPendingWidgets(this@TodoApp) }
        }
        container = AppContainer(repository, AppSettings(this), PhoneCalendar(this))
    }
}

class AppContainer(
    val repository: TaskRepository,
    val settings: AppSettings,
    val calendar: PhoneCalendar,
)
