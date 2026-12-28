package pl.streakker.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

internal fun List<Habit>.asJson(): JSONArray = JSONArray().apply {
    for (habit in this@asJson) {
        put(JSONObject().apply {
            put("name", habit.name)
            put("id", habit.id)
            put("days", JSONArray(habit.days.sorted().map { it.toEpochDay() }))
        })
    }
}

internal fun JSONArray.toHabits(): List<Habit> {
    require(length() > 0)
    val ids = HashSet<String>()
    return List(length()) { i ->
        val item = getJSONObject(i)
        val dates = item.getJSONArray("days")
        val id = item.getString("id")
        val name = item.getString("name")
        require(name.isNotBlank() && name.length <= Tracker.NAME_LIMIT)
        require(id.length in 1..64 && ids.add(id))
        Habit(
            name = name,
            id = id,
            days = buildSet {
                for (n in 0 until dates.length()) {
                    val value = LocalDate.ofEpochDay(dates.getLong(n))
                    require(value.year in 1..9999)
                    add(value)
                }
            },
        )
    }
}

/** Version 1.0 used "streakker". It stays local, separate from each signed-in account. */
internal class TrackerStore(context: Context, file: String = "streakker", private val member: Boolean = false) : LocalHabits {
    private val preferences = context.getSharedPreferences(file, Context.MODE_PRIVATE)
    val reminders = ReminderPreferences(preferences)
    val hasTracker: Boolean get() = preferences.contains("tracker")

    override var tracker by mutableStateOf(read())
        private set
    override var synced by mutableStateOf(preferences.getString("synced", null)?.let { JSONArray(it).toHabits() })
        private set

    fun read(): Tracker {
        val json = preferences.getString("tracker", null)
            ?: return if (member) Tracker(listOf(starter())) else Tracker()
        val root = JSONObject(json)
        val habits = root.getJSONArray("habits").toHabits()
        return Tracker(
            habits = habits,
            selectedId = root.getString("selected").takeIf { id -> habits.any { it.id == id } } ?: habits.first().id,
            haptics = root.optBoolean("haptics", true),
            intensity = Intensity.entries.firstOrNull { it.name == root.optString("intensity") }
                ?: Intensity.Normal,
            reduceMotion = root.optBoolean("reduceMotion", false),
            hapticStyle = HapticStyle.entries.firstOrNull { it.name == root.optString("hapticStyle") }
                ?: HapticStyle.System,
            interfaceHaptics = root.optBoolean("interfaceHaptics", true),
        )
    }

    private fun serialize(value: Tracker) = JSONObject().apply {
        put("habits", value.habits.asJson())
        put("selected", value.selectedId)
        put("haptics", value.haptics)
        put("intensity", value.intensity.name)
        put("reduceMotion", value.reduceMotion)
        put("hapticStyle", value.hapticStyle.name)
        put("interfaceHaptics", value.interfaceHaptics)
    }.toString()

    fun save(next: Tracker) {
        preferences.edit { putString("tracker", serialize(next)) }
        tracker = next
    }

    override fun acknowledge(remote: List<Habit>, next: Tracker) {
        if (next == tracker && remote == synced) return
        preferences.edit {
            putString("tracker", serialize(next))
            putString("synced", remote.asJson().toString())
        }
        tracker = next
        synced = remote
    }
}

/** Separate from synced habits and UI state copied when importing guest streaks. */
internal class ReminderPreferences(private val file: SharedPreferences) {
    var settings by mutableStateOf(ReminderSettings(
        enabled = file.getBoolean("reminders", false),
        time = file.getString("reminderTime", null)?.let(LocalTime::parse) ?: ReminderSettings().time,
    ))
        private set

    fun configure(value: ReminderSettings) {
        if (value == settings) return
        file.edit {
            putBoolean("reminders", value.enabled)
            putString("reminderTime", value.time.toString())
            remove("reminderScheduled")
        }
        settings = value
    }

    var scheduled: LocalDate?
        get() = file.getString("reminderScheduled", null)?.let(LocalDate::parse)
        set(value) = file.edit { putString("reminderScheduled", value?.toString()) }

    var delivered: LocalDate?
        get() = file.getString("reminderDelivered", null)?.let(LocalDate::parse)
        set(value) = file.edit { putString("reminderDelivered", value?.toString()) }
}
