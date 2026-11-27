package app.firstyou.todo.data

data class ParsedTask(
    val title: String,
    val tagNames: List<String>,
    val timeMinutes: Int?,
)

private val tagPattern = Regex("#([^\\s#@]+)")
private val timePattern = Regex("@(\\d{1,2})(?::(\\d{2}))?")

fun parseQuickAdd(raw: String): ParsedTask {
    val tags = tagPattern.findAll(raw).map { it.groupValues[1] }.distinct().toList()
    val time = timePattern.find(raw)?.let { match ->
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
    }
    val title = raw
        .replace(tagPattern, " ")
        .replace(timePattern, " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return ParsedTask(title, tags, time)
}

fun formatTime(minutes: Int): String {
    val hour = minutes / 60
    val minute = minutes % 60
    return "%d:%02d".format(hour, minute)
}

fun formatSpan(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "${rest}m"
        rest == 0 -> "${hours}h"
        else -> "${hours}h ${rest}m"
    }
}
