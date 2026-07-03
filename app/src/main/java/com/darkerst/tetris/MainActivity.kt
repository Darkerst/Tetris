package com.darkerst.tetris

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay

private enum class AppStage { SPLASH, MENU, GAME }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        CrashHandler.install(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideNavigationBar()

        val lastCrash = CrashHandler.getLastCrash(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF00CCCC),
                    background = Color(0xFF0A0A0A),
                    surface = Color(0xFF1C1C1C)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0A0A0A)) {
                    if (lastCrash != null) {
                        CrashScreen(
                            trace = lastCrash,
                            onDismiss = {
                                CrashHandler.clearLastCrash(this@MainActivity)
                                recreate()
                            }
                        )
                    } else {
                        var stage by remember { mutableStateOf(AppStage.SPLASH) }

                        LaunchedEffect(Unit) {
                            delay(4000)
                            if (stage == AppStage.SPLASH) stage = AppStage.MENU
                        }

                        when (stage) {
                            AppStage.SPLASH -> SplashScreen()
                            AppStage.MENU -> StartMenuScreen(onStart = { stage = AppStage.GAME })
                            AppStage.GAME -> TetrisScreen(onExit = { stage = AppStage.MENU })
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNavigationBar()
    }

    // Hides only the navigation bar (keeps the status bar visible) and makes it
    // reappear temporarily on a swipe-in gesture rather than staying shown.
    private fun hideNavigationBar() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.navigationBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}

// --- Splash screen ----------------------------------------------------------

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .size(120.dp)
            ) {
                drawSplashLogo(this)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "TETRIS",
                color = Color(0xFF00FFFF),
                fontWeight = FontWeight.Bold,
                fontSize = 34.sp,
                modifier = Modifier
            )
        }
    }
}

private fun drawSplashLogo(scope: DrawScope) {
    with(scope) {
        val block = size.minDimension / 3f
        val cells = listOf(
            Triple(1, 0, Color(0xFF00CCCC)),
            Triple(0, 1, Color(0xFF9900CC)),
            Triple(1, 1, Color(0xFF00CCCC)),
            Triple(2, 1, Color(0xFFCCCC00)),
            Triple(1, 2, Color(0xFFCC6600)),
        )
        for ((cx, cy, color) in cells) {
            drawSplashBlock(this, cx * block, cy * block, block, color)
        }
    }
}

private fun drawSplashBlock(scope: DrawScope, px: Float, py: Float, s: Float, base: Color) {
    with(scope) {
        val bevel = s * 0.12f
        drawRect(base.copy(alpha = 0.55f), topLeft = Offset(px, py), size = Size(s, s))
        val path = Path().apply {
            moveTo(px, py)
            lineTo(px + s, py)
            lineTo(px + s - bevel, py + bevel)
            lineTo(px + bevel, py + bevel)
            lineTo(px + bevel, py + s - bevel)
            lineTo(px, py + s)
            close()
        }
        drawPath(path, base.copy(alpha = 0.85f), style = Fill)
        drawRect(
            color = base,
            topLeft = Offset(px + bevel, py + bevel),
            size = Size(s - 2 * bevel, s - 2 * bevel)
        )
    }
}

// --- Start menu ---------------------------------------------------------------

@Composable
private fun StartMenuScreen(onStart: () -> Unit) {
    val context = LocalContext.current
    val highScore = remember { HighScoreStore.getHighScore(context) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "TETRIS",
                color = Color(0xFF00FFFF),
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp
            )
            if (highScore > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Hoogste score: $highScore",
                    color = Color(0xFF888888),
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.height(48.dp))
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00CCCC)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .width(180.dp)
                    .height(56.dp)
            ) {
                Text("START", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
    }
}

// --- Crash screen -------------------------------------------------------------

@Composable
private fun CrashScreen(trace: String, onDismiss: () -> Unit) {
    val context = LocalContext.current

    LaunchedEffect(trace) {
        val clipboard = context.getSystemService<ClipboardManager>()
        clipboard?.setPrimaryClip(ClipData.newPlainText("Crash trace", trace))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A))
            .padding(16.dp)
    ) {
        Text(
            text = "De app is gecrasht. De foutmelding is automatisch gekopieerd \u2014 plak hem waar je wilt, of selecteer handmatig hieronder:",
            color = Color.White,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        SelectionContainer(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Text(text = trace, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFFCCCCCC))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Button(onClick = {
                val clipboard = context.getSystemService<ClipboardManager>()
                clipboard?.setPrimaryClip(ClipData.newPlainText("Crash trace", trace))
            }) {
                Text("Kopiëren")
            }
            Button(onClick = onDismiss) {
                Text("OK, opnieuw proberen")
            }
        }
    }
}
