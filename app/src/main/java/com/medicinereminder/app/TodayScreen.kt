package com.medicinereminder.app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId

private fun describe(schedule: Schedule) = when {
    schedule.type == "fixed" -> "Fixed time"
    schedule.offsetMinutes == 0 -> "With ${schedule.meal}"
    else -> "${schedule.offsetMinutes} min ${schedule.relation} ${schedule.meal}"
}

private fun String.capitalised() = replaceFirstChar(Char::uppercase)

@Composable
fun TodayScreen(data: AppData, now: Long, update: ((AppData) -> AppData) -> Unit, openMedicines: () -> Unit) {
    val context = LocalContext.current
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val items = timeline(data, today)
    val doses = items.filter { it.medicine != null }
    val remaining = doses.count { it.status != "taken" }
    var editingMeal by remember { mutableStateOf<String?>(null) }

    fun record(item: TimelineItem, current: AppData, change: (DoseRecord) -> DoseRecord): AppData {
        val existing = current.doseRecords[item.id] ?: DoseRecord(
            item.id, item.medicine!!.id, item.schedule!!.id, today.toString(),
            Instant.ofEpochMilli(item.at).toString(), "pending",
        )
        return current.copy(doseRecords = current.doseRecords + (item.id to change(existing)))
    }

    ScreenColumn {
        Header("TODAY", longDay(today))
        GlassCard {
            Text("DOSES REMAINING", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
            Text("$remaining", fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Muted(
                if (doses.isEmpty()) "Add a medicine to start your reminder schedule."
                else "${doses.size - remaining} of ${doses.size} taken today",
            )
            if (doses.isEmpty()) AppButton("Add medicine", kind = Kind.Secondary, onClick = openMedicines)
        }
        Column {
            Title("Timeline")
            Muted("Tap a meal card to change its time")
        }

        items.forEach { item ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                Text(clock(item.at), Modifier.width(66.dp).padding(top = 18.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                val meal = item.meal
                if (meal != null) {
                    GlassCard(Modifier.weight(1f), onClick = { editingMeal = meal }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Title(meal.capitalised())
                                Muted(if (item.overridden) "Changed for today" else "Default time — tap to change")
                            }
                            Icon(Icons.Default.ChevronRight, "Change ${meal.capitalised()} time for today", tint = Colors.muted)
                        }
                    }
                } else {
                    val medicine = item.medicine!!
                    val missed = item.status != "taken" && item.at < now
                    GlassCard(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) { Title(medicine.name) }
                            Text(
                                if (missed) "MISSED" else item.status.uppercase(),
                                color = when {
                                    missed -> Colors.danger
                                    item.status == "taken" -> Colors.primary
                                    else -> Colors.warning
                                },
                                fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Title("${plain(medicine.amount)} pill${if (medicine.amount == 1.0) "" else "s"}", Colors.primary)
                        Muted(describe(item.schedule!!))
                        if (item.status != "taken") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppButton("Taken", Modifier.weight(1f)) {
                                    playSound(context, R.raw.complete)
                                    update { current ->
                                        record(item, current) { it.copy(status = "taken", takenAt = Instant.now().toString()) }
                                    }
                                }
                                AppButton("+${data.snoozeMinutes} min", Modifier.weight(1f), Kind.Secondary) {
                                    playSound(context, R.raw.snooze)
                                    val until = Instant.ofEpochMilli(item.at + data.snoozeMinutes * 60_000L).toString()
                                    update { current ->
                                        record(item, current) { it.copy(status = "delayed", delayedUntil = until) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingMeal?.let { meal ->
        val key = today.toString()
        var time by remember(meal) {
            mutableStateOf(data.mealOverrides[key]?.get(meal) ?: data.mealDefaults.getValue(meal))
        }
        AlertDialog(
            onDismissRequest = { editingMeal = null },
            title = { Text("Today’s $meal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Muted("Only today’s linked reminders will move.")
                    TimeField("Time", time) { time = it }
                }
            },
            confirmButton = {
                TextButton({
                    update { it.copy(mealOverrides = it.mealOverrides + (key to (it.mealOverrides[key].orEmpty() + (meal to time)))) }
                    editingMeal = null
                }) { Text("Save for today") }
            },
            dismissButton = {
                TextButton({
                    update {
                        val times = it.mealOverrides[key].orEmpty() - meal
                        it.copy(mealOverrides = if (times.isEmpty()) it.mealOverrides - key else it.mealOverrides + (key to times))
                    }
                    editingMeal = null
                }) { Text("Use default") }
            },
        )
    }
}
