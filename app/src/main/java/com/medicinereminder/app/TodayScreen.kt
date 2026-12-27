package com.medicinereminder.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

    val narrow = LocalConfiguration.current.screenWidthDp < 380

    Page({ Header("TODAY", longDay(today)) }, gap = 0) {
        val summary = RoundedCornerShape(20.dp)
        Column(
            Modifier.padding(bottom = 20.dp).fillMaxWidth().clip(summary)
                .background(Brush.linearGradient(listOf(Color(0xFF1E4A44), Color(0xFF332A56))))
                .border(1.dp, Colors.border, summary).padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                IconBox(Icons.Default.MedicalServices, 28, 10, 16, Colors.ink, Color(0x29FFFFFF))
                Text("DOSES REMAINING", style = Type.eyebrow, color = Colors.ink)
            }
            Text("$remaining", Modifier.padding(top = 6.dp), style = Type.stat)
            Text(
                if (doses.isEmpty()) "Add a medicine to start your reminder schedule."
                else "${doses.size - remaining} of ${doses.size} taken today",
                Modifier.padding(top = 2.dp), style = Type.body, color = Colors.ink.copy(alpha = 0.85f),
            )
            if (doses.isEmpty()) {
                AppButton("Add medicine", Modifier.padding(top = 14.dp), Kind.Secondary, onClick = openMedicines)
            }
        }

        val hint = "Tap a meal card to change its time"
        if (narrow) {
            Column(Modifier.padding(bottom = 10.dp), Arrangement.spacedBy(4.dp)) {
                Title("Timeline")
                Caption(hint)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                Title("Timeline")
                Caption(hint)
            }
        }

        items.forEach { item ->
            val meal = item.meal
            val dot = when {
                meal != null -> Colors.card
                item.status == "taken" -> Colors.placeholder
                else -> Colors.primary
            }
            val ring = if (meal != null) Colors.accent else dot
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Text(
                    clock(item.at), Modifier.width(if (narrow) 56.dp else 66.dp).padding(top = 15.dp),
                    style = Type.h3.copy(fontSize = if (narrow) 11.sp else 12.sp, lineHeight = 16.sp),
                )
                Box(
                    Modifier.width(if (narrow) 16.dp else 22.dp).fillMaxHeight().drawBehind {
                        drawLine(Colors.border, Offset(1.dp.toPx(), 0f), Offset(1.dp.toPx(), size.height), 2.dp.toPx())
                        val center = Offset(1.dp.toPx(), 23.dp.toPx())
                        drawCircle(dot, 4.dp.toPx(), center)
                        drawCircle(ring, 4.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                    },
                )
                val card = Modifier.weight(1f).padding(bottom = 14.dp)
                val padding = PaddingValues(horizontal = 18.dp, vertical = 24.dp)
                if (meal != null) {
                    GlassCard(card, padding, onClick = { editingMeal = meal }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Title(meal.capitalised())
                                Muted(
                                    if (item.overridden) "Changed for today" else "Default time — tap to change",
                                    Modifier.padding(top = 6.dp),
                                )
                            }
                            Icon(Icons.Default.ChevronRight, "Change ${meal.capitalised()} time for today", Modifier.size(18.dp), Colors.muted)
                        }
                    }
                } else {
                    val medicine = item.medicine!!
                    val missed = item.status != "taken" && item.at < now
                    GlassCard(card, padding) {
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                            Title(medicine.name, Modifier.weight(1f))
                            val (ink, fill) = when {
                                missed -> Colors.danger to Colors.dangerSoft
                                item.status == "taken" -> Colors.primary to Colors.primarySoft
                                else -> Colors.warning to Colors.warningSoft
                            }
                            Text(
                                if (missed) "MISSED" else item.status.uppercase(),
                                Modifier.background(fill, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
                                style = Type.eyebrow.copy(fontSize = 9.sp, lineHeight = 12.sp, letterSpacing = 0.sp), color = ink,
                            )
                        }
                        Title(
                            "${plain(medicine.amount)} pill${if (medicine.amount == 1.0) "" else "s"}",
                            Modifier.padding(top = 6.dp), Colors.primary,
                        )
                        Muted(describe(item.schedule!!), Modifier.padding(top = 6.dp))
                        if (item.status != "taken") {
                            Row(Modifier.padding(top = 16.dp), Arrangement.spacedBy(10.dp)) {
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
        Dialog(onDismissRequest = { editingMeal = null }) {
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.fillMaxWidth().clip(shape).background(Colors.dialog)
                    .border(1.dp, Colors.borderStrong, shape).padding(18.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                Text("Today’s $meal", style = Type.h1.copy(fontSize = 19.sp, lineHeight = 24.sp))
                Muted("Only today’s linked reminders will move.")
                TimeField("Time", time) { time = it }
                val useDefault: @Composable (Modifier) -> Unit = { modifier ->
                    AppButton("Use default", modifier, Kind.Secondary) {
                        update {
                            val times = it.mealOverrides[key].orEmpty() - meal
                            it.copy(mealOverrides = if (times.isEmpty()) it.mealOverrides - key else it.mealOverrides + (key to times))
                        }
                        editingMeal = null
                    }
                }
                val saveToday: @Composable (Modifier) -> Unit = { modifier ->
                    AppButton("Save for today", modifier) {
                        update { it.copy(mealOverrides = it.mealOverrides + (key to (it.mealOverrides[key].orEmpty() + (meal to time)))) }
                        editingMeal = null
                    }
                }
                if (narrow) {
                    useDefault(Modifier.fillMaxWidth())
                    saveToday(Modifier.fillMaxWidth())
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        useDefault(Modifier.weight(1f))
                        saveToday(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
