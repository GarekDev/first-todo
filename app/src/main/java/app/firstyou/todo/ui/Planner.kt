package app.firstyou.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.firstyou.todo.data.MARK_PURPLE
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.formatTime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.firstyou.todo.data.homeDay
import app.firstyou.todo.data.isOverdue
import app.firstyou.todo.data.localToday
import app.firstyou.todo.data.tasksForDay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive

private const val DayChunkSize = 7
private val TaskOverdue = Color(0xFFB86B6B)
private val spanish = Locale.forLanguageTag("es")
private val weekLetters = listOf("lu", "ma", "mi", "ju", "vi", "sá", "do")

fun monthTitle(day: LocalDate): String {
    val name = day.month.getDisplayName(TextStyle.FULL, spanish)
    return name.replaceFirstChar { it.titlecase(spanish) } + " " + day.year
}

fun monthTitle(month: YearMonth): String = monthTitle(month.atDay(1))

fun weekStart(day: LocalDate): LocalDate = day.minusDays((day.dayOfWeek.value - 1).toLong())

fun monthCells(month: YearMonth): List<LocalDate?> {
    val first = month.atDay(1)
    val cells = MutableList<LocalDate?>(first.dayOfWeek.value - 1) { null }
    for (day in 1..month.lengthOfMonth()) cells += month.atDay(day)
    while (cells.size % 7 != 0) cells += null
    return cells
}

fun dayHeading(date: LocalDate): String {
    val name = date.dayOfWeek.getDisplayName(TextStyle.FULL, spanish)
    return name.replaceFirstChar { it.titlecase(spanish) } + " " + date.dayOfMonth
}

private fun millisUntilNextLocalDay(): Long {
    val zone = ZoneId.systemDefault()
    val next = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant()
    return Duration.between(Instant.now(), next).toMillis().coerceAtLeast(1_000L)
}

@Composable
fun PlannerPane(
    focus: LocalDate,
    tasks: List<TaskItem>,
    onPick: (LocalDate) -> Unit,
    onFocus: (LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var today by remember { mutableStateOf(localToday()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = localToday()
                if (now != today) today = now
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(today) {
        delay(millisUntilNextLocalDay())
        today = localToday()
    }
    val calendar = remember(today) { buildCalendar(today) }
    val dates = calendar.dates
    val anchor = if (focus in calendar.indexOf) focus else today
    val scroll = remember { PlannerScroll() }
    val focusNow = rememberUpdatedState(focus)
    val tasksByDay = remember(tasks, today) { tasksOnDays(tasks, today) }
    val overdue = remember(tasks, today) { overdueTasks(tasks, today) }
    var anchoredOn by remember { mutableStateOf<LocalDate?>(null) }
    val carry = remember { DayCarry() }
    val density = LocalDensity.current
    val headingStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    val bodyStyle = MaterialTheme.typography.bodyLarge
    val subStyle = MaterialTheme.typography.bodyMedium
    val addStyle = MaterialTheme.typography.labelLarge
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val metrics = remember(density, headingStyle, bodyStyle, addStyle) {
        dayMetrics(measurer, density, headingStyle, bodyStyle, addStyle)
    }
    val widthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val geometry = remember(calendar, tasksByDay, overdue, metrics, headingStyle, bodyStyle, subStyle, addStyle, ink, muted, today, widthPx) {
        val counts = IntArray(dates.size) { index -> tasksByDay[dates[index]]?.size ?: 0 }
        val headings = calendar.headings.map { measurer.measure(it, headingStyle, maxLines = 1, softWrap = false) }
        val late = paintOverdueRows(
            measurer = measurer,
            tasks = overdue,
            bodyStyle = bodyStyle,
            subStyle = subStyle,
            placeStyle = addStyle,
            ink = ink,
            muted = muted,
            widthPx = widthPx,
            density = density,
        )
        val lead = if (late.isEmpty()) 0f else late.size * metrics.row + metrics.gap
        val rows = paintTaskRows(
            measurer = measurer,
            dates = dates,
            tasksByDay = tasksByDay,
            today = today,
            bodyStyle = bodyStyle,
            subStyle = subStyle,
            placeStyle = addStyle,
            ink = ink,
            muted = muted,
            widthPx = widthPx,
            density = density,
        )
        DayGeometry(counts, buildDayTops(counts, metrics, lead), headings, rows, late, lead)
    }
    if (scroll.tops !== geometry.tops) {
        scroll.tops = geometry.tops
        scroll.total = geometry.tops.last()
        scroll.max = (scroll.total - scroll.viewport).coerceAtLeast(0f)
        val dayChanged = anchoredOn != today
        if (!scroll.ready || dayChanged) {
            val index = calendar.indexOf[anchor] ?: 0
            scroll.value = if (index == 0) 0f else geometry.tops[index].coerceIn(0f, scroll.max)
            scroll.ready = true
            anchoredOn = today
        } else if (scroll.value > scroll.max) {
            scroll.value = scroll.max
        }
    }
    carry.scroll = scroll
    carry.dates = dates
    val visible = remember(dates) {
        derivedStateOf {
            val tops = scroll.tops
            if (tops.size < 2) anchor else dates[indexAt(scroll.value, tops)]
        }
    }
    LaunchedEffect(today) {
        if (focusNow.value !in calendar.indexOf) onFocus(today)
    }
    LaunchedEffect(scroll.state) {
        snapshotFlow { scroll.state.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) return@collect
                val tops = scroll.tops
                if (tops.size < 2) return@collect
                val day = dates[indexAt(scroll.value, tops)]
                if (day != focusNow.value) onFocus(day)
            }
    }
    LaunchedEffect(focus) {
        if (scroll.state.isScrollInProgress) return@LaunchedEffect
        val index = calendar.indexOf[focus] ?: return@LaunchedEffect
        val tops = scroll.tops
        if (tops.size < 2) return@LaunchedEffect
        if (indexAt(scroll.value, tops) != index) {
            scroll.value = if (index == 0) 0f else tops[index].coerceIn(0f, scroll.max)
        }
    }
    LaunchedEffect(carry.edge) {
        while (isActive && carry.edge != 0) {
            scroll.state.scroll { scrollBy(carry.edge * 28f) }
            carry.at(carry.y)
            delay(16)
        }
    }
    Box(modifier.onGloballyPositioned { carry.paneTop = it.positionInRoot().y }) {
    Column(Modifier.fillMaxSize()) {
        PlannerChrome(
            visible = visible,
            titles = calendar.titles,
            firstDay = dates.first(),
            lastDay = dates.last(),
            onWeek = onPick,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
        PlannerList(
            scroll = scroll,
            dates = dates,
            geometry = geometry,
            headings = calendar.headings,
            metrics = metrics,
            tasksByDay = tasksByDay,
            overdue = overdue,
            today = today,
            carry = carry,
            onAdd = onAdd,
            onToggle = onToggle,
            onOpen = onOpen,
            onReorder = onReorder,
            onPlace = onPlace,
            modifier = Modifier.weight(1f),
        )
    }
        val moving = carry.task
        if (moving != null) {
            DraggedTask(
                task = moving,
                modifier = Modifier
                    .zIndex(4f)
                    .offset { IntOffset(0, (carry.y - carry.paneTop - 36f).toInt()) }
                    .padding(start = 48.dp, end = 16.dp),
            )
        }
    }
}

@Composable
private fun PlannerChrome(
    visible: State<LocalDate>,
    titles: Map<YearMonth, String>,
    firstDay: LocalDate,
    lastDay: LocalDate,
    onWeek: (LocalDate) -> Unit,
) {
    val day = visible.value
    PlannerTitle(titles[YearMonth.from(day)].orEmpty())
    WeekStrip(
        selected = day,
        firstDay = firstDay,
        lastDay = lastDay,
        onWeek = onWeek,
    )
}

@Composable
private fun PlannerTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    )
}

@Composable
private fun WeekStrip(
    selected: LocalDate,
    firstDay: LocalDate,
    lastDay: LocalDate,
    onWeek: (LocalDate) -> Unit,
) {
    val monday = weekStart(selected)
    val mondayNow = rememberUpdatedState(monday)
    Column(
        Modifier.pointerInput(Unit) {
            var dragged = 0f
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, amount -> dragged += amount },
                onDragEnd = {
                    val threshold = 48.dp.toPx()
                    val weeks = when {
                        dragged <= -threshold -> 1L
                        dragged >= threshold -> -1L
                        else -> 0L
                    }
                    dragged = 0f
                    if (weeks == 0L) return@detectHorizontalDragGestures
                    val monday = mondayNow.value
                    val target = monday.plusWeeks(weeks)
                    val day = when {
                        target.isBefore(firstDay) -> firstDay
                        target.isAfter(lastDay) -> lastDay
                        else -> target
                    }
                    onWeek(day)
                },
            )
        },
    ) {
        Row(Modifier.fillMaxWidth()) {
            weekLetters.forEach { letter ->
                Text(
                    text = letter,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            (0..6).forEach { offset ->
                val date = monday.plusDays(offset.toLong())
                val available = !date.isBefore(firstDay) && !date.isAfter(lastDay)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    DayDot(
                        date = date,
                        selected = date == selected,
                        onClick = { if (available) onWeek(date) },
                        modifier = Modifier.alpha(if (available) 1f else 0.28f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlannerList(
    scroll: PlannerScroll,
    dates: List<LocalDate>,
    geometry: DayGeometry,
    headings: List<String>,
    metrics: DayMetrics,
    tasksByDay: Map<LocalDate, List<TaskItem>>,
    overdue: List<TaskItem>,
    today: LocalDate,
    carry: DayCarry,
    onAdd: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fling = ScrollableDefaults.flingBehavior()
    val slop = LocalViewConfiguration.current.touchSlop
    val headingColor = MaterialTheme.colorScheme.onSurface
    val emptyColor = MaterialTheme.colorScheme.onSurfaceVariant
    val addColor = MaterialTheme.colorScheme.primary
    val hotColor = Color(MARK_PURPLE).copy(alpha = 0.14f)
    val addNow = rememberUpdatedState(onAdd)
    val chunks by remember(dates) {
        derivedStateOf {
            val tops = scroll.tops
            val lastChunk = ((dates.size - 1) / DayChunkSize).coerceAtLeast(0)
            if (tops.size < 2) return@derivedStateOf 0..0
            val first = indexAt(scroll.value, tops) / DayChunkSize
            val last = indexAt(scroll.value + scroll.viewport, tops) / DayChunkSize
            (first - 1).coerceAtLeast(0)..(last + 1).coerceAtMost(lastChunk)
        }
    }
    var settled by remember { mutableStateOf(emptyList<Int>()) }
    var overdueMounted by remember { mutableStateOf(false) }
    if (!scroll.state.isScrollInProgress) {
        val next = daysOnScreen(scroll, geometry.counts)
        if (settled != next) settled = next
        val showLate = geometry.lead > 0f && scroll.viewport > 0f && scroll.value < geometry.lead
        if (overdueMounted != showLate) overdueMounted = showLate
    }
    val fromIndex = carry.from?.let { date -> dates.indexOf(date).takeIf { it >= 0 } }
    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { size ->
                scroll.viewport = size.height.toFloat()
                scroll.max = (scroll.total - scroll.viewport).coerceAtLeast(0f)
                if (scroll.value > scroll.max) scroll.value = scroll.max
            }
            .onGloballyPositioned {
                val top = it.positionInRoot().y
                carry.listTop = top
                carry.listBottom = top + it.size.height
            }
            .scrollable(
                state = scroll.state,
                orientation = Orientation.Vertical,
                enabled = carry.task == null,
                reverseDirection = true,
                flingBehavior = fling,
            )
            .pointerInput(geometry, slop) {
                awaitEachGesture {
                    val first = awaitPointerEvent(PointerEventPass.Initial)
                    val down = first.changes.firstOrNull() ?: return@awaitEachGesture
                    val start = down.position
                    var released = false
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val delta = change.position - start
                        if (delta.x * delta.x + delta.y * delta.y > slop * slop) moved = true
                        if (!change.pressed) {
                            released = true
                            break
                        }
                    }
                    if (!released || moved || geometry.counts.isEmpty()) return@awaitEachGesture
                    val y = start.y + scroll.value
                    val tops = geometry.tops
                    if (y < tops.first() || y >= tops.last()) return@awaitEachGesture
                    val index = indexAt(y, tops)
                    if (geometry.counts[index] != 0) return@awaitEachGesture
                    val local = y - tops[index]
                    if (local >= tops[index + 1] - tops[index] - metrics.add) addNow.value(dates[index])
                }
            },
    ) {
        val hover = carry.hover
        val hoverIndex = if (carry.task != null && hover != null && hover != carry.from) {
            dates.indexOf(hover)
        } else {
            -1
        }
        Layout(
            content = {
                if (hoverIndex >= 0) {
                    HotBand(
                        top = geometry.tops[hoverIndex],
                        height = geometry.tops[hoverIndex + 1] - geometry.tops[hoverIndex],
                        scroll = scroll,
                        color = hotColor,
                    )
                }
                if (geometry.lead > 0f) {
                    OverdueLayer(
                        rows = geometry.overdue,
                        lead = geometry.lead,
                        row = metrics.row,
                        scroll = scroll,
                    )
                }
                val shown = chunks
                for (chunk in shown) {
                    key(chunk) {
                        DayChunk(
                            start = chunk * DayChunkSize,
                            end = minOf(dates.size, (chunk + 1) * DayChunkSize),
                            geometry = geometry,
                            metrics = metrics,
                            scroll = scroll,
                            headingColor = headingColor,
                            emptyColor = emptyColor,
                            addColor = addColor,
                        )
                    }
                }
                if (overdueMounted && geometry.lead > 0f && overdue.isNotEmpty()) {
                    OverdueTasks(
                        tasks = overdue,
                        lead = geometry.lead,
                        scroll = scroll,
                        today = today,
                        carry = carry,
                        onToggle = onToggle,
                        onOpen = onOpen,
                        onReorder = onReorder,
                        onPlace = onPlace,
                    )
                }
                for (index in settled) {
                    if (index !in geometry.counts.indices || geometry.counts[index] == 0) continue
                    val date = dates[index]
                    key(date.toEpochDay()) {
                        TaskDay(
                            date = date,
                            heading = headings[index],
                            rows = tasksByDay[date] ?: EmptyDay,
                            heightPx = geometry.tops[index + 1] - geometry.tops[index],
                            topPx = geometry.tops[index],
                            metrics = metrics,
                            scroll = scroll,
                            today = today,
                            carry = carry,
                            onAdd = onAdd,
                            onToggle = onToggle,
                            onOpen = onOpen,
                            onReorder = onReorder,
                            onPlace = onPlace,
                        )
                    }
                }
                if (fromIndex != null && fromIndex !in settled && geometry.counts[fromIndex] > 0) {
                    val date = dates[fromIndex]
                    key(date.toEpochDay()) {
                        TaskDay(
                            date = date,
                            heading = headings[fromIndex],
                            rows = tasksByDay[date] ?: EmptyDay,
                            heightPx = geometry.tops[fromIndex + 1] - geometry.tops[fromIndex],
                            topPx = geometry.tops[fromIndex],
                            metrics = metrics,
                            scroll = scroll,
                            today = today,
                            carry = carry,
                            onAdd = onAdd,
                            onToggle = onToggle,
                            onOpen = onOpen,
                            onReorder = onReorder,
                            onPlace = onPlace,
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
            val placeables = measurables.map { it.measure(loose) }
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeables.forEach { it.place(0, 0) }
            }
        }
    }
}

@Composable
private fun DayChunk(
    start: Int,
    end: Int,
    geometry: DayGeometry,
    metrics: DayMetrics,
    scroll: PlannerScroll,
    headingColor: Color,
    emptyColor: Color,
    addColor: Color,
) {
    val density = LocalDensity.current
    val paint = remember { WeekPaint() }
    val top = geometry.tops[start]
    val heightPx = geometry.tops[end] - top
    paint.sync(start, end, top, geometry, metrics, headingColor, emptyColor, addColor)
    val draw = remember(paint) {
        Modifier.drawBehind {
            // La revisión no es el scroll: solo cambia cuando el texto de la semana cambia.
            val revision = paint.revision
            if (revision >= 0) paint.draw(this)
        }
    }
    Box(
        Modifier
            .graphicsLayer { translationY = top - scroll.value }
            .fillMaxWidth()
            .height(with(density) { heightPx.toDp() })
            .then(draw),
    )
}

@Composable
private fun HotBand(
    top: Float,
    height: Float,
    scroll: PlannerScroll,
    color: Color,
) {
    val density = LocalDensity.current
    Box(
        Modifier
            .graphicsLayer { translationY = top - scroll.value }
            .fillMaxWidth()
            .height(with(density) { height.toDp() })
            .background(color),
    )
}

private class WeekPaint {
    var start = 0
    var end = 0
    var origin = 0f
    var tops: FloatArray = FloatArray(0)
    var counts: IntArray = IntArray(0)
    var headings: List<TextLayoutResult> = emptyList()
    var rows: List<List<PaintedRow>> = emptyList()
    var metrics: DayMetrics? = null
    var headingColor = Color.Unspecified
    var emptyColor = Color.Unspecified
    var addColor = Color.Unspecified
    var revision by mutableIntStateOf(0)

    fun sync(
        start: Int,
        end: Int,
        origin: Float,
        geometry: DayGeometry,
        metrics: DayMetrics,
        headingColor: Color,
        emptyColor: Color,
        addColor: Color,
    ) {
        if (
            this.start == start &&
            this.end == end &&
            this.origin == origin &&
            this.tops === geometry.tops &&
            this.counts === geometry.counts &&
            this.headings === geometry.headings &&
            this.rows === geometry.rows &&
            this.metrics === metrics &&
            this.headingColor == headingColor &&
            this.emptyColor == emptyColor &&
            this.addColor == addColor
        ) {
            return
        }
        this.start = start
        this.end = end
        this.origin = origin
        this.tops = geometry.tops
        this.counts = geometry.counts
        this.headings = geometry.headings
        this.rows = geometry.rows
        this.metrics = metrics
        this.headingColor = headingColor
        this.emptyColor = emptyColor
        this.addColor = addColor
        revision++
    }

    fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope) {
        val metrics = metrics ?: return
        with(scope) {
            for (index in start until end) {
                val y = tops[index] - origin
                val height = tops[index + 1] - tops[index]
                drawCentered(headings[index], y + metrics.topPad, headingColor)
                if (counts[index] == 0) {
                    val emptyTop = y + metrics.header + (metrics.emptyBody - metrics.emptyLayout.size.height) / 2f
                    drawCentered(metrics.emptyLayout, emptyTop, emptyColor)
                } else {
                    val dayRows = rows.getOrNull(index).orEmpty()
                    for (rowIndex in dayRows.indices) {
                        drawPaintedRow(dayRows[rowIndex], y + metrics.header + rowIndex * metrics.row, metrics.row)
                    }
                }
                val addTop = y + height - metrics.add + (metrics.add - metrics.addLayout.size.height) / 2f
                drawCentered(metrics.addLayout, addTop, addColor)
            }
        }
    }
}

@Immutable
private class PlannerCalendar(
    val dates: List<LocalDate>,
    val headings: List<String>,
    val indexOf: Map<LocalDate, Int>,
    val titles: Map<YearMonth, String>,
)

private fun buildCalendar(today: LocalDate): PlannerCalendar {
    val first = today
    val count = ChronoUnit.DAYS.between(first, today.plusDays(365)).toInt() + 1
    val dates = ArrayList<LocalDate>(count)
    val headings = ArrayList<String>(count)
    val indexOf = HashMap<LocalDate, Int>(count)
    val titles = HashMap<YearMonth, String>()
    repeat(count) { index ->
        val date = first.plusDays(index.toLong())
        dates += date
        headings += dayHeading(date)
        indexOf[date] = index
        val month = YearMonth.from(date)
        if (month !in titles) titles[month] = monthTitle(date)
    }
    return PlannerCalendar(dates, headings, indexOf, titles)
}

private fun tasksOnDays(tasks: List<TaskItem>, today: LocalDate): Map<LocalDate, List<TaskItem>> {
    return tasks.mapNotNull { task ->
        val day = task.day ?: return@mapNotNull null
        if (day.isBefore(today)) null else day to task
    }.groupBy({ it.first }, { it.second })
        .mapValues { (_, rows) ->
            rows.sortedWith(
                compareBy<TaskItem> { it.position }
                    .thenBy { it.timeMinutes ?: Int.MAX_VALUE }
                    .thenBy { it.id },
            )
        }
}

private fun overdueTasks(tasks: List<TaskItem>, today: LocalDate): List<TaskItem> {
    return tasks.filter { isOverdue(it, today) }.sortedWith(
        compareBy<TaskItem> { it.day }
            .thenBy { it.position }
            .thenBy { it.timeMinutes ?: Int.MAX_VALUE }
            .thenBy { it.id },
    )
}

private val EmptyDay = emptyList<TaskItem>()

private class DayCarry {
    var task by mutableStateOf<TaskItem?>(null)
    var from by mutableStateOf<LocalDate?>(null)
    var hover by mutableStateOf<LocalDate?>(null)
    var y by mutableFloatStateOf(0f)
    var edge by mutableIntStateOf(0)
    var listTop = 0f
    var listBottom = 0f
    var paneTop = 0f
    var scroll: PlannerScroll? = null
    var dates: List<LocalDate> = emptyList()

    fun at(rawY: Float): LocalDate? {
        y = rawY
        edge = when {
            listBottom > listTop && rawY < listTop + 96f -> -1
            listBottom > listTop && rawY > listBottom - 96f -> 1
            else -> 0
        }
        val scroller = scroll
        val days = dates
        val tops = scroller?.tops
        if (scroller == null || tops == null || tops.size < 2 || days.isEmpty()) {
            hover = null
            return null
        }
        val contentY = (rawY - listTop + scroller.value).coerceIn(0f, (tops.last() - 0.01f).coerceAtLeast(0f))
        val day = days[indexAt(contentY, tops)]
        hover = day
        return day
    }
}

@Composable
private fun OverdueLayer(
    rows: List<PaintedRow>,
    lead: Float,
    row: Float,
    scroll: PlannerScroll,
) {
    val density = LocalDensity.current
    val paint = remember { OverduePaint() }
    paint.sync(rows, row)
    val draw = remember(paint) {
        Modifier.drawBehind {
            val revision = paint.revision
            if (revision >= 0) paint.draw(this)
        }
    }
    Box(
        Modifier
            .graphicsLayer { translationY = -scroll.value }
            .fillMaxWidth()
            .height(with(density) { lead.toDp() })
            .then(draw),
    )
}

private class OverduePaint {
    var rows: List<PaintedRow> = emptyList()
    var row = 0f
    var revision by mutableIntStateOf(0)

    fun sync(rows: List<PaintedRow>, row: Float) {
        if (this.rows === rows && this.row == row) return
        this.rows = rows
        this.row = row
        revision++
    }

    fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope) {
        val height = row
        rows.forEachIndexed { index, painted ->
            scope.drawPaintedRow(painted, index * height, height)
        }
    }
}

@Composable
private fun OverdueTasks(
    tasks: List<TaskItem>,
    lead: Float,
    scroll: PlannerScroll,
    today: LocalDate,
    carry: DayCarry,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit,
) {
    val density = LocalDensity.current
    Column(
        Modifier
            .graphicsLayer { translationY = -scroll.value }
            .fillMaxWidth()
            .height(with(density) { lead.toDp() })
            .background(MaterialTheme.colorScheme.background),
    ) {
        TaskList(
            tasks = tasks,
            empty = "",
            onToggle = onToggle,
            onOpen = onOpen,
            onReorder = onReorder,
            onPlace = onPlace,
            today = today,
            scrolling = false,
            centerEmpty = true,
            onFinger = carry::at,
            onCarry = { item ->
                carry.task = item
                carry.from = null
                if (item == null) {
                    carry.edge = 0
                    carry.hover = null
                }
            },
            onDropDay = onPlace,
        )
    }
}

@Composable
private fun TaskDay(
    date: LocalDate,
    heading: String,
    rows: List<TaskItem>,
    heightPx: Float,
    topPx: Float,
    metrics: DayMetrics,
    scroll: PlannerScroll,
    today: LocalDate,
    carry: DayCarry,
    onAdd: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit,
) {
    val density = LocalDensity.current
    val headingDp = with(density) { (metrics.header - metrics.topPad).toDp() }
    val addDp = with(density) { metrics.add.toDp() }
    Column(
        Modifier
            .graphicsLayer { translationY = topPx - scroll.value }
            .fillMaxWidth()
            .height(with(density) { heightPx.toDp() })
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(with(density) { metrics.topPad.toDp() }))
        Box(Modifier.fillMaxWidth().height(headingDp), contentAlignment = Alignment.TopCenter) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
        TaskList(
            tasks = rows,
            empty = "Sin tareas",
            onToggle = onToggle,
            onOpen = onOpen,
            onReorder = onReorder,
            onPlace = onPlace,
            today = today,
            scrolling = false,
            centerEmpty = true,
            groupByDone = false,
            originDay = date,
            onFinger = carry::at,
            onCarry = { item ->
                carry.task = item
                carry.from = if (item == null) null else date
                if (item == null) {
                    carry.edge = 0
                    carry.hover = null
                }
            },
            onDropDay = onPlace,
        )
        }
        Box(
            Modifier.fillMaxWidth().height(addDp).clickable { onAdd(date) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Agregar",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Stable
private class PlannerScroll {
    var value by mutableFloatStateOf(0f)
    var viewport by mutableFloatStateOf(0f)
    var max = 0f
    var total = 0f
    var ready = false
    var tops by mutableStateOf(FloatArray(0))
    val state = ScrollableState { delta ->
        val old = value
        val next = (value + delta).coerceIn(0f, max)
        value = next
        next - old
    }
}

@Immutable
private class DayMetrics(
    val topPad: Float,
    val headingGap: Float,
    val header: Float,
    val emptyBody: Float,
    val add: Float,
    val row: Float,
    val gap: Float,
    val emptyLayout: TextLayoutResult,
    val addLayout: TextLayoutResult,
)

@Immutable
private class DayGeometry(
    val counts: IntArray,
    val tops: FloatArray,
    val headings: List<TextLayoutResult>,
    val rows: List<List<PaintedRow>>,
    val overdue: List<PaintedRow>,
    val lead: Float,
)

private fun dayMetrics(
    measurer: TextMeasurer,
    density: Density,
    headingStyle: androidx.compose.ui.text.TextStyle,
    bodyStyle: androidx.compose.ui.text.TextStyle,
    addStyle: androidx.compose.ui.text.TextStyle,
): DayMetrics {
    val heading = measurer.measure("Lunes 1", headingStyle, maxLines = 1, softWrap = false)
    val empty = measurer.measure("Sin tareas", bodyStyle, maxLines = 1, softWrap = false)
    val add = measurer.measure("Agregar", addStyle, maxLines = 1, softWrap = false)
    return with(density) {
        val topPad = 18.dp.toPx()
        val headingGap = 4.dp.toPx()
        val header = topPad + heading.size.height + headingGap
        val emptyBody = 8.dp.toPx() * 2f + empty.size.height
        val addHeight = maxOf(48.dp.toPx(), 8.dp.toPx() * 2f + add.size.height)
        DayMetrics(
            topPad = topPad,
            headingGap = headingGap,
            header = header,
            emptyBody = emptyBody,
            add = addHeight,
            row = 68.dp.toPx(),
            gap = 8.dp.toPx(),
            emptyLayout = empty,
            addLayout = add,
        )
    }
}

private fun buildDayTops(counts: IntArray, metrics: DayMetrics, lead: Float): FloatArray {
    val tops = FloatArray(counts.size + 1)
    var y = lead
    for (index in counts.indices) {
        tops[index] = y
        val count = counts[index]
        y += if (count == 0) {
            metrics.header + metrics.emptyBody + metrics.add
        } else {
            metrics.header + count * metrics.row + metrics.gap + metrics.add
        }
    }
    tops[counts.size] = y
    return tops
}

private class PaintedRow(
    val title: TextLayoutResult,
    val titleColor: Color,
    val subtitle: TextLayoutResult,
    val subtitleColor: Color,
    val time: TextLayoutResult?,
    val timeColor: Color,
    val place: TextLayoutResult?,
    val placeColor: Color,
    val boxColor: Color,
    val done: Boolean,
)

private fun paintTaskRows(
    measurer: TextMeasurer,
    dates: List<LocalDate>,
    tasksByDay: Map<LocalDate, List<TaskItem>>,
    today: LocalDate,
    bodyStyle: androidx.compose.ui.text.TextStyle,
    subStyle: androidx.compose.ui.text.TextStyle,
    placeStyle: androidx.compose.ui.text.TextStyle,
    ink: Color,
    muted: Color,
    widthPx: Float,
    density: Density,
): List<List<PaintedRow>> {
    val check = with(density) { 48.dp.toPx() }
    val endPad = with(density) { 8.dp.toPx() }
    val placeGap = with(density) { 16.dp.toPx() }
    val timeGap = with(density) { 8.dp.toPx() }
    return List(dates.size) { index ->
        val items = tasksByDay[dates[index]] ?: return@List emptyList()
        items.map { task ->
            val overdue = isOverdue(task, today)
            val place = if (overdue) {
                measurer.measure("A este día", placeStyle, maxLines = 1, softWrap = false)
            } else {
                null
            }
            val time = task.timeMinutes?.let {
                measurer.measure(formatTime(it), subStyle, maxLines = 1, softWrap = false)
            }
            val reserved = endPad +
                (place?.let { it.size.width + placeGap } ?: 0f) +
                (time?.let { it.size.width + timeGap } ?: 0f)
            val max = (widthPx - check - reserved).toInt().coerceAtLeast(1)
            val limits = Constraints(maxWidth = max)
            val label = task.tags.joinToString(" · ") { it.name }.ifEmpty { task.projectName }
            val tint = task.tags.firstOrNull()?.let { Color(it.color) }
            val titleColor = when {
                task.done -> (tint ?: ink).copy(alpha = 0.4f)
                tint != null -> tint
                overdue -> TaskOverdue
                else -> ink
            }
            val subtitleColor = when {
                tint != null -> tint.copy(alpha = if (task.done) 0.45f else 0.8f)
                overdue -> TaskOverdue.copy(alpha = 0.85f)
                else -> muted.copy(alpha = if (task.done) 0.4f else 1f)
            }
            PaintedRow(
                title = measurer.measure(
                    task.title,
                    bodyStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    constraints = limits,
                ),
                titleColor = titleColor,
                subtitle = measurer.measure(
                    if (overdue) "Pasada · $label" else label,
                    subStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    constraints = limits,
                ),
                subtitleColor = subtitleColor,
                time = time,
                timeColor = muted,
                place = place,
                placeColor = TaskOverdue,
                boxColor = (if (task.projectColor != null) Color(task.projectColor) else muted)
                    .copy(alpha = if (task.done) 0.4f else 1f),
                done = task.done,
            )
        }
    }
}

private fun paintOverdueRows(
    measurer: TextMeasurer,
    tasks: List<TaskItem>,
    bodyStyle: androidx.compose.ui.text.TextStyle,
    subStyle: androidx.compose.ui.text.TextStyle,
    placeStyle: androidx.compose.ui.text.TextStyle,
    ink: Color,
    muted: Color,
    widthPx: Float,
    density: Density,
): List<PaintedRow> {
    if (tasks.isEmpty()) return emptyList()
    val check = with(density) { 48.dp.toPx() }
    val endPad = with(density) { 8.dp.toPx() }
    val placeGap = with(density) { 16.dp.toPx() }
    val timeGap = with(density) { 8.dp.toPx() }
    val faded = ink.copy(alpha = 0.4f)
    val sub = muted.copy(alpha = 0.45f)
    return tasks.map { task ->
        val place = measurer.measure("A este día", placeStyle, maxLines = 1, softWrap = false)
        val time = task.timeMinutes?.let {
            measurer.measure(formatTime(it), subStyle, maxLines = 1, softWrap = false)
        }
        val reserved = endPad + place.size.width + placeGap + (time?.let { it.size.width + timeGap } ?: 0f)
        val max = (widthPx - check - reserved).toInt().coerceAtLeast(1)
        val limits = Constraints(maxWidth = max)
        val label = task.tags.joinToString(" · ") { it.name }.ifEmpty { task.projectName }
        PaintedRow(
            title = measurer.measure(
                task.title,
                bodyStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                constraints = limits,
            ),
            titleColor = faded,
            subtitle = measurer.measure(
                "Pasada · $label",
                subStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                constraints = limits,
            ),
            subtitleColor = sub,
            time = time,
            timeColor = sub,
            place = place,
            placeColor = ink,
            boxColor = muted.copy(alpha = 0.55f),
            done = false,
        )
    }
}

private fun daysOnScreen(scroll: PlannerScroll, counts: IntArray): List<Int> {
    val tops = scroll.tops
    if (tops.size < 2 || scroll.viewport <= 0f) return emptyList()
    val start = indexAt(scroll.value, tops)
    val end = indexAt((scroll.value + scroll.viewport).coerceAtMost(tops.last() - 0.01f), tops)
    val found = ArrayList<Int>()
    val bottom = scroll.value + scroll.viewport
    for (index in start..end) {
        if (index !in counts.indices || counts[index] == 0) continue
        if (tops[index] >= bottom || tops[index + 1] <= scroll.value) continue
        found += index
    }
    return found
}

private fun indexAt(y: Float, tops: FloatArray): Int {
    val last = tops.size - 2
    if (last <= 0) return 0
    if (y <= tops[0]) return 0
    if (y >= tops[last]) return last
    var lo = 0
    var hi = last
    while (lo < hi) {
        val mid = (lo + hi + 1) ushr 1
        if (tops[mid] <= y) lo = mid else hi = mid - 1
    }
    return lo
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPaintedRow(
    row: PaintedRow,
    top: Float,
    height: Float,
) {
    val box = 22.dp.toPx()
    val radius = 6.dp.toPx()
    val left = (48.dp.toPx() - box) / 2f
    val boxTop = top + (height - box) / 2f
    if (row.done) {
        drawRoundRect(row.boxColor, Offset(left, boxTop), Size(box, box), CornerRadius(radius, radius))
        val stroke = 2.dp.toPx()
        drawLine(
            Color.Black,
            Offset(left + box * 0.22f, boxTop + box * 0.52f),
            Offset(left + box * 0.42f, boxTop + box * 0.72f),
            stroke,
            StrokeCap.Round,
        )
        drawLine(
            Color.Black,
            Offset(left + box * 0.42f, boxTop + box * 0.72f),
            Offset(left + box * 0.78f, boxTop + box * 0.30f),
            stroke,
            StrokeCap.Round,
        )
    } else {
        drawRoundRect(
            row.boxColor,
            Offset(left, boxTop),
            Size(box, box),
            CornerRadius(radius, radius),
            style = Stroke(1.5.dp.toPx()),
        )
    }
    val textLeft = 48.dp.toPx()
    val block = row.title.size.height + row.subtitle.size.height
    val textTop = top + (height - block) / 2f
    drawText(row.title, row.titleColor, Offset(textLeft, textTop))
    drawText(row.subtitle, row.subtitleColor, Offset(textLeft, textTop + row.title.size.height))
    var right = size.width - 8.dp.toPx()
    val place = row.place
    if (place != null) {
        right -= place.size.width + 16.dp.toPx()
        drawText(place, row.placeColor, Offset(right + 8.dp.toPx(), top + (height - place.size.height) / 2f))
    }
    val time = row.time
    if (time != null) {
        right -= time.size.width + 8.dp.toPx()
        drawText(time, row.timeColor, Offset(right, top + (height - time.size.height) / 2f))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCentered(
    layout: TextLayoutResult,
    y: Float,
    color: Color,
) {
    drawText(layout, color, Offset((size.width - layout.size.width) / 2f, y))
}

@Composable
fun CalendarPane(
    month: YearMonth,
    selected: LocalDate,
    tasks: List<TaskItem>,
    onShift: (Int) -> Unit,
    onPick: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            IconButton(onClick = { onShift(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
            }
            Text(
                text = monthTitle(month),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = { onShift(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            weekLetters.forEach { letter ->
                Text(
                    text = letter,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        monthCells(month).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    if (date == null) {
                        Box(Modifier.weight(1f).size(44.dp))
                    } else {
                        val today = LocalDate.now()
                        val marked = tasks.any { homeDay(it, today) == date && !it.done }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            DayDot(date, selected = date == selected, onClick = { onPick(date) })
                            Box(
                                Modifier
                                    .padding(bottom = 4.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (marked) Color(MARK_PURPLE) else Color.Transparent),
                            )
                        }
                    }
                }
            }
        }
        TaskList(
            tasks = tasksForDay(tasks, selected, LocalDate.now()),
            empty = "Sin tareas",
            onToggle = onToggle,
            onOpen = onOpen,
            onReorder = onReorder,
            onPlace = onPlace,
            today = LocalDate.now(),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DayDot(date: LocalDate, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val today = date == LocalDate.now()
    Box(modifier.size(44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (selected) Color(MARK_PURPLE) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                color = when {
                    selected -> Color.White
                    today -> Color(MARK_PURPLE)
                    else -> MaterialTheme.colorScheme.onSurface
                },
                fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}
