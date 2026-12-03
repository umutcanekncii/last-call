package app.lastcall.android.lockscreen

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lastcall.android.LocaleHelper
import app.lastcall.android.R
import app.lastcall.android.countdown.CountdownState
import app.lastcall.android.countdown.CountdownUi
import app.lastcall.android.countdown.Phase

/** Full-screen countdown shown on the lock screen when the screen was off. */
class LockScreenActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        if (CountdownState.ui.value.phase == Phase.IDLE) {
            finish()
            return
        }

        setContent {
            val ui by CountdownState.ui.collectAsState()
            LaunchedEffect(ui.phase) {
                if (ui.phase == Phase.IDLE) finish()
            }
            LockScreenContent(ui = ui, onClose = { finish() })
        }
    }
}

@Composable
private fun LockScreenContent(ui: CountdownUi, onClose: () -> Unit) {
    val red = Color(0xFFE5484D)
    val green = Color(0xFF2E7D32)

    val transition = rememberInfiniteTransition(label = "blink")
    val blinkAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
        label = "blinkAlpha"
    )
    val alpha = if (ui.blinking) blinkAlpha else 1f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (ui.phase == Phase.CHARGING_OK) green else red)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.alpha(alpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_stat_lastcall),
                contentDescription = null,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(24.dp))
            when (ui.phase) {
                Phase.COUNTING -> {
                    Text(
                        text = ui.secondsLeft.toString(),
                        color = Color.White,
                        fontSize = 120.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.strip_label),
                        color = Color.White,
                        fontSize = 26.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Phase.MAY_DIE_NOW -> Text(
                    text = stringResource(R.string.may_die_now),
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Phase.CHARGING_OK -> Text(
                    text = stringResource(R.string.charging_ok),
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Phase.IDLE -> Unit
            }
        }
        TextButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Text(stringResource(R.string.ok), color = Color.White, fontSize = 18.sp)
        }
    }
}
