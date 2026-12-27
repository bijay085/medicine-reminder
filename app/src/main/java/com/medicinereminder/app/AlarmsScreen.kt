package com.medicinereminder.app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

private val DAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private fun describe(alarm: Alarm): String {
    if (alarm.repeat == "once" && alarm.date != null) {
        return "${shortDate(LocalDate.parse(alarm.date))} · ${clock(LocalTime.parse(alarm.time))}"
    }
    val days = alarm.weekdays.sorted()
    val names = if (days.size == 7) "Every day" else days.joinToString { DAY_NAMES[it] }
    return "$names · ${clock(LocalTime.parse(alarm.time))}"
}

@Composable
fun AlarmsScreen(activity: MainActivity, data: AppData, update: ((AppData) -> AppData) -> Unit) {
    var formOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var deleting by remember { mutableStateOf<Alarm?>(null) }

    fun open(alarm: Alarm?) {
        editing = alarm
        formOpen = true
    }

    Page({
        Header("ALARMS", "Your alarms", "One-off or repeating alerts — appointments, refills, anything.") {
            AppButton(if (formOpen) "Close" else "Add", icon = if (formOpen) Icons.Default.Close else Icons.Default.Add) {
                if (formOpen) formOpen = false else open(null)
            }
        }
    }) {

        if (formOpen) {
            key(editing?.id) {
                AlarmForm(activity, editing) { saved ->
                    update { current ->
                        val exists = current.alarms.any { it.id == saved.id }
                        current.copy(
                            alarms = if (exists) current.alarms.map { if (it.id == saved.id) saved else it }
                            else current.alarms + saved,
                        )
                    }
                    formOpen = false
                }
            }
        }

        if (data.alarms.isEmpty() && !formOpen) {
            EmptyCard(Icons.Outlined.Alarm, "No alarms yet", "Add one for anything tied to a specific time — a one-off date, or a repeating weekly alert.") {
                FullButton("Add an alarm") { open(null) }
            }
        }

        data.alarms.sortedBy { if (it.repeat == "once") "${it.date}T${it.time}" else "9999-${it.time}" }.forEach { alarm ->
            GlassCard(padding = PaddingValues(16.dp), gap = 14) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBox(
                        if (alarm.repeat == "weekly") Icons.Default.Repeat else Icons.Default.Alarm,
                        40, 13, 18, fill = Colors.accentSoft,
                    )
                    Column(Modifier.weight(1f)) {
                        Title(alarm.title)
                        Caption(describe(alarm), Modifier.padding(top = 3.dp), Colors.accent)
                        alarm.notes?.let { Muted(it, Modifier.padding(top = 4.dp)) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppButton("Edit", Modifier.weight(1f), Kind.Secondary) { open(alarm) }
                    AppButton("Delete", Modifier.weight(1f), Kind.Danger) { deleting = alarm }
                }
            }
        }
    }

    deleting?.let { alarm ->
        Confirm("Delete this alarm?", "It will no longer notify you.", "Delete", onDismiss = { deleting = null }) {
            update { current -> current.copy(alarms = current.alarms.filter { it.id != alarm.id }) }
        }
    }
}

@Composable
private fun AlarmForm(activity: MainActivity, existing: Alarm?, onSave: (Alarm) -> Unit) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var repeat by remember { mutableStateOf(existing?.repeat ?: "once") }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var time by remember { mutableStateOf(existing?.time ?: "09:00") }
    var weekdays by remember { mutableStateOf(existing?.weekdays?.ifEmpty { null } ?: listOf(1, 2, 3, 4, 5)) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        error = when {
            title.isBlank() -> "Give this alarm a name, like \"Hospital appointment\"."
            repeat == "once" && at(LocalDate.parse(date), time) <= System.currentTimeMillis() ->
                "Pick a date and time in the future."
            repeat == "weekly" && weekdays.isEmpty() -> "Pick at least one day."
            else -> null
        }
        if (error != null) return
        activity.withNotifications { allowed ->
            if (!allowed) {
                error = "Notifications are blocked for this app — enable them in your phone settings."
                return@withNotifications
            }
            playSound(activity, R.raw.add)
            val once = repeat == "once"
            onSave(
                Alarm(
                    existing?.id ?: newId("alarm"), title.trim(), notes.trim().ifEmpty { null }, time, repeat,
                    if (once) date else null, if (once) emptyList() else weekdays,
                    existing?.createdAt ?: Instant.now().toString(),
                ),
            )
        }
    }

    GlassCard(padding = PaddingValues(18.dp), gap = 18) {
        Field("Name", title, { title = it }, placeholder = "e.g. Hospital appointment")
        Field("Notes (optional)", notes, { notes = it }, placeholder = "e.g. Bring insurance card")
        Chips("Repeat", listOf("once" to "One-off date", "weekly" to "Weekly"), { it == repeat }) { repeat = it }
        if (repeat == "once") DateField("Date", date, LocalDate.now()) { date = it }
        else WeekdayPicker(weekdays) { weekdays = it }
        TimeField("Time", time) { time = it }
        error?.let { ErrorBox(it) }
        FullButton(if (existing == null) "Save alarm" else "Save changes", icon = Icons.Default.Alarm) { save() }
    }
}
