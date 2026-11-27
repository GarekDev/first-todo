package app.firstyou.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.firstyou.todo.data.MARK_PURPLE
import app.firstyou.todo.data.TaskItem
import app.firstyou.todo.data.loadLabel
import app.firstyou.todo.data.plannedMinutes
import app.firstyou.todo.data.tasksForDay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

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

@Composable
fun PlannerPane(
    day: LocalDate,
    tasks: List<TaskItem>,
    capacity: Int,
    onPick: (LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = weekStart(day)
    Column(modifier.verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            weekLetters.forEach { letter ->
                Text(
                    text = letter,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            (0..6).forEach { offset ->
                val date = start.plusDays(offset.toLong())
                DayDot(date, selected = date == day, onClick = { onPick(date) }, modifier = Modifier.weight(1f))
            }
        }
        (0..13).forEach { offset ->
            val date = day.plusDays(offset.toLong())
            DayBlock(date, tasks, capacity, onAdd, onToggle, onOpen, onReorder)
        }
    }
}

@Composable
private fun DayBlock(
    date: LocalDate,
    tasks: List<TaskItem>,
    capacity: Int,
    onAdd: (LocalDate) -> Unit,
    onToggle: (TaskItem) -> Unit,
    onOpen: (TaskItem) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    val rows = tasksForDay(tasks, date)
    val heading = date.dayOfWeek.getDisplayName(TextStyle.FULL, spanish)
        .replaceFirstChar { it.titlecase(spanish) } + " " + date.dayOfMonth
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            text = loadLabel(plannedMinutes(rows), capacity),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )
        TaskList(
            tasks = rows,
            empty = "Sin tareas",
            onToggle = onToggle,
            onOpen = onOpen,
            onReorder = onReorder,
            scrolling = false,
        )
        TextButton(onClick = { onAdd(date) }, modifier = Modifier.padding(start = 8.dp)) {
            Text("+ Agregar")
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
                        val marked = tasks.any { it.day == date && !it.done }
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
            tasks = tasksForDay(tasks, selected),
            empty = "Sin tareas",
            onToggle = onToggle,
            onOpen = onOpen,
            onReorder = onReorder,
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
