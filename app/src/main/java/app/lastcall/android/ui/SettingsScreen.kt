package app.lastcall.android.ui

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lastcall.android.BuildConfig
import app.lastcall.android.PermissionChecks
import app.lastcall.android.Prefs
import app.lastcall.android.R
import app.lastcall.android.countdown.CountdownState
import app.lastcall.android.countdown.Phase
import app.lastcall.android.countdown.QuietHours
import app.lastcall.android.service.BatteryMonitorService

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(resumeCount: Int, onLanguageChanged: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val perms = remember(resumeCount) { PermissionChecks.state(ctx) }
    val countdown by CountdownState.ui.collectAsState()

    var enabled by remember { mutableStateOf(prefs.enabled) }
    var triggerLevel by remember { mutableStateOf(prefs.triggerLevel) }
    var smart by remember { mutableStateOf(prefs.smartEstimate) }
    var vibration by remember { mutableStateOf(prefs.vibrationEnabled) }
    var vibOn by remember { mutableStateOf(prefs.vibrateScreenOnSec) }
    var vibOff by remember { mutableStateOf(prefs.vibrateScreenOffSec) }
    var quiet by remember { mutableStateOf(prefs.quietEnabled) }
    var quietStart by remember { mutableStateOf(prefs.quietStartMin) }
    var quietEnd by remember { mutableStateOf(prefs.quietEndMin) }
    var fullscreen by remember { mutableStateOf(prefs.showInFullscreen) }
    val language = prefs.language

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) PermissionChecks.open(ctx, PermissionChecks.notificationSettingsIntent(ctx))
    }

    fun pickTime(current: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            ctx,
            { _, h, m -> onPicked(h * 60 + m) },
            current / 60, current % 60,
            DateFormat.is24HourFormat(ctx)
        ).show()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---------------------------------------------------------- header
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(size = 52)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        stringResource(if (enabled) R.string.status_active else R.string.status_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        prefs.enabled = it
                        if (it) BatteryMonitorService.start(ctx) else BatteryMonitorService.stop(ctx)
                    }
                )
            }

            // ---------------------------------------------------------- test
            val testRunning = countdown.isTest && countdown.phase != Phase.IDLE
            Button(
                onClick = {
                    if (testRunning) {
                        BatteryMonitorService.start(ctx, BatteryMonitorService.ACTION_STOP_TEST)
                    } else {
                        BatteryMonitorService.start(ctx, BatteryMonitorService.ACTION_START_TEST)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors()
            ) {
                Text(stringResource(if (testRunning) R.string.stop_test else R.string.test))
            }
            Text(
                stringResource(R.string.test_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ---------------------------------------------------------- permissions
            Section(stringResource(R.string.section_permissions)) {
                if (perms.allGranted) {
                    Text(stringResource(R.string.all_permissions_ok), color = MaterialTheme.colorScheme.primary)
                } else {
                    PermissionRow(stringResource(R.string.step_notif_title), perms.notifications) {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PermissionChecks.open(ctx, PermissionChecks.notificationSettingsIntent(ctx))
                        }
                    }
                    PermissionRow(stringResource(R.string.step_overlay_title), perms.overlay) {
                        PermissionChecks.open(ctx, PermissionChecks.overlayIntent(ctx))
                    }
                    PermissionRow(stringResource(R.string.step_battery_title), perms.battery) {
                        PermissionChecks.open(ctx, PermissionChecks.batteryIntent(ctx))
                    }
                    if (PermissionChecks.needsFullScreenStep) {
                        PermissionRow(stringResource(R.string.step_fullscreen_title), perms.fullScreen) {
                            PermissionChecks.open(ctx, PermissionChecks.fullScreenIntent(ctx))
                        }
                    }
                    if (!perms.overlay) {
                        Text(
                            stringResource(R.string.overlay_needed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (PermissionChecks.isSamsung) {
                    Text(
                        stringResource(R.string.step_battery_samsung),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { PermissionChecks.open(ctx, PermissionChecks.appDetailsIntent(ctx)) }) {
                        Text(stringResource(R.string.open_app_settings))
                    }
                }
            }

            // ---------------------------------------------------------- trigger
            Section(stringResource(R.string.section_trigger)) {
                Text(stringResource(R.string.trigger_level), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3).forEach { lvl ->
                        FilterChip(
                            selected = triggerLevel == lvl,
                            onClick = { triggerLevel = lvl; prefs.triggerLevel = lvl },
                            label = { Text("$lvl%") }
                        )
                    }
                }
                SwitchRow(
                    title = stringResource(R.string.smart_estimate),
                    subtitle = stringResource(R.string.smart_estimate_hint),
                    checked = smart,
                    onChange = { smart = it; prefs.smartEstimate = it }
                )
            }

            // ---------------------------------------------------------- vibration
            Section(stringResource(R.string.section_vibration)) {
                SwitchRow(
                    title = stringResource(R.string.vibration_enabled),
                    checked = vibration,
                    onChange = { vibration = it; prefs.vibrationEnabled = it }
                )
                if (vibration) {
                    Text(stringResource(R.string.vibrate_screen_on), style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 20).forEach { s ->
                            FilterChip(
                                selected = vibOn == s,
                                onClick = { vibOn = s; prefs.vibrateScreenOnSec = s },
                                label = { Text(stringResource(R.string.seconds_short, s)) }
                            )
                        }
                    }
                    Text(stringResource(R.string.vibrate_screen_off), style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 5).forEach { s ->
                            FilterChip(
                                selected = vibOff == s,
                                onClick = { vibOff = s; prefs.vibrateScreenOffSec = s },
                                label = { Text(stringResource(R.string.seconds_short, s)) }
                            )
                        }
                    }
                }
            }

            // ---------------------------------------------------------- quiet hours
            Section(stringResource(R.string.section_quiet)) {
                SwitchRow(
                    title = stringResource(R.string.quiet_enabled),
                    subtitle = stringResource(R.string.quiet_hint),
                    checked = quiet,
                    onChange = { quiet = it; prefs.quietEnabled = it }
                )
                if (quiet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = {
                            pickTime(quietStart) { quietStart = it; prefs.quietStartMin = it }
                        }) {
                            Text(stringResource(R.string.quiet_from) + "  " + QuietHours.format(quietStart))
                        }
                        OutlinedButton(onClick = {
                            pickTime(quietEnd) { quietEnd = it; prefs.quietEndMin = it }
                        }) {
                            Text(stringResource(R.string.quiet_to) + "  " + QuietHours.format(quietEnd))
                        }
                    }
                }
            }

            // ---------------------------------------------------------- display
            Section(stringResource(R.string.section_display)) {
                SwitchRow(
                    title = stringResource(R.string.show_fullscreen),
                    checked = fullscreen,
                    onChange = { fullscreen = it; prefs.showInFullscreen = it }
                )
            }

            // ---------------------------------------------------------- language
            Section(stringResource(R.string.section_language)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Prefs.LANG_SYSTEM to stringResource(R.string.lang_system),
                        "tr" to stringResource(R.string.lang_tr),
                        "en" to stringResource(R.string.lang_en),
                        "de" to stringResource(R.string.lang_de),
                    ).forEach { (code, name) ->
                        FilterChip(
                            selected = language == code,
                            onClick = {
                                if (language != code) {
                                    prefs.language = code
                                    onLanguageChanged()
                                }
                            },
                            label = { Text(name) }
                        )
                    }
                }
            }

            // ---------------------------------------------------------- about
            Section(stringResource(R.string.section_about)) {
                Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onFix: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = (if (granted) "✓  " else "•  ") + title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium
        )
        if (!granted) {
            TextButton(onClick = onFix) { Text(stringResource(R.string.fix)) }
        }
    }
}
