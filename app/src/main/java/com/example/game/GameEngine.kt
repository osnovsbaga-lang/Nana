package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.ShipSkin
import com.example.data.ShipSkinCatalog
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class PowerUpType { SHIELD, MAGNET, CHRONO }

enum class GameEvent {
    CRYSTAL,
    BOLT,
    METEOR_POP,
    POWERUP,
    SHIELD_BREAK,
    HIT,
    NOVA,
    WAVE_UP,
    GAME_OVER
}

data class StarDot(
    var x: Float,
    var y: Float,
    val size: Float,
    val speed: Float,
    val alpha: Float
)

data class MeteorShard(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    var hp: Int,
    val maxHp: Int,
    val sides: Int,
    var angle: Float,
    val spin: Float,
    val jaggedOffsets: FloatArray
)

data class TrackerDrone(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float = 0.032f,
    var lockTimer: Float = 0.75f,
    var locked: Boolean = false
)

data class LaserGate(
    val yPos: Float,
    var warningTimer: Float = 1.15f,
    var activeTimer: Float = 0.55f,
    val thickness: Float = 0.022f
)

data class PulseMine(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var pulsePhase: Float = 0f,
    val baseRadius: Float = 0.028f
)

data class StarCrystal(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var spin: Float = 0f,
    val isSuper: Boolean = false
)

data class PowerUpOrb(
    var x: Float,
    var y: Float,
    val vy: Float,
    val type: PowerUpType,
    var pulse: Float = 0f
)

data class PlayerBolt(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val color: Color
)

data class FloatingPopup(
    var x: Float,
    var y: Float,
    val text: String,
    val color: Color,
    var life: Float = 0.85f
)

data class ShockwaveRing(
    val x: Float,
    val y: Float,
    var radius: Float = 0.04f,
    var life: Float = 0.55f,
    val color: Color
)

data class GameHudSnapshot(
    val score: Int = 0,
    val wave: Int = 1,
    val combo: Int = 1,
    val maxCombo: Int = 1,
    val stardustEarned: Int = 0,
    val lives: Int = 3,
    val hasShield: Boolean = false,
    val novaCharge: Float = 0f,
    val magnetTimer: Float = 0f,
    val chronoTimer: Float = 0f,
    val isGameOver: Boolean = false
)

class GameEngine(
    initialSkin: ShipSkin = ShipSkinCatalog.Spark
) {
    var skin: ShipSkin = initialSkin
        private set

    var playerX: Float = 0.5f
    var playerY: Float = 0.78f
    var targetX: Float = 0.5f
    var targetY: Float = 0.78f
    var playerVx: Float = 0f
    var playerTilt: Float = 0f
    val playerRadius: Float = 0.032f

    var lives: Int = 3
    var hasShield: Boolean = false
    var invulnTimer: Float = 0f
    var magnetTimer: Float = 0f
    var chronoTimer: Float = 0f
    var novaCharge: Float = 0.35f

    var score: Int = 0
    var wave: Int = 1
    var combo: Int = 1
    var maxCombo: Int = 1
    var comboDecayTimer: Float = 0f
    var stardustEarned: Int = 0
    var isGameOver: Boolean = false

    var elapsed: Float = 0f
    var screenShake: Float = 0f
    var arenaPulse: Float = 0f

    private var fireCooldown: Float = 0f
    private var meteorSpawnTimer: Float = 0.6f
    private var crystalSpawnTimer: Float = 0.45f
    private var droneSpawnTimer: Float = 5.5f
    private var laserSpawnTimer: Float = 8.5f
    private var mineSpawnTimer: Float = 7.0f
    private var powerUpSpawnTimer: Float = 9.0f
    private var trailSpawnTimer: Float = 0f
    private var nextWaveTime: Float = 20f

    val stars = mutableListOf<StarDot>()
    val meteors = mutableListOf<MeteorShard>()
    val drones = mutableListOf<TrackerDrone>()
    val lasers = mutableListOf<LaserGate>()
    val mines = mutableListOf<PulseMine>()
    val crystals = mutableListOf<StarCrystal>()
    val powerUps = mutableListOf<PowerUpOrb>()
    val bolts = mutableListOf<PlayerBolt>()
    val particles = mutableListOf<Particle>()
    val popups = mutableListOf<FloatingPopup>()
    val shockwaves = mutableListOf<ShockwaveRing>()

    init {
        reset(initialSkin)
    }

    fun reset(selectedSkin: ShipSkin = skin) {
        skin = selectedSkin
        playerX = 0.5f
        playerY = 0.78f
        targetX = 0.5f
        targetY = 0.78f
        playerVx = 0f
        playerTilt = 0f

        lives = 3
        hasShield = false
        invulnTimer = 1.2f
        magnetTimer = 0f
        chronoTimer = 0f
        novaCharge = 0.35f

        score = 0
        wave = 1
        combo = 1
        maxCombo = 1
        comboDecayTimer = 0f
        stardustEarned = 0
        isGameOver = false

        elapsed = 0f
        screenShake = 0f
        arenaPulse = 0f

        fireCooldown = 0.1f
        meteorSpawnTimer = 0.5f
        crystalSpawnTimer = 0.35f
        droneSpawnTimer = 5.0f
        laserSpawnTimer = 8.0f
        mineSpawnTimer = 6.5f
        powerUpSpawnTimer = 8.5f
        trailSpawnTimer = 0f
        nextWaveTime = 18f

        meteors.clear()
        drones.clear()
        lasers.clear()
        mines.clear()
        crystals.clear()
        powerUps.clear()
        bolts.clear()
        particles.clear()
        popups.clear()
        shockwaves.clear()

        if (stars.isEmpty()) {
            repeat(55) {
                stars.add(
                    StarDot(
                        x = Random.nextFloat(),
                        y = Random.nextFloat(),
                        size = Random.nextFloat() * 2.4f + 1.0f,
                        speed = Random.nextFloat() * 0.18f + 0.05f,
                        alpha = Random.nextFloat() * 0.6f + 0.25f
                    )
                )
            }
        }
    }

    fun moveByDelta(dxNorm: Float, dyNorm: Float) {
        if (isGameOver) return
        targetX = (targetX + dxNorm).coerceIn(0.06f, 0.94f)
        targetY = (targetY + dyNorm).coerceIn(0.14f, 0.90f)
    }

    fun moveToNormalized(nx: Float, ny: Float) {
        if (isGameOver) return
        targetX = nx.coerceIn(0.06f, 0.94f)
        targetY = ny.coerceIn(0.14f, 0.90f)
    }

    fun triggerNova(onEvent: (GameEvent) -> Unit): Boolean {
        if (isGameOver || novaCharge < 1f) return false
        novaCharge = 0f
        screenShake = 0.025f
        invulnTimer = maxOf(invulnTimer, 1.0f)
        shockwaves.add(ShockwaveRing(playerX, playerY, radius = 0.05f, life = 0.65f, color = skin.primaryColor))
        popups.add(FloatingPopup(playerX, playerY - 0.06f, "НОВА!", skin.secondaryColor))

        var cleared = 0
        meteors.forEach { m ->
            spawnExplosion(m.x, m.y, skin.primaryColor, 10)
            crystals.add(StarCrystal(m.x, m.y, 0f, 0.12f, isSuper = false))
            cleared++
        }
        meteors.clear()

        drones.forEach { d ->
            spawnExplosion(d.x, d.y, Color(0xFFFF476F), 12)
            cleared++
        }
        drones.clear()

        mines.forEach { mine ->
            spawnExplosion(mine.x, mine.y, Color(0xFFFFD166), 10)
            cleared++
        }
        mines.clear()

        lasers.clear()

        val bonus = (cleared * 75 + 250) * combo
        score += bonus
        stardustEarned += (cleared * 2 + 5)
        onEvent(GameEvent.NOVA)
        return true
    }

    fun update(dtRaw: Float, aspectRatio: Float, onEvent: (GameEvent) -> Unit): GameHudSnapshot {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        val safeAspect = aspectRatio.coerceIn(0.5f, 3.0f)

        // Update background stars even if paused/game over slightly
        for (star in stars) {
            val speedMult = if (chronoTimer > 0f) 0.45f else 1f + wave * 0.08f
            star.y += star.speed * speedMult * dt
            if (star.y > 1.02f) {
                star.y = -0.02f
                star.x = Random.nextFloat()
            }
        }

        // Update particles, shockwaves, popups
        updateVisualEffects(dt)

        if (isGameOver) {
            return snapshot()
        }

        elapsed += dt
        screenShake = (screenShake - dt * 0.06f).coerceAtLeast(0f)
        arenaPulse = (arenaPulse + dt * 2.1f) % (2f * PI.toFloat())

        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (magnetTimer > 0f) magnetTimer = (magnetTimer - dt).coerceAtLeast(0f)
        if (chronoTimer > 0f) chronoTimer = (chronoTimer - dt).coerceAtLeast(0f)

        if (combo > 1) {
            comboDecayTimer -= dt
            if (comboDecayTimer <= 0f) {
                combo = (combo - 1).coerceAtLeast(1)
                comboDecayTimer = 3.2f
            }
        }

        // Smooth ship movement
        val prevX = playerX
        val lerpFactor = (1f - kotlin.math.exp(-20f * dt)).coerceIn(0f, 1f)
        playerX += (targetX - playerX) * lerpFactor
        playerY += (targetY - playerY) * lerpFactor
        playerVx = (playerX - prevX) / dt
        playerTilt = (playerVx * 0.14f).coerceIn(-0.45f, 0.45f)

        // Thruster trail particles
        trailSpawnTimer -= dt
        if (trailSpawnTimer <= 0f) {
            trailSpawnTimer = 0.03f
            particles.add(
                Particle(
                    x = playerX + (Random.nextFloat() - 0.5f) * 0.015f,
                    y = playerY + 0.028f,
                    vx = (Random.nextFloat() - 0.5f) * 0.05f,
                    vy = 0.18f + Random.nextFloat() * 0.08f,
                    life = 0.28f,
                    maxLife = 0.28f,
                    size = 4.5f,
                    color = skin.trailColor
                )
            )
        }

        // Wave progression
        if (elapsed >= nextWaveTime) {
            wave++
            nextWaveTime += 18f + (wave * 1.5f).coerceAtMost(12f)
            popups.add(FloatingPopup(0.5f, 0.34f, "ВОЛНА $wave!", Color(0xFF00E5FF)))
            shockwaves.add(ShockwaveRing(0.5f, 0.5f, radius = 0.06f, life = 0.7f, color = Color(0xFF00E5FF)))
            onEvent(GameEvent.WAVE_UP)
        }

        val hazardSpeedScale = (1f + (wave - 1) * 0.12f) * if (chronoTimer > 0f) 0.45f else 1f

        // Auto-fire bolts
        val fireInterval = if (skin.id == ShipSkinCatalog.Singularity.id) 0.22f else 0.27f
        fireCooldown -= dt
        if (fireCooldown <= 0f && (meteors.isNotEmpty() || drones.isNotEmpty())) {
            fireCooldown = fireInterval
            bolts.add(PlayerBolt(x = playerX, y = playerY - 0.035f, vx = 0f, vy = -1.15f))
            onEvent(GameEvent.BOLT)
        }

        // Spawners
        spawnEntities(dt, hazardSpeedScale)

        // Move bolts & check hits
        updateBolts(dt, safeAspect, onEvent)

        // Move crystals & powerups
        updateCollectibles(dt, safeAspect, onEvent)

        // Move hazards & check collisions
        updateHazards(dt, hazardSpeedScale, safeAspect, onEvent)

        // Passive survival score tick
        score += (dt * 25f * combo).toInt().coerceAtLeast(1)

        return snapshot()
    }

    private fun spawnEntities(dt: Float, hazardSpeedScale: Float) {
        meteorSpawnTimer -= dt
        if (meteorSpawnTimer <= 0f) {
            val baseInterval = (0.95f - wave * 0.06f).coerceAtLeast(0.35f)
            meteorSpawnTimer = baseInterval * (0.75f + Random.nextFloat() * 0.5f)
            val radius = Random.nextFloat() * 0.025f + 0.028f
            val hp = if (radius > 0.044f && wave >= 2) 2 + (wave / 4) else 1
            val sides = Random.nextInt(5, 8)
            val offsets = FloatArray(sides) { 0.78f + Random.nextFloat() * 0.35f }
            meteors.add(
                MeteorShard(
                    x = Random.nextFloat() * 0.86f + 0.07f,
                    y = -0.06f,
                    vx = (Random.nextFloat() - 0.5f) * 0.16f,
                    vy = (Random.nextFloat() * 0.14f + 0.22f) * hazardSpeedScale,
                    radius = radius,
                    hp = hp,
                    maxHp = hp,
                    sides = sides,
                    angle = Random.nextFloat() * 6.28f,
                    spin = (Random.nextFloat() - 0.5f) * 3.5f,
                    jaggedOffsets = offsets
                )
            )
        }

        crystalSpawnTimer -= dt
        if (crystalSpawnTimer <= 0f) {
            crystalSpawnTimer = 0.85f + Random.nextFloat() * 0.65f
            val isSuper = Random.nextFloat() < 0.2f
            crystals.add(
                StarCrystal(
                    x = Random.nextFloat() * 0.82f + 0.09f,
                    y = -0.04f,
                    vx = (Random.nextFloat() - 0.5f) * 0.06f,
                    vy = 0.20f + Random.nextFloat() * 0.07f,
                    isSuper = isSuper
                )
            )
        }

        if (wave >= 2) {
            droneSpawnTimer -= dt
            if (droneSpawnTimer <= 0f) {
                droneSpawnTimer = (4.8f - wave * 0.25f).coerceAtLeast(2.0f)
                drones.add(
                    TrackerDrone(
                        x = Random.nextFloat() * 0.8f + 0.1f,
                        y = -0.05f,
                        vx = 0f,
                        vy = 0.16f * hazardSpeedScale
                    )
                )
            }
        }

        if (wave >= 2) {
            laserSpawnTimer -= dt
            if (laserSpawnTimer <= 0f) {
                laserSpawnTimer = (8.5f - wave * 0.35f).coerceAtLeast(4.2f)
                lasers.add(LaserGate(yPos = 0.22f + Random.nextFloat() * 0.58f))
            }
        }

        if (wave >= 3) {
            mineSpawnTimer -= dt
            if (mineSpawnTimer <= 0f) {
                mineSpawnTimer = (6.5f - wave * 0.25f).coerceAtLeast(3.0f)
                mines.add(
                    PulseMine(
                        x = Random.nextFloat() * 0.78f + 0.11f,
                        y = -0.05f,
                        vx = (Random.nextFloat() - 0.5f) * 0.09f,
                        vy = 0.15f * hazardSpeedScale
                    )
                )
            }
        }

        powerUpSpawnTimer -= dt
        if (powerUpSpawnTimer <= 0f) {
            powerUpSpawnTimer = 10.5f + Random.nextFloat() * 4.5f
            val type = PowerUpType.entries[Random.nextInt(PowerUpType.entries.size)]
            powerUps.add(
                PowerUpOrb(
                    x = Random.nextFloat() * 0.76f + 0.12f,
                    y = -0.04f,
                    vy = 0.17f,
                    type = type
                )
            )
        }
    }

    private fun updateBolts(dt: Float, aspect: Float, onEvent: (GameEvent) -> Unit) {
        val it = bolts.iterator()
        while (it.hasNext()) {
            val bolt = it.next()
            bolt.x += bolt.vx * dt
            bolt.y += bolt.vy * dt
            if (bolt.y < -0.05f) {
                it.remove()
                continue
            }

            var consumed = false
            val mIt = meteors.iterator()
            while (mIt.hasNext()) {
                val m = mIt.next()
                if (distanceNorm(bolt.x, bolt.y, m.x, m.y, aspect) <= m.radius + 0.014f) {
                    m.hp--
                    consumed = true
                    spawnExplosion(bolt.x, bolt.y, skin.secondaryColor, 4)
                    if (m.hp <= 0) {
                        val pts = 60 * combo
                        score += pts
                        novaCharge = (novaCharge + 0.04f).coerceAtMost(1f)
                        spawnExplosion(m.x, m.y, Color(0xFFFF7A59), 12)
                        if (Random.nextFloat() < 0.35f) {
                            crystals.add(StarCrystal(m.x, m.y, 0f, 0.15f, isSuper = false))
                        }
                        mIt.remove()
                        onEvent(GameEvent.METEOR_POP)
                    }
                    break
                }
            }
            if (consumed) {
                it.remove()
                continue
            }

            val dIt = drones.iterator()
            while (dIt.hasNext()) {
                val d = dIt.next()
                if (distanceNorm(bolt.x, bolt.y, d.x, d.y, aspect) <= d.radius + 0.015f) {
                    score += 90 * combo
                    novaCharge = (novaCharge + 0.06f).coerceAtMost(1f)
                    spawnExplosion(d.x, d.y, Color(0xFFFF476F), 14)
                    dIt.remove()
                    it.remove()
                    onEvent(GameEvent.METEOR_POP)
                    break
                }
            }
        }
    }

    private fun updateCollectibles(dt: Float, aspect: Float, onEvent: (GameEvent) -> Unit) {
        val cIt = crystals.iterator()
        while (cIt.hasNext()) {
            val c = cIt.next()
            if (magnetTimer > 0f) {
                val dx = playerX - c.x
                val dy = playerY - c.y
                val dist = hypot(dx, dy).coerceAtLeast(0.001f)
                if (dist < 0.48f) {
                    c.x += (dx / dist) * 0.72f * dt
                    c.y += (dy / dist) * 0.72f * dt
                } else {
                    c.x += c.vx * dt
                    c.y += c.vy * dt
                }
            } else {
                c.x += c.vx * dt
                c.y += c.vy * dt
            }
            c.spin += 4.2f * dt

            if (distanceNorm(playerX, playerY, c.x, c.y, aspect) <= playerRadius + 0.032f) {
                val value = if (c.isSuper) 120 else 50
                val gained = value * combo
                score += gained
                val dust = if (c.isSuper) 5 else 2
                stardustEarned += dust
                val novaGain = (if (c.isSuper) 0.16f else 0.09f) *
                    (if (skin.id == ShipSkinCatalog.Phoenix.id) 1.12f else 1f)
                novaCharge = (novaCharge + novaGain).coerceAtMost(1f)
                combo = (combo + 1).coerceAtMost(12)
                maxCombo = maxOf(maxCombo, combo)
                comboDecayTimer = 3.6f

                val popupColor = if (c.isSuper) Color(0xFFFFD166) else Color(0xFF00E5FF)
                popups.add(FloatingPopup(c.x, c.y - 0.02f, "+$gained x$combo", popupColor))
                spawnExplosion(c.x, c.y, popupColor, 7)
                cIt.remove()
                onEvent(GameEvent.CRYSTAL)
                continue
            }

            if (c.y > 1.06f) {
                cIt.remove()
            }
        }

        val pIt = powerUps.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.y += p.vy * dt
            p.pulse += 5f * dt
            if (distanceNorm(playerX, playerY, p.x, p.y, aspect) <= playerRadius + 0.034f) {
                val buffScale = if (skin.id == ShipSkinCatalog.Cryo.id) 1.18f else 1f
                when (p.type) {
                    PowerUpType.SHIELD -> {
                        hasShield = true
                        popups.add(FloatingPopup(p.x, p.y - 0.02f, "ЩИТ АКТИВЕН", Color(0xFF22F3A6)))
                    }
                    PowerUpType.MAGNET -> {
                        magnetTimer = 6.5f * buffScale
                        popups.add(FloatingPopup(p.x, p.y - 0.02f, "МАГНИТ!", Color(0xFF00E5FF)))
                    }
                    PowerUpType.CHRONO -> {
                        chronoTimer = 5.0f * buffScale
                        popups.add(FloatingPopup(p.x, p.y - 0.02f, "ХРОНО-ПОЛЕ", Color(0xFFA855F7)))
                    }
                }
                score += 100 * combo
                spawnExplosion(p.x, p.y, Color(0xFF22F3A6), 10)
                pIt.remove()
                onEvent(GameEvent.POWERUP)
                continue
            }
            if (p.y > 1.06f) {
                pIt.remove()
            }
        }
    }

    private fun updateHazards(
        dt: Float,
        hazardSpeedScale: Float,
        aspect: Float,
        onEvent: (GameEvent) -> Unit
    ) {
        val mIt = meteors.iterator()
        while (mIt.hasNext()) {
            val m = mIt.next()
            m.x += m.vx * dt
            m.y += m.vy * dt
            m.angle += m.spin * dt
            if (m.x < 0.04f || m.x > 0.96f) m.vx = -m.vx

            if (distanceNorm(playerX, playerY, m.x, m.y, aspect) <= playerRadius + m.radius * 0.85f) {
                mIt.remove()
                applyPlayerDamage(m.x, m.y, onEvent)
                continue
            }
            if (m.y > 1.08f) mIt.remove()
        }

        val dIt = drones.iterator()
        while (dIt.hasNext()) {
            val d = dIt.next()
            if (!d.locked) {
                d.y += d.vy * dt
                d.lockTimer -= dt
                val dx = playerX - d.x
                d.vx = (dx * 1.4f).coerceIn(-0.35f, 0.35f)
                d.x += d.vx * dt
                if (d.lockTimer <= 0f) {
                    d.locked = true
                    val angle = atan2((playerY - d.y) * aspect, playerX - d.x)
                    val speed = 0.56f * hazardSpeedScale
                    d.vx = cos(angle) * speed
                    d.vy = (sin(angle) * speed) / aspect
                }
            } else {
                d.x += d.vx * dt
                d.y += d.vy * dt
            }

            if (distanceNorm(playerX, playerY, d.x, d.y, aspect) <= playerRadius + d.radius * 0.85f) {
                dIt.remove()
                applyPlayerDamage(d.x, d.y, onEvent)
                continue
            }
            if (d.y > 1.1f || d.y < -0.15f || d.x < -0.1f || d.x > 1.1f) dIt.remove()
        }

        val lIt = lasers.iterator()
        while (lIt.hasNext()) {
            val l = lIt.next()
            if (l.warningTimer > 0f) {
                l.warningTimer -= dt
            } else {
                l.activeTimer -= dt
                if (kotlin.math.abs(playerY - l.yPos) <= (playerRadius / aspect) + l.thickness * 0.5f) {
                    applyPlayerDamage(playerX, l.yPos, onEvent)
                }
                if (l.activeTimer <= 0f) {
                    lIt.remove()
                }
            }
        }

        val mineIt = mines.iterator()
        while (mineIt.hasNext()) {
            val mine = mineIt.next()
            mine.x += mine.vx * dt
            mine.y += mine.vy * dt
            mine.pulsePhase += 4.5f * dt
            if (mine.x < 0.06f || mine.x > 0.94f) mine.vx = -mine.vx
            val effectiveR = mine.baseRadius + (sin(mine.pulsePhase) * 0.5f + 0.5f) * 0.018f
            if (distanceNorm(playerX, playerY, mine.x, mine.y, aspect) <= playerRadius + effectiveR * 0.82f) {
                mineIt.remove()
                applyPlayerDamage(mine.x, mine.y, onEvent)
                continue
            }
            if (mine.y > 1.08f) mineIt.remove()
        }
    }

    private fun applyPlayerDamage(hitX: Float, hitY: Float, onEvent: (GameEvent) -> Unit) {
        if (invulnTimer > 0f || isGameOver) return

        if (hasShield) {
            hasShield = false
            invulnTimer = 1.4f
            screenShake = 0.018f
            shockwaves.add(ShockwaveRing(playerX, playerY, radius = 0.04f, life = 0.45f, color = Color(0xFF22F3A6)))
            popups.add(FloatingPopup(playerX, playerY - 0.04f, "ЩИТ РАЗБИТ!", Color(0xFF22F3A6)))
            spawnExplosion(hitX, hitY, Color(0xFF22F3A6), 14)
            onEvent(GameEvent.SHIELD_BREAK)
            return
        }

        lives--
        combo = 1
        invulnTimer = 1.6f
        screenShake = 0.024f
        spawnExplosion(playerX, playerY, Color(0xFFFF476F), 20)
        shockwaves.add(ShockwaveRing(playerX, playerY, radius = 0.04f, life = 0.5f, color = Color(0xFFFF476F)))

        if (lives <= 0) {
            lives = 0
            isGameOver = true
            onEvent(GameEvent.GAME_OVER)
        } else {
            popups.add(FloatingPopup(playerX, playerY - 0.04f, "ПРОБОИНА!", Color(0xFFFF476F)))
            onEvent(GameEvent.HIT)
        }
    }

    private fun updateVisualEffects(dt: Float) {
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            if (p.life <= 0f) pIt.remove()
        }

        val popIt = popups.iterator()
        while (popIt.hasNext()) {
            val pop = popIt.next()
            pop.y -= 0.08f * dt
            pop.life -= dt
            if (pop.life <= 0f) popIt.remove()
        }

        val swIt = shockwaves.iterator()
        while (swIt.hasNext()) {
            val sw = swIt.next()
            sw.radius += 1.15f * dt
            sw.life -= dt
            if (sw.life <= 0f) swIt.remove()
        }
    }

    private fun spawnExplosion(x: Float, y: Float, color: Color, count: Int) {
        repeat(count) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val speed = Random.nextFloat() * 0.34f + 0.06f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    life = 0.35f + Random.nextFloat() * 0.25f,
                    maxLife = 0.6f,
                    size = Random.nextFloat() * 4.5f + 2.5f,
                    color = color
                )
            )
        }
    }

    private fun distanceNorm(x1: Float, y1: Float, x2: Float, y2: Float, aspect: Float): Float {
        val dx = x1 - x2
        val dy = (y1 - y2) * aspect
        return hypot(dx, dy)
    }

    fun snapshot(): GameHudSnapshot = GameHudSnapshot(
        score = score,
        wave = wave,
        combo = combo,
        maxCombo = maxCombo,
        stardustEarned = stardustEarned,
        lives = lives,
        hasShield = hasShield,
        novaCharge = novaCharge,
        magnetTimer = magnetTimer,
        chronoTimer = chronoTimer,
        isGameOver = isGameOver
    )
}
