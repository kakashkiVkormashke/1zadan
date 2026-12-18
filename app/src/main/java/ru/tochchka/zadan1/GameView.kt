package ru.tochchka.zadan1

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import kotlin.math.max

class GameView(context: Context) : View(context), SensorEventListener, Runnable {
    // Здесь хранятся данные игры, которыми пользуются и View, и игровой поток.
    private val lock = Any()
    private val board = Board()
    private var fieldWidth = 0
    private var fieldHeight = 0
    private var tiltX = 0f
    private var tiltY = 0f

    private val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED }
    private val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GREEN }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val panelPaint = Paint().apply { color = 0xFF202020.toInt() }
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val headerHeight = (72 * density).toInt()
    private val scoreSize = 21f * scaledDensity
    private val helpSize = 13f * scaledDensity

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var hasTilt = false
    @Volatile private var thread: Thread? = null
    @Volatile private var isRunning = false

    init {
        contentDescription = context.getString(R.string.field)
        isClickable = true
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val newWidth = max(0, width - paddingLeft - paddingRight)
        val newHeight = max(0, height - paddingTop - paddingBottom - headerHeight)
        synchronized(lock) {
            if (newWidth != fieldWidth || newHeight != fieldHeight) {
                fieldWidth = newWidth
                fieldHeight = newHeight
                board.reset(fieldWidth, fieldHeight)
            }
        }
    }

    fun startGame() {
        if (isRunning) return
        hasTilt = accelerometer != null &&
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        isRunning = true
        val gameThread = Thread(this, "MagicBall")
        thread = gameThread
        gameThread.start()
    }

    fun stopGame() {
        isRunning = false
        thread?.interrupt()
        thread = null
        sensorManager.unregisterListener(this)
        synchronized(lock) {
            tiltX = 0f
            tiltY = 0f
        }
    }

    override fun run() {
        val thisThread = Thread.currentThread()
        val frameNanos = 1_000_000_000L / 60
        var nextFrame = SystemClock.elapsedRealtimeNanos()
        while (isRunning && thread === thisThread) {
            synchronized(lock) {
                if (thread === thisThread) board.update(tiltX, tiltY)
            }
            postInvalidateOnAnimation()
            nextFrame += frameNanos
            val remaining = nextFrame - SystemClock.elapsedRealtimeNanos()
            if (remaining > 0) {
                try {
                    Thread.sleep(remaining / 1_000_000, (remaining % 1_000_000).toInt())
                } catch (_: InterruptedException) {
                    break
                }
            } else {
                nextFrame = SystemClock.elapsedRealtimeNanos()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate(paddingLeft.toFloat(), (paddingTop + headerHeight).toFloat())
        synchronized(lock) {
            canvas.save()
            canvas.clipRect(0f, 0f, fieldWidth.toFloat(), fieldHeight.toFloat())
            for (target in board.targets) {
                canvas.drawCircle(target.x, target.y, Board.TARGET_RADIUS, targetPaint)
            }
            canvas.drawCircle(board.ballX, board.ballY, Board.BALL_RADIUS, ballPaint)
            if (board.gameWon) {
                val y = fieldHeight * 0.46f
                canvas.drawRect(0f, y - 46 * density, fieldWidth.toFloat(), y + 49 * density, panelPaint)
                centerText(canvas, context.getString(R.string.win), y, 32f * scaledDensity)
                centerText(canvas, context.getString(R.string.again), y + 27 * density, helpSize)
            }
            canvas.restore()

            centerText(canvas, context.getString(R.string.score, board.score, Board.TARGET_COUNT),
                -42 * density, scoreSize)
            val help = if (hasTilt) R.string.tilt else R.string.touch
            centerText(canvas, context.getString(help), -17 * density, helpSize)
        }
        canvas.restore()
    }

    private fun centerText(canvas: Canvas, text: String, y: Float, size: Float) {
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = size
        val available = (fieldWidth - 16 * density).coerceAtLeast(1f)
        val length = textPaint.measureText(text)
        if (length > available) textPaint.textSize = size * available / length
        canvas.drawText(text, fieldWidth / 2f, y, textPaint)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        synchronized(lock) {
            when (display?.rotation) {
                Surface.ROTATION_90 -> { tiltX = y; tiltY = x }
                Surface.ROTATION_180 -> { tiltX = x; tiltY = -y }
                Surface.ROTATION_270 -> { tiltX = -y; tiltY = -x }
                else -> { tiltX = -x; tiltY = y }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (!hasTilt) {
                    synchronized(lock) {
                        val x = event.x - paddingLeft
                        val y = event.y - paddingTop - headerHeight
                        tiltX = ((x - board.ballX) / 18f).coerceIn(-9f, 9f)
                        tiltY = ((y - board.ballY) / 18f).coerceIn(-9f, 9f)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                synchronized(lock) {
                    if (!hasTilt) {
                        tiltX = 0f
                        tiltY = 0f
                    }
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
            else -> return super.onTouchEvent(event)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        synchronized(lock) {
            if (board.gameWon) board.reset(fieldWidth, fieldHeight)
        }
        return true
    }
}
