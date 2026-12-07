package app.firstyou.todo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.firstyou.todo.AppContainer
import app.firstyou.todo.data.AppSettings
import app.firstyou.todo.data.DeviceCalendar
import app.firstyou.todo.data.PhoneCalendar
import app.firstyou.todo.data.Project
import app.firstyou.todo.data.Settings
import app.firstyou.todo.data.Tag
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.TaskRepository
import app.firstyou.todo.data.decodeBackup
import app.firstyou.todo.data.encodeBackup
import app.firstyou.todo.data.mirrorsToCalendar
import app.firstyou.todo.data.parseQuickAdd
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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
    private val calendar: PhoneCalendar,
) : ViewModel() {
    private val _state = MutableStateFlow(TodoUi())
    val state: StateFlow<TodoUi> = _state
    private val calendarLock = Mutex()
    private val copyLock = Mutex()
    private val linkedEvents = HashMap<Long, String>()
    private var repaired = false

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
        viewModelScope.launch {
            _state.collect { state ->
                val id = state.settings.calendarId ?: return@collect
                if (state.loading || repaired) return@collect
                repaired = true
                copyDatedTasks(id, announce = false)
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

    fun addQuick(
        raw: String,
        day: LocalDate?,
        projectId: Long?,
        notes: String = "",
        tagIds: Set<Long> = emptySet(),
        onCalendar: Boolean = false,
    ) {
        val parsed = parseQuickAdd(raw)
        if (parsed.title.isBlank()) {
            _state.update { it.copy(notice = "Escribe un título") }
            return
        }
        viewModelScope.launch {
            val id = repository.addTask(parsed, day, projectId, notes, tagIds)
            val calendarId = _state.value.settings.calendarId
            if (id != 0L && onCalendar && mirrorsToCalendar(false, day, LocalDate.now()) && calendarId != null) {
                val created = repository.one(id)
                if (created != null) {
                    val linked = mirror(calendarId, created, onCalendar = true, create = true)
                    repository.setCalendarEvent(id, linked.calendarEventId)
                }
            }
            _state.update { it.copy(quick = false) }
        }
    }

    fun openTask(id: Long) {
        _state.update { it.copy(editingId = id) }
    }

    fun closeTask() {
        _state.update { it.copy(editingId = null) }
    }

    fun saveTask(task: TaskItem, onCalendar: Boolean) {
        if (task.title.isBlank()) return
        viewModelScope.launch {
            val calendarId = _state.value.settings.calendarId
            val show = onCalendar && mirrorsToCalendar(task.done, task.day, LocalDate.now())
            val linked = if (calendarId == null) task else mirror(calendarId, task, show, create = show)
            repository.update(linked)
        }
    }

    fun toggle(task: TaskItem) {
        viewModelScope.launch {
            repository.toggle(task.id)
            val calendarId = _state.value.settings.calendarId ?: return@launch
            val done = !task.done
            val show = mirrorsToCalendar(done, task.day, LocalDate.now())
            if (task.calendarEventId == null && !show) return@launch
            val linked = mirror(calendarId, task.copy(done = done), show, create = show)
            if (linked.calendarEventId != task.calendarEventId) {
                repository.setCalendarEvent(task.id, linked.calendarEventId)
            }
        }
    }

    fun place(task: TaskItem, day: LocalDate) {
        viewModelScope.launch {
            repository.place(task.id, day)
            val calendarId = _state.value.settings.calendarId ?: return@launch
            if (task.day == day) return@launch
            val moved = task.copy(day = day)
            val show = mirrorsToCalendar(task.done, day, LocalDate.now())
            val linked = mirror(calendarId, moved, show, create = show)
            if (linked.calendarEventId != task.calendarEventId) {
                repository.setCalendarEvent(task.id, linked.calendarEventId)
            }
        }
    }

    fun createTag(name: String, color: Int, then: (Tag) -> Unit) {
        viewModelScope.launch {
            repository.createTag(name, color)?.let(then)
        }
    }

    fun recolorTag(tag: Tag, color: Int) {
        viewModelScope.launch {
            val affected = _state.value.tasks.filter { task -> task.tags.any { it.id == tag.id } }.map { it.id }
            repository.recolorTag(tag.id, color)
            refreshCalendar(affected)
        }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch {
            val affected = _state.value.tasks.filter { task -> task.tags.any { it.id == id } }.map { it.id }
            repository.deleteTag(id)
            refreshCalendar(affected)
        }
    }

    private suspend fun refreshCalendar(ids: List<Long>) {
        val calendarId = _state.value.settings.calendarId ?: return
        val today = LocalDate.now()
        for (id in ids) {
            val task = repository.one(id) ?: continue
            val show = mirrorsToCalendar(task.done, task.day, today)
            if (!show && task.calendarEventId == null) continue
            val linked = mirror(calendarId, task, show, create = false)
            if (linked.calendarEventId != task.calendarEventId) {
                repository.setCalendarEvent(id, linked.calendarEventId)
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            val task = _state.value.tasks.find { it.id == id }
            val calendarId = _state.value.settings.calendarId
            if (task?.calendarEventId != null && calendarId != null) {
                mirror(calendarId, task, onCalendar = false, create = false)
            }
            repository.delete(id)
            linkedEvents.remove(id)
            _state.update { it.copy(editingId = null) }
        }
    }

    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repository.reorder(ids) }
    }

    fun addList(name: String, color: Int) {
        viewModelScope.launch { repository.addProject(name, color) }
    }

    fun saveList(id: Long, name: String, color: Int) {
        viewModelScope.launch {
            val affected = _state.value.tasks.filter { it.projectId == id }.map { it.id }
            repository.updateProject(id, name, color)
            refreshCalendar(affected)
        }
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

    fun disableCalendar() {
        viewModelScope.launch { settings.setCalendarOn(false) }
    }

    fun chooseCalendar(id: Long) {
        viewModelScope.launch {
            settings.setCalendarId(id)
            copyDatedTasks(id, announce = true)
        }
    }

    suspend fun phoneCalendars(): List<DeviceCalendar> = withContext(Dispatchers.IO) {
        calendar.writableCalendars()
    }

    private suspend fun copyDatedTasks(calendarId: Long, announce: Boolean) {
        copyLock.withLock {
            val today = LocalDate.now()
            val tasks = _state.value.tasks.sortedBy { !mirrorsToCalendar(it.done, it.day, today) }
            var failed = false
            var copied = 0
            for (task in tasks) {
                val show = mirrorsToCalendar(task.done, task.day, today)
                val linked = mirror(calendarId, task, show, create = show && announce)
                if (linked.calendarEventId != task.calendarEventId) {
                    repository.setCalendarEvent(task.id, linked.calendarEventId)
                }
                if (show && linked.calendarEventId == null) failed = true
                if (show && linked.calendarEventId != null) copied++
            }
            settings.setCalendarCopied(true)
            if (!announce || failed) return
            val notice = if (copied == 0) {
                "Ninguna tarea pendiente tiene un día de hoy o después, así que no hay nada que copiar."
            } else {
                "Las tareas de hoy y de los próximos días ya están en el calendario."
            }
            _state.update { it.copy(notice = notice) }
        }
    }

    private suspend fun mirror(calendarId: Long, task: TaskItem, onCalendar: Boolean, create: Boolean): TaskItem {
        return calendarLock.withLock {
            val remembered = _state.value.tasks.find { it.id == task.id }?.calendarEventId
            val known = task.calendarEventId ?: remembered ?: linkedEvents[task.id]
            val source = task.copy(calendarEventId = known)
            val linked = try {
                withContext(Dispatchers.IO) { calendar.sync(calendarId, source, onCalendar, create) }
            } catch (_: Exception) {
                _state.update { it.copy(notice = "No se pudo actualizar el calendario") }
                source
            }
            val eventId = linked.calendarEventId
            if (eventId == null) linkedEvents.remove(task.id) else linkedEvents[task.id] = eventId
            linked
        }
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
                    return TodoViewModel(container.repository, container.settings, container.calendar) as T
                }
            }
        }
    }
}
