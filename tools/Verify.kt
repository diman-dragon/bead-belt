package dev.beadbelt.game
import java.io.File
/**
 * Проверка подобранных лент: берёт «подобранная + запас для живого игрока» и, если такая лента не проходится
 * (на самых длинных лентах игра иногда проигрывает чаще, чем на коротких), спускается к самой подобранной.
 * Вход: строки «индекс_сложности попытка лента минимум», выход: «индекс_сложности попытка лента OK|BAD».
 */
fun main(args: Array<String>) {
    val out = File(args[1]); out.delete()
    for (line in File(args[0]).readLines()) {
        val p = line.split(" ").map { it.toInt() }
        val d = p[0]; val att = p[1]
        val id = Levels.idOf(d)
        var b = minOf(30, p[2] + if (d <= 10) 2 else if (d <= 30) 1 else if (d <= 50) 0 else 1)
        while (b > p[2] && !pass(id, att, b)) b--
        val ok = pass(id, att, b)
        out.appendText("$d $att $b ${if (ok) "OK" else "BAD"}\n")
    }
}
