package app.firstyou.todo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.formatTime
import app.firstyou.todo.data.isOverdue
import java.time.LocalDate
import kotlin.math.abs

private val RowHeight = 68.dp
private val CheckWidth = 48.dp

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
    groupByDone: Boolean = true,
    originDay: LocalDate? = null,
    onFinger: ((Float) -> LocalDate?)? = null,
    onCarry: (TaskItem?) -> Unit = {},
    onDropDay: (TaskItem, LocalDate) -> Unit = { _, _ -> },
) {
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val rowPx = with(density) { RowHeight.toPx() }
    val holdMillis = viewConfig.longPressTimeoutMillis
    val holdSlop = viewConfig.touchSlop * 2f
    var dragId by remember { mutableStateOf<Long?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var boxTop by remember { mutableFloatStateOf(0f) }
    var slotTop by remember { mutableFloatStateOf(0f) }
    var orderIds by remember { mutableStateOf<List<Long>?>(null) }
    var restIndex by remember { mutableIntStateOf(0) }
    var insertAt by remember { mutableIntStateOf(0) }
    var landed by remember { mutableStateOf<LocalDate?>(null) }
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
    Box(modifier.onGloballyPositioned { boxTop = it.positionInRoot().y }) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (scrolling) {
                    Modifier.fillMaxHeight().verticalScroll(scroll, enabled = dragId == null)
                } else {
                    Modifier
                },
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
        shown.forEachIndexed { index, task ->
            androidx.compose.runtime.key(task.id) {
                val lifted = task.id == dragId
                val shift = when {
                    dragId == null || index == restIndex -> 0.dp
                    insertAt > restIndex && index in (restIndex + 1)..insertAt -> -RowHeight
                    insertAt < restIndex && index in insertAt until restIndex -> RowHeight
                    else -> 0.dp
                }
                TaskRow(
                    task = task,
                    lifted = lifted,
                    hidden = lifted,
                    overdue = isOverdue(task, today),
                    shift = shift,
                    moving = dragId != null,
                    holdMillis = holdMillis,
                    holdSlop = holdSlop,
                    onToggle = { onToggle(task) },
                    onPlace = { onPlace(task, today) },
                    onOpen = { onOpen(task) },
                    onSlotTop = { if (index == 0) slotTop = it },
                    onLift = { startY ->
                        val ids = currentIds.value
                        orderIds = ids
                        restIndex = ids.indexOf(task.id).coerceAtLeast(0)
                        insertAt = restIndex
                        dragId = task.id
                        landed = null
                        dragY = startY
                        onCarry(task)
                        onFinger?.invoke(startY)
                    },
                    onDrag = { finger ->
                        dragY = finger
                        val target = onFinger?.invoke(finger)
                        val left = target != null && originDay != null && target != originDay
                        val ids = orderIds ?: currentIds.value
                        if (left) {
                            landed = target
                            insertAt = restIndex
                        } else if (target == originDay || onFinger == null) {
                            landed = null
                            val raw = ((finger - slotTop) / rowPx).toInt().coerceIn(0, ids.lastIndex.coerceAtLeast(0))
                            insertAt = if (groupByDone) sameGroup(ids, doneOf.value, task.id, raw) else raw
                        }
                    },
                    onRelease = {
                        val day = landed
                        val ids = (orderIds ?: currentIds.value).toMutableList()
                        if (day != null) {
                            onDropDay(task, day)
                            orderIds = null
                        } else {
                            val from = ids.indexOf(task.id)
                            if (from >= 0 && insertAt != from) {
                                ids.add(insertAt.coerceIn(0, ids.lastIndex), ids.removeAt(from))
                            }
                            orderIds = ids
                            onReorder(ids)
                        }
                        onCarry(null)
                        dragId = null
                        landed = null
                    },
                )
            }
        }
        Spacer(Modifier.height(if (centerEmpty) 8.dp else 24.dp))
    }
        val dragging = shown.find { it.id == dragId }
        if (dragging != null && onFinger == null) {
            DraggedTask(
                task = dragging,
                modifier = Modifier
                    .zIndex(4f)
                    .offset { IntOffset(0, (dragY - boxTop - rowPx / 2f).toInt()) }
                    .padding(start = 48.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun TaskRow(
    task: TaskItem,
    lifted: Boolean,
    hidden: Boolean,
    overdue: Boolean,
    shift: Dp,
    moving: Boolean,
    holdMillis: Long,
    holdSlop: Float,
    onToggle: () -> Unit,
    onPlace: () -> Unit,
    onOpen: () -> Unit,
    onSlotTop: (Float) -> Unit,
    onLift: (Float) -> Unit,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
) {
    val mark = task.tags.firstOrNull()
    val tint = mark?.let { Color(it.color) }
    val label = task.tags.joinToString(" · ") { it.name }.ifEmpty { task.projectName }
    val ink = when {
        task.done -> (tint ?: MaterialTheme.colorScheme.onSurface).copy(alpha = 0.4f)
        overdue -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        tint != null -> tint
        else -> MaterialTheme.colorScheme.onSurface
    }
    val subColor = when {
        overdue -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        tint != null -> tint.copy(alpha = if (task.done) 0.45f else 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (task.done) 0.4f else 1f)
    }
    val openNow = rememberUpdatedState(onOpen)
    val liftNow = rememberUpdatedState(onLift)
    val dragNow = rememberUpdatedState(onDrag)
    val releaseNow = rememberUpdatedState(onRelease)
    val holdNow = rememberUpdatedState(holdMillis)
    val slopNow = rememberUpdatedState(holdSlop)
    val top = remember { floatArrayOf(0f) }
    val targetPx = with(LocalDensity.current) { shift.toPx() }
    val slide = remember { Animatable(0f) }
    LaunchedEffect(targetPx, moving) {
        if (moving) {
            slide.animateTo(
                targetPx,
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            )
        } else {
            slide.snapTo(0f)
        }
    }
    Box(Modifier.fillMaxWidth().onGloballyPositioned { onSlotTop(it.positionInRoot().y) }) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .graphicsLayer { translationY = if (moving) slide.value else 0f }
            .zIndex(if (lifted) 1f else 0f)
            .alpha(if (hidden) 0f else 1f)
            .background(if (lifted && !hidden) MaterialTheme.colorScheme.surface else Color.Transparent)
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
            CheckBox(done = task.done, color = if (overdue) null else task.projectColor)
        }
        Row(
            Modifier
                .weight(1f)
                .onGloballyPositioned { top[0] = it.positionInRoot().y }
                .pointerInput(task.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var tapped = false
                        var movedAway = false
                        val slop = slopNow.value
                        try {
                            withTimeout(holdNow.value) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        tapped = true
                                        break
                                    }
                                    val moved = change.position - down.position
                                    if (abs(moved.x) > slop || abs(moved.y) > slop) {
                                        movedAway = true
                                        break
                                    }
                                }
                            }
                        } catch (_: PointerEventTimeoutCancellationException) {
                        }
                        if (tapped) openNow.value()
                        if (tapped || movedAway) return@awaitEachGesture
                        liftNow.value(top[0] + down.position.y)
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            dragNow.value(top[0] + change.position.y)
                        }
                        releaseNow.value()
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = task.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = ink,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = if (overdue) "Pasada · $label" else label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = subColor,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (task.timeMinutes != null) {
                Text(
                    text = formatTime(task.timeMinutes),
                    color = if (overdue) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
        if (overdue) {
            Text(
                text = "A este día",
                color = MaterialTheme.colorScheme.onSurface,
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
            .background(if (done) tint.copy(alpha = 0.4f) else Color.Transparent)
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

private fun sameGroup(ids: List<Long>, done: Map<Long, Boolean>, id: Long, raw: Int): Int {
    val from = ids.indexOf(id)
    if (from < 0) return raw
    var dest = raw.coerceIn(0, ids.lastIndex)
    val mine = done[id]
    while (dest != from && done[ids[dest]] != mine) {
        dest += if (dest > from) -1 else 1
    }
    return dest
}

@Composable
internal fun DraggedTask(task: TaskItem, modifier: Modifier = Modifier) {
    val mark = task.tags.firstOrNull()?.let { Color(it.color) }
    val titleColor = mark ?: MaterialTheme.colorScheme.onSurface
    val label = task.tags.joinToString(" · ") { it.name }.ifEmpty { task.projectName }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(task.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = titleColor, style = MaterialTheme.typography.bodyLarge)
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = titleColor.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
    }
}
