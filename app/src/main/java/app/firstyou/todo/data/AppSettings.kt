package app.firstyou.todo.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("first_todo_settings")

data class Settings(
    val dark: Boolean = true,
    val accent: Int = DEFAULT_ACCENT,
    val capacityMinutes: Int = DEFAULT_CAPACITY,
    val calendarOn: Boolean = false,
    val calendarId: Long? = null,
    val calendarCopied: Boolean = false,
)

const val DEFAULT_ACCENT = 0xFF7986CB.toInt()
const val MARK_PURPLE = 0xFF9B6DFF.toInt()
const val DEFAULT_CAPACITY = 8 * 60

class AppSettings(private val context: Context) {
    private val darkKey = booleanPreferencesKey("dark")
    private val accentKey = intPreferencesKey("accent")
    private val capacityKey = intPreferencesKey("capacity")
    private val calendarOnKey = booleanPreferencesKey("calendar_on")
    private val calendarIdKey = longPreferencesKey("calendar_id")
    private val calendarCopiedKey = booleanPreferencesKey("calendar_copied")

    val flow: Flow<Settings> = context.store.data.map { prefs ->
        Settings(
            dark = prefs[darkKey] ?: true,
            accent = prefs[accentKey] ?: DEFAULT_ACCENT,
            capacityMinutes = prefs[capacityKey] ?: DEFAULT_CAPACITY,
            calendarOn = prefs[calendarOnKey] ?: false,
            calendarId = prefs[calendarIdKey],
            calendarCopied = prefs[calendarCopiedKey] ?: false,
        )
    }

    suspend fun setDark(dark: Boolean) {
        context.store.edit { it[darkKey] = dark }
    }

    suspend fun setAccent(color: Int) {
        context.store.edit { it[accentKey] = color }
    }

    suspend fun setCapacity(minutes: Int) {
        context.store.edit { it[capacityKey] = minutes }
    }

    suspend fun setCalendarOn(on: Boolean) {
        context.store.edit {
            it[calendarOnKey] = on
            if (!on) {
                it.remove(calendarIdKey)
                it[calendarCopiedKey] = false
            }
        }
    }

    suspend fun setCalendarCopied(copied: Boolean) {
        context.store.edit { it[calendarCopiedKey] = copied }
    }

    suspend fun setCalendarId(id: Long) {
        context.store.edit {
            it[calendarOnKey] = true
            it[calendarIdKey] = id
        }
    }
}
