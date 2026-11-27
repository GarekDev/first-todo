package app.firstyou.todo.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.Settings
import app.firstyou.todo.data.palette
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPane(
    settings: Settings,
    onDark: (Boolean) -> Unit,
    onAccent: (Int) -> Unit,
    onCapacity: (Int) -> Unit,
    exportJson: suspend () -> String,
    onImport: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<String?>(null) }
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            palette.forEach { color ->
                Spacer(
                    Modifier
                        .size(32.dp)
                        .background(Color(color), CircleShape)
                        .border(
                            width = if (color == settings.accent) 3.dp else 1.dp,
                            color = if (color == settings.accent) MaterialTheme.colorScheme.onSurface else Color(0x33000000),
                            shape = CircleShape,
                        )
                        .clickable { onAccent(color) },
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
private fun RowSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
