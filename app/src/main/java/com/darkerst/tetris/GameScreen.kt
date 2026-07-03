package com.darkerst.tetris

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rotate90DegreesCcw
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import kotlinx.coroutines.delay

// Colors matched to the reference SVG: base / light bevel / dark bevel
private data class BlockColors(val base: Color, val light: Color, val dark: Color)

private val PIECE_COLORS: Map<PieceType, BlockColors> = mapOf(
    PieceType.I to BlockColors(Color(0xFF00CCCC), Color(0xFF00FFFF), Color(0xFF009999)),
    PieceType.O to BlockColors(Color(0xFFCCCC00), Color(0xFFFFFF00), Color(0xFF999900)),
    PieceType.T to BlockColors(Color(0xFF9900CC), Color(0xFFCC00FF), Color(0xFF660099)),
    PieceType.S to BlockColors(Color(0xFF00CC00), Color(0xFF00FF00), Color(0xFF009900)),
    PieceType.Z to BlockColors(Color(0xFFCC0000), Color(0xFFFF0000), Color(0xFF990000)),
    PieceType.J to BlockColors(Color(0xFF0000CC), Color(0xFF0000FF), Color(0xFF000099)),
    PieceType.L to BlockColors(Color(0xFFCC6600), Color(0xFFFF8800), Color(0xFF994400)),
)

private val PanelBg = Color(0xFF1C1C1C)
private val ScreenBg = Color(0xFF0A0A0A)

@Composable
fun TetrisScreen(onExit: (() -> Unit)? = null) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(newGame()) }
    var softDrop by remember { mutableStateOf(false) }
    var lastLines by remember { mutableStateOf(0) }
    var lastLevel by remember { mutableStateOf(1) }
    val sound = remember { SoundManager() }
    var highScore by remember { mutableStateOf(HighScoreStore.getHighScore(context)) }
    var isNewRecord by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { sound.release() }
    }

    // Game loop: re-evaluates the drop interval every tick so speed-ups from
    // leveling up take effect immediately without restarting the coroutine.
    LaunchedEffect(Unit) {
        while (true) {
            val interval = if (softDrop) minOf(state.dropIntervalMs, 50L) else state.dropIntervalMs
            delay(interval)
            if (!state.paused && !state.gameOver) {
                state = tick(state)
            }
        }
    }

    LaunchedEffect(state.lines, state.level, state.gameOver) {
        if (state.lines > lastLines) {
            vibrate(context, 40)
            sound.lineClear()
            lastLines = state.lines
        }
        if (state.level > lastLevel) {
            sound.levelUp()
            lastLevel = state.level
        }
        if (state.gameOver) {
            vibrate(context, 250)
            sound.gameOver()
            isNewRecord = HighScoreStore.saveIfHighScore(context, state.score)
            if (isNewRecord) highScore = state.score
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HudRow(state = state, onExit = onExit, highScore = highScore)
        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(COLS / ROWS.toFloat())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF555555), RoundedCornerShape(4.dp))
                        .padding(6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawBoard(this, state)
                    }
                }

                if (state.paused || state.gameOver) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (state.gameOver) "GAME OVER" else "GEPAUZEERD",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                            if (state.gameOver && isNewRecord) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "NIEUWE HOOGSTE SCORE!",
                                    color = Color(0xFFFFFF00),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    if (state.gameOver) {
                                        isNewRecord = false
                                        lastLines = 0
                                        lastLevel = 1
                                        state = newGame()
                                    } else {
                                        state = togglePause(state)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00CCCC))
                            ) {
                                Text(if (state.gameOver) "Opnieuw spelen" else "Verder", color = Color.Black)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Controls(
            onLeft = { state = move(state, -1, 0); sound.move() },
            onRight = { state = move(state, 1, 0); sound.move() },
            onRotate = { state = rotate(state); sound.rotate() },
            onSoftDropStart = { softDrop = true },
            onSoftDropEnd = { softDrop = false },
            onHardDrop = { state = hardDrop(state); vibrate(context, 15); sound.hardDrop() },
            onPause = { state = togglePause(state); sound.uiTap() },
            onRestart = { isNewRecord = false; lastLines = 0; lastLevel = 1; state = newGame(); sound.uiTap() },
            paused = state.paused,
            gameOver = state.gameOver,
        )
    }
}

@Composable
private fun HudRow(state: GameState, onExit: (() -> Unit)?, highScore: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (onExit != null) {
            IconButton(onClick = onExit) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Terug", tint = Color.White)
            }
        } else {
            Spacer(modifier = Modifier.width(4.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            StatBadge("Score", state.score.toString())
            StatBadge("Beste", maxOf(highScore, state.score).toString())
            StatBadge("Lijnen", state.lines.toString())
            StatBadge("Level", state.level.toString())
        }

        NextPiecePreview(type = state.next)
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.Text(label, color = Color(0xFF888888), fontSize = 10.sp)
        androidx.compose.material3.Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun NextPiecePreview(type: PieceType) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .background(PanelBg, RoundedCornerShape(6.dp))
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawNextPreview(this, type)
        }
    }
}

@Composable
private fun Controls(
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onRotate: () -> Unit,
    onSoftDropStart: () -> Unit,
    onSoftDropEnd: () -> Unit,
    onHardDrop: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    paused: Boolean,
    gameOver: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RoundControlButton(icon = Icons.Filled.Rotate90DegreesCcw, desc = "Draaien", onClick = onRotate)
            RoundControlButton(
                icon = Icons.Filled.ArrowDownward,
                desc = "Zachte val",
                onClick = {},
                onPressStart = onSoftDropStart,
                onPressEnd = onSoftDropEnd,
            )
            RoundControlButton(icon = Icons.Filled.KeyboardDoubleArrowDown, desc = "Harde val", onClick = onHardDrop)
            RoundControlButton(
                icon = if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                desc = "Pauze",
                onClick = onPause,
                enabled = !gameOver,
            )
            RoundControlButton(icon = Icons.Filled.Refresh, desc = "Opnieuw", onClick = onRestart)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundControlButton(icon = Icons.Filled.KeyboardArrowLeft, desc = "Links", onClick = onLeft, big = true)
            RoundControlButton(icon = Icons.Filled.KeyboardArrowRight, desc = "Rechts", onClick = onRight, big = true)
        }
    }
}

@Composable
private fun RoundControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit,
    onPressStart: (() -> Unit)? = null,
    onPressEnd: (() -> Unit)? = null,
    enabled: Boolean = true,
    big: Boolean = false,
) {
    val size = if (big) 64.dp else 52.dp
    val latestOnClick = rememberUpdatedState(onClick)
    val latestOnPressStart = rememberUpdatedState(onPressStart)
    val latestOnPressEnd = rememberUpdatedState(onPressEnd)
    Box(
        modifier = Modifier
            .size(size)
            .background(if (enabled) Color(0xFF2A2A2A) else Color(0xFF1A1A1A), CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { latestOnClick.value() },
                    onPress = {
                        latestOnPressStart.value?.invoke()
                        try {
                            tryAwaitRelease()
                        } finally {
                            latestOnPressEnd.value?.invoke()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = desc,
            tint = if (enabled) Color.White else Color(0xFF555555),
            modifier = Modifier.size(if (big) 34.dp else 26.dp)
        )
    }
}

private fun vibrate(context: Context, durationMs: Long) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService<VibratorManager>()?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService<Vibrator>()
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        @Suppress("DEPRECATION")
        vibrator?.vibrate(durationMs)
    }
}

// --- Rendering, styled after the reference SVG (beveled blocks) ------------

private fun drawBoard(scope: DrawScope, state: GameState) {
    with(scope) {
        val blockSize = size.width / COLS
        drawRect(Color.Black, size = Size(COLS * blockSize, ROWS * blockSize))

        // Settled blocks
        for (y in 0 until ROWS) {
            for (x in 0 until COLS) {
                val type = state.grid[y][x] ?: continue
                drawBlock(this, x * blockSize, y * blockSize, blockSize, PIECE_COLORS.getValue(type))
            }
        }

        // Ghost piece
        val gy = ghostY(state)
        if (gy != state.current.y) {
            val colors = PIECE_COLORS.getValue(state.current.type)
            for ((cx, cy) in state.current.cells) {
                val py = cy + gy
                if (py >= 0) drawGhostBlock(this, (cx + state.current.x) * blockSize, py * blockSize, blockSize, colors.base)
            }
        }

        // Falling piece
        val colors = PIECE_COLORS.getValue(state.current.type)
        for ((x, y) in state.current.absoluteCells()) {
            if (y >= 0) drawBlock(this, x * blockSize, y * blockSize, blockSize, colors)
        }
    }
}

private fun drawNextPreview(scope: DrawScope, type: PieceType) {
    with(scope) {
        val cells = pieceCellsFor(type)
        val minX = cells.minOf { it.first }
        val maxX = cells.maxOf { it.first }
        val minY = cells.minOf { it.second }
        val maxY = cells.maxOf { it.second }
        val cellsWide = (maxX - minX + 1)
        val cellsHigh = (maxY - minY + 1)
        val blockSize = minOf(size.width / cellsWide, size.height / cellsHigh)
        val offX = (size.width - cellsWide * blockSize) / 2f - minX * blockSize
        val offY = (size.height - cellsHigh * blockSize) / 2f - minY * blockSize
        val colors = PIECE_COLORS.getValue(type)
        for ((x, y) in cells) {
            drawBlock(this, x * blockSize + offX, y * blockSize + offY, blockSize, colors)
        }
    }
}

private fun pieceCellsFor(type: PieceType): List<Pair<Int, Int>> = Piece(type).cells

private fun drawBlock(scope: DrawScope, px: Float, py: Float, s: Float, colors: BlockColors) {
    with(scope) {
        val bevel = s * (2f / 24f)
        // dark bevel (bottom-right)
        val darkPath = Path().apply {
            moveTo(px + s, py)
            lineTo(px + s, py + s)
            lineTo(px, py + s)
            lineTo(px + bevel, py + s - bevel)
            lineTo(px + s - bevel, py + s - bevel)
            lineTo(px + s - bevel, py + bevel)
            close()
        }
        drawPath(darkPath, colors.dark, style = Fill)

        // light bevel (top-left)
        val lightPath = Path().apply {
            moveTo(px, py)
            lineTo(px + s, py)
            lineTo(px + s - bevel, py + bevel)
            lineTo(px + bevel, py + bevel)
            lineTo(px + bevel, py + s - bevel)
            lineTo(px, py + s)
            close()
        }
        drawPath(lightPath, colors.light, style = Fill)

        // base
        drawRect(
            color = colors.base,
            topLeft = Offset(px + bevel, py + bevel),
            size = Size(s - 2 * bevel, s - 2 * bevel)
        )
    }
}

private fun drawGhostBlock(scope: DrawScope, px: Float, py: Float, s: Float, color: Color) {
    with(scope) {
        drawRect(color, topLeft = Offset(px, py), size = Size(s, s))
        drawRect(Color.Black, topLeft = Offset(px + s * 0.04f, py + s * 0.04f), size = Size(s * 0.92f, s * 0.92f))
    }
}
