package app.firstyou.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.NOTE_LIMIT
import app.firstyou.todo.data.Project
import app.firstyou.todo.data.Tag
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.formatTime
import app.firstyou.todo.data.palette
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
    onAdd: (String, LocalDate?, Long?, String, Set<Long>) -> Unit,
    onCreateTag: (String, Int, (Tag) -> Unit) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onRecolor: (Tag, Int) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf(initialProject) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var extra by remember { mutableStateOf(listOf<Tag>()) }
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
        Text(
            text = initialDay?.let { "Para el ${dayHeading(it).replaceFirstChar { letter -> letter.lowercase() }}" } ?: "Sin fecha",
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
        Text("Proyecto", modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip("Bandeja", projectId == null) { projectId = null }
            projects.forEach { project ->
                DayChip(project.name, projectId == project.id) { projectId = project.id }
            }
        }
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
        TextButton(
            onClick = { onAdd(text, initialDay, projectId, notes, selected) },
            modifier = Modifier.padding(top = 8.dp),
        ) { Text("Agregar") }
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
    onSave: (TaskItem) -> Unit,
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
    var selected by remember(task.id) { mutableStateOf(task.tags.map { it.id }.toSet()) }
    var extra by remember(task.id) { mutableStateOf<List<Tag>>(emptyList()) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    picking = false
                }) { Text("Elegir") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar") } },
        ) { DatePicker(state = state) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Borrar tarea") },
            text = { Text("Esta tarea se borra de este teléfono.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
    fun known(more: List<Tag> = extra): List<Tag> = (tags + more).distinctBy { it.id }
    fun publish(selection: Set<Long> = selected, more: List<Tag> = extra) {
        onSave(
            task.copy(
                title = title.trim(),
                notes = notes.take(NOTE_LIMIT),
                day = day,
                timeMinutes = parseClock(time),
                durationMinutes = duration.toIntOrNull()?.takeIf { it > 0 },
                projectId = projectId,
                tags = known(more).filter { it.id in selection },
            ),
        )
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        OutlinedTextField(value = title, onValueChange = { title = it; publish() }, modifier = Modifier.fillMaxWidth(), label = { Text("Título") })
        Text("Día", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip("Sin fecha", day == null) { day = null; publish() }
            DayChip("Hoy", day == LocalDate.now()) { day = LocalDate.now(); publish() }
            DayChip("Mañana", day == LocalDate.now().plusDays(1)) { day = LocalDate.now().plusDays(1); publish() }
            DayChip("Elegir", false) { picking = true }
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
        Text("Proyecto", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip("Bandeja", projectId == null) { projectId = null; publish() }
            projects.forEach { project ->
                DayChip(project.name, projectId == project.id) { projectId = project.id; publish() }
            }
        }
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
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Borrar") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    var color by remember { mutableStateOf(palette.first()) }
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
    HorizontalDivider(Modifier.padding(top = 16.dp, bottom = 12.dp))
    Text("Etiquetas")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        tags.filter { it.id in selected }.forEach { tag ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(tag.color)))
                Text(tag.name, modifier = Modifier.padding(horizontal = 6.dp))
                Text(
                    text = "×",
                    modifier = Modifier.padding(horizontal = 4.dp).clickable { onChange(selected - tag.id) },
                )
            }
        }
        TextButton(onClick = { open = !open }) { Text(if (open) "Cerrar" else "+") }
    }
    if (open) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(10.dp),
        ) {
            if (tags.isEmpty()) {
                Text("Todavía no hay etiquetas", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            tags.forEach { tag ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .padding(end = 8.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(tag.color))
                            .clickable { painting = if (painting == tag.id) null else tag.id },
                    )
                    Text(
                        text = tag.name,
                        modifier = Modifier.weight(1f).clickable {
                            if (tag.id !in selected) onChange(selected + tag.id)
                        },
                    )
                    if (tag.id !in selected) {
                        TextButton(onClick = { onChange(selected + tag.id) }) { Text("Usar") }
                    }
                    TextButton(onClick = { dropping = tag }) { Text("Eliminar") }
                }
            }
            tags.find { it.id == painting }?.let { tag ->
                Text("Color de ${tag.name}", modifier = Modifier.padding(top = 4.dp))
                ColorDots(tag.color) { onRecolor(tag, it) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) Text("Nueva", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            inner()
                        }
                    },
                )
                TextButton(onClick = {
                    val next = name.trim()
                    if (next.isEmpty()) return@TextButton
                    name = ""
                    onCreate(next, color)
                }) { Text("Crear") }
            }
            ColorDots(color) { color = it }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorDots(selected: Int, onPick: (Int) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 6.dp),
    ) {
        palette.forEach { color ->
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(color))
                    .border(
                        width = if (color == selected) 3.dp else 1.dp,
                        color = if (color == selected) Color.White else Color(0x33000000),
                        shape = CircleShape,
                    )
                    .clickable { onPick(color) },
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
