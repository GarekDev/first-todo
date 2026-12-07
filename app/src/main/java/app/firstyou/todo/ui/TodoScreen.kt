package app.firstyou.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.MARK_PURPLE
import app.firstyou.todo.data.eventColors
import app.firstyou.todo.data.snapColor
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.inboxTasks
import app.firstyou.todo.data.projectTasks
import app.firstyou.todo.data.searchTasks
import app.firstyou.todo.data.tagTasks
import app.firstyou.todo.data.tasksForDay
import androidx.compose.ui.graphics.Color
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(state: TodoUi, viewModel: TodoViewModel) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var editingList by remember { mutableStateOf(false) }
    LaunchedEffect(state.place, state.projectId) {
        if (state.place != Place.PROJECT) editingList = false
    }
    LaunchedEffect(state.drawer) {
        if (state.drawer && drawerState.isClosed) drawerState.open()
        if (!state.drawer && drawerState.isOpen) drawerState.close()
    }
    LaunchedEffect(drawerState.currentValue) {
        val open = drawerState.currentValue == DrawerValue.Open
        if (open != state.drawer) viewModel.drawer(open)
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = { AppDrawer(state, viewModel) },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { BottomBar(state, viewModel) },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (state.place != Place.PLANNER) {
                    val list = if (state.place == Place.PROJECT) {
                        state.projects.find { it.id == state.projectId }
                    } else {
                        null
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = screenTitle(state),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = list?.let { Color(snapColor(it.color)) } ?: Color.Unspecified,
                            modifier = Modifier.weight(1f),
                        )
                        if (list != null) {
                            IconButton(onClick = { editingList = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Editar lista", tint = Color(snapColor(list.color)))
                            }
                        }
                    }
                }
                if (state.loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    Board(state, viewModel, Modifier.weight(1f))
                }
            }
        }
    }
    if (state.quick) {
        ModalBottomSheet(onDismissRequest = viewModel::closeQuick) {
            QuickAddSheet(
                projects = state.projects,
                tags = state.tags,
                initialDay = state.quickDay,
                initialProject = state.quickProject,
                showDay = state.place != Place.PLANNER,
                calendarReady = state.settings.calendarOn && state.settings.calendarId != null,
                onAdd = { text, day, project, notes, tagIds, onCalendar ->
                    viewModel.addQuick(text, day, project, notes, tagIds, onCalendar)
                },
                onCreateTag = viewModel::createTag,
                onDeleteTag = viewModel::deleteTag,
                onRecolor = viewModel::recolorTag,
            )
        }
    }
    val editing = state.tasks.find { it.id == state.editingId }
    if (editing != null) {
        ModalBottomSheet(onDismissRequest = viewModel::closeTask) {
            TaskDetailSheet(
                editing,
                state.projects,
                state.tags,
                state.settings.calendarOn && state.settings.calendarId != null,
                viewModel::saveTask,
                { viewModel.delete(editing.id) },
                viewModel::createTag,
                viewModel::recolorTag,
                viewModel::deleteTag,
            )
        }
    }
    val listEditor = state.projects.find { it.id == state.projectId }?.takeIf {
        editingList && state.place == Place.PROJECT
    }
    if (listEditor != null) {
        ModalBottomSheet(onDismissRequest = { editingList = false }) {
            EditListSheet(listEditor.name, listEditor.color) { name, color ->
                viewModel.saveList(listEditor.id, name, color)
                editingList = false
            }
        }
    }
    state.notice?.let { text ->
        AlertDialog(
            onDismissRequest = viewModel::clearNotice,
            title = { Text("First To-Do") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = viewModel::clearNotice) { Text("Listo") } },
        )
    }
}

@Composable
private fun Board(state: TodoUi, viewModel: TodoViewModel, modifier: Modifier) {
    when (state.place) {
        Place.PLANNER -> PlannerPane(
            focus = state.plannerDay,
            tasks = state.tasks,
            onPick = viewModel::selectPlanner,
            onFocus = viewModel::focusPlanner,
            onAdd = { viewModel.openQuick(it, null) },
            onToggle = viewModel::toggle,
            onOpen = { viewModel.openTask(it.id) },
            onReorder = viewModel::reorder,
            onPlace = viewModel::place,
            modifier = modifier,
        )
        Place.CALENDAR -> CalendarPane(
            month = state.month,
            selected = state.calendarDay,
            tasks = state.tasks,
            onShift = viewModel::shiftMonth,
            onPick = viewModel::selectCalendar,
            onToggle = viewModel::toggle,
            onOpen = { viewModel.openTask(it.id) },
            onReorder = viewModel::reorder,
            onPlace = viewModel::place,
            modifier = modifier,
        )
        Place.SETTINGS -> Column(modifier.verticalScroll(rememberScrollState())) {
            SettingsPane(
                settings = state.settings,
                onDark = viewModel::setDark,
                onAccent = viewModel::setAccent,
                onCapacity = viewModel::setCapacity,
                onCalendarOff = viewModel::disableCalendar,
                onCalendarId = viewModel::chooseCalendar,
                loadCalendars = viewModel::phoneCalendars,
                exportJson = viewModel::exportJson,
                onImport = viewModel::importJson,
            )
        }
        Place.SEARCH -> Column(modifier) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::query,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                placeholder = { Text("Buscar") },
                singleLine = true,
            )
            TaskList(
                tasks = searchTasks(state.tasks, state.query),
                empty = if (state.query.isBlank()) "Escribe para buscar" else "Sin tareas",
                onToggle = viewModel::toggle,
                onOpen = { viewModel.openTask(it.id) },
                onReorder = viewModel::reorder,
                onPlace = viewModel::place,
                modifier = Modifier.weight(1f),
            )
        }
        else -> TaskList(
            tasks = listed(state),
            empty = "Sin tareas",
            onToggle = viewModel::toggle,
            onOpen = { viewModel.openTask(it.id) },
            onReorder = viewModel::reorder,
            onPlace = viewModel::place,
            modifier = modifier,
        )
    }
}

private fun listed(state: TodoUi): List<TaskItem> = when (state.place) {
    Place.TODAY -> tasksForDay(state.tasks, LocalDate.now())
    Place.INBOX -> inboxTasks(state.tasks)
    Place.PROJECT -> state.projectId?.let { projectTasks(state.tasks, it) }.orEmpty()
    Place.TAG -> state.tagId?.let { tagTasks(state.tasks, it) }.orEmpty()
    else -> emptyList()
}

private fun screenTitle(state: TodoUi): String = when (state.place) {
    Place.TODAY -> "Hoy"
    Place.INBOX -> "Bandeja de entrada"
    Place.PLANNER -> monthTitle(state.plannerDay)
    Place.CALENDAR -> "Calendario"
    Place.SEARCH -> "Buscar"
    Place.SETTINGS -> "Ajustes"
    Place.PROJECT -> state.projects.find { it.id == state.projectId }?.name ?: "Lista"
    Place.TAG -> state.tags.find { it.id == state.tagId }?.let { "#${it.name}" } ?: "Etiqueta"
}

@Composable
private fun EditListSheet(name: String, color: Int, onSave: (String, Int) -> Unit) {
    var nextName by remember { mutableStateOf(name) }
    var nextColor by remember { mutableStateOf(color) }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text("Editar lista", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = nextName,
            onValueChange = { nextName = it },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            label = { Text("Nombre") },
            singleLine = true,
        )
        Text("Color", modifier = Modifier.padding(top = 16.dp))
        EventColorDots(nextColor) { nextColor = it }
        SheetButton("Guardar") {
            if (nextName.isBlank()) return@SheetButton
            onSave(nextName.trim(), nextColor)
        }
    }
}

@Composable
private fun AppDrawer(state: TodoUi, viewModel: TodoViewModel) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(eventColors.first().color) }
    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("Crear lista") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nombre") },
                        singleLine = true,
                    )
                    EventColorDots(color) { color = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isBlank()) return@TextButton
                    viewModel.addList(name, color)
                    name = ""
                    color = eventColors.first().color
                    creating = false
                }) { Text("Crear") }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Cancelar") } },
        )
    }
    ModalDrawerSheet {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 28.dp),
        ) {
            Text(
                "Listas",
                modifier = Modifier.padding(start = 12.dp, bottom = 12.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Button(
                onClick = { creating = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp),
            ) { Text("Crear lista") }
            if (state.projects.isEmpty()) {
                Text(
                    "Todavía no hay listas",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.projects.forEach { project ->
                val pending = state.tasks.count { it.projectId == project.id && !it.done }
                val countLabel = if (pending == 1) "1 pendiente" else "$pending pendientes"
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { viewModel.openProject(project.id) }
                        .semantics { contentDescription = "${project.name}, $countLabel" }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(snapColor(project.color))),
                    )
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(project.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            countLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            DrawerLine("Bandeja") { viewModel.go(Place.INBOX) }
            DrawerLine("Buscar") { viewModel.go(Place.SEARCH) }
            DrawerLine("Ajustes") { viewModel.go(Place.SETTINGS) }
        }
    }
}

@Composable
private fun DrawerLine(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun BottomBar(state: TodoUi, viewModel: TodoViewModel) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarItem(Icons.Outlined.Today, "Hoy", state.place == Place.TODAY) { viewModel.go(Place.TODAY) }
            BarItem(Icons.Outlined.ViewAgenda, "Planificador", state.place == Place.PLANNER) { viewModel.go(Place.PLANNER) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Surface(
                    onClick = viewModel::openQuickFromBar,
                    shape = CircleShape,
                    color = Color(MARK_PURPLE),
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = "Agregar", tint = Color.White)
                    }
                }
            }
            BarItem(Icons.Outlined.CalendarMonth, "Calendario", state.place == Place.CALENDAR) { viewModel.go(Place.CALENDAR) }
            BarItem(Icons.AutoMirrored.Outlined.FormatListBulleted, "Listas", state.drawer || state.place == Place.PROJECT) {
                viewModel.drawer(true)
            }
        }
    }
}

@Composable
private fun RowScope.BarItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .weight(1f)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
