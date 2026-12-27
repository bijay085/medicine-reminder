package com.medicinereminder.app

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var data by mutableStateOf(AppData())
    private var saveFailed by mutableStateOf(false)
    private var onPermission: ((Boolean) -> Unit)? = null

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        syncReminders(this, data)
        onPermission?.invoke(notificationsAllowed())
        onPermission = null
    }

    private fun notificationsAllowed() = NotificationManagerCompat.from(this).areNotificationsEnabled()

    /** Asks for the notification permission if needed, then reports whether reminders can be shown. */
    fun withNotifications(result: (Boolean) -> Unit) {
        if (notificationsAllowed() || Build.VERSION.SDK_INT < 33) {
            result(notificationsAllowed())
        } else {
            onPermission = result
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun update(change: (AppData) -> AppData) {
        data = change(data)
        saveFailed = !saveData(this, data)
        syncReminders(this, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        data = loadData(this)
        syncReminders(this, data)
        if (data.medicines.isNotEmpty() || data.alarms.isNotEmpty() || data.water.enabled || data.sleep.enabled) {
            withNotifications {}
        }
        setContent { AppTheme { App() } }
    }

    @Composable
    private fun App() {
        var screen by remember { mutableStateOf(Screen.Today) }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            // A reminder receiver never writes data, so only the clock needs refreshing.
            now = System.currentTimeMillis()
            syncReminders(this@MainActivity, data)
        }
        LaunchedEffect(Unit) {
            while (true) {
                delay(30_000)
                now = System.currentTimeMillis()
            }
        }

        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(Colors.background, Colors.backgroundMid, Colors.backgroundEnd)))
                .drawBehind {
                    // The three faint circles of the old background: diameter, then the circle's top-left corner.
                    fun orb(color: Color, size: Float, x: Float, y: Float) =
                        drawCircle(color, size.dp.toPx() / 2, Offset(x + size.dp.toPx() / 2, y + size.dp.toPx() / 2))
                    orb(Color(0x14C29BFF), 260f, this.size.width - 120.dp.toPx(), -140.dp.toPx())
                    orb(Color(0x0DFF8FCF), 180f, -120.dp.toPx(), 300.dp.toPx())
                    orb(Color(0x0F5FF5D2), 300f, this.size.width - 140.dp.toPx(), this.size.height - 120.dp.toPx())
                },
        ) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                if (saveFailed) {
                    Text(
                        "Changes could not be saved on this device.",
                        Modifier.fillMaxWidth().background(Colors.dangerSoft).padding(16.dp, 10.dp),
                        style = Type.link, color = Colors.danger, textAlign = TextAlign.Center,
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                        when (screen) {
                            Screen.Today -> TodayScreen(data, now, ::update) { screen = Screen.Medicines }
                            Screen.Medicines -> MedicinesScreen(this@MainActivity, data, ::update)
                            Screen.Alarms -> AlarmsScreen(this@MainActivity, data, ::update)
                            Screen.History -> HistoryScreen(data)
                            Screen.Settings -> SettingsScreen(this@MainActivity, data, ::update)
                        }
                    }
                }
                BottomNav(screen) { screen = it }
            }
        }
    }
}

@Composable
private fun BottomNav(active: Screen, onChange: (Screen) -> Unit) {
    val shell = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(shell).background(Colors.navigation).border(1.dp, Colors.border, shell).padding(5.dp),
    ) {
        Screen.entries.forEach {
            val selected = active == it
            val color = if (selected) Colors.accent else Colors.muted
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                    .background(if (selected) Colors.accentSoft else Color.Transparent)
                    .semantics { this.selected = selected }
                    .press(0.68f, role = Role.Tab) { onChange(it) }
                    .heightIn(min = 52.dp),
                Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                Alignment.CenterHorizontally,
            ) {
                Icon(if (selected) it.activeIcon else it.icon, null, Modifier.size(20.dp), color)
                Text(
                    it.name, maxLines = 1, color = color,
                    style = Type.link.copy(fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
                )
            }
        }
    }
}

private enum class Screen(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Today(Icons.Outlined.Today, Icons.Filled.Today),
    Medicines(Icons.Outlined.MedicalServices, Icons.Filled.MedicalServices),
    Alarms(Icons.Outlined.Alarm, Icons.Filled.Alarm),
    History(Icons.Outlined.Schedule, Icons.Filled.Schedule),
    Settings(Icons.Outlined.Tune, Icons.Filled.Tune),
}
