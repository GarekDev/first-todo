package app.firstyou.todo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.firstyou.todo.data.DeviceCalendar
import app.firstyou.todo.data.Settings
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsPane(
    settings: Settings,
    onDark: (Boolean) -> Unit,
    onAccent: (Int) -> Unit,
    onCapacity: (Int) -> Unit,
    onCalendarOff: () -> Unit,
    onCalendarId: (Long) -> Unit,
    loadCalendars: suspend () -> List<DeviceCalendar>,
    exportJson: suspend () -> String,
    onImport: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
    var calendars by remember { mutableStateOf<List<DeviceCalendar>>(emptyList()) }
    var looked by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    fun permitted(): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
        return read && write
    }
    fun applyCalendars(rows: List<DeviceCalendar>) {
        calendars = rows
        looked = true
    }
    fun refreshCalendars() {
        scope.launch {
            if (!permitted()) {
                denied = true
                looked = true
                return@launch
            }
            try {
                applyCalendars(loadCalendars())
            } catch (_: Exception) {
                calendars = emptyList()
                looked = true
                denied = !permitted()
            }
        }
    }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result[Manifest.permission.READ_CALENDAR] == true && result[Manifest.permission.WRITE_CALENDAR] == true
        sheet = true
        if (!granted) {
            denied = true
            looked = true
            onCalendarOff()
        } else {
            denied = false
            refreshCalendars()
        }
    }
    LaunchedEffect(settings.calendarId) {
        if (settings.calendarId != null && permitted()) refreshCalendars()
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                writeText(context.contentResolver, uri, exportJson())
            }
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pending = readText(context.contentResolver, uri)
    }
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Importar") },
            text = { Text("Esto sustituye las tareas de este teléfono.") },
            confirmButton = {
                TextButton(onClick = {
                    onImport(pending.orEmpty())
                    pending = null
                }) { Text("Sustituir") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancelar") } },
        )
    }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        RowSwitch("Tema oscuro", settings.dark, onDark)
        Text("Color", modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        EventColorDots(settings.accent, onAccent)
        val connected = calendars.find { it.id == settings.calendarId }
        fun openSheet() {
            if (permitted()) {
                sheet = true
                refreshCalendars()
            } else {
                askCalendar.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
            }
        }
        CalendarRow(
            subtitle = connected?.name ?: if (settings.calendarId != null) "Conectado" else "Apagado",
            checked = settings.calendarId != null || sheet,
            onChecked = { on -> if (on) openSheet() else onCalendarOff() },
            onOpen = ::openSheet,
        )
        if (sheet) {
            ModalBottomSheet(onDismissRequest = { sheet = false }) {
                CalendarSheet(
                    calendars = calendars,
                    selectedId = settings.calendarId,
                    looked = looked,
                    denied = denied,
                    onPick = { id ->
                        onCalendarId(id)
                        sheet = false
                    },
                    onDisconnect = {
                        onCalendarOff()
                        sheet = false
                    },
                    onAllow = {
                        askCalendar.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                    },
                )
            }
        }
        Text("Horas del día", modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(6, 8, 10).forEach { hours ->
                FilterChip(
                    selected = settings.capacityMinutes == hours * 60,
                    onClick = { onCapacity(hours * 60) },
                    label = { Text("${hours}h") },
                )
            }
        }
        Text(
            text = "La copia guarda tareas, proyectos y etiquetas. Importar sustituye lo que hay en este teléfono.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
        )
        Button(onClick = { exportFile.launch("first-todo-backup.json") }, modifier = Modifier.fillMaxWidth()) {
            Text("Exportar JSON")
        }
        Button(
            onClick = { importFile.launch(arrayOf("application/json", "text/plain")) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text("Importar JSON") }
    }
}

private fun writeText(resolver: android.content.ContentResolver, uri: Uri, text: String) {
    resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
}

private fun readText(resolver: android.content.ContentResolver, uri: Uri): String {
    return resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
}

@Composable
private fun CalendarRow(
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
            Text("Calendario")
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun CalendarSheet(
    calendars: List<DeviceCalendar>,
    selectedId: Long?,
    looked: Boolean,
    denied: Boolean,
    onPick: (Long) -> Unit,
    onDisconnect: () -> Unit,
    onAllow: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text("Calendario", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            text = "Elige uno. Las tareas que tienen día se copian ahí, y el interruptor de arriba lo apaga.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
        )
        when {
            denied -> {
                Text("Hace falta el permiso del calendario.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onAllow, modifier = Modifier.padding(top = 4.dp)) { Text("Dar permiso") }
            }
            !looked -> Text("Buscando calendarios…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            calendars.isEmpty() -> Text(
                "Este teléfono no tiene un calendario en el que se pueda escribir.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> Column(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp)),
            ) {
                calendars.forEachIndexed { index, calendar ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(calendar.id) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(calendar.name)
                            if (calendar.account.isNotBlank()) {
                                Text(calendar.account, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (calendar.id == selectedId) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        if (selectedId != null) {
            TextButton(onClick = onDisconnect, modifier = Modifier.padding(top = 12.dp)) { Text("Desconectar") }
        }
    }
}

@Composable
private fun RowSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
