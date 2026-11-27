package app.firstyou.todo.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.firstyou.todo.MainActivity
import app.firstyou.todo.TodoApp
import app.firstyou.todo.data.widgetLines
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val TaskIdKey = ActionParameters.Key<Long>("taskId")
private val Card = Color(0xFF2C2C2C)
private val Ink = Color(0xFFF2F2F2)

object WidgetRefresh {
    val tick = MutableStateFlow(0)
    fun bump() {
        tick.value += 1
    }
}

class PendingWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = (context.applicationContext as TodoApp).container.repository
        val initial = withContext(Dispatchers.IO) { repository.observe().first() }
        provideContent {
            val data by repository.observe().collectAsState(initial)
            val tick by WidgetRefresh.tick.collectAsState(0)
            val today = remember(tick, data) { LocalDate.now() }
            val lines = remember(data, today) { widgetLines(data.tasks, today) }
            val metrics = LocalContext.current.resources.displayMetrics
            PendingContent(lines, metrics.density, metrics.densityDpi)
        }
    }
}

class PendingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PendingWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetPrefs.clear(context, appWidgetIds)
        super.onDeleted(context, appWidgetIds)
    }
}

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val taskId = parameters[TaskIdKey] ?: return
        val repository = (context.applicationContext as TodoApp).container.repository
        repository.setDone(taskId, true)
    }
}

suspend fun refreshPendingWidgets(context: Context) {
    WidgetRefresh.bump()
    PendingWidget().updateAll(context)
}

@androidx.compose.runtime.Composable
private fun PendingContent(
    lines: List<app.firstyou.todo.data.WidgetLine>,
    density: Float,
    densityDpi: Int,
) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Card))
            .cornerRadius(16.dp)
            .padding(14.dp),
    ) {
        Text(
            text = "Pendientes",
            style = TextStyle(color = ColorProvider(Ink), fontSize = 16.sp, fontWeight = FontWeight.Medium),
            modifier = GlanceModifier.clickable(openApp(context)),
        )
        lines.take(16).forEach { line ->
            if (line.header) {
                Text(
                    text = line.title,
                    style = TextStyle(
                        color = ColorProvider(Ink.copy(alpha = 0.55f)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = GlanceModifier.padding(top = 10.dp),
                )
            } else if (line.taskId == null) {
                Text(
                    text = line.title,
                    style = TextStyle(color = ColorProvider(Ink.copy(alpha = 0.7f)), fontSize = 14.sp),
                    modifier = GlanceModifier.padding(top = 4.dp),
                )
            } else {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val box = remember(densityDpi) {
                        checkBitmap((22f * density).toInt().coerceAtLeast(1), densityDpi)
                    }
                    Image(
                        provider = ImageProvider(box),
                        contentDescription = "Pendiente",
                        modifier = GlanceModifier.size(22.dp).clickable(
                            actionRunCallback<ToggleTaskAction>(actionParametersOf(TaskIdKey to line.taskId)),
                        ),
                    )
                    Spacer(GlanceModifier.width(10.dp))
                    Text(
                        text = line.title,
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(Ink), fontSize = 15.sp),
                        modifier = GlanceModifier.clickable(openApp(context)),
                    )
                }
            }
        }
    }
}

private fun openApp(context: Context) = actionStartActivity(
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    },
)

object WidgetPrefs {
    private const val FILE = "first_todo_widgets"

    fun save(context: Context, id: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("ready_$id", true)
            .commit()
    }

    fun clear(context: Context, ids: IntArray) {
        val edit = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        ids.forEach { edit.remove("ready_$it") }
        edit.commit()
    }
}
