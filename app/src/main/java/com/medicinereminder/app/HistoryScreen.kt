package com.medicinereminder.app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate

@Composable
fun HistoryScreen(data: AppData) {
    val days = data.doseRecords.values.filter { it.status != "pending" }
        .groupBy { it.date }.toSortedMap(reverseOrder())

    ScreenColumn {
        Header("HISTORY", "Dose log", "Every dose you've marked taken or delayed.")
        if (days.isEmpty()) {
            EmptyCard(Icons.Outlined.Schedule, "No history yet", "Doses you mark taken or delayed on the Today screen will show up here.")
        }
        days.forEach { (date, records) ->
            Muted(longDay(LocalDate.parse(date)))
            GlassCard {
                records.sortedByDescending { Instant.parse(it.scheduledAt) }.forEachIndexed { index, record ->
                    if (index > 0) HorizontalDivider(color = Colors.border)
                    val taken = record.status == "taken"
                    val color = if (taken) Colors.primary else Colors.warning
                    Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Icon(if (taken) Icons.Default.CheckCircle else Icons.Default.Schedule, null, tint = color)
                        Column(Modifier.weight(1f)) {
                            Label(data.medicines.find { it.id == record.medicineId }?.name ?: "Deleted medicine")
                            val extra = when {
                                taken && record.takenAt != null -> " · Taken ${clock(record.takenAt)}"
                                !taken && record.delayedUntil != null -> " · Delayed to ${clock(record.delayedUntil)}"
                                else -> ""
                            }
                            Muted("Scheduled ${clock(record.scheduledAt)}$extra")
                        }
                        Text(record.status.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
