package app.firstyou.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.MARK_PURPLE
import app.firstyou.todo.data.NOTE_LIMIT
import app.firstyou.todo.data.Project
import app.firstyou.todo.data.Tag
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.eventColors
import app.firstyou.todo.data.formatTime
import app.firstyou.todo.data.snapColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    projects: List<Project>,
    tags: List<Tag>,
    initialDay: LocalDate?,
    initialProject: Long?,
    showDay: Boolean,
    calendarReady: Boolean,
    onAdd: (String, LocalDate?, Long?, String, Set<Long>, Boolean) -> Unit,
    onCreateTag: (String, Int, (Tag) -> Unit) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onRecolor: (Tag, Int) -> Unit,
) {
    val inList = initialProject != null
    var text by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var day by remember { mutableStateOf(initialDay) }
    var projectId by remember { mutableStateOf(initialProject) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var extra by remember { mutableStateOf(listOf<Tag>()) }
    var onCalendar by remember { mutableStateOf(true) }
    var picking by remember { mutableStateOf(false) }
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = state.selectedDateMillis
                    picking = false
                    if (chosen != null) day = Instant.ofEpochMilli(chosen).atZone(ZoneOffset.UTC).toLocalDate()
                }) { Text("Elegir") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar") } },
        ) { DatePicker(state = state) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text("Nueva tarea", modifier = Modifier.padding(bottom = 8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Un título @16:00") },
            singleLine = true,
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(NOTE_LIMIT) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("Nota") },
            supportingText = { Text("${notes.length}/$NOTE_LIMIT") },
            minLines = 2,
            maxLines = 4,
        )
        if (!inList) {
            TagSection(
                tags = (tags + extra).distinctBy { it.id },
                selected = selected,
                onChange = { selected = it },
                onCreate = { name, color ->
                    onCreateTag(name, color) { tag ->
                        extra = extra + tag
                        selected = selected + tag.id
                    }
                },
                onDelete = { id ->
                    extra = extra.filter { it.id != id }
                    selected = selected - id
                    onDeleteTag(id)
                },
                onRecolor = onRecolor,
            )
        }
        if (inList) {
            Text("Fecha de vencimiento", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayChip("Sin fecha", day == null) { day = null }
                DayChip("Hoy", day == LocalDate.now()) { day = LocalDate.now() }
                DayChip("Mañana", day == LocalDate.now().plusDays(1)) { day = LocalDate.now().plusDays(1) }
                DayChip("Elegir", false) { picking = true }
            }
        } else if (showDay) {
            Text(
                text = day?.let { "Para el ${dayHeading(it).replaceFirstChar { letter -> letter.lowercase() }}" } ?: "Sin fecha",
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }
        if (calendarReady && day != null) {
            CalendarSwitch("En el calendario", onCalendar) { onCalendar = it }
        }
        if (!inList) {
            Text("Lista", modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayChip("Bandeja", projectId == null) { projectId = null }
                projects.forEach { project ->
                    DayChip(project.name, projectId == project.id) { projectId = project.id }
                }
            }
        }
        SheetButton("Agregar") {
            onAdd(
                text,
                day,
                projectId,
                notes,
                if (inList) emptySet() else selected,
                onCalendar && calendarReady && day != null,
            )
        }
    }
}

@Composable
private fun CalendarSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun DayChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailSheet(
    task: TaskItem,
    projects: List<Project>,
    tags: List<Tag>,
    calendarReady: Boolean,
    onSave: (TaskItem, Boolean) -> Unit,
    onDelete: () -> Unit,
    onCreateTag: (String, Int, (Tag) -> Unit) -> Unit,
    onRecolor: (Tag, Int) -> Unit,
    onDeleteTag: (Long) -> Unit,
) {
    var title by remember(task.id) { mutableStateOf(task.title) }
    var notes by remember(task.id) { mutableStateOf(task.notes) }
    var day by remember(task.id) { mutableStateOf(task.day) }
    var time by remember(task.id) { mutableStateOf(task.timeMinutes?.let(::formatTime).orEmpty()) }
    var duration by remember(task.id) { mutableStateOf(task.durationMinutes?.toString().orEmpty()) }
    var projectId by remember(task.id) { mutableStateOf(task.projectId) }
    var onCalendar by remember(task.id) { mutableStateOf(task.calendarEventId != null) }
    var selected by remember(task.id) { mutableStateOf(task.tags.map { it.id }.toSet()) }
    var extra by remember(task.id) { mutableStateOf<List<Tag>>(emptyList()) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Borrar tarea") },
            text = { Text(if (onCalendar && calendarReady) "Esta tarea se borra de este teléfono y del calendario." else "Esta tarea se borra de este teléfono.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
    fun known(more: List<Tag> = extra): List<Tag> = (tags + more).distinctBy { it.id }
    fun publish(selection: Set<Long> = selected, more: List<Tag> = extra, listed: Boolean = onCalendar) {
        onSave(
            task.copy(
                title = title.trim(),
                notes = notes.take(NOTE_LIMIT),
                day = day,
                timeMinutes = parseClock(time),
                durationMinutes = duration.toIntOrNull()?.takeIf { it > 0 },
                projectId = projectId,
                tags = if (task.projectId != null) task.tags else known(more).filter { it.id in selection },
            ),
            listed && day != null && calendarReady,
        )
    }
    fun putDay(next: LocalDate) {
        val gained = day == null
        day = next
        if (gained && calendarReady) onCalendar = true
        publish()
    }
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = state.selectedDateMillis
                    picking = false
                    if (chosen != null) {
                        putDay(Instant.ofEpochMilli(chosen).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                }) { Text("Elegir") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar") } },
        ) { DatePicker(state = state) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        OutlinedTextField(value = title, onValueChange = { title = it; publish() }, modifier = Modifier.fillMaxWidth(), label = { Text("Título") })
        Text(
            if (task.projectId != null) "Fecha de vencimiento" else "Día",
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip("Sin fecha", day == null) {
                day = null
                onCalendar = false
                publish(listed = false)
            }
            DayChip("Hoy", day == LocalDate.now()) { putDay(LocalDate.now()) }
            DayChip("Mañana", day == LocalDate.now().plusDays(1)) { putDay(LocalDate.now().plusDays(1)) }
            DayChip("Elegir", false) { picking = true }
        }
        if (calendarReady && day != null) {
            CalendarSwitch("En el calendario", onCalendar) { checked ->
                onCalendar = checked
                publish(listed = checked)
            }
        }
        OutlinedTextField(
            value = time,
            onValueChange = { time = it; publish() },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("Hora") },
            placeholder = { Text("16:00") },
            singleLine = true,
        )
        OutlinedTextField(
            value = duration,
            onValueChange = { duration = it.filter(Char::isDigit); publish() },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("Duración en minutos") },
            singleLine = true,
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(NOTE_LIMIT); publish() },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("Nota") },
            supportingText = { Text("${notes.length}/$NOTE_LIMIT") },
            minLines = 2,
            maxLines = 4,
        )
        if (task.projectId == null) {
            TagSection(
                tags = known(),
                selected = selected,
                onChange = { next ->
                    selected = next
                    publish(next)
                },
                onCreate = { name, color ->
                    onCreateTag(name, color) { tag ->
                        val next = selected + tag.id
                        val more = extra + tag
                        selected = next
                        extra = more
                        publish(next, more)
                    }
                },
                onDelete = { id ->
                    val next = selected - id
                    val more = extra.filter { it.id != id }
                    selected = next
                    extra = more
                    publish(next, more)
                    onDeleteTag(id)
                },
                onRecolor = onRecolor,
            )
        }
        if (task.projectId == null) {
            Text("Lista", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayChip("Bandeja", projectId == null) { projectId = null; publish() }
                projects.forEach { project ->
                    DayChip(project.name, projectId == project.id) { projectId = project.id; publish() }
                }
            }
        }
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Borrar") }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TagSection(
    tags: List<Tag>,
    selected: Set<Long>,
    onChange: (Set<Long>) -> Unit,
    onCreate: (String, Int) -> Unit,
    onDelete: (Long) -> Unit,
    onRecolor: (Tag, Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(eventColors.first().color) }
    var painting by remember { mutableStateOf<Long?>(null) }
    var dropping by remember { mutableStateOf<Tag?>(null) }
    dropping?.let { tag ->
        AlertDialog(
            onDismissRequest = { dropping = null },
            title = { Text("Borrar etiqueta") },
            text = { Text("«${tag.name}» se quita de todas las tareas.") },
            confirmButton = {
                TextButton(onClick = {
                    dropping = null
                    onDelete(tag.id)
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { dropping = null }) { Text("Cancelar") } },
        )
    }
    Text("Etiquetas", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tags.filter { it.id in selected }.forEach { tag ->
            Row(
                Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(tag.color).copy(alpha = 0.22f))
                    .padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(Color(tag.color)))
                Text(tag.name, modifier = Modifier.padding(horizontal = 8.dp), color = Color(tag.color))
                IconButton(onClick = { onChange(selected - tag.id) }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Quitar ${tag.name}")
                }
            }
        }
        DayChip("+", false) { open = true }
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text("Etiquetas", style = MaterialTheme.typography.titleLarge)
                if (tags.isEmpty()) {
                    Text(
                        "Todavía no hay etiquetas",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                tags.forEach { tag ->
                    val on = tag.id in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { painting = if (painting == tag.id) null else tag.id },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(tag.color))
                                    .semantics { contentDescription = "Color de ${tag.name}" },
                            )
                        }
                        Text(
                            text = tag.name,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onChange(if (on) selected - tag.id else selected + tag.id)
                                }
                                .padding(vertical = 12.dp),
                        )
                        if (on) {
                            Icon(Icons.Filled.Check, contentDescription = "Asignada", tint = Color(tag.color))
                        }
                        IconButton(onClick = { dropping = tag }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Borrar ${tag.name}")
                        }
                    }
                    if (painting == tag.id) {
                        Text("Color de ${tag.name}", modifier = Modifier.padding(top = 4.dp))
                        EventColorDots(tag.color) { onRecolor(tag, it) }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nueva etiqueta") },
                    singleLine = true,
                )
                EventColorDots(color) { color = it }
                SheetButton("Crear") {
                    val next = name.trim()
                    if (next.isEmpty()) return@SheetButton
                    name = ""
                    onCreate(next, color)
                }
                SheetButton("Listo", filled = false) { open = false }
            }
        }
    }
}

@Composable
internal fun SheetButton(label: String, filled: Boolean = true, onClick: () -> Unit) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(16.dp)
    val color = if (filled) Color(MARK_PURPLE) else MaterialTheme.colorScheme.surfaceVariant
    val ink = if (filled) Color.White else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .heightIn(min = 52.dp)
            .then(
                if (filled) {
                    Modifier
                } else {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f), shape)
                },
            )
            .sheetTap {
                focus.clearFocus(force = true)
                keyboard?.hide()
                onClick()
            },
        shape = shape,
        color = color,
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, color = ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun Modifier.sheetTap(onClick: () -> Unit): Modifier = pointerInput(onClick) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
        down.consume()
        val start = down.position
        var moved = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if ((change.position - start).getDistance() > slop) moved = true
            if (!moved) change.consume()
            if (!change.pressed) {
                if (!moved) onClick()
                return@awaitEachGesture
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EventColorDots(selected: Int, onPick: (Int) -> Unit) {
    val chosen = snapColor(selected)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        eventColors.forEach { swatch ->
            val on = swatch.color == chosen
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(swatch.color))
                    .border(
                        width = if (on) 3.dp else 2.dp,
                        color = if (on) Color.White else Color.White.copy(alpha = 0.45f),
                        shape = CircleShape,
                    )
                    .semantics { contentDescription = swatch.name }
                    .clickable(onClickLabel = swatch.name) { onPick(swatch.color) },
            )
        }
    }
}

private fun parseClock(raw: String): Int? {
    val match = Regex("^(\\d{1,2})(?::(\\d{2}))?$").matchEntire(raw.trim()) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toIntOrNull() ?: 0
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}
