package app.firstyou.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.MARK_PURPLE
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.homeDay
import app.firstyou.todo.data.loadLabel
import app.firstyou.todo.data.plannedMinutes
import app.firstyou.todo.data.tasksForDay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged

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

@Composable
fun PlannerPane(
    focus: LocalDate,
    tasks: List<TaskItem>,
    capacity: Int,
    onPick: (LocalDate) -> Unit,
    onFocus: (LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val dates = remember(today) { plannerDates(today) }
    val indexOf = remember(dates) { dates.withIndex().associate { it.value to it.index } }
    val firstDay = dates.first()
    val firstWeek = remember(firstDay) { weekStart(firstDay) }
    val weekCount = remember(dates) {
        ChronoUnit.WEEKS.between(firstWeek, weekStart(dates.last())).toInt() + 1
    }
    fun pageOf(day: LocalDate) = ChronoUnit.WEEKS.between(firstWeek, weekStart(day)).toInt().coerceIn(0, weekCount - 1)
    val anchor = if (focus in indexOf) focus else today
    val days = rememberLazyListState(initialFirstVisibleItemIndex = indexOf[anchor] ?: 0)
    val pager = rememberPagerState(initialPage = pageOf(anchor)) { weekCount }
    val focusNow = rememberUpdatedState(focus)
    var shown by remember { mutableStateOf(anchor) }
    var fromPager by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (focus !in indexOf) onFocus(today)
    }
    LaunchedEffect(days, pager) {
        snapshotFlow { days.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                if (fromPager) return@collect
                val day = dates.getOrNull(index) ?: return@collect
                shown = day
                if (day != focusNow.value) onFocus(day)
                val page = pageOf(day)
                if (pager.currentPage != page && !pager.isScrollInProgress) pager.scrollToPage(page)
            }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val monday = firstWeek.plusWeeks(page.toLong())
                if (weekStart(shown) == monday) return@collect
                val target = if (monday.isBefore(firstDay)) firstDay else monday
                val index = indexOf[target] ?: return@collect
                fromPager = true
                shown = target
                onPick(target)
                days.scrollToItem(index)
                fromPager = false
            }
    }
    LaunchedEffect(focus) {
        if (days.isScrollInProgress || pager.isScrollInProgress) return@LaunchedEffect
        val index = indexOf[focus] ?: return@LaunchedEffect
        if (days.firstVisibleItemIndex != index) days.scrollToItem(index)
    }
    Column(modifier) {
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
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) { page ->
            val monday = firstWeek.plusWeeks(page.toLong())
            Row(Modifier.fillMaxWidth()) {
                (0..6).forEach { offset ->
                    val date = monday.plusDays(offset.toLong())
                    val available = !date.isBefore(firstDay) && !date.isAfter(dates.last())
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DayDot(
                            date = date,
                            selected = date == focus,
                            onClick = { if (available) onPick(date) },
                            modifier = Modifier.alpha(if (available) 1f else 0.28f),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
        LazyColumn(state = days, modifier = Modifier.weight(1f)) {
            items(dates, key = { it.toEpochDay() }) { date ->
                DayBlock(
                    date = date,
                    tasks = tasks,
                    today = today,
                    capacity = capacity,
                    onAdd = onAdd,
                    onToggle = onToggle,
                    onOpen = onOpen,
                    onReorder = onReorder,
                    onPlace = onPlace,
                )
            }
        }
    }
}

private fun plannerDates(today: LocalDate): List<LocalDate> {
    val first = today.minusDays(1)
    val count = ChronoUnit.DAYS.between(first, today.plusDays(365)).toInt() + 1
    return List(count) { first.plusDays(it.toLong()) }
}

@Composable
private fun DayBlock(
    date: LocalDate,
    tasks: List<TaskItem>,
    today: LocalDate,
    capacity: Int,
    onAdd: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onPlace: (TaskItem, LocalDate) -> Unit,
) {
    val rows = tasksForDay(tasks, date, today)
    Column(
        Modifier.fillMaxWidth().padding(top = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = dayHeading(date),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Text(
            text = loadLabel(plannedMinutes(rows), capacity),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            textAlign = TextAlign.Center,
        )
        if (rows.isEmpty()) {
            Text(
                text = "Sin tareas",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                textAlign = TextAlign.Center,
            )
        } else {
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
            )
        }
        TextButton(onClick = { onAdd(date) }) {
            Text("Agregar")
        }
    }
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
