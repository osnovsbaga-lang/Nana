package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.ArcadeSoundEngine
import com.example.data.GameSettings
import com.example.data.ShipSkin
import com.example.game.GameCanvas
import com.example.game.GameEngine
import com.example.game.GameEvent
import com.example.game.GameHudSnapshot
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.HazardCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidObsidian
import java.util.Locale

@Composable
fun GameScreen(
    skin: ShipSkin,
    previousBestScore: Long,
    settings: GameSettings,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleRelativeControl: (Boolean) -> Unit,
    onRunFinished: (score: Int, wave: Int, maxCombo: Int, stardustEarned: Int) -> Unit,
    onExitToMenu: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val soundEngine = remember { ArcadeSoundEngine() }

    LaunchedEffect(settings.soundEnabled) {
        soundEngine.enabled = settings.soundEnabled
    }

    DisposableEffect(Unit) {
        onDispose { soundEngine.release() }
    }

    val engine = remember(skin.id) { GameEngine(skin) }
    var isPaused by remember { mutableStateOf(false) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(engine.snapshot()) }
    var runRecorded by remember { mutableStateOf(false) }

    val handleEvent: (GameEvent) -> Unit = remember(settings.hapticsEnabled) {
        { event ->
            when (event) {
                GameEvent.CRYSTAL -> {
                    soundEngine.playCrystalPickup(engine.combo)
                    if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                GameEvent.BOLT -> soundEngine.playBolt()
                GameEvent.METEOR_POP -> soundEngine.playMeteorPop()
                GameEvent.POWERUP -> {
                    soundEngine.playPowerUp()
                    if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                GameEvent.SHIELD_BREAK -> {
                    soundEngine.playShieldBreak()
                    if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                GameEvent.HIT -> {
                    soundEngine.playHit()
                    if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                GameEvent.NOVA -> {
                    soundEngine.playNovaBlast()
                    if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                GameEvent.WAVE_UP -> soundEngine.playWaveUp()
                GameEvent.GAME_OVER -> {
                    soundEngine.playGameOver()
                    if (settings.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }
    }

    LaunchedEffect(hud.isGameOver) {
        if (hud.isGameOver && !runRecorded) {
            runRecorded = true
            onRunFinished(hud.score, hud.wave, hud.maxCombo, hud.stardustEarned)
        }
    }

    BackHandler {
        if (hud.isGameOver) {
            onExitToMenu()
        } else {
            isPaused = !isPaused
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val aspectRatio = (heightPx / widthPx).coerceIn(0.5f, 3.0f)

        LaunchedEffect(isPaused, aspectRatio) {
            var lastNanos = 0L
            while (!isPaused) {
                withFrameNanos { now ->
                    if (lastNanos != 0L) {
                        val dt = (now - lastNanos) / 1_000_000_000f
                        hud = engine.update(dt, aspectRatio, handleEvent)
                        frameTick++
                    }
                    lastNanos = now
                }
            }
        }

        Image(
            painter = painterResource(id = R.drawable.img_cosmic_nebula_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.24f)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(settings.relativeControl, isPaused, hud.isGameOver, widthPx, heightPx) {
                    if (isPaused || hud.isGameOver) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            if (!settings.relativeControl) {
                                engine.moveToNormalized(offset.x / widthPx, offset.y / heightPx)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (settings.relativeControl) {
                                engine.moveByDelta(dragAmount.x / widthPx, dragAmount.y / heightPx)
                            } else {
                                engine.moveToNormalized(
                                    change.position.x / widthPx,
                                    change.position.y / heightPx
                                )
                            }
                        }
                    )
                }
                .pointerInput(isPaused, hud.isGameOver) {
                    if (isPaused || hud.isGameOver) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = {
                            if (engine.triggerNova(handleEvent)) {
                                hud = engine.snapshot()
                            }
                        }
                    )
                }
        ) {
            GameCanvas(engine = engine, frameTick = frameTick)
        }

        // Top HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${hud.score}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = NeonCyan.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "ВОЛНА ${hud.wave}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (hud.combo > 1) {
                            Surface(
                                shape = CircleShape,
                                color = ElectricMagenta.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "x${hud.combo}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricMagenta,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            repeat(3) { idx ->
                                Icon(
                                    imageVector = Icons.Filled.Favorite,
                                    contentDescription = null,
                                    tint = if (idx < hud.lives) HazardCrimson else Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (hud.hasShield) {
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Щит активен",
                                    tint = EmeraldShield,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = SolarGold.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Пыль",
                                tint = SolarGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${hud.stardustEarned}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SolarGold
                            )
                        }
                    }

                    IconButton(
                        onClick = { isPaused = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                            .testTag("pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = "Пауза",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (hud.magnetTimer > 0f || hud.chronoTimer > 0f) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hud.magnetTimer > 0f) {
                        BuffBadge(
                            label = "МАГНИТ ${String.format(Locale.US, "%.1f", hud.magnetTimer)}с",
                            color = NeonCyan
                        )
                    }
                    if (hud.chronoTimer > 0f) {
                        BuffBadge(
                            label = "ХРОНО ${String.format(Locale.US, "%.1f", hud.chronoTimer)}с",
                            color = Color(0xFFA855F7)
                        )
                    }
                }
            }
        }

        // Hyper-Nova Trigger Button
        if (!hud.isGameOver && !isPaused) {
            val ready = hud.novaCharge >= 1f
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                NovaButton(
                    charge = hud.novaCharge,
                    ready = ready,
                    onClick = {
                        if (engine.triggerNova(handleEvent)) {
                            hud = engine.snapshot()
                        }
                    }
                )
            }
        }

        // Pause Overlay
        if (isPaused && !hud.isGameOver) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidObsidian.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "ПАУЗА",
                            style = MaterialTheme.typography.headlineMedium,
                            color = NeonCyan
                        )

                        SettingSwitchRow(
                            label = "Звуковые эффекты",
                            checked = settings.soundEnabled,
                            onCheckedChange = onToggleSound
                        )
                        SettingSwitchRow(
                            label = "Виброотклик",
                            checked = settings.hapticsEnabled,
                            onCheckedChange = onToggleHaptics
                        )
                        SettingSwitchRow(
                            label = "Относительный свайп",
                            checked = settings.relativeControl,
                            onCheckedChange = onToggleRelativeControl
                        )

                        Button(
                            onClick = { isPaused = false },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = VoidObsidian
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("resume_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Продолжить", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onExitToMenu,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pause_exit_button")
                        ) {
                            Text("Выйти в меню")
                        }
                    }
                }
            }
        }

        // Game Over Overlay
        if (hud.isGameOver) {
            val isNewRecord = hud.score > previousBestScore
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidObsidian.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .border(
                            1.5.dp,
                            if (isNewRecord) SolarGold else ElectricMagenta.copy(alpha = 0.55f),
                            RoundedCornerShape(26.dp)
                        ),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isNewRecord) {
                            Surface(
                                shape = CircleShape,
                                color = SolarGold.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "НОВЫЙ РЕКОРД!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SolarGold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Text(
                            text = "ПОЛЁТ ЗАВЕРШЁН",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "${hud.score}",
                            style = MaterialTheme.typography.displayLarge,
                            color = NeonCyan
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MiniStat("Волна", "${hud.wave}", ElectricMagenta)
                            MiniStat("Макс. комбо", "x${hud.maxCombo}", NeonCyan)
                            MiniStat("Пыль", "+${hud.stardustEarned}", SolarGold)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Button(
                            onClick = {
                                runRecorded = false
                                engine.reset(skin)
                                hud = engine.snapshot()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = VoidObsidian
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("play_again_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ещё раз", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onExitToMenu,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("exit_to_menu_button")
                        ) {
                            Text("В главное меню")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NovaButton(
    charge: Float,
    ready: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(
                if (ready) ElectricMagenta.copy(alpha = 0.92f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            )
            .testTag("nova_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 6f)
            )
            drawArc(
                color = if (ready) SolarGold else NeonCyan,
                startAngle = -90f,
                sweepAngle = 360f * charge.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )
        }
        IconButton(
            onClick = onClick,
            enabled = ready,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = "Супер-Нова",
                    tint = if (ready) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = if (ready) "НОВА" else "${(charge * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ready) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BuffBadge(label: String, color: Color) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.18f),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), CircleShape)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}
