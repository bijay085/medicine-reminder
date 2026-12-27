package com.medicinereminder.app

import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

private const val BLOCKED = "Enable notifications for this app in your phone settings."

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    text: String,
    tint: Color = Colors.accent,
    action: @Composable () -> Unit = {},
) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    IconBox(icon, tint = tint)
    Column(Modifier.weight(1f)) {
        Text(title, style = Type.h3, color = Colors.accent)
        Muted(text, Modifier.padding(top = 4.dp))
    }
    action()
}

@Composable
fun SettingsScreen(activity: MainActivity, data: AppData, update: ((AppData) -> AppData) -> Unit) {
    var times by remember { mutableStateOf(data.mealDefaults) }
    var saved by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    // Bumped after an import so the time inputs re-read their values.
    var imported by remember { mutableIntStateOf(0) }
    val now = System.currentTimeMillis()

    /** Runs [change] only if reminders can actually be shown. */
    fun ifAllowed(change: () -> Unit) = activity.withNotifications { allowed ->
        if (allowed) change() else notice = "Notifications blocked" to BLOCKED
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = runCatching {
            parseAppData(activity.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() })
        }
        val restored = result.getOrNull()
        notice = when {
            restored != null -> {
                update { restored }
                times = restored.mealDefaults
                imported++
                "Imported" to "Your backup has been restored."
            }
            result.isSuccess -> "Invalid file" to "That doesn't look like a Medicine Reminder backup."
            else -> "Import failed" to "Something went wrong reading that file."
        }
    }

    fun export() {
        runCatching {
            val file = File(activity.cacheDir, "medicine-reminder-backup.json")
            file.writeText(data.toJson().toString(2))
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("application/json")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            activity.startActivity(Intent.createChooser(send, "Save your Medicine Reminder backup"))
        }.onFailure { notice = "Export failed" to "Something went wrong creating the backup file." }
    }

    val card = PaddingValues(20.dp)
    Page({ Header("SETTINGS", "Preferences", "Meal times, hydration, and notifications.") }, gap = 16) {
        GlassCard(padding = card, gap = 20) {
            Title("Default meal times")
            MEALS.forEach { meal ->
                key(imported) {
                    TimeField(meal.replaceFirstChar(Char::uppercase), times.getValue(meal)) {
                        times = times + (meal to it)
                        saved = false
                    }
                }
            }
            if (saved) ErrorBox("Default meal times saved.", Colors.primary, Colors.primarySoft)
            FullButton("Save default times", icon = Icons.Default.Check) {
                update { it.copy(mealDefaults = times) }
                saved = true
            }
        }

        GlassCard(padding = card, gap = 20) {
            Title("Snooze duration")
            Chips("\"+N min\" delays a dose by", listOf(5, 10, 15, 30).map { it to "$it min" }, { it == data.snoozeMinutes }) { minutes ->
                update { it.copy(snoozeMinutes = minutes) }
            }
        }

        GlassCard(padding = card, gap = 20) {
            val water = data.water
            fun set(next: Water) = update { it.copy(water = next) }
            val next = nextPreview(data, "water", now)
            InfoRow(
                Icons.Outlined.WaterDrop,
                "Water reminder",
                when {
                    !water.enabled -> "A nudge to drink water, independent of your medicines."
                    next != null -> "Next: ${dayAndTime(next)}"
                    else -> "Pick at least one day below."
                },
            ) {
                AppSwitch(water.enabled, "Enable water reminder") { on ->
                    if (on) ifAllowed { set(water.copy(enabled = true)) } else set(water.copy(enabled = false))
                }
            }
            if (water.enabled) {
                Chips("Schedule", listOf("interval" to "Every N hours", "weekly" to "Specific days"), { it == water.mode }) {
                    set(water.copy(mode = it))
                }
                key(imported) { TimeField("Start time", water.startTime) { set(water.copy(startTime = it)) } }
                if (water.mode == "interval") {
                    Chips("Then every", (1..4).map { it to "$it hour${if (it == 1) "" else "s"}" }, { it == water.intervalHours }) {
                        set(water.copy(intervalHours = it))
                    }
                } else {
                    WeekdayPicker(water.weekdays) { set(water.copy(weekdays = it)) }
                }
            }
        }

        GlassCard(padding = card, gap = 20) {
            val sleep = data.sleep
            fun set(next: Sleep) = update { it.copy(sleep = next) }
            val next = nextPreview(data, "sleep", now)
            InfoRow(
                Icons.Outlined.Bedtime,
                "Sleep reminder",
                if (next == null) "A daily nudge that it's time to sleep." else "Next: ${dayAndTime(next)}",
            ) {
                AppSwitch(sleep.enabled, "Enable sleep reminder") { on ->
                    if (on) ifAllowed { set(sleep.copy(enabled = true)) } else set(sleep.copy(enabled = false))
                }
            }
            if (sleep.enabled) key(imported) { TimeField("Time", sleep.time) { set(sleep.copy(time = it)) } }
        }

        GlassCard(padding = card, gap = 20) {
            InfoRow(Icons.Outlined.Notifications, "Notifications", "Send a test alert to confirm reminders work on this phone.")
            FullButton("Send test notification", Kind.Secondary, Icons.Default.Notifications) {
                ifAllowed {
                    scheduleTest(activity)
                    notice = "Sent" to "A test notification will arrive in about 5 seconds."
                }
            }
        }

        GlassCard(padding = card, gap = 20) {
            InfoRow(
                Icons.Outlined.Alarm, "If reminders arrive late or not at all",
                "A 5-second test always fires, but reminders hours away can get silently delayed or dropped by Android's " +
                    "battery saver. Fix it once: open this app's settings, allow \"Alarms & reminders\", and set battery usage to \"Unrestricted\".",
                Colors.warning,
            )
            FullButton("Open app settings", Kind.Secondary, Icons.Default.Settings) {
                activity.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
                )
            }
        }

        GlassCard(padding = card, gap = 20) {
            Title("Backup")
            Muted("Since nothing leaves this device, back up to a file every so often — or before switching phones.")
            FullButton("Export data", Kind.Secondary, Icons.Default.Download) { export() }
            FullButton("Import data", Kind.Danger, Icons.Default.CloudUpload) { confirmImport = true }
        }

        GlassCard(Modifier, PaddingValues(15.dp)) {
            InfoRow(Icons.Outlined.VerifiedUser, "Stored on this device", "Medicines, meal times, and dose status stay local. There is no account or cloud sync.")
        }

        Text(
            "Medicine Reminder · v${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth(),
            style = Type.caption, textAlign = TextAlign.Center,
        )
    }

    if (confirmImport) {
        Confirm(
            "Replace all data?",
            "Importing a backup replaces everything currently on this device — medicines, alarms, history, settings. This cannot be undone.",
            "Import", onDismiss = { confirmImport = false },
        ) { importer.launch(arrayOf("application/json", "text/*")) }
    }
    Notice(notice) { notice = null }
}
