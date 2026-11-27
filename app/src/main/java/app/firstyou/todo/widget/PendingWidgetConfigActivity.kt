package app.firstyou.todo.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import app.firstyou.todo.ui.theme.FirstTodoTheme
import kotlinx.coroutines.launch

class PendingWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        setContent {
            FirstTodoTheme(dark = true, accent = Color(0xFFD0BCFF)) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .background(Color(0xFF121212))
                        .navigationBarsPadding()
                        .padding(20.dp),
                ) {
                    TextButton(
                        onClick = { finish() },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFF2F2F2)),
                    ) { Text("Cancelar") }
                    Text(
                        text = "Pendientes",
                        color = Color(0xFFF2F2F2),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        text = "Muestra las tareas sin hacer de hoy y de mañana. El recuadro se estira en la pantalla principal.",
                        color = Color(0xFFC8C8C8),
                    )
                    Spacer(Modifier.size(20.dp))
                    Button(
                        onClick = { save(appWidgetId) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Guardar") }
                }
            }
        }
    }

    private fun save(appWidgetId: Int) {
        WidgetPrefs.save(this, appWidgetId)
        lifecycleScope.launch {
            val glanceId = try {
                GlanceAppWidgetManager(this@PendingWidgetConfigActivity).getGlanceIdBy(appWidgetId)
            } catch (_: Exception) {
                null
            }
            if (glanceId != null) PendingWidget().update(this@PendingWidgetConfigActivity, glanceId)
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
