package ru.tochchka.zadan1

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class Target(val x: Float, val y: Float)

/** Правила игры без Android: можно проверять обычными тестами. */
class Board(private val random: Random = Random.Default) {
    companion object {
        const val BALL_RADIUS = 40f
        const val TARGET_RADIUS = 24f
        const val TARGET_COUNT = 5
        const val SENSITIVITY = 0.3f
    }

    private var width = 0f
    private var height = 0f
    var ballX = 100f
        private set
    var ballY = 100f
        private set
    var ballSpeedX = 0f
        private set
    var ballSpeedY = 0f
        private set
    var score = 0
        private set
    var gameWon = false
        private set
    private val activeTargets = mutableListOf<Target>()
    val targets: List<Target> get() = activeTargets

    fun reset(fieldWidth: Int, fieldHeight: Int) {
        width = fieldWidth.toFloat()
        height = fieldHeight.toFloat()
        ballX = width / 2f
        ballY = height / 2f
        ballSpeedX = 0f
        ballSpeedY = 0f
        score = 0
        gameWon = false

        activeTargets.clear()
        if (width <= 0f || height <= 0f) return
        val radiusX = min(TARGET_RADIUS, width / 2f)
        val radiusY = min(TARGET_RADIUS, height / 2f)
        repeat(TARGET_COUNT) {
            var target = Target(width / 2f, height / 2f)
            // Первое допустимое случайное место. Ограничение попыток важно
            // для очень маленького окна, где свободных мест может не быть.
            for (attempt in 0 until 150) {
                val x = radiusX + random.nextFloat() * (width - 2f * radiusX)
                val y = radiusY + random.nextFloat() * (height - 2f * radiusY)
                target = Target(x, y)
                if (!touching(x, y, ballX, ballY, BALL_RADIUS + TARGET_RADIUS + 12f)
                    && activeTargets.none { touching(x, y, it.x, it.y, TARGET_RADIUS * 2f + 12f) }) {
                    break
                }
            }
            activeTargets.add(target)
        }
    }

    fun update(tiltX: Float, tiltY: Float) {
        if (gameWon || width <= 0f || height <= 0f) return
        // Наклон разгоняет шарик, а трение плавно гасит скорость.
        ballSpeedX = ((ballSpeedX + tiltX * SENSITIVITY) * 0.97f).coerceIn(-28f, 28f)
        ballSpeedY = ((ballSpeedY + tiltY * SENSITIVITY) * 0.97f).coerceIn(-28f, 28f)
        ballX += ballSpeedX
        ballY += ballSpeedY

        val left = min(BALL_RADIUS, width / 2f)
        val top = min(BALL_RADIUS, height / 2f)
        val right = max(left, width - left)
        val bottom = max(top, height - top)
        if (ballX < left || ballX > right) {
            ballX = ballX.coerceIn(left, right)
            ballSpeedX *= -0.75f
        }
        if (ballY < top || ballY > bottom) {
            ballY = ballY.coerceIn(top, bottom)
            ballSpeedY *= -0.75f
        }

        val before = activeTargets.size
        activeTargets.removeAll { touching(ballX, ballY, it.x, it.y, BALL_RADIUS + TARGET_RADIUS) }
        score += before - activeTargets.size
        gameWon = activeTargets.isEmpty()
    }

    private fun touching(x1: Float, y1: Float, x2: Float, y2: Float, distance: Float): Boolean {
        val x = x1 - x2
        val y = y1 - y2
        return x * x + y * y <= distance * distance
    }
}
