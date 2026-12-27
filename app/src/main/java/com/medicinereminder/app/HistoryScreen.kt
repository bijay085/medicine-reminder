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

    Page({ Header("HISTORY", "Dose log", "Every dose you've marked taken or delayed.") }, gap = 20) {
        if (days.isEmpty()) {
            EmptyCard(Icons.Outlined.Schedule, "No history yet", "Doses you mark taken or delayed on the Today screen will show up here.")
        }
        days.forEach { (date, records) ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(longDay(LocalDate.parse(date)), Modifier.padding(start = 2.dp), style = Type.h3, color = Colors.muted)
                GlassCard(padding = PaddingValues(4.dp)) {
                    records.sortedByDescending { Instant.parse(it.scheduledAt) }.forEachIndexed { index, record ->
                        if (index > 0) HorizontalDivider(color = Colors.border)
                        val taken = record.status == "taken"
                        val color = if (taken) Colors.primary else Colors.warning
                        Row(Modifier.padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                            IconBox(
                                if (taken) Icons.Default.CheckCircle else Icons.Default.WatchLater, 36, 12, 18, color,
                                if (taken) Colors.primarySoft else Colors.warningSoft,
                            )
                            Column(Modifier.weight(1f)) {
                                Label(data.medicines.find { it.id == record.medicineId }?.name ?: "Deleted medicine")
                                val extra = when {
                                    taken && record.takenAt != null -> " · Taken ${clock(record.takenAt)}"
                                    !taken && record.delayedUntil != null -> " · Delayed to ${clock(record.delayedUntil)}"
                                    else -> ""
                                }
                                Caption("Scheduled ${clock(record.scheduledAt)}$extra", Modifier.padding(top = 3.dp))
                            }
                            Text(
                                record.status.uppercase(), color = color,
                                style = Type.eyebrow.copy(fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.6.sp, color = color),
                            )
                        }
                    }
                }
            }
        }
    }
}
