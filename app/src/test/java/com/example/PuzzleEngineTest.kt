package com.example

import com.example.engine.PuzzleEngine
import com.example.ui.theme.LiquidColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleEngineTest {

    @Test
    fun `continuous block pouring moves matching contiguous colors up to destination capacity`() {
        val tubes = listOf(
            listOf(LiquidColor.RED, LiquidColor.BLUE, LiquidColor.BLUE),
            listOf(LiquidColor.YELLOW, LiquidColor.BLUE),
            emptyList(),
        )
        // Tube 0 has 2 BLUE on top; Tube 1 has 1 space? No, Tube 1 has size 2 -> 2 spaces!
        val after = PuzzleEngine.pour(tubes, from = 0, to = 1)
        assertNotNull(after)
        assertEquals(listOf(LiquidColor.RED), after!![0])
        assertEquals(listOf(LiquidColor.YELLOW, LiquidColor.BLUE, LiquidColor.BLUE, LiquidColor.BLUE), after[1])
    }

    @Test
    fun `pouring mismatched colors or into full tube returns null`() {
        val tubes = listOf(
            listOf(LiquidColor.RED, LiquidColor.BLUE),
            listOf(LiquidColor.RED, LiquidColor.GREEN),
            listOf(LiquidColor.BLUE, LiquidColor.BLUE, LiquidColor.BLUE, LiquidColor.BLUE),
        )
        assertNull(PuzzleEngine.pour(tubes, from = 0, to = 1))
        assertNull(PuzzleEngine.pour(tubes, from = 0, to = 2))
    }

    @Test
    fun `generated levels 1 to 20 are non-solved and yield valid hints`() {
        for (level in 1..20) {
            val puzzle = PuzzleEngine.generateLevel(level)
            assertFalse("Level $level should not start solved", PuzzleEngine.isSolved(puzzle.tubes))
            assertNotNull("Level $level should provide a smart hint", PuzzleEngine.findSmartHint(puzzle.tubes))
        }
    }

    @Test
    fun `solved board detection works accurately`() {
        val solved = listOf(
            listOf(LiquidColor.RED, LiquidColor.RED, LiquidColor.RED, LiquidColor.RED),
            listOf(LiquidColor.CYAN, LiquidColor.CYAN, LiquidColor.CYAN, LiquidColor.CYAN),
            emptyList(),
        )
        assertTrue(PuzzleEngine.isSolved(solved))
    }
}
