package com.medicinereminder.app

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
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

    Page({ Header("MEDICINES", "Your medicines") { AppButton("Add", icon = Icons.Default.Add) { openNew() } } }) {
        if (data.medicines.isEmpty()) {
            EmptyCard(Icons.Outlined.MedicalServices, "No medicines yet", "Enter the exact medicine, amount, and timing from your instructions.") {
                FullButton("Add your first medicine") { openNew() }
            }
            return@Page
        }

        val lastTaken = data.doseRecords.values.filter { it.status == "taken" && it.takenAt != null }
            .maxByOrNull { Instant.parse(it.takenAt!!) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(Icons.Outlined.MedicalServices, Colors.accent, "${data.medicines.size}", "total")
                Stat(Icons.Outlined.PowerSettingsNew, Colors.primary, "${data.medicines.count { it.enabled }}", "active")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(Icons.Outlined.Layers, Colors.warning, plain(data.medicines.sumOf { it.totalQuantity }), "pills left")
                Stat(
                    Icons.Outlined.CheckCircle, Colors.primary,
                    lastTaken?.let { taken -> data.medicines.find { it.id == taken.medicineId }?.name ?: "Medicine" } ?: "—",
                    lastTaken?.let { "last taken ${clock(it.takenAt!!)}" } ?: "nothing taken yet",
                )
            }
        }

        data.medicines.forEach { medicine ->
            GlassCard(Modifier.alpha(if (medicine.enabled) 1f else 0.6f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title(medicine.name, Modifier.weight(1f))
                    AppSwitch(medicine.enabled, "${if (medicine.enabled) "Disable" else "Enable"} ${medicine.name}") { enabled ->
                        update { current ->
                            current.copy(medicines = current.medicines.map {
                                if (it.id == medicine.id) it.copy(enabled = enabled, updatedAt = Instant.now().toString()) else it
                            })
                        }
                    }
                }
                Text(
                    "${plain(medicine.amount)} pill${if (medicine.amount == 1.0) "" else "s"} per dose",
                    Modifier.padding(top = 10.dp), style = Type.h3.copy(fontSize = 15.sp), color = Colors.primary,
                )
                Caption(
                    "${medicine.schedules.size}x daily · ${plain(medicine.totalQuantity)} pills left · runs out ${medicine.endDate}",
                    Modifier.padding(top = 3.dp),
                )
                Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(10.dp)) {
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
private fun RowScope.Stat(icon: ImageVector, tint: Color, value: String, label: String) =
    GlassCard(Modifier.weight(1f), PaddingValues(13.dp), gap = 3) {
        Icon(icon, null, Modifier.size(16.dp), tint)
        Text(value, Modifier.padding(top = 4.dp), style = Type.h3, maxLines = 1)
        Caption(label)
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

    val card = PaddingValues(18.dp)
    Page(
        {
            Column {
                Row(Modifier.fillMaxWidth().background(Color(0x660C081E)).heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.width(76.dp).heightIn(min = 40.dp).clickable(role = Role.Button, onClick = onCancel),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.ChevronLeft, null, Modifier.size(18.dp), Colors.accent)
                        Text("Cancel", style = Type.link)
                    }
                    Text(
                        if (medicine == null) "Add medicine" else "Edit medicine",
                        Modifier.weight(1f), style = Type.h2, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.width(76.dp))
                }
                HorizontalDivider(color = Colors.border)
                Spacer(Modifier.height(16.dp))
            }
        },
        gap = 16,
    ) {
        GlassCard(padding = card, gap = 20) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { aiOpen = !aiOpen },
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), Colors.accent)
                Text("Fill from AI instead", Modifier.weight(1f), style = Type.h3, color = Colors.accent)
                Icon(if (aiOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, Modifier.size(18.dp), Colors.muted)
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

        GlassCard(padding = card, gap = 20) {
            Field("Medicine name", name, { name = it }, placeholder = "e.g. Amoxicillin", caps = KeyboardCapitalization.Words)
            val perDoseField: @Composable (Modifier) -> Unit = {
                Field("Pills per dose", amount, { amount = it }, it, placeholder = "1", keyboard = KeyboardType.Decimal)
            }
            val totalField: @Composable (Modifier) -> Unit = {
                Field("Pills you have", total, { total = it }, it, placeholder = "30", keyboard = KeyboardType.Number)
            }
            if (LocalConfiguration.current.screenWidthDp < 520) {
                perDoseField(Modifier.fillMaxWidth())
                totalField(Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    perDoseField(Modifier.weight(1f))
                    totalField(Modifier.weight(1f))
                }
            }
            DateField("Start date", start) { start = it }
            val perDose = number(amount)
            val quantity = number(total)
            val from = runCatching { LocalDate.parse(start) }.getOrNull()
            if (perDose != null && quantity != null && from != null) {
                val days = daysOfSupply(quantity, perDose, schedules.size)
                Row(
                    Modifier.fillMaxWidth().background(Colors.accentSoft, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp), Colors.accent)
                    Caption(
                        "Lasts $days day${if (days == 1) "" else "s"} · runs out ${from.plusDays(days - 1L)}",
                        color = Colors.accent,
                    )
                }
            }
        }

        Column {
            Title("Reminder times")
            Caption("Add each daily time for this medicine.", Modifier.padding(top = 2.dp))
        }

        schedules.forEachIndexed { index, schedule ->
            key(schedule.id, filled) {
                GlassCard(padding = card, gap = 20) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Label("Time ${index + 1}") }
                        if (schedules.size > 1) {
                            Caption(
                                "Remove",
                                Modifier.clickable(role = Role.Button) { schedules = schedules.filterIndexed { i, _ -> i != index } }
                                    .padding(horizontal = 4.dp, vertical = 12.dp),
                                Colors.danger,
                            )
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
