package dev.beadbelt.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Усложнения: цепи и скрытые коробки. */
class MechanicsTest {
    private val dt = 1f / 60f
    private fun run(g: Game, sec: Float) { var t = 0f; while (t < sec) { g.update(dt); t += dt } }

    @Test
    fun chainedTrayRefusesUntilEnoughBoxesAreCollected() {
        val cols = listOf(listOf(TrayDef(0, 3, lock = 1)), listOf(TrayDef(1, 3)), listOf(TrayDef(2, 3)))
        val g = Game(Level(1, cols, listOf(0, 1, 2, 3), 20)) { _, _ -> }
        assertTrue("цепь держит", !g.tapColumn(0))
        assertEquals("лоток остался", 1, g.cols[0].size)
        assertTrue("дрожит", g.rattle[0] > 0f)
        assertTrue(g.tapColumn(1))
        run(g, 12f)
        assertTrue("коробка собрана", g.done >= 1)
        assertTrue("цепь спала", g.tapColumn(0))
        assertEquals(0, g.cols[0].size)
    }

    @Test
    fun plannerRespectsChains() {
        val cols = listOf(listOf(TrayDef(0, 3, lock = 2)), listOf(TrayDef(1, 3)))
        val b = Board(cols, Levels.stacksOf(listOf(0, 1, 2, 3)).map { it.toIntArray() }, -1, 20)
        assertEquals(null, Planner.launch(b, IntArray(2), 0, 1))
        assertTrue(Planner.launch(b, IntArray(2), 0, 2) != null)
        assertTrue(Planner.launch(b, IntArray(2), 1, 0) != null)
    }

    @Test
    fun mysteryBoxesAreHiddenOnlyWhileTheyWait() {
        val g = Game(Level(1, listOf(listOf(TrayDef(0, 3))), List(8) { it % 4 }, 20, -1, setOf(4, 5))) { _, _ -> }
        assertTrue(g.queues[0][0].hidden && g.queues[1][0].hidden)
        assertTrue(!g.queues[2][0].hidden && !g.queues[3][0].hidden)
        assertTrue("активные коробки видны", g.boxes.all { it != null && !it.hidden })
    }

    @Test
    fun lockedOutPositionLosesInsteadOfFreezing() {
        val cols = listOf(listOf(TrayDef(0, 3, lock = 2)), listOf(TrayDef(1, 3, lock = 3)))
        val g = Game(Level(1, cols, listOf(0, 1, 2, 3), 20)) { _, _ -> }
        run(g, 6f)
        assertEquals(State.LOST, g.state)
    }

    /** Тупик при включённом `holdLoss` не проигрыш: партия живёт, поднят флаг `stuck`, очистка ленты возвращает игру в строй. */
    @Test
    fun jammedBeltKeepsTheGameAliveWhileHelpersCanStillHelp() {
        val cols = listOf(listOf(TrayDef(0, 3), TrayDef(0, 3)))
        val g = Game(Level(1, cols, listOf(1, 2, 3, 4), 3)) { _, _ -> }       // лента на 3 гнезда, а коробок цвета 0 нет
        g.holdLoss = true
        assertTrue(g.tapColumn(0))
        run(g, 5f)
        assertEquals("партия продолжается", State.PLAY, g.state)
        assertTrue("лента забита и это тупик", g.stuck)
        assertTrue(g.canClear && g.clearBelt())
        run(g, 0.3f)
        assertTrue("после очистки тупика нет", !g.stuck && g.slots.all { it < 0 })
        assertTrue(g.tapColumn(0))
        run(g, 5f)
        assertTrue(g.stuck)
        g.lose()
        assertEquals(State.LOST, g.state)
    }

    /** Без `holdLoss` (тесты и подбор лент) тупик по-прежнему заканчивает партию сам. */
    @Test
    fun withoutHoldLossAJamEndsTheGame() {
        val cols = listOf(listOf(TrayDef(0, 3), TrayDef(0, 3)))
        val g = Game(Level(1, cols, listOf(1, 2, 3, 4), 3)) { _, _ -> }
        g.tapColumn(0)
        run(g, 5f)
        assertEquals(State.LOST, g.state)
    }

    @Test
    fun hintsNeverAdviseLockedTrays() {
        for (id in 76..200 step 7) {
            val g = Game(Levels.make(id), 3L) { _, _ -> }
            val a = Hints.advise(g)
            if (a.kind == Advice.TAP) assertTrue("уровень $id: совет на закованный лоток", g.cols[a.col][0].lock <= g.done)
        }
    }
}

/** Номер уровня, на котором начинается урок. */
val Lesson.at: Int get() = Lessons.idOf(this)
