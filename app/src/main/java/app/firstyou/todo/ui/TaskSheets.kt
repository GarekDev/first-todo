package app.firstyou.todo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.Project
import app.firstyou.todo.data.Tag
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.formatTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    projects: List<Project>,
    initialDay: LocalDate?,
    initialProject: Long?,
    onAdd: (String, LocalDate?, Long?) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var day by remember { mutableStateOf(initialDay) }
    var projectId by remember { mutableStateOf(initialProject) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text("Nueva tarea", modifier = Modifier.padding(bottom = 8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Un título de tarea #etiqueta @16:00") },
            singleLine = true,
        )
        Text("Día", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip("Sin fecha", day == null) { day = null }
            DayChip("Hoy", day == LocalDate.now()) { day = LocalDate.now() }
            DayChip("Mañana", day == LocalDate.now().plusDays(1)) { day = LocalDate.now().plusDays(1) }
            if (initialDay != null && initialDay != LocalDate.now() && initialDay != LocalDate.now().plusDays(1)) {
                DayChip(initialDay.dayOfMonth.toString(), day == initialDay) { day = initialDay }
            }
        }
        Text("Proyecto", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip("Bandeja", projectId == null) { projectId = null }
            projects.forEach { project ->
                DayChip(project.name, projectId == project.id) { projectId = project.id }
            }
        }
        TextButton(
            onClick = { onAdd(text, day, projectId) },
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
) {
    var title by remember(task.id) { mutableStateOf(task.title) }
    var day by remember(task.id) { mutableStateOf(task.day) }
    var time by remember(task.id) { mutableStateOf(task.timeMinutes?.let(::formatTime).orEmpty()) }
    var duration by remember(task.id) { mutableStateOf(task.durationMinutes?.toString().orEmpty()) }
    var projectId by remember(task.id) { mutableStateOf(task.projectId) }
    var selected by remember(task.id) { mutableStateOf(task.tags.map { it.id }.toSet()) }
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
    fun publish() {
        onSave(
            task.copy(
                title = title.trim(),
                day = day,
                timeMinutes = parseClock(time),
                durationMinutes = duration.toIntOrNull()?.takeIf { it > 0 },
                projectId = projectId,
                tags = tags.filter { it.id in selected },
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
        Text("Proyecto", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip("Bandeja", projectId == null) { projectId = null; publish() }
            projects.forEach { project ->
                DayChip(project.name, projectId == project.id) { projectId = project.id; publish() }
            }
        }
        Text("Etiquetas", modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tags.forEach { tag ->
                DayChip(tag.name, tag.id in selected) {
                    selected = if (tag.id in selected) selected - tag.id else selected + tag.id
                    publish()
                }
            }
        }
        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Borrar") }
    }
}

private fun parseClock(raw: String): Int? {
    val match = Regex("^(\\d{1,2})(?::(\\d{2}))?$").matchEntire(raw.trim()) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toIntOrNull() ?: 0
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}
