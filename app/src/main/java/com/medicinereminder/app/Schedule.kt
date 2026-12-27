package com.medicinereminder.app

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.max

const val FOLLOW_UP_MILLIS = 15 * 60_000L
private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

/** A meal (meal != null) or a dose (medicine and schedule != null) on the Today timeline. */
data class TimelineItem(
    val id: String,
    val at: Long,
    val meal: String? = null,
    val overridden: Boolean = false,
    val medicine: Medicine? = null,
    val schedule: Schedule? = null,
    val status: String = "pending",
)

fun isActiveOn(medicine: Medicine, date: LocalDate): Boolean =
    medicine.enabled && medicine.startDate <= date.toString() && medicine.endDate >= date.toString()

fun doseTime(date: LocalDate, schedule: Schedule, mealTimes: Map<String, String>): Long {
    if (schedule.type == "fixed") return at(date, schedule.time)
    val direction = if (schedule.relation == "before") -1 else 1
    return at(date, mealTimes.getValue(schedule.meal)) + direction * schedule.offsetMinutes * 60_000L
}

fun timeline(data: AppData, date: LocalDate): List<TimelineItem> {
    val override = data.mealOverrides[date.toString()].orEmpty()
    val mealTimes = data.mealDefaults + override
    val meals = MEALS.map {
        TimelineItem("meal:$it:$date", at(date, mealTimes.getValue(it)), meal = it, overridden = it in override)
    }
    val doses = data.medicines.filter { isActiveOn(it, date) }.flatMap { medicine ->
        medicine.schedules.map { schedule ->
            val id = "${medicine.id}:${schedule.id}:$date"
            val record = data.doseRecords[id]
            val time = record?.delayedUntil?.let { Instant.parse(it).toEpochMilli() } ?: doseTime(date, schedule, mealTimes)
            TimelineItem(id, time, medicine = medicine, schedule = schedule, status = record?.status ?: "pending")
        }
    }
    return (meals + doses).sortedBy { it.at }
}

fun daysOfSupply(totalQuantity: Double, amountPerDose: Double, timesPerDay: Int): Int {
    val usage = amountPerDose * max(timesPerDay, 1)
    return if (usage <= 0) 0 else max(1, ceil(totalQuantity / usage).toInt())
}

fun endDate(start: LocalDate, totalQuantity: Double, amountPerDose: Double, timesPerDay: Int): LocalDate =
    start.plusDays(daysOfSupply(totalQuantity, amountPerDose, timesPerDay) - 1L)

data class Reminder(val at: Long, val key: String, val title: String, val body: String)

/** 0 = Sunday, like the saved data. */
private fun weekday(date: LocalDate) = date.dayOfWeek.value % 7

/** Every notification due between [from] and [to], both inclusive, oldest first. */
fun reminders(data: AppData, from: Long, to: Long): List<Reminder> {
    fun dateOf(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val out = mutableListOf<Reminder>()
    fun add(time: Long, key: String, title: String, body: String) {
        if (time in from..to) out += Reminder(time, key, title, body)
    }

    // Start a day early: a delayed dose or a follow-up can run past midnight.
    var date = dateOf(from).minusDays(1)
    val last = dateOf(to)
    while (date <= last) {
        for (item in timeline(data, date)) {
            val medicine = item.medicine ?: continue
            if (item.status == "taken") continue
            add(item.at, item.id, medicine.name, "Time to take it — tap to mark as taken.")
            add(item.at + FOLLOW_UP_MILLIS, "${item.id}:again", medicine.name, "Still not marked as taken — you haven't confirmed this dose yet.")
        }
        val day = weekday(date)
        if (data.water.enabled && data.water.mode == "weekly" && day in data.water.weekdays) {
            add(at(date, data.water.startTime), "water", "Drink some water", "It's been a while — stay hydrated.")
        }
        if (data.sleep.enabled) add(at(date, data.sleep.time), "sleep", "Time to sleep", "Wind down and get some rest.")
        for (alarm in data.alarms) {
            val due = if (alarm.repeat == "once") alarm.date == date.toString() else day in alarm.weekdays
            if (due) add(at(date, alarm.time), alarm.id, alarm.title, alarm.notes ?: "Reminder")
        }
        date = date.plusDays(1)
    }

    if (data.water.enabled && data.water.mode == "interval") {
        val step = data.water.intervalHours.coerceAtLeast(1) * HOUR
        val anchor = at(dateOf(from), data.water.startTime)
        var slot = from + Math.floorMod(anchor - from, step)
        while (slot <= to) {
            add(slot, "water", "Drink some water", "It's been a while — stay hydrated.")
            slot += step
        }
    }
    return out.sortedBy { it.at }
}

/** When to wake up next: the first reminder after [now], or in a week to look again. */
fun nextWake(data: AppData, now: Long): Long =
    minOf(reminders(data, now + 1, now + 8 * DAY).firstOrNull()?.at ?: Long.MAX_VALUE, now + 7 * DAY)

/** The next water or sleep reminder, for the Settings screen. */
fun nextPreview(data: AppData, key: String, now: Long): Long? =
    reminders(data, now + 1, now + 8 * DAY).firstOrNull { it.key == key }?.at

val AI_MEDICINE_PROMPT = """
You are helping fill out a medicine reminder app. Based on the medicine instructions I give you below, respond with ONLY a single JSON object — no markdown, no code fences, no explanation, nothing before or after it — in exactly this shape:

{
  "name": string,               // medicine name
  "amountPerDose": number,      // pills taken per dose, e.g. 1
  "totalQuantity": number,      // total pills in the prescription, e.g. 30
  "startDate": "YYYY-MM-DD",    // today if not specified
  "schedules": [                // one entry per daily dose time
    { "type": "meal", "meal": "breakfast" | "lunch" | "dinner" }
    // OR, for a specific clock time instead of a meal:
    // { "type": "fixed", "time": "HH:mm" }  (24-hour format)
  ]
}

Here are my medicine instructions:

""".trimStart()

data class ParsedMedicine(val name: String, val amount: Double, val total: Double, val startDate: String, val schedules: List<Schedule>)

/** Validates the JSON an AI returned for [AI_MEDICINE_PROMPT]; null if it does not match. */
fun parseMedicineJson(text: String): ParsedMedicine? = runCatching {
    val cleaned = text.trim().replace(Regex("^```(json)?\\s*", RegexOption.IGNORE_CASE), "").replace(Regex("```\\s*$"), "")
    val root = JSONObject(cleaned)
    val name = root.get("name") as String
    val amount = (root.get("amountPerDose") as Number).toDouble()
    val total = (root.get("totalQuantity") as Number).toDouble()
    val start = root.get("startDate") as String
    val entries = root.getJSONArray("schedules")
    require(name.isNotBlank() && amount > 0 && total > 0 && entries.length() > 0)
    require(Regex("\\d{4}-\\d{2}-\\d{2}").matches(start))
    val schedules = List(entries.length()) { i ->
        val entry = entries.getJSONObject(i)
        when (entry.getString("type")) {
            "meal" -> Schedule(newId("schedule"), meal = entry.getString("meal").also { require(it in MEALS) })
            "fixed" -> Schedule(newId("schedule"), type = "fixed", time = entry.getString("time").also {
                require(Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(it))
            })
            else -> error("unknown schedule type")
        }
    }
    ParsedMedicine(name.trim(), amount, total, start, schedules)
}.getOrNull()

fun newId(prefix: String): String = "$prefix-${java.util.UUID.randomUUID()}"
