package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.data.ShipSkin
import com.example.ui.theme.Exo2FontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GameCanvas(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        // Touch frameTick so Compose redraws every frame
        @Suppress("UNUSED_EXPRESSION")
        frameTick

        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val shakeX = if (engine.screenShake > 0f) (Random.nextFloat() - 0.5f) * engine.screenShake * w else 0f
        val shakeY = if (engine.screenShake > 0f) (Random.nextFloat() - 0.5f) * engine.screenShake * h else 0f

        // 1. Chrono tint overlay if active
        if (engine.chronoTimer > 0f) {
            drawRect(
                color = Color(0xFF5B21B6).copy(alpha = 0.14f),
                size = size
            )
        }

        // 2. Subtle pulsing concentric orbital rings in center of arena
        val center = Offset(w * 0.5f + shakeX, h * 0.46f + shakeY)
        val ringPulse = sin(engine.arenaPulse) * 0.015f
        for (i in 1..3) {
            val r = w * (0.22f * i + ringPulse)
            drawCircle(
                color = engine.skin.primaryColor.copy(alpha = 0.08f - i * 0.015f),
                radius = r,
                center = center,
                style = Stroke(width = 2f)
            )
        }

        // 3. Parallax starfield
        for (star in engine.stars) {
            drawCircle(
                color = Color.White.copy(alpha = star.alpha),
                radius = star.size,
                center = Offset(star.x * w + shakeX * 0.3f, star.y * h + shakeY * 0.3f)
            )
        }

        // 4. Sweeping laser gates (telegraph + active beam)
        for (laser in engine.lasers) {
            val y = laser.yPos * h + shakeY
            if (laser.warningTimer > 0f) {
                val blink = 0.35f + 0.45f * kotlin.math.abs(sin(laser.warningTimer * 14f))
                drawLine(
                    color = Color(0xFFFFD166).copy(alpha = blink),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 16f), 0f)
                )
            } else {
                val beamThickness = laser.thickness * w
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFF2E93).copy(alpha = 0.9f),
                            Color.White,
                            Color(0xFFFF2E93).copy(alpha = 0.9f),
                            Color.Transparent
                        ),
                        startY = y - beamThickness,
                        endY = y + beamThickness
                    ),
                    topLeft = Offset(0f, y - beamThickness),
                    size = Size(w, beamThickness * 2f)
                )
            }
        }

        // 5. Shockwave rings
        for (sw in engine.shockwaves) {
            val alpha = (sw.life / 0.65f).coerceIn(0f, 1f)
            drawCircle(
                color = sw.color.copy(alpha = alpha * 0.85f),
                radius = sw.radius * w,
                center = Offset(sw.x * w + shakeX, sw.y * h + shakeY),
                style = Stroke(width = 8f * alpha + 2f)
            )
        }

        // 6. Player bolts
        for (bolt in engine.bolts) {
            val bx = bolt.x * w + shakeX
            val by = bolt.y * h + shakeY
            drawLine(
                color = engine.skin.secondaryColor,
                start = Offset(bx, by + 18f),
                end = Offset(bx, by - 18f),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
        }

        // 7. Collectibles (Star Crystals)
        for (c in engine.crystals) {
            val cx = c.x * w + shakeX
            val cy = c.y * h + shakeY
            val r = (if (c.isSuper) 0.028f else 0.020f) * w
            val primary = if (c.isSuper) Color(0xFFFFD166) else Color(0xFF00E5FF)
            rotate(degrees = c.spin * 57.2958f, pivot = Offset(cx, cy)) {
                val diamond = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 0.72f, cy)
                    lineTo(cx, cy + r)
                    lineTo(cx - r * 0.72f, cy)
                    close()
                }
                drawCircle(color = primary.copy(alpha = 0.25f), radius = r * 1.35f, center = Offset(cx, cy))
                drawPath(path = diamond, color = primary)
                drawPath(path = diamond, color = Color.White, style = Stroke(width = 2.5f))
            }
        }

        // 8. Power-up Orbs
        for (p in engine.powerUps) {
            val px = p.x * w + shakeX
            val py = p.y * h + shakeY
            val r = 0.028f * w
            val color = when (p.type) {
                PowerUpType.SHIELD -> Color(0xFF22F3A6)
                PowerUpType.MAGNET -> Color(0xFF00E5FF)
                PowerUpType.CHRONO -> Color(0xFFA855F7)
            }
            val pulseScale = 1f + sin(p.pulse) * 0.14f
            drawCircle(color = color.copy(alpha = 0.24f), radius = r * 1.45f * pulseScale, center = Offset(px, py))
            drawCircle(color = color, radius = r * 0.75f, center = Offset(px, py))
            drawCircle(color = Color.White, radius = r, center = Offset(px, py), style = Stroke(width = 3f))
        }

        // 9. Meteor Shards
        for (m in engine.meteors) {
            val mx = m.x * w + shakeX
            val my = m.y * h + shakeY
            val mr = m.radius * w
            val path = Path().apply {
                for (i in 0 until m.sides) {
                    val theta = m.angle + (i.toFloat() / m.sides) * (2f * PI.toFloat())
                    val rad = mr * m.jaggedOffsets[i]
                    val px = mx + cos(theta) * rad
                    val py = my + sin(theta) * rad
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            val fill = if (m.hp > 1) Color(0xFF2D1938) else Color(0xFF1F1630)
            val edge = if (m.hp > 1) Color(0xFFFF8A00) else Color(0xFFFF476F)
            drawPath(path = path, color = fill)
            drawPath(path = path, color = edge, style = Stroke(width = 3.5f))
        }

        // 10. Tracker Drones
        for (d in engine.drones) {
            val dx = d.x * w + shakeX
            val dy = d.y * h + shakeY
            val dr = d.radius * w
            if (!d.locked) {
                drawLine(
                    color = Color(0xFFFF476F).copy(alpha = 0.35f),
                    start = Offset(dx, dy),
                    end = Offset(engine.playerX * w + shakeX, engine.playerY * h + shakeY),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                )
            }
            val dronePath = Path().apply {
                moveTo(dx, dy + dr)
                lineTo(dx + dr * 0.85f, dy - dr * 0.5f)
                lineTo(dx, dy - dr * 0.15f)
                lineTo(dx - dr * 0.85f, dy - dr * 0.5f)
                close()
            }
            drawPath(path = dronePath, color = Color(0xFFFF2E93))
            drawPath(path = dronePath, color = Color.White, style = Stroke(width = 2.5f))
        }

        // 11. Pulse Mines
        for (mine in engine.mines) {
            val mx = mine.x * w + shakeX
            val my = mine.y * h + shakeY
            val pulseR = (mine.baseRadius + (sin(mine.pulsePhase) * 0.5f + 0.5f) * 0.018f) * w
            drawCircle(
                color = Color(0xFFFF476F).copy(alpha = 0.2f),
                radius = pulseR,
                center = Offset(mx, my)
            )
            drawCircle(
                color = Color(0xFFFF476F),
                radius = pulseR,
                center = Offset(mx, my),
                style = Stroke(width = 2.5f)
            )
            drawCircle(
                color = Color(0xFFFFD166),
                radius = mine.baseRadius * 0.45f * w,
                center = Offset(mx, my)
            )
        }

        // 12. Particles
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = p.color.copy(alpha = alpha),
                radius = p.size * alpha + 1f,
                center = Offset(p.x * w + shakeX, p.y * h + shakeY)
            )
        }

        // 13. Player Starfighter
        if (!engine.isGameOver) {
            val visible = engine.invulnTimer <= 0f || ((engine.invulnTimer * 16f).toInt() % 2 == 0)
            if (visible) {
                val px = engine.playerX * w + shakeX
                val py = engine.playerY * h + shakeY
                val pr = engine.playerRadius * w

                if (engine.magnetTimer > 0f) {
                    drawCircle(
                        color = Color(0xFF00E5FF).copy(alpha = 0.14f),
                        radius = pr * 2.2f,
                        center = Offset(px, py),
                        style = Stroke(
                            width = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), engine.elapsed * 60f)
                        )
                    )
                }

                if (engine.hasShield) {
                    drawCircle(
                        color = Color(0xFF22F3A6).copy(alpha = 0.18f),
                        radius = pr * 1.65f,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = Color(0xFF22F3A6),
                        radius = pr * 1.65f,
                        center = Offset(px, py),
                        style = Stroke(width = 3.5f)
                    )
                }

                drawShipSprite(
                    center = Offset(px, py),
                    radius = pr,
                    tiltDegrees = engine.playerTilt * 32f,
                    skin = engine.skin
                )
            }
        }

        // 14. Floating score popups
        drawPopups(engine, textMeasurer, w, h)
    }
}

fun DrawScope.drawShipSprite(
    center: Offset,
    radius: Float,
    tiltDegrees: Float,
    skin: ShipSkin
) {
    rotate(degrees = tiltDegrees, pivot = center) {
        // Outer glow
        drawCircle(
            color = skin.primaryColor.copy(alpha = 0.22f),
            radius = radius * 1.45f,
            center = center
        )

        // Main hull
        val hull = Path().apply {
            moveTo(center.x, center.y - radius * 1.25f)
            lineTo(center.x + radius * 1.05f, center.y + radius * 0.85f)
            lineTo(center.x + radius * 0.35f, center.y + radius * 0.45f)
            lineTo(center.x, center.y + radius * 0.72f)
            lineTo(center.x - radius * 0.35f, center.y + radius * 0.45f)
            lineTo(center.x - radius * 1.05f, center.y + radius * 0.85f)
            close()
        }
        drawPath(path = hull, color = skin.primaryColor)
        drawPath(path = hull, color = Color.White.copy(alpha = 0.9f), style = Stroke(width = 3f))

        // Inner cockpit core
        val cockpit = Path().apply {
            moveTo(center.x, center.y - radius * 0.65f)
            lineTo(center.x + radius * 0.32f, center.y + radius * 0.2f)
            lineTo(center.x, center.y + radius * 0.35f)
            lineTo(center.x - radius * 0.32f, center.y + radius * 0.2f)
            close()
        }
        drawPath(path = cockpit, color = skin.secondaryColor)
    }
}

private fun DrawScope.drawPopups(
    engine: GameEngine,
    textMeasurer: TextMeasurer,
    w: Float,
    h: Float
) {
    for (pop in engine.popups) {
        val alpha = (pop.life / 0.85f).coerceIn(0f, 1f)
        val style = TextStyle(
            fontFamily = Exo2FontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp,
            color = pop.color.copy(alpha = alpha)
        )
        val layout = textMeasurer.measure(pop.text, style = style)
        val x = (pop.x * w - layout.size.width / 2f).coerceIn(8f, (w - layout.size.width - 8f).coerceAtLeast(8f))
        val y = (pop.y * h - layout.size.height / 2f).coerceIn(8f, (h - layout.size.height - 8f).coerceAtLeast(8f))
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(x, y)
        )
    }
}
