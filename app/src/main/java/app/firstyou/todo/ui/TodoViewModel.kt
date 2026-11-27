package app.firstyou.todo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.firstyou.todo.AppContainer
import app.firstyou.todo.data.AppSettings
import app.firstyou.todo.data.Project
import app.firstyou.todo.data.Settings
import app.firstyou.todo.data.Tag
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.TaskRepository
import app.firstyou.todo.data.decodeBackup
import app.firstyou.todo.data.encodeBackup
import app.firstyou.todo.data.parseQuickAdd
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Place { TODAY, INBOX, PLANNER, CALENDAR, SEARCH, SETTINGS, PROJECT, TAG }

data class TodoUi(
    val loading: Boolean = true,
    val place: Place = Place.TODAY,
    val tasks: List<TaskItem> = emptyList(),
    val projects: List<Project> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val drawer: Boolean = false,
    val quick: Boolean = false,
    val quickDay: LocalDate? = LocalDate.now(),
    val quickProject: Long? = null,
    val editingId: Long? = null,
    val plannerDay: LocalDate = LocalDate.now(),
    val month: YearMonth = YearMonth.now(),
    val calendarDay: LocalDate = LocalDate.now(),
    val query: String = "",
    val projectId: Long? = null,
    val tagId: Long? = null,
    val settings: Settings = Settings(),
    val notice: String? = null,
)

class TodoViewModel(
    private val repository: TaskRepository,
    private val settings: AppSettings,
) : ViewModel() {
    private val _state = MutableStateFlow(TodoUi())
    val state: StateFlow<TodoUi> = _state

    init {
        viewModelScope.launch {
            repository.observe().collect { board ->
                _state.update {
                    it.copy(loading = false, tasks = board.tasks, projects = board.projects, tags = board.tags)
                }
            }
        }
        viewModelScope.launch {
            settings.flow.collect { value ->
                _state.update { it.copy(settings = value) }
            }
        }
    }

    fun go(place: Place) {
        _state.update { it.copy(place = place, drawer = false, projectId = null, tagId = null) }
    }

    fun openProject(id: Long) {
        _state.update { it.copy(place = Place.PROJECT, projectId = id, drawer = false) }
    }

    fun openTag(id: Long) {
        _state.update { it.copy(place = Place.TAG, tagId = id, drawer = false) }
    }

    fun drawer(open: Boolean) {
        _state.update { it.copy(drawer = open) }
    }

    fun selectPlanner(day: LocalDate) {
        _state.update { it.copy(plannerDay = day, place = Place.PLANNER) }
    }

    fun focusPlanner(day: LocalDate) {
        _state.update { if (it.plannerDay == day) it else it.copy(plannerDay = day) }
    }

    fun shiftMonth(by: Int) {
        _state.update { it.copy(month = it.month.plusMonths(by.toLong())) }
    }

    fun selectCalendar(day: LocalDate) {
        _state.update { it.copy(calendarDay = day, month = YearMonth.from(day), place = Place.CALENDAR) }
    }

    fun query(text: String) {
        _state.update { it.copy(query = text) }
    }

    fun openQuick(day: LocalDate?, projectId: Long?) {
        _state.update { it.copy(quick = true, quickDay = day, quickProject = projectId) }
    }

    fun openQuickFromBar() {
        val now = _state.value
        val day = when (now.place) {
            Place.PLANNER -> now.plannerDay
            Place.CALENDAR -> now.calendarDay
            Place.INBOX, Place.PROJECT -> null
            else -> LocalDate.now()
        }
        val project = if (now.place == Place.PROJECT) now.projectId else null
        openQuick(day, project)
    }

    fun closeQuick() {
        _state.update { it.copy(quick = false) }
    }

    fun addQuick(raw: String, day: LocalDate?, projectId: Long?, notes: String = "", tagIds: Set<Long> = emptySet()) {
        val parsed = parseQuickAdd(raw)
        if (parsed.title.isBlank()) {
            _state.update { it.copy(notice = "Escribe un título") }
            return
        }
        viewModelScope.launch {
            repository.addTask(parsed, day, projectId, notes, tagIds)
            _state.update { it.copy(quick = false) }
        }
    }

    fun openTask(id: Long) {
        _state.update { it.copy(editingId = id) }
    }

    fun closeTask() {
        _state.update { it.copy(editingId = null) }
    }

    fun saveTask(task: TaskItem) {
        if (task.title.isBlank()) return
        viewModelScope.launch { repository.update(task) }
    }

    fun toggle(task: TaskItem) {
        viewModelScope.launch { repository.toggle(task.id) }
    }

    fun place(task: TaskItem, day: LocalDate) {
        viewModelScope.launch { repository.place(task.id, day) }
    }

    fun createTag(name: String, color: Int, then: (Tag) -> Unit) {
        viewModelScope.launch {
            repository.createTag(name, color)?.let(then)
        }
    }

    fun recolorTag(tag: Tag, color: Int) {
        viewModelScope.launch { repository.recolorTag(tag.id, color) }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch { repository.deleteTag(id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            repository.delete(id)
            _state.update { it.copy(editingId = null) }
        }
    }

    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repository.reorder(ids) }
    }

    fun addProject(name: String) {
        viewModelScope.launch { repository.addProject(name) }
    }

    fun addTag(name: String) {
        viewModelScope.launch { repository.addTag(name) }
    }

    fun setDark(dark: Boolean) {
        viewModelScope.launch { settings.setDark(dark) }
    }

    fun setAccent(color: Int) {
        viewModelScope.launch { settings.setAccent(color) }
    }

    fun setCapacity(minutes: Int) {
        viewModelScope.launch { settings.setCapacity(minutes) }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null) }
    }

    suspend fun exportJson(): String = encodeBackup(repository.snapshot())

    fun importJson(raw: String) {
        val file = decodeBackup(raw)
        if (file == null) {
            _state.update { it.copy(notice = "Ese archivo no es una copia de First To-Do") }
            return
        }
        viewModelScope.launch {
            try {
                repository.replace(file)
                _state.update { it.copy(notice = "Lista restaurada") }
            } catch (_: Exception) {
                _state.update { it.copy(notice = "No se pudo importar") }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TodoViewModel(container.repository, container.settings) as T
                }
            }
        }
    }
}
