package dev.beadbelt.game

import java.util.Locale

/** Язык интерфейса: «Авто» берёт язык системы (русский, иначе английский). */
object Lang {
    const val AUTO = 0
    const val RU = 1
    const val EN = 2

    var mode = AUTO; private set
    var ru = true; private set
    /** Растёт при каждой смене языка: кэши готовых строк сверяют с ним свою версию. */
    var version = 0; private set

    fun set(m: Int) {
        mode = m.coerceIn(AUTO, EN)
        ru = when (mode) {
            RU -> true
            EN -> false
            else -> Locale.getDefault().language == "ru"
        }
        version++
    }
}

/** Форма существительного по числу: 1 монета, 2 монеты, 5 монет (для английского — one / many). */
fun plural(n: Int, one: String, few: String, many: String): String {
    val m100 = n % 100; val m10 = n % 10
    return when { m100 in 11..14 -> many; m10 == 1 -> one; m10 in 2..4 -> few; else -> many }
}

/** «1 монета», «2 монеты», «40 монет» / “1 coin”, “40 coins”. */
fun coinsText(n: Int): String = if (Lang.ru) "$n ${plural(n, "монета", "монеты", "монет")}" else if (n == 1) "1 coin" else "$n coins"

/** Строка на текущем языке. Обе строки — константы, поэтому в кадре ничего не создаётся. */
fun tr(ru: String, en: String): String = if (Lang.ru) ru else en
