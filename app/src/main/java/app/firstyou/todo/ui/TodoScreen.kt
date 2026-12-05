package app.firstyou.todo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.MARK_PURPLE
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
                    Text(
                        text = screenTitle(state),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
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
                onAdd = { text, day, project, notes, tagIds ->
                    viewModel.addQuick(text, day, project, notes, tagIds)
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
                viewModel::saveTask,
                { viewModel.delete(editing.id) },
                viewModel::createTag,
                viewModel::recolorTag,
                viewModel::deleteTag,
            )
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
    Place.PROJECT -> state.projects.find { it.id == state.projectId }?.name ?: "Proyecto"
    Place.TAG -> state.tags.find { it.id == state.tagId }?.let { "#${it.name}" } ?: "Etiqueta"
}

@Composable
private fun AppDrawer(state: TodoUi, viewModel: TodoViewModel) {
    var naming by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    if (naming != null) {
        AlertDialog(
            onDismissRequest = { naming = null },
            title = { Text(if (naming == "proyecto") "Proyecto" else "Etiqueta") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (naming == "proyecto") viewModel.addProject(name) else viewModel.addTag(name)
                    name = ""
                    naming = null
                }) { Text("Crear") }
            },
            dismissButton = { TextButton(onClick = { naming = null }) { Text("Cancelar") } },
        )
    }
    ModalDrawerSheet {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 28.dp),
        ) {
            DrawerLine("Hoy") { viewModel.go(Place.TODAY) }
            DrawerLine("Bandeja de entrada") { viewModel.go(Place.INBOX) }
            DrawerLine("Planificador") { viewModel.go(Place.PLANNER) }
            DrawerLine("Calendario") { viewModel.go(Place.CALENDAR) }
            Text("Proyectos", modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 4.dp), fontWeight = FontWeight.SemiBold)
            state.projects.forEach { project ->
                DrawerLine(project.name) { viewModel.openProject(project.id) }
            }
            TextButton(onClick = { name = ""; naming = "proyecto" }) { Text("+ Proyecto") }
            Text("Etiquetas", modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp), fontWeight = FontWeight.SemiBold)
            state.tags.forEach { tag ->
                DrawerLine("#${tag.name}") { viewModel.openTag(tag.id) }
            }
            TextButton(onClick = { name = ""; naming = "etiqueta" }) { Text("+ Etiqueta") }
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
            BarItem(Icons.Outlined.Menu, "Menú", state.drawer) { viewModel.drawer(true) }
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
