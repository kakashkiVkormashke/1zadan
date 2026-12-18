package ru.tochchka.zadan1

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class BoardTest {
    @Test
    fun startsAtCenterWithFiveTargets() {
        val board = Board(Random(1))
        board.reset(400, 800)
        assertEquals(200f, board.ballX, 0f)
        assertEquals(400f, board.ballY, 0f)
        assertEquals(0f, board.ballSpeedX, 0f)
        assertEquals(0f, board.ballSpeedY, 0f)
        assertEquals(5, board.targets.size)
        assertEquals(0, board.score)
        assertFalse(board.gameWon)
        assertTrue(board.targets.all { it.x in 24f..376f && it.y in 24f..776f })
    }

    @Test
    fun acceleratesThenSlowsDown() {
        val board = Board(Random(1))
        board.reset(400, 800)
        board.update(5f, 0f)
        assertTrue(board.ballX > 200f)
        val speed = board.ballSpeedX
        board.update(0f, 0f)
        assertTrue(board.ballSpeedX in 0f..speed)
        assertTrue(board.ballSpeedX < speed)
    }

    @Test
    fun bouncesAtWall() {
        val board = Board(Random(2))
        board.reset(400, 800)
        var bounced = false
        repeat(120) {
            if (!bounced) {
                board.update(9f, 0f)
                if (board.ballSpeedX < 0f) {
                    assertEquals(360f, board.ballX, 0f)
                    bounced = true
                }
            }
        }
        assertTrue(bounced)
    }

    @Test
    fun collectsAllTargetsAndResetsAfterVictory() {
        val board = Board(Random(4))
        board.reset(400, 800)
        repeat(2000) {
            val target = board.targets.firstOrNull() ?: return@repeat
            val x = ((target.x - board.ballX) * 0.1f - board.ballSpeedX).coerceIn(-9f, 9f)
            val y = ((target.y - board.ballY) * 0.1f - board.ballSpeedY).coerceIn(-9f, 9f)
            board.update(x, y)
        }
        assertEquals(5, board.score)
        assertTrue(board.gameWon)
        assertTrue(board.targets.isEmpty())
        board.reset(400, 800)
        assertEquals(0, board.score)
        assertFalse(board.gameWon)
        assertEquals(5, board.targets.size)
    }
}
