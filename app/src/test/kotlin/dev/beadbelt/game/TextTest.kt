package dev.beadbelt.game

import org.junit.Assert.assertEquals
import org.junit.Test

class TextTest {
    @Test
    fun russianPluralsFollowTheRules() {
        fun f(n: Int) = plural(n, "монета", "монеты", "монет")
        for (n in listOf(1, 21, 31, 101, 1001)) assertEquals("$n", "монета", f(n))
        for (n in listOf(2, 3, 4, 22, 24, 102)) assertEquals("$n", "монеты", f(n))
        for (n in listOf(0, 5, 10, 11, 12, 13, 14, 15, 20, 25, 100, 111, 112, 114)) assertEquals("$n", "монет", f(n))
    }
}
