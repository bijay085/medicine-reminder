package com.medicinereminder.app

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate

@Composable
fun MedicinesScreen(activity: MainActivity, data: AppData, update: ((AppData) -> AppData) -> Unit) {
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Medicine?>(null) }
    var deleting by remember { mutableStateOf<Medicine?>(null) }

    if (editorOpen) {
        BackHandler { editorOpen = false }
        MedicineForm(activity, editing, onCancel = { editorOpen = false }) { medicine ->
            update { current ->
                val exists = current.medicines.any { it.id == medicine.id }
                current.copy(
                    medicines = if (exists) current.medicines.map { if (it.id == medicine.id) medicine else it }
                    else current.medicines + medicine,
                )
            }
            editorOpen = false
            activity.withNotifications {}
        }
        return
    }

    fun openNew() {
        editing = null
        editorOpen = true
    }

    ScreenColumn {
        Header("MEDICINES", "Your medicines") { AppButton("Add", icon = Icons.Default.Add) { openNew() } }

        if (data.medicines.isEmpty()) {
            EmptyCard(Icons.Outlined.MedicalServices, "No medicines yet", "Enter the exact medicine, amount, and timing from your instructions.") {
                AppButton("Add your first medicine") { openNew() }
            }
            return@ScreenColumn
        }

        val lastTaken = data.doseRecords.values.filter { it.status == "taken" && it.takenAt != null }
            .maxByOrNull { Instant.parse(it.takenAt!!) }
        GlassCard {
            Label(
                "${data.medicines.size} total · ${data.medicines.count { it.enabled }} active · " +
                    "${plain(data.medicines.sumOf { it.totalQuantity })} pills left",
            )
            Muted(
                if (lastTaken == null) "Nothing taken yet"
                else "${data.medicines.find { it.id == lastTaken.medicineId }?.name ?: "Medicine"} last taken ${clock(lastTaken.takenAt!!)}",
            )
        }

        data.medicines.forEach { medicine ->
            GlassCard(Modifier.alpha(if (medicine.enabled) 1f else 0.6f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Title(medicine.name) }
                    Switch(medicine.enabled, { enabled ->
                        update { current ->
                            current.copy(medicines = current.medicines.map {
                                if (it.id == medicine.id) it.copy(enabled = enabled, updatedAt = Instant.now().toString()) else it
                            })
                        }
                    })
                }
                Title("${plain(medicine.amount)} pill${if (medicine.amount == 1.0) "" else "s"} per dose", Colors.primary)
                Muted("${medicine.schedules.size}x daily · ${plain(medicine.totalQuantity)} pills left · runs out ${medicine.endDate}")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppButton("Edit", Modifier.weight(1f), Kind.Secondary) {
                        editing = medicine
                        editorOpen = true
                    }
                    AppButton("Delete", Modifier.weight(1f), Kind.Danger) { deleting = medicine }
                }
            }
        }
    }

    deleting?.let { medicine ->
        Confirm(
            "Delete ${medicine.name}?", "Its saved dose history will also be removed from this device.", "Delete",
            onDismiss = { deleting = null },
        ) {
            update { current ->
                current.copy(
                    medicines = current.medicines.filter { it.id != medicine.id },
                    doseRecords = current.doseRecords.filterValues { it.medicineId != medicine.id },
                )
            }
        }
    }
}

@Composable
private fun MedicineForm(activity: MainActivity, medicine: Medicine?, onCancel: () -> Unit, onSave: (Medicine) -> Unit) {
    var name by remember { mutableStateOf(medicine?.name ?: "") }
    var amount by remember { mutableStateOf(plain(medicine?.amount ?: 1.0)) }
    var total by remember { mutableStateOf(plain(medicine?.totalQuantity ?: 30.0)) }
    var start by remember { mutableStateOf(medicine?.startDate ?: LocalDate.now().toString()) }
    var schedules by remember {
        mutableStateOf(medicine?.schedules?.ifEmpty { null } ?: listOf(Schedule(newId("schedule"))))
    }
    var error by remember { mutableStateOf<String?>(null) }
    var aiOpen by remember { mutableStateOf(false) }
    var aiJson by remember { mutableStateOf("") }
    var aiError by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    // Bumped after an AI fill so the time inputs re-read their values.
    var filled by remember { mutableIntStateOf(0) }

    fun number(text: String) = text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() }

    fun change(index: Int, schedule: Schedule) {
        schedules = schedules.mapIndexed { i, old -> if (i == index) schedule else old }
    }

    fun save() {
        val perDose = number(amount)
        val quantity = number(total)
        error = when {
            name.isBlank() -> "Enter the medicine name."
            perDose == null -> "Amount per dose must be greater than zero."
            quantity == null -> "Enter how many pills you have."
            runCatching { LocalDate.parse(start) }.isFailure -> "Pick a valid start date."
            else -> null
        }
        if (error != null) return
        // The form only offers "with a meal" or a fixed time.
        val saved = schedules.map {
            if (it.type == "fixed") it else it.copy(relation = "after", offsetMinutes = 0)
        }
        val now = Instant.now().toString()
        playSound(activity, R.raw.add)
        onSave(
            Medicine(
                medicine?.id ?: newId("medicine"), name.trim(), perDose!!, quantity!!, start,
                endDate(LocalDate.parse(start), quantity, perDose, saved.size).toString(),
                saved, medicine?.enabled ?: true, medicine?.createdAt ?: now, now,
            ),
        )
    }

    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onCancel) { Text("‹ Cancel", color = Colors.accent) }
            Spacer(Modifier.width(12.dp))
            Title(if (medicine == null) "Add medicine" else "Edit medicine")
        }

        GlassCard {
            TextButton({ aiOpen = !aiOpen }) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = Colors.accent)
                Spacer(Modifier.width(8.dp))
                Text("Fill from AI instead ${if (aiOpen) "▴" else "▾"}", color = Colors.accent)
            }
            if (aiOpen) {
                Muted("Copy the prompt, paste it into any AI chat along with your prescription, then paste the JSON it replies with below.")
                FullButton("Copy AI prompt", Kind.Secondary, Icons.Default.ContentCopy) {
                    activity.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("AI prompt", AI_MEDICINE_PROMPT))
                    notice = "Prompt copied" to "Paste it into any AI chat, add your prescription details, then paste the JSON it gives you back here."
                }
                Field("Paste JSON here", aiJson, { aiJson = it; aiError = null }, placeholder = "{ \"name\": ... }", lines = 4)
                aiError?.let { ErrorBox(it) }
                FullButton("Fill form", icon = Icons.Default.Check) {
                    val parsed = parseMedicineJson(aiJson)
                    if (parsed == null) {
                        aiError = "That doesn't look like valid JSON in the expected shape — check it matches the prompt's format."
                    } else {
                        name = parsed.name
                        amount = plain(parsed.amount)
                        total = plain(parsed.total)
                        start = parsed.startDate
                        schedules = parsed.schedules
                        filled++
                        aiJson = ""
                        aiOpen = false
                    }
                }
            }
        }

        GlassCard {
            Field("Medicine name", name, { name = it }, placeholder = "e.g. Amoxicillin")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Pills per dose", amount, { amount = it }, Modifier.weight(1f), "1", KeyboardType.Decimal)
                Field("Pills you have", total, { total = it }, Modifier.weight(1f), "30", KeyboardType.Number)
            }
            DateField("Start date", start) { start = it }
            val perDose = number(amount)
            val quantity = number(total)
            val from = runCatching { LocalDate.parse(start) }.getOrNull()
            if (perDose != null && quantity != null && from != null) {
                val days = daysOfSupply(quantity, perDose, schedules.size)
                Text(
                    "Lasts $days day${if (days == 1) "" else "s"} · runs out ${from.plusDays(days - 1L)}",
                    color = Colors.accent,
                )
            }
        }

        Column {
            Title("Reminder times")
            Muted("Add each daily time for this medicine.")
        }

        schedules.forEachIndexed { index, schedule ->
            key(schedule.id, filled) {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Label("Time ${index + 1}") }
                        if (schedules.size > 1) {
                            TextButton({ schedules = schedules.filterIndexed { i, _ -> i != index } }) {
                                Text("Remove", color = Colors.danger)
                            }
                        }
                    }
                    Chips("Type", listOf("meal" to "With a meal", "fixed" to "Fixed time"), { it == schedule.type }) {
                        change(index, schedule.copy(type = it))
                    }
                    if (schedule.type == "meal") {
                        Chips("Meal", MEALS.map { it to it.replaceFirstChar(Char::uppercase) }, { it == schedule.meal }) {
                            change(index, schedule.copy(meal = it))
                        }
                    } else {
                        TimeField("Fixed time", schedule.time) { change(index, schedules[index].copy(time = it)) }
                    }
                }
            }
        }

        FullButton("Add another time", Kind.Secondary, Icons.Default.AddCircle) {
            schedules = schedules + Schedule(newId("schedule"))
        }
        error?.let { ErrorBox(it) }
        FullButton(if (medicine == null) "Add medicine" else "Save changes", icon = Icons.Default.Check) { save() }
    }

    Notice(notice) { notice = null }
}
