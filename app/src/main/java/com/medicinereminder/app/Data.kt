package com.medicinereminder.app

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

val MEALS = listOf("breakfast", "lunch", "dinner")

/** type is "meal" or "fixed"; dates are "yyyy-MM-dd" and times 24-hour "HH:mm", as in the backup file. */
data class Schedule(
    val id: String,
    val type: String = "meal",
    val meal: String = "breakfast",
    val relation: String = "after",
    val offsetMinutes: Int = 0,
    val time: String = "20:00",
)

data class Medicine(
    val id: String,
    val name: String,
    val amount: Double,
    val totalQuantity: Double,
    val startDate: String,
    val endDate: String,
    val schedules: List<Schedule>,
    val enabled: Boolean = true,
    val createdAt: String,
    val updatedAt: String,
)

data class DoseRecord(
    val id: String,
    val medicineId: String,
    val scheduleId: String,
    val date: String,
    val scheduledAt: String,
    val status: String,
    val takenAt: String? = null,
    val delayedUntil: String? = null,
)

/** repeat is "once" (uses date) or "weekly" (uses weekdays, 0 = Sunday). */
data class Alarm(
    val id: String,
    val title: String,
    val notes: String? = null,
    val time: String,
    val repeat: String,
    val date: String? = null,
    val weekdays: List<Int> = emptyList(),
    val createdAt: String,
)

data class Water(
    val enabled: Boolean = false,
    val mode: String = "interval",
    val intervalHours: Int = 2,
    val startTime: String = "08:00",
    val weekdays: List<Int> = listOf(1, 2, 3, 4, 5),
)

data class Sleep(val enabled: Boolean = false, val time: String = "22:00")

data class AppData(
    val medicines: List<Medicine> = emptyList(),
    val mealDefaults: Map<String, String> = mapOf("breakfast" to "08:00", "lunch" to "13:00", "dinner" to "20:00"),
    val mealOverrides: Map<String, Map<String, String>> = emptyMap(),
    val doseRecords: Map<String, DoseRecord> = emptyMap(),
    val alarms: List<Alarm> = emptyList(),
    val water: Water = Water(),
    val sleep: Sleep = Sleep(),
    val snoozeMinutes: Int = 15,
)

fun at(date: LocalDate, time: String): Long =
    LocalDateTime.of(date, LocalTime.parse(time)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun checkTime(value: String) = value.also { require(Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(it)) }
private fun checkDate(value: String) = value.also { LocalDate.parse(it) }
private fun checkStamp(value: String) = value.also { Instant.parse(it) }

private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).ifEmpty { null }
private fun <T> JSONArray?.map(transform: (JSONArray, Int) -> T): List<T> =
    if (this == null) emptyList() else List(length()) { transform(this, it) }
private fun <T> JSONArray?.objects(transform: (JSONObject) -> T): List<T> = map { a, i -> transform(a.getJSONObject(i)) }
private fun JSONArray?.ints(): List<Int> = map { a, i -> a.getInt(i) }
private fun JSONObject?.keyList(): List<String> = this?.keys()?.asSequence()?.toList() ?: emptyList()

/**
 * Reads the same version 1 JSON the React Native app exported, so old backups import.
 * Returns null if it is not a backup; throws on a damaged one.
 */
fun parseAppData(text: String): AppData? {
    val root = JSONObject(text)
    if (root.optInt("version") != 1) return null
    val defaults = AppData()

    val medicines = root.optJSONArray("medicines").objects { m ->
        Medicine(
            id = m.getString("id"),
            name = m.getString("name"),
            amount = m.getDouble("amount"),
            totalQuantity = m.optDouble("totalQuantity", 0.0),
            startDate = checkDate(m.getString("startDate")),
            endDate = checkDate(m.getString("endDate")),
            schedules = m.optJSONArray("schedules").objects { s ->
                val fixed = s.getString("type") == "fixed"
                Schedule(
                    id = s.getString("id"),
                    type = if (fixed) "fixed" else "meal",
                    meal = if (fixed) "breakfast" else s.getString("meal").also { require(it in MEALS) },
                    relation = s.optString("relation", "after"),
                    offsetMinutes = s.optInt("offsetMinutes"),
                    time = if (fixed) checkTime(s.getString("time")) else "20:00",
                )
            },
            enabled = m.optBoolean("enabled", true),
            createdAt = m.optString("createdAt"),
            updatedAt = m.optString("updatedAt"),
        )
    }

    fun times(o: JSONObject?) = o.keyList().filter { it in MEALS }.associateWith { checkTime(o!!.getString(it)) }

    val overrides = root.optJSONObject("mealOverrides")
    val records = root.optJSONObject("doseRecords")

    val alarms = root.optJSONArray("alarms").objects { a ->
        val title = a.optString("title", "Reminder")
        val old = a.text("dateTime")
        if (a.text("repeat") == null && old != null) {
            // Oldest shape: a single "dateTime".
            val whenLocal = Instant.parse(old).atZone(ZoneId.systemDefault())
            Alarm(
                a.text("id") ?: "alarm-${whenLocal.toEpochSecond()}", title, a.text("notes"),
                "%02d:%02d".format(java.util.Locale.ROOT, whenLocal.hour, whenLocal.minute), "once",
                whenLocal.toLocalDate().toString(), emptyList(), a.optString("createdAt"),
            )
        } else {
            val once = a.getString("repeat") == "once"
            Alarm(
                a.getString("id"), title, a.text("notes"), checkTime(a.getString("time")),
                if (once) "once" else "weekly",
                if (once) checkDate(a.getString("date")) else null,
                a.optJSONArray("weekdays").ints(), a.optString("createdAt"),
            )
        }
    }

    val w = root.optJSONObject("waterReminder")
    val s = root.optJSONObject("sleepReminder")
    return AppData(
        medicines = medicines,
        mealDefaults = defaults.mealDefaults + times(root.optJSONObject("mealDefaults")),
        mealOverrides = overrides.keyList().associate { checkDate(it) to times(overrides!!.getJSONObject(it).optJSONObject("times")) },
        doseRecords = records.keyList().associateWith { id ->
            val r = records!!.getJSONObject(id)
            DoseRecord(
                id, r.getString("medicineId"), r.getString("scheduleId"), checkDate(r.getString("date")),
                checkStamp(r.getString("scheduledAt")), r.getString("status"),
                r.text("takenAt")?.let(::checkStamp), r.text("delayedUntil")?.let(::checkStamp),
            )
        },
        alarms = alarms,
        water = if (w == null) defaults.water else Water(
            w.optBoolean("enabled"), w.optString("mode", "interval"),
            w.optInt("intervalHours", 2).coerceAtLeast(1), checkTime(w.optString("startTime", "08:00")),
            w.optJSONArray("weekdays")?.ints() ?: defaults.water.weekdays,
        ),
        sleep = if (s == null) defaults.sleep else Sleep(s.optBoolean("enabled"), checkTime(s.optString("time", "22:00"))),
        snoozeMinutes = root.optInt("snoozeMinutes", 15),
    )
}

private fun obj(vararg pairs: Pair<String, Any?>) = JSONObject().apply { pairs.forEach { (k, v) -> if (v != null) put(k, v) } }
private fun <T> array(items: Iterable<T>, transform: (T) -> Any?) = JSONArray().apply { items.forEach { put(transform(it)) } }
private fun map(entries: Map<String, *>, transform: (String) -> Any) =
    JSONObject().apply { entries.keys.forEach { put(it, transform(it)) } }

fun AppData.toJson(): JSONObject = obj(
    "version" to 1,
    "medicines" to array(medicines) { m ->
        obj(
            "id" to m.id, "name" to m.name, "amount" to m.amount, "totalQuantity" to m.totalQuantity,
            "startDate" to m.startDate, "endDate" to m.endDate, "enabled" to m.enabled,
            "createdAt" to m.createdAt, "updatedAt" to m.updatedAt,
            "schedules" to array(m.schedules) { s ->
                if (s.type == "fixed") obj("id" to s.id, "type" to s.type, "time" to s.time)
                else obj("id" to s.id, "type" to s.type, "meal" to s.meal, "relation" to s.relation, "offsetMinutes" to s.offsetMinutes)
            },
        )
    },
    "mealDefaults" to map(mealDefaults) { mealDefaults.getValue(it) },
    "mealOverrides" to map(mealOverrides) { date ->
        val times = mealOverrides.getValue(date)
        obj("date" to date, "times" to map(times) { times.getValue(it) })
    },
    "doseRecords" to map(doseRecords) { id ->
        val r = doseRecords.getValue(id)
        obj(
            "id" to r.id, "medicineId" to r.medicineId, "scheduleId" to r.scheduleId, "date" to r.date,
            "scheduledAt" to r.scheduledAt, "status" to r.status, "takenAt" to r.takenAt, "delayedUntil" to r.delayedUntil,
        )
    },
    // "notificationIds" stays in the file so the React Native app can still read a backup.
    "alarms" to array(alarms) { a ->
        obj(
            "id" to a.id, "title" to a.title, "notes" to a.notes, "time" to a.time, "repeat" to a.repeat, "date" to a.date,
            "weekdays" to if (a.repeat == "weekly") array(a.weekdays) { it } else null,
            "notificationIds" to JSONArray(), "createdAt" to a.createdAt,
        )
    },
    "waterReminder" to obj(
        "enabled" to water.enabled, "mode" to water.mode, "intervalHours" to water.intervalHours,
        "startTime" to water.startTime, "weekdays" to array(water.weekdays) { it }, "notificationIds" to JSONArray(),
    ),
    "sleepReminder" to obj("enabled" to sleep.enabled, "time" to sleep.time, "notificationIds" to JSONArray()),
    "snoozeMinutes" to snoozeMinutes,
)
