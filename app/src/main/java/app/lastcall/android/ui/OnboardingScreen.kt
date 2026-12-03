package app.lastcall.android.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.lastcall.android.PermissionChecks
import app.lastcall.android.R
import app.lastcall.android.service.BatteryMonitorService

private enum class Step { WELCOME, NOTIFICATIONS, OVERLAY, BATTERY, FULLSCREEN, DONE }

@Composable
fun OnboardingScreen(resumeCount: Int, onFinish: () -> Unit) {
    val ctx = LocalContext.current
    val steps = remember {
        buildList {
            add(Step.WELCOME)
            add(Step.NOTIFICATIONS)
            add(Step.OVERLAY)
            add(Step.BATTERY)
            if (PermissionChecks.needsFullScreenStep) add(Step.FULLSCREEN)
            add(Step.DONE)
        }
    }
    var index by rememberSaveable { mutableStateOf(0) }
    val step = steps[index]

    // Re-read permissions whenever the user comes back from a settings screen.
    val perms = remember(resumeCount, index) { PermissionChecks.state(ctx) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) PermissionChecks.open(ctx, PermissionChecks.notificationSettingsIntent(ctx))
    }

    fun next() {
        if (index < steps.lastIndex) index++
    }

    val done: Boolean = when (step) {
        Step.NOTIFICATIONS -> perms.notifications
        Step.OVERLAY -> perms.overlay
        Step.BATTERY -> perms.battery
        Step.FULLSCREEN -> perms.fullScreen
        else -> true
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StepDots(count = steps.size, current = index)
            Spacer(Modifier.height(48.dp))
            AppIcon(size = 96)
            Spacer(Modifier.height(32.dp))

            val (titleRes, textRes) = when (step) {
                Step.WELCOME -> R.string.onb_welcome_title to R.string.onb_welcome_text
                Step.NOTIFICATIONS -> R.string.step_notif_title to R.string.step_notif_text
                Step.OVERLAY -> R.string.step_overlay_title to R.string.step_overlay_text
                Step.BATTERY -> R.string.step_battery_title to R.string.step_battery_text
                Step.FULLSCREEN -> R.string.step_fullscreen_title to R.string.step_fullscreen_text
                Step.DONE -> R.string.onb_done_title to R.string.onb_done_text
            }
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (step == Step.BATTERY && PermissionChecks.isSamsung) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.step_battery_samsung),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    PermissionChecks.open(ctx, PermissionChecks.appDetailsIntent(ctx))
                }) {
                    Text(stringResource(R.string.open_app_settings))
                }
            }

            Spacer(Modifier.height(40.dp))

            when (step) {
                Step.WELCOME -> Button(onClick = { next() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.onb_start))
                }

                Step.DONE -> {
                    OutlinedButton(
                        onClick = { BatteryMonitorService.start(ctx, BatteryMonitorService.ACTION_START_TEST) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.test))
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.finish))
                    }
                }

                else -> {
                    if (done) {
                        Text(
                            text = stringResource(R.string.granted),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { next() }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.next))
                        }
                    } else {
                        Button(
                            onClick = {
                                when (step) {
                                    Step.NOTIFICATIONS ->
                                        if (Build.VERSION.SDK_INT >= 33) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            PermissionChecks.open(ctx, PermissionChecks.notificationSettingsIntent(ctx))
                                        }
                                    Step.OVERLAY -> PermissionChecks.open(ctx, PermissionChecks.overlayIntent(ctx))
                                    Step.BATTERY -> PermissionChecks.open(ctx, PermissionChecks.batteryIntent(ctx))
                                    Step.FULLSCREEN -> PermissionChecks.open(ctx, PermissionChecks.fullScreenIntent(ctx))
                                    else -> Unit
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.grant))
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { next() }) {
                            Text(stringResource(R.string.skip))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepDots(count: Int, current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Box(
                modifier = Modifier
                    .size(width = if (i == current) 20.dp else 8.dp, height = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (i <= current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
            )
        }
    }
}

@Composable
fun AppIcon(size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.22f).dp))
            .background(LastCallRed),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize((size * 1.5f).dp)
        )
    }
}

