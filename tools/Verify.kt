package dev.beadbelt.game
import java.io.File
/**
 * Проверка подобранных лент: берёт «подобранная + запас для живого игрока» и, если такая лента не проходится
 * (на самых длинных лентах игра иногда проигрывает чаще, чем на коротких), спускается к самой подобранной.
 * Вход: строки «уровень попытка лента минимум», выход: «уровень попытка лента OK|BAD».
 */
fun main(args: Array<String>) {
    val out = File(args[1]); out.delete()
    for (line in File(args[0]).readLines()) {
        val p = line.split(" ").map { it.toInt() }
        val id = p[0]; val att = p[1]
        var b = minOf(30, p[2] + if (id <= 10) 2 else if (id <= 30) 1 else if (id <= 50) 0 else 1)
        while (b > p[2] && !pass(id, att, b)) b--
        val ok = pass(id, att, b)
        out.appendText("$id $att $b ${if (ok) "OK" else "BAD"}\n")
    }
}
