package app.firstyou.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.formatTime
import app.firstyou.todo.data.isOverdue
import java.time.LocalDate
import kotlin.math.abs

private val RowHeight = 68.dp
private val CheckWidth = 48.dp
private val Overdue = Color(0xFFB86B6B)

@Composable
fun TaskList(
    tasks: List<TaskItem>,
    empty: String,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit = { _, _ -> },
    today: LocalDate = LocalDate.now(),
    modifier: Modifier = Modifier,
    scrolling: Boolean = true,
    centerEmpty: Boolean = false,
) {
    val density = LocalDensity.current
    val rowPx = with(density) { RowHeight.toPx() }
    var dragId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var orderIds by remember { mutableStateOf<List<Long>?>(null) }
    val shown = remember(tasks, orderIds) {
        val ids = orderIds ?: return@remember tasks
        val byId = tasks.associateBy { it.id }
        val ordered = ids.mapNotNull { byId[it] }
        if (ordered.size == tasks.size) ordered else tasks
    }
    val currentIds = rememberUpdatedState(shown.map { it.id })
    val doneOf = rememberUpdatedState(shown.associate { it.id to it.done })
    val scroll = rememberScrollState()
    LaunchedEffect(tasks.map { it.id }, dragId) {
        if (dragId == null && orderIds != null && tasks.map { it.id } == orderIds) orderIds = null
    }
    Column(
        modifier = modifier.then(
            if (scrolling) Modifier.verticalScroll(scroll, enabled = dragId == null) else Modifier,
        ),
    ) {
        if (shown.isEmpty()) {
            Text(
                text = empty,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = if (centerEmpty) 8.dp else 28.dp),
                textAlign = if (centerEmpty) TextAlign.Center else TextAlign.Start,
            )
        }
        shown.forEach { task ->
            androidx.compose.runtime.key(task.id) {
                val lifted = task.id == dragId
                TaskRow(
                    task = task,
                    lifted = lifted,
                    offset = if (lifted) dragOffset else 0f,
                    overdue = isOverdue(task, today),
                    onToggle = { onToggle(task) },
                    onPlace = { onPlace(task, today) },
                    onGesture = {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var tapped = false
                            var movedAway = false
                            try {
                                withTimeout(viewConfiguration.longPressTimeoutMillis) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            tapped = true
                                            break
                                        }
                                        val moved = change.position - down.position
                                        if (abs(moved.x) > viewConfiguration.touchSlop || abs(moved.y) > viewConfiguration.touchSlop) {
                                            movedAway = true
                                            break
                                        }
                                    }
                                }
                            } catch (_: PointerEventTimeoutCancellationException) {
                            }
                            if (tapped) onOpen(task)
                            if (tapped || movedAway) return@awaitEachGesture
                            orderIds = currentIds.value
                            dragId = task.id
                            dragOffset = 0f
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                change.consume()
                                dragOffset += change.positionChange().y
                                val ids = orderIds?.toMutableList() ?: continue
                                val index = ids.indexOf(task.id)
                                if (index < 0) continue
                                val flags = doneOf.value
                                if (dragOffset > rowPx / 2f && index < ids.lastIndex && flags[ids[index]] == flags[ids[index + 1]]) {
                                    ids.swap(index, index + 1)
                                    orderIds = ids
                                    dragOffset -= rowPx
                                } else if (dragOffset < -rowPx / 2f && index > 0 && flags[ids[index]] == flags[ids[index - 1]]) {
                                    ids.swap(index, index - 1)
                                    orderIds = ids
                                    dragOffset += rowPx
                                }
                            }
                            onReorder(orderIds ?: currentIds.value)
                            dragId = null
                            dragOffset = 0f
                        }
                    },
                )
            }
        }
        Spacer(Modifier.height(if (centerEmpty) 8.dp else 24.dp))
    }
}

@Composable
private fun TaskRow(
    task: TaskItem,
    lifted: Boolean,
    offset: Float,
    overdue: Boolean,
    onToggle: () -> Unit,
    onPlace: () -> Unit,
    onGesture: suspend androidx.compose.ui.input.pointer.PointerInputScope.() -> Unit,
) {
    val ink = when {
        task.done -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        overdue -> Overdue
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .zIndex(if (lifted) 1f else 0f)
            .graphicsLayer {
                translationY = offset
                shadowElevation = if (lifted) 8.dp.toPx() else 0f
            }
            .background(if (lifted) MaterialTheme.colorScheme.surface else Color.Transparent)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(CheckWidth)
                .fillMaxHeight()
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            CheckBox(done = task.done, color = task.projectColor)
        }
        Column(
            Modifier
                .weight(1f)
                .pointerInput(task.id) { onGesture() },
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = task.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = ink,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = if (overdue) "Pasada · ${task.projectName}" else task.projectName,
                maxLines = 1,
                color = if (overdue) Overdue.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (task.done) 0.4f else 1f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (task.timeMinutes != null) {
                Text(
                    text = formatTime(task.timeMinutes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (overdue) {
                Text(
                    text = "A este día",
                    color = Overdue,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clickable(onClick = onPlace)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CheckBox(done: Boolean, color: Int?) {
    val tint = if (color != null) Color(color) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (done) tint else Color.Transparent)
            .borderBox(done, tint),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Hecha",
                tint = Color.Black,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private fun Modifier.borderBox(done: Boolean, tint: Color): Modifier {
    return if (done) this else this.then(
            border(1.5.dp, tint, RoundedCornerShape(6.dp)),
    )
}

private fun <T> MutableList<T>.swap(first: Int, second: Int) {
    val item = this[first]
    this[first] = this[second]
    this[second] = item
}
