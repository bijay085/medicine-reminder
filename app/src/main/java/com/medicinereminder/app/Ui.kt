package com.medicinereminder.app

import android.app.DatePickerDialog
import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object Colors {
    val background = Color(0xFF0A0A1A)
    val backgroundMid = Color(0xFF170F35)
    val backgroundEnd = Color(0xFF1C1142)
    val navigation = Color(0x8C120C2A)
    val card = Color(0xFF16112C)
    val dialog = Color(0xFF1C1636)
    val ink = Color(0xFFF9F7FF)
    val muted = Color(0xFFADA8CC)
    val primary = Color(0xFF5FF5D2)
    val primaryInk = Color(0xFF04261F)
    val primarySoft = Color(0x295FF5D2)
    val accent = Color(0xFFB99BFF)
    val accentSoft = Color(0x29B99BFF)
    val border = Color(0x24FFFFFF)
    val danger = Color(0xFFFF9FB0)
    val dangerSoft = Color(0x29FF6381)
    val warning = Color(0xFFFFD37A)
    val warningSoft = Color(0x29FFC35A)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Colors.primary, onPrimary = Colors.primaryInk, secondary = Colors.accent,
        background = Colors.background, onBackground = Colors.ink, surface = Colors.dialog, onSurface = Colors.ink,
        surfaceContainerHigh = Colors.dialog, onSurfaceVariant = Colors.muted, error = Colors.danger,
    ),
) {
    CompositionLocalProvider(LocalContentColor provides Colors.ink, content = content)
}

private fun formatter(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())

fun clock(millis: Long): String = clock(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime())
fun clock(time: LocalTime): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(time)
fun clock(stamp: String): String = clock(Instant.parse(stamp).toEpochMilli())
fun longDay(date: LocalDate): String = formatter("EEEE, MMMM d").format(date)
fun shortDate(date: LocalDate): String = formatter("EEE, MMM d, yyyy").format(date)
fun dayAndTime(millis: Long): String =
    formatter("EEE ").format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())) + clock(millis)
fun plain(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

/** A short one-shot sound; never required for anything to work. */
fun playSound(context: Context, sound: Int) {
    MediaPlayer.create(context, sound)?.apply {
        setOnCompletionListener { it.release() }
        start()
    }
}

@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    content = content,
)

@Composable
fun Header(eyebrow: String, title: String, subtitle: String? = null, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow, color = Colors.accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
            Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) Muted(subtitle)
        }
        action()
    }
}

@Composable
fun Title(text: String, color: Color = Colors.ink) = Text(text, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)

@Composable
fun Label(text: String) = Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = Colors.muted, fontSize = 13.sp)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val inner: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(18.dp), Arrangement.spacedBy(10.dp), content = content)
    }
    val shape = RoundedCornerShape(18.dp)
    val border = BorderStroke(1.dp, Colors.border)
    if (onClick == null) Surface(modifier.fillMaxWidth(), shape, Colors.card, Colors.ink, border = border, content = inner)
    else Surface(onClick, modifier.fillMaxWidth(), shape = shape, color = Colors.card, contentColor = Colors.ink, border = border, content = inner)
}

enum class Kind { Primary, Secondary, Danger }

@Composable
fun AppButton(
    label: String,
    modifier: Modifier = Modifier,
    kind: Kind = Kind.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val (container, content) = when (kind) {
        Kind.Primary -> Colors.primary to Colors.primaryInk
        Kind.Secondary -> Color(0xFF2A2450) to Colors.ink
        Kind.Danger -> Color(0xFF3A1826) to Colors.danger
    }
    Button(
        onClick, modifier.heightIn(min = 48.dp), enabled, RoundedCornerShape(12.dp),
        ButtonDefaults.buttonColors(container, content),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FullButton(label: String, kind: Kind = Kind.Primary, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) =
    AppButton(label, Modifier.fillMaxWidth(), kind, icon, enabled, onClick)

@Composable
fun EmptyCard(icon: ImageVector, title: String, text: String, action: @Composable () -> Unit = {}) = GlassCard {
    Icon(icon, null, tint = Colors.accent)
    Title(title)
    Muted(text)
    action()
}

@Composable
fun ErrorBox(text: String, color: Color = Colors.danger, background: Color = Colors.dangerSoft) =
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), background) {
        Text(text, Modifier.padding(12.dp), color = color, fontSize = 13.sp)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(label: String, options: List<Pair<T, String>>, selected: (T) -> Boolean, onClick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, text) ->
                FilterChip(
                    selected(value), { onClick(value) }, { Text(text) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Colors.muted, selectedContainerColor = Colors.accentSoft, selectedLabelColor = Colors.accent,
                    ),
                )
            }
        }
    }
}

/** Multi-select weekdays, Monday first; 0 = Sunday. */
@Composable
fun WeekdayPicker(value: List<Int>, onChange: (List<Int>) -> Unit) = Chips(
    "On these days",
    listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 0 to "Sun"),
    { it in value },
) { day -> onChange(if (day in value) value - day else value + day) }

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
) = OutlinedTextField(
    value, onChange, modifier,
    label = { Text(label) },
    placeholder = { Text(placeholder, color = Color(0xFF6E6890)) },
    keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    singleLine = lines == 1,
    minLines = lines,
    shape = RoundedCornerShape(13.dp),
)

/** 12-hour hour, minute and AM/PM input that reports 24-hour "HH:mm" whenever the three are valid. */
@Composable
fun TimeField(label: String, value: String, onChange: (String) -> Unit) {
    val initial = LocalTime.parse(value)
    var hour by remember { mutableStateOf(((initial.hour + 11) % 12 + 1).toString()) }
    var minute by remember { mutableStateOf("%02d".format(Locale.ROOT, initial.minute)) }
    var pm by remember { mutableStateOf(initial.hour >= 12) }

    fun commit() {
        val h = hour.toIntOrNull() ?: return
        val m = minute.toIntOrNull() ?: return
        if (h in 1..12 && m in 0..59) onChange("%02d:%02d".format(Locale.ROOT, h % 12 + if (pm) 12 else 0, m))
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(label)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun box(text: String, description: String, set: (String) -> Unit) = OutlinedTextField(
                text,
                { set(it.filter(Char::isDigit).take(2)); commit() },
                Modifier.width(68.dp),
                placeholder = { Text(description) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontSize = 17.sp),
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
            )
            box(hour, "8") { hour = it }
            Text(":", fontSize = 18.sp)
            box(minute, "00") { minute = it }
            Spacer(Modifier.width(8.dp))
            listOf(false to "AM", true to "PM").forEach { (isPm, text) ->
                FilterChip(
                    pm == isPm, { pm = isPm; commit() }, { Text(text) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = Colors.muted, selectedContainerColor = Colors.accentSoft, selectedLabelColor = Colors.accent,
                    ),
                )
            }
        }
    }
}

/** Date input backed by the system date picker. */
@Composable
fun DateField(label: String, value: String, minimum: LocalDate? = null, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val date = runCatching { LocalDate.parse(value) }.getOrElse { LocalDate.now() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(label)
        OutlinedButton(
            {
                val dialog = DatePickerDialog(
                    context, { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day).toString()) },
                    date.year, date.monthValue - 1, date.dayOfMonth,
                )
                if (minimum != null) {
                    dialog.datePicker.minDate = minimum.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
                dialog.show()
            },
            Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(13.dp),
        ) { Text(shortDate(date), color = Colors.ink) }
    }
}

@Composable
fun Confirm(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(action, color = Colors.danger) } },
    dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
)

@Composable
fun Notice(message: Pair<String, String>?, onDismiss: () -> Unit) {
    if (message == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(message.first) },
        text = { Text(message.second) },
        confirmButton = { TextButton(onDismiss) { Text("OK") } },
    )
}
