package com.medicinereminder.app

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.delay
import android.app.DatePickerDialog
import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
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
    val faint = Color(0x12FFFFFF)
    val input = Color(0x730A0A1A)
    val dialog = Color(0xFF1C1636)
    val ink = Color(0xFFF9F7FF)
    val muted = Color(0xFFADA8CC)
    val placeholder = Color(0xFF6E6890)
    val primary = Color(0xFF5FF5D2)
    val primaryPressed = Color(0xFF33DCB6)
    val primaryInk = Color(0xFF04261F)
    val primarySoft = Color(0x295FF5D2)
    val accent = Color(0xFFB99BFF)
    val accentSoft = Color(0x29B99BFF)
    val border = Color(0x24FFFFFF)
    val borderStrong = Color(0x42FFFFFF)
    val danger = Color(0xFFFF9FB0)
    val dangerSoft = Color(0x29FF6381)
    val warning = Color(0xFFFFD37A)
    val warningSoft = Color(0x29FFC35A)
}

private val Grotesk = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)
private val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private fun style(family: FontFamily, weight: FontWeight, size: Int, line: Int, color: Color) =
    TextStyle(color = color, fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

/** The React Native app's type scale. */
object Type {
    val eyebrow = style(Jakarta, FontWeight.ExtraBold, 11, 14, Colors.accent).copy(letterSpacing = 1.4.sp)
    val h1 = style(Grotesk, FontWeight.Bold, 21, 32, Colors.ink)
    val h2 = style(Grotesk, FontWeight.Bold, 16, 24, Colors.ink)
    val h3 = style(Jakarta, FontWeight.Bold, 14, 19, Colors.ink)
    val stat = style(Grotesk, FontWeight.Bold, 34, 50, Colors.ink)
    val body = style(Jakarta, FontWeight.Normal, 13, 19, Colors.muted)
    val input = style(Jakarta, FontWeight.Medium, 15, 20, Colors.ink)
    val caption = style(Jakarta, FontWeight.Medium, 12, 16, Colors.muted)
    val link = style(Jakarta, FontWeight.Bold, 13, 17, Colors.accent)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Colors.primary, onPrimary = Colors.primaryInk, secondary = Colors.accent,
        background = Colors.background, onBackground = Colors.ink, surface = Colors.dialog, onSurface = Colors.ink,
        surfaceContainerHigh = Colors.dialog, onSurfaceVariant = Colors.muted, error = Colors.danger,
    ),
) {
    CompositionLocalProvider(
        LocalContentColor provides Colors.ink,
        LocalTextStyle provides Type.body.copy(color = Color.Unspecified),
        content = content,
    )
}

private fun formatter(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())

fun clock(millis: Long): String = clock(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime())
fun clock(time: LocalTime): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(time)
fun clock(stamp: String): String = clock(Instant.parse(stamp).toEpochMilli())
fun longDay(date: LocalDate): String = formatter("EEEE, MMMM d").format(date)
fun shortDate(date: LocalDate): String = formatter("EEE, MMM d, yyyy").format(date)
fun alarmDate(date: LocalDate): String = formatter("EEE, MMM d").format(date)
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

/** A screen: header that stays put, content that scrolls under it. */
@Composable
fun Page(
    header: @Composable () -> Unit,
    gap: Int = 14,
    content: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxSize()) {
    header()
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(gap.dp),
        content = content,
    )
}

@Composable
fun Header(eyebrow: String, title: String, subtitle: String? = null, action: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        Arrangement.spacedBy(12.dp),
        if (subtitle == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow, style = Type.eyebrow)
            Text(title, Modifier.padding(top = 2.dp), style = Type.h1)
            if (subtitle != null) Text(subtitle, Modifier.padding(top = 6.dp), style = Type.body)
        }
        action()
    }
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier, color: Color = Colors.ink) =
    Text(text, modifier, style = Type.h2, color = color)

@Composable
fun Label(text: String) = Text(text, style = Type.h3)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = Type.body)

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = Colors.muted) =
    Text(text, modifier, style = Type.caption, color = color)

/** A solid dark card with a faint diagonal sheen. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(18.dp),
    gap: Int = 0,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.press(0.75f, onClick = onClick))
            .clip(shape).background(Colors.card)
            .background(Brush.linearGradient(listOf(Color(0x12FFFFFF), Color(0x03FFFFFF))))
            .border(1.dp, Colors.border, shape)
            
            .padding(padding),
        Arrangement.spacedBy(gap.dp),
        content = content,
    )
}

/** The small rounded square behind a card's icon. */
@Composable
fun IconBox(icon: ImageVector, size: Int = 38, corner: Int = 12, glyph: Int = 20, tint: Color = Colors.accent, fill: Color = Color(0x14FFFFFF)) =
    Box(Modifier.size(size.dp).background(fill, RoundedCornerShape(corner.dp)), Alignment.Center) {
        Icon(icon, null, Modifier.size(glyph.dp), tint)
    }

/** The old app's touch feedback: the control fades (and buttons shrink a little) instead of rippling. */
@Composable
fun Modifier.press(dim: Float, shrink: Float = 1f, enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return graphicsLayer {
        alpha = if (pressed) dim else 1f
        scaleX = if (pressed) shrink else 1f
        scaleY = if (pressed) shrink else 1f
    }.clickable(source, null, enabled, role = role, onClick = onClick)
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
    val content = when (kind) {
        Kind.Primary -> Colors.primaryInk
        Kind.Secondary -> Colors.ink
        Kind.Danger -> Colors.danger
    }
    val shape = RoundedCornerShape(12.dp)
    val fill = when (kind) {
        Kind.Primary -> Modifier.background(Brush.linearGradient(listOf(Colors.primary, Colors.primaryPressed)))
        Kind.Secondary -> Modifier.background(Color(0xFF2A2450)).border(1.dp, Color(0xFF4A4270), shape)
        Kind.Danger -> Modifier.background(Color(0xFF3A1826)).border(1.dp, Color(0xFF6B3040), shape)
    }
    Row(
        modifier.alpha(if (enabled) 1f else 0.45f).press(0.78f, 0.985f, enabled, onClick = onClick).clip(shape).then(fill)
            .heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 12.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), content)
        Text(label, style = Type.h3, color = content, textAlign = TextAlign.Center)
    }
}

@Composable
fun FullButton(label: String, kind: Kind = Kind.Primary, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) =
    AppButton(label, Modifier.fillMaxWidth(), kind, icon, enabled, onClick)

@Composable
fun EmptyCard(icon: ImageVector, title: String, text: String, action: @Composable () -> Unit = {}) =
    GlassCard(padding = PaddingValues(20.dp), gap = 12) {
        IconBox(icon, 48, 16, 24, fill = Colors.accentSoft)
        Title(title)
        Muted(text)
        action()
    }

@Composable
fun ErrorBox(text: String, color: Color = Colors.danger, background: Color = Colors.dangerSoft) =
    Text(
        text,
        Modifier.fillMaxWidth().background(background, RoundedCornerShape(12.dp)).padding(12.dp),
        style = Type.body, color = color,
    )

/** Drawn like the platform switch the old app used: a thin track with a larger thumb over it. */
@Composable
fun AppSwitch(checked: Boolean, description: String, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (checked) 20.dp else 0.dp, label = "switch")
    Box(
        Modifier.size(40.dp, 32.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = description },
        Alignment.CenterStart,
    ) {
        Box(
            Modifier.padding(horizontal = 3.dp).fillMaxWidth().height(14.dp)
                .background(if (checked) Colors.primaryPressed else Color(0xFF4A466B), CircleShape),
        )
        Box(
            Modifier.offset(x = x).size(20.dp).shadow(2.dp, CircleShape)
                .background(if (checked) Colors.primary else Color(0xFFEDEBFA), CircleShape),
        )
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, minWidth: Int, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        Modifier.clip(shape).background(if (selected) Colors.accentSoft else Colors.input)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Colors.accent else Colors.border, shape)
            .semantics { this.selected = selected }
            .press(0.72f, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 42.dp).widthIn(min = minWidth.dp).padding(horizontal = 14.dp),
        Alignment.Center,
    ) {
        Text(text, style = if (selected) Type.link else Type.caption.copy(fontSize = 13.sp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(label: String, options: List<Pair<T, String>>, selected: (T) -> Boolean, onClick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Label(label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, text) -> Chip(text, selected(value), 48) { onClick(value) } }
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

/** The bordered box shared by text, time and date inputs. */
private fun Modifier.inputBox(): Modifier = clip(RoundedCornerShape(13.dp)).background(Colors.input)
    .border(1.dp, Colors.border, RoundedCornerShape(13.dp))

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
    caps: KeyboardCapitalization = KeyboardCapitalization.Sentences,
) = Column(modifier, Arrangement.spacedBy(8.dp)) {
    Label(label)
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = Type.input,
        keyboardOptions = KeyboardOptions(capitalization = caps, keyboardType = keyboard),
        singleLine = lines == 1,
        cursorBrush = SolidColor(Colors.accent),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().inputBox()
                    .heightIn(min = if (lines == 1) 48.dp else 90.dp).padding(horizontal = 14.dp, vertical = 12.dp),
                if (lines == 1) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) Text(placeholder, style = Type.input, color = Colors.placeholder)
                inner()
            }
        },
    )
}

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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(label)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val centered = Type.input.copy(fontSize = 17.sp, textAlign = TextAlign.Center)

            // Focusing a box selects its digits, so typing replaces them.
            @Composable
            fun box(text: String, hint: String, description: String, set: (String) -> Unit) {
                var field by remember { mutableStateOf(TextFieldValue(text)) }
                var focused by remember { mutableStateOf(false) }
                LaunchedEffect(focused) {
                    if (focused) {
                        delay(50) // after the tap has placed its cursor
                        field = field.copy(selection = TextRange(0, 2))
                    }
                }
                BasicTextField(
                    field.copy(text = text),
                    { typed ->
                        val digits = typed.text.filter(Char::isDigit).take(2)
                        field = typed.copy(text = digits)
                        if (digits != text) {
                            set(digits)
                            commit()
                        }
                    },
                    Modifier.width(56.dp).onFocusChanged { focused = it.isFocused }
                        .semantics { contentDescription = "$label $description" },
                    textStyle = centered,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    cursorBrush = SolidColor(Colors.accent),
                    decorationBox = { inner ->
                        Box(Modifier.inputBox().heightIn(min = 48.dp), Alignment.Center) {
                            if (text.isEmpty()) Text(hint, style = centered, color = Colors.placeholder)
                            inner()
                        }
                    },
                )
            }
            box(hour, "8", "hour") { hour = it }
            Text(":", fontSize = 18.sp)
            box(minute, "00", "minute") { minute = it }
            Row(
                Modifier.padding(start = 8.dp).clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Colors.border, RoundedCornerShape(12.dp)),
            ) {
                listOf(false to "AM", true to "PM").forEach { (isPm, text) ->
                    Box(
                        Modifier.background(if (pm == isPm) Colors.accentSoft else Colors.input)
                            .selectable(pm == isPm) { pm = isPm; commit() }
                            .size(48.dp),
                        Alignment.Center,
                    ) {
                        Text(text, style = Type.input.copy(fontSize = 14.sp), color = if (pm == isPm) Colors.accent else Colors.muted)
                    }
                }
            }
        }
    }
}

/** Date input backed by the system date picker. */
@Composable
fun DateField(label: String, value: String, minimum: LocalDate? = null, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val date = runCatching { LocalDate.parse(value) }.getOrElse { LocalDate.now() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(label)
        Box(
            Modifier.fillMaxWidth().inputBox().clickable(role = Role.Button) {
                val dialog = DatePickerDialog(
                    context, android.R.style.Theme_Material_Light_Dialog,
                    { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day).toString()) },
                    date.year, date.monthValue - 1, date.dayOfMonth,
                )
                if (minimum != null) {
                    dialog.datePicker.minDate = minimum.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
                dialog.show()
            }.heightIn(min = 48.dp).padding(horizontal = 14.dp),
            Alignment.CenterStart,
        ) { Text(shortDate(date), style = Type.input) }
    }
}

@Composable
fun Confirm(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val dialog = android.app.AlertDialog.Builder(context, android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(title)
            .setMessage(text)
            .setPositiveButton(action) { _, _ -> onConfirm() }
            .setNegativeButton("Cancel", null)
            .setOnDismissListener { onDismiss() }
            .show()
        onDispose {
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
    }
}

@Composable
fun Notice(message: Pair<String, String>?, onDismiss: () -> Unit) {
    if (message == null) return
    val context = LocalContext.current
    DisposableEffect(message) {
        val dialog = android.app.AlertDialog.Builder(context, android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(message.first)
            .setMessage(message.second)
            .setPositiveButton("OK", null)
            .setOnDismissListener { onDismiss() }
            .show()
        onDispose {
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
    }
}
