package com.beeswarm.macro.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class FruitRaidGameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    data class HudState(val wave: Int, val hp: Int, val energy: Int, val fruit: String)
    data class Enemy(var x: Float, var y: Float, var hp: Float, val speed: Float)
    data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Int, val size: Float)

    var onHudUpdate: ((HudState) -> Unit)? = null

    private val playerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val enemyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF6B6B") }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var playerX = 300f
    private var playerY = 450f
    private var playerHp = 100
    private var energy = 100
    private var wave = 1

    private var joystickX = 0f
    private var joystickY = 0f
    private var touchActive = false

    private val fruits = listOf("Flame", "Light", "Gravity")
    private var fruitIndex = 0

    private val enemies = mutableListOf<Enemy>()
    private val particles = mutableListOf<Particle>()
    private var lastTick = SystemClock.elapsedRealtime()
    private var lastSpawn = 0L

    fun cycleFruit() {
        fruitIndex = (fruitIndex + 1) % fruits.size
        emitBurst(playerX, playerY, when (fruits[fruitIndex]) {
            "Flame" -> Color.parseColor("#FF7043")
            "Light" -> Color.parseColor("#FFE082")
            else -> Color.parseColor("#9575CD")
        }, 26, 7f)
        postHud()
    }

    fun castSkill() {
        if (energy < 20) return
        energy -= 20
        when (fruits[fruitIndex]) {
            "Flame" -> {
                ringPaint.color = Color.parseColor("#FF7043")
                enemies.removeAll { enemy ->
                    val hit = hypot((enemy.x - playerX).toDouble(), (enemy.y - playerY).toDouble()) < 260
                    if (hit) emitBurst(enemy.x, enemy.y, Color.parseColor("#FFAB91"), 18, 6f)
                    hit
                }
                emitBurst(playerX, playerY, Color.parseColor("#FF5722"), 70, 10f)
            }
            "Light" -> {
                ringPaint.color = Color.parseColor("#FFE082")
                for (enemy in enemies) {
                    enemy.hp -= 60f
                    emitBurst(enemy.x, enemy.y, Color.parseColor("#FFF9C4"), 10, 5f)
                }
                enemies.removeAll { it.hp <= 0 }
            }
            else -> {
                ringPaint.color = Color.parseColor("#B39DDB")
                enemies.forEach { enemy ->
                    val dx = playerX - enemy.x
                    val dy = playerY - enemy.y
                    enemy.x += dx * 0.28f
                    enemy.y += dy * 0.28f
                    enemy.hp -= 25f
                    emitBurst(enemy.x, enemy.y, Color.parseColor("#D1C4E9"), 8, 4f)
                }
                enemies.removeAll { it.hp <= 0 }
            }
        }
        postHud()
    }

    fun resume() {
        lastTick = SystemClock.elapsedRealtime()
        invalidate()
    }

    fun pause() = Unit

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        playerX = w * 0.5f
        playerY = h * 0.72f
        spawnWave()
        postHud()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.elapsedRealtime()
        val dt = ((now - lastTick).coerceAtMost(33)).toFloat() / 1000f
        lastTick = now

        drawBackground(canvas)
        updateGame(dt, now)
        drawEffects(canvas)
        drawEntities(canvas)
        invalidate()
    }

    private fun updateGame(dt: Float, now: Long) {
        val speed = 360f
        if (touchActive) {
            playerX = (playerX + joystickX * speed * dt).coerceIn(40f, width - 40f)
            playerY = (playerY + joystickY * speed * dt).coerceIn(120f, height - 40f)
        }

        enemies.forEach { enemy ->
            val angle = atan2(playerY - enemy.y, playerX - enemy.x)
            enemy.x += cos(angle) * enemy.speed * dt
            enemy.y += sin(angle) * enemy.speed * dt
            if (hypot((enemy.x - playerX).toDouble(), (enemy.y - playerY).toDouble()) < 28) {
                playerHp = (playerHp - 8).coerceAtLeast(0)
                emitBurst(playerX, playerY, Color.parseColor("#EF9A9A"), 8, 5f)
                enemy.hp = 0f
            }
        }

        enemies.removeAll { it.hp <= 0f }
        if (enemies.isEmpty()) {
            wave++
            energy = min(100, energy + 18)
            spawnWave()
        }

        if (now - lastSpawn > 9000) {
            energy = min(100, energy + 6)
            lastSpawn = now
        }

        particles.forEach {
            it.x += it.vx * dt
            it.y += it.vy * dt
            it.life -= dt
        }
        particles.removeAll { it.life <= 0f }
        postHud()
    }

    private fun spawnWave() {
        val enemyCount = min(18, 4 + wave)
        repeat(enemyCount) {
            val side = Random.nextInt(4)
            val (x, y) = when (side) {
                0 -> Pair(0f, Random.nextFloat() * height)
                1 -> Pair(width.toFloat(), Random.nextFloat() * height)
                2 -> Pair(Random.nextFloat() * width, 0f)
                else -> Pair(Random.nextFloat() * width, height.toFloat())
            }
            enemies += Enemy(x, y, 40f + wave * 9, 70f + wave * 4)
        }
    }

    private fun drawBackground(canvas: Canvas) {
        val shader = RadialGradient(
            width * 0.5f,
            height * 0.3f,
            height * 0.9f,
            Color.parseColor("#1E3A8A"),
            Color.parseColor("#020617"),
            Shader.TileMode.CLAMP
        )
        bgPaint.shader = shader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        ringPaint.color = Color.parseColor("#22D3EE")
        canvas.drawCircle(playerX, playerY, 48f, ringPaint)
    }

    private fun drawEntities(canvas: Canvas) {
        canvas.drawCircle(playerX, playerY, 20f, playerPaint)
        enemyPaint.color = Color.parseColor("#F97316")
        enemies.forEach { enemy ->
            canvas.drawCircle(enemy.x, enemy.y, 15f, enemyPaint)
        }
    }

    private fun drawEffects(canvas: Canvas) {
        particles.forEach { p ->
            val alpha = (255 * (p.life / 1.2f).coerceIn(0f, 1f)).toInt()
            particlePaint.color = p.color
            particlePaint.alpha = alpha
            canvas.drawCircle(p.x, p.y, p.size, particlePaint)
        }
    }

    private fun emitBurst(x: Float, y: Float, color: Int, count: Int, power: Float) {
        repeat(count) {
            val angle = Random.nextFloat() * 6.2831f
            val velocity = Random.nextFloat() * (220f * power / 10f)
            particles += Particle(
                x = x,
                y = y,
                vx = cos(angle) * velocity,
                vy = sin(angle) * velocity,
                life = 0.45f + Random.nextFloat() * 0.9f,
                color = color,
                size = 2f + Random.nextFloat() * 8f
            )
        }
    }

    private fun postHud() {
        onHudUpdate?.invoke(HudState(wave, playerHp, energy, fruits[fruitIndex]))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val cx = width * 0.5f
                val cy = height * 0.75f
                joystickX = ((event.x - cx) / (width * 0.45f)).coerceIn(-1f, 1f)
                joystickY = ((event.y - cy) / (height * 0.35f)).coerceIn(-1f, 1f)
                touchActive = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                joystickX = 0f
                joystickY = 0f
                touchActive = false
            }
        }
        return true
    }
}
