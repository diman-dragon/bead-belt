package dev.beadbelt.game

import kotlin.math.abs
import kotlin.math.min

/**
 * Лоток: n шариков цвета c.
 *
 * Связь двух лотков — это ПАРА, а не «стрелка на лотке»: у обоих лотков один и тот же `pid` (> 0).
 * Ведущий лоток несёт стрелку (`arrow` = [Links.LEFT] или [Links.RIGHT] — туда, где стоит ведомый),
 * у ведомого `arrow` = 0. Связь работает только в одну сторону: тап по ведущему высыпает и ведомого
 * (если тот сейчас впереди своей колонки), тап по ведомому высыпает только его самого.
 */
class TrayDef(val c: Int, val n: Int, val arrow: Int = 0, val pid: Int = 0,
              /** Цвет скрыт («?»), пока лоток не выйдет вперёд своей колонки. Бывает только у лотков не в самом начале колонки. */
              val hidden: Boolean = false,
              /** Цепь: лоток нельзя высыпать, пока не собрано `lock` коробок (0 — цепи нет). Лоток в связанной паре цепей не носит. */
              val lock: Int = 0)

/**
 * elevator — индекс стопки коробок «на лифте»: первая коробка закрыта замком, пока не соберётся любая другая.
 * mystery — номера в списке `boxes` (кроме первых четырёх), цвет которых скрыт («?»), пока коробка не выйдет на место.
 */
class Level(val id: Int, val columns: List<List<TrayDef>>, val boxes: List<Int>, val belt: Int, val elevator: Int = -1,
            val mystery: Set<Int> = emptySet())

/**
 * В игре 200 уровней. Первые 50 остались такими, какими были (те же раскладки и ленты), дальше кривая сложности
 * (`Levels.spec`) растёт до максимума к 200-му: больше цветов и коробок, больше связей и новые усложнения
 * (цепи, скрытые коробки, лотки до 9 шариков). Ленты подбирает `tools/Tune.kt` (tools/README.md).
 */
const val LEVEL_COUNT = 500
const val BOX = 3          // шариков в коробке
const val SLOTS = 4        // активных коробок
const val COLOR_COUNT = 8

/**
 * Единственное место, где записано правило связи. Им пользуются игра, модель-решатель и отрисовка,
 * поэтому они не могут разойтись.
 */
object Links {
    const val LEFT = 1
    const val RIGHT = 2

    /**
     * Колонка ведомого лотка, который запустится вместе с ведущим лотком (стрелка `arrow`, пара `pid`),
     * стоящим в колонке `col`; -1 — запускается только сам лоток.
     * `headPid(колонка)` — pid переднего лотка колонки или 0, если колонка пуста или лоток ни с кем не связан.
     * Ведомый должен стоять впереди своей колонки именно сейчас; у ведомого стрелки нет, обратного хода нет.
     */
    inline fun follower(arrow: Int, pid: Int, col: Int, cols: Int, headPid: (Int) -> Int): Int {
        if (pid == 0) return -1
        val to = when (arrow) { LEFT -> col - 1; RIGHT -> col + 1; else -> return -1 }
        if (to < 0 || to >= cols) return -1
        return if (headPid(to) == pid) to else -1
    }
}

/** mulberry32: одинаковая последовательность на любом устройстве. */
class Rng(seed: Int) {
    private var a = seed
    fun next(): Double {
        a += 0x6D2B79F5
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return (t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0
    }
    fun nextInt(n: Int) = (next() * n).toInt()
}

/** Параметры уровня: всё, что отличает один уровень от другого, кроме случайной раскладки. */
class Spec(
    val colors: Int, val perColor: Int, val cols: Int,
    /** Сколько пар связанных лотков. */
    val pairs: Int,
    /** Пары только из лотков одного цвета (учебные связи). */
    val sameOnly: Boolean,
    /** Первая пара стоит впереди обеих колонок с самого начала. */
    val headFirst: Boolean,
    val lift: Boolean,
    /** Наибольший «обычный» размер лотка (3..6). */
    val sizeHi: Int,
    /** Доля лотков со скрытым цветом (среди тех, что не в начале колонки). */
    val hiddenShare: Double,
    /** Учебный уровень про скрытый цвет: два скрытых лотка стоят сразу за первыми. */
    val hiddenLesson: Boolean,
    /** Сколько лотков закованы в цепь и какое наибольшее число коробок надо собрать, чтобы цепь спала. */
    val chains: Int = 0,
    val maxLock: Int = 0,
    /** Доля скрытых («?») коробок среди тех, что ждут в очереди. */
    val mysteryShare: Double = 0.0,
)

object Levels {
    /**
     * Кривая сложности на 500 уровней (индекс сложности до 540; до 200-го она прежняя до последнего шарика, дальше растёт ступеньками). Новые механики вводятся уроками (`Lessons`), дальше растёт только сложность,
     * по одной ступеньке за раз (`LevelsTest.difficultyCurveIsGentleAndMonotonic`):
     *  цветов 3 (до 9-го), 4 (до 24-го), 5 (до 69-го), 6, 7 (с 120-го), 8 (с 165-го);
     *  коробок на цвет 2 (до 12-го), 3 (до 94-го), 4, 5 (с 150-го);
     *  связанных пар 0 (до урока связей), 1, 2 (с 85-го), 3 (с 140-го), 4 (с 185-го);
     *  скрытых лотков от 12% до 45%; лифт каждый третий уровень, с 120-го через один;
     *  размер лотка до 9 шариков (4, 5, 6, 7, 8, 9 по мере роста), цепи (с урока «Цепь»), скрытые коробки (с урока «Тайна»).
     * Связи односторонние: ведущий → ведомый. Первые 50 уровней совпадают с прежней версией до последнего шарика.
     */
    /**
     * Первые десять уровней — спрессованные прежние 90: берутся уровни сложности 1, 4, 8, 12, 16, 20, 26, 34, 76 и 90.
     * На каждом из первых девяти идёт свой урок (основы, авторасклад, отмена, очистка, перемешивание, скрытые лотки,
     * связи, лифт, цепь), десятый — свободная игра. Дальше номер уровня = сложность − 80 (11-й = индекс 91).
     */
    val EARLY = intArrayOf(1, 4, 8, 12, 16, 20, 26, 34, 76, 90)

    /** Индекс сложности уровня `id`: по нему считаются параметры, раскладка, уроки и ленты. */
    fun diff(id: Int): Int = if (id <= EARLY.size) EARLY[(id - 1).coerceAtLeast(0)] else id + (90 - EARLY.size)

    /** Номер уровня, у которого индекс сложности `d` (-1, если такого нет среди спрессованных первых). */
    fun idOf(d: Int): Int = if (d > 90) d - (90 - EARLY.size) else EARLY.indexOf(d).let { if (it < 0) -1 else it + 1 }

    fun spec(id: Int): Spec = specD(diff(id))

    /** Кривая по индексу сложности `id` (в этой функции он зовётся id, как раньше). */
    private fun specD(id: Int): Spec {
        val colors = when { id < 10 -> 3; id < 25 -> 4; id < 70 -> 5; id < 120 -> 6; id < 165 -> 7; else -> COLOR_COUNT }
        val perColor = when { id < 13 -> 2; id < 95 -> 3; id < 150 -> 4; id < 260 -> 5; else -> 6 }
        val linksAt = Lessons.all[LS_LINKS].level
        val pairs = when { id < linksAt -> 0; id < 85 -> 1; id < 140 -> 2; id < 185 -> 3; id < 330 -> 4; id < 440 -> 5; else -> 6 }
        val liftAt = Lessons.all[LS_LIFT].level
        val lift = id >= liftAt && (if (id < 120) (id - liftAt) % 3 == 0 else id % 2 == 0)
        val sizeHi = when { id <= 15 -> 4; id <= 100 -> 5; id <= 160 -> 6; id <= 230 -> 7; id <= 320 -> 8; else -> 9 }
        val hiddenAt = Lessons.all[LS_HIDDEN].level
        val share = when {
            id < hiddenAt -> 0.0
            id <= 50 -> 0.12 + 0.38 * (id - hiddenAt) / (500.0 - hiddenAt)
            else -> {
                val at50 = 0.12 + 0.38 * (50 - hiddenAt) / (500.0 - hiddenAt)
                at50 + (0.45 - at50) * minOf(id - 50, 150) / 150.0 + 0.03 * minOf(5, maxOf(0, id - 200) / 68)     // после 200-го ещё до 60%
            }
        }
        val chainAt = Lessons.all[LS_CHAIN].level
        val mysteryAt = Lessons.all[LS_MYSTERY].level
        val chains = if (id < chainAt) 0 else if (id <= 200) minOf(4, 1 + (id - chainAt) / 40) else minOf(6, 4 + (id - 200) / 100)
        val maxLock = if (id < chainAt) 0 else if (id <= 200) minOf(6, 2 + (id - chainAt) / 30) else minOf(9, 6 + (id - 200) / 70)
        val mystery = if (id < mysteryAt) 0.0 else if (id <= 200) minOf(0.6, 0.25 + 0.35 * (id - mysteryAt) / 100.0) else minOf(0.8, 0.6 + 0.05 * ((id - 200) / 85))
        return Spec(colors, perColor, if (id <= 5) 3 else 4, pairs, id < linksAt + 20, id in linksAt until linksAt + 6, lift, sizeHi, share, id == hiddenAt,
            chains, maxLock, mystery)
    }

    fun stacksOf(boxes: List<Int>): List<ArrayDeque<Int>> {
        val st = List(SLOTS) { ArrayDeque<Int>() }
        boxes.forEachIndexed { i, c -> st[i % SLOTS].addLast(c) }
        return st
    }

    /** Делит `total` шариков одного цвета на лотки по 3..`hi` (до 9; ни одного лотка меньше трёх). */
    private fun split(total: Int, hi: Int, r: Rng): List<Int> {
        val out = ArrayList<Int>()
        var rem = total
        while (rem > 0) {
            var n = minOf(rem, 3 + r.nextInt(hi - 2))
            if (rem - n in 1..2) n = if (rem - 3 >= 3) rem - 3 else rem
            out.add(n); rem -= n
        }
        return out
    }

    private fun <T> shuffle(a: MutableList<T>, r: Rng) {
        for (i in a.size - 1 downTo 1) { val j = r.nextInt(i + 1); val t = a[i]; a[i] = a[j]; a[j] = t }
    }

    /**
     * Расставляет `spec.pairs` связанных пар в соседних колонках. Ведущим становится случайный лоток пары;
     * стрелка ведущего смотрит на ведомого. Каждый лоток входит не более чем в одну пару.
     */
    private fun placePairs(cols: List<MutableList<TrayDef>>, spec: Spec, r: Rng) {
        val used = HashSet<Int>()
        fun key(ci: Int, ti: Int) = ci * 1000 + ti
        fun link(ci: Int, ti: Int, cj: Int, tj: Int, pid: Int) {
            val a = cols[ci][ti]; val b = cols[cj][tj]
            val leadIsA = r.nextInt(2) == 0
            val dirA = if (cj > ci) Links.RIGHT else Links.LEFT
            val dirB = if (ci > cj) Links.RIGHT else Links.LEFT
            cols[ci][ti] = TrayDef(a.c, a.n, if (leadIsA) dirA else 0, pid)
            cols[cj][tj] = TrayDef(b.c, b.n, if (leadIsA) 0 else dirB, pid)
            used.add(key(ci, ti)); used.add(key(cj, tj))
        }
        val depth = if (spec.sameOnly) 4 else 6
        for (pid in 1..spec.pairs) {
            if (pid == 1 && spec.headFirst) {
                // учебная пара: два лотка одного цвета впереди соседних колонок (недостающий подтягиваем вперёд)
                val order = (0 until cols.size - 1).toMutableList(); shuffle(order, r)
                var done = false
                for (ci in order) {
                    val want = cols[ci][0].c
                    val tj = cols[ci + 1].indexOfFirst { it.c == want }
                    if (tj < 0) continue
                    val t = cols[ci + 1][0]; cols[ci + 1][0] = cols[ci + 1][tj]; cols[ci + 1][tj] = t
                    link(ci, 0, ci + 1, 0, pid); done = true; break
                }
                if (done) continue
            }
            val wantSame = spec.sameOnly || r.next() < 0.4
            fun candidates(sameRequired: Boolean?): ArrayList<IntArray> {
                val out = ArrayList<IntArray>()
                for (ci in 0 until cols.size - 1) for (ti in 0 until min(depth, cols[ci].size)) for (tj in 0 until min(depth, cols[ci + 1].size)) {
                    if (abs(ti - tj) > 2 || key(ci, ti) in used || key(ci + 1, tj) in used) continue
                    if (sameRequired != null && (cols[ci][ti].c == cols[ci + 1][tj].c) != sameRequired) continue
                    out.add(intArrayOf(ci, ti, tj))
                }
                return out
            }
            var cand = candidates(wantSame)
            if (cand.isEmpty() && !spec.sameOnly) cand = candidates(null)
            if (cand.isEmpty() && spec.sameOnly) {
                // подходящего соседа нет: подтягиваем лоток нужного цвета из другой колонки на место рядом
                val order = (0 until cols.size - 1).toMutableList(); shuffle(order, r)
                search@ for (ci in order) for (ti in 0 until min(depth, cols[ci].size)) {
                    if (key(ci, ti) in used) continue
                    val want = cols[ci][ti].c
                    for (tj in maxOf(0, ti - 2)..min(ti + 2, min(depth, cols[ci + 1].size) - 1)) {
                        if (key(ci + 1, tj) in used) continue
                        for (ck in cols.indices) for (tk in cols[ck].indices) {
                            if (ck == ci || key(ck, tk) in used || cols[ck][tk].c != want || (ck == ci + 1 && tk == tj)) continue
                            val t = cols[ci + 1][tj]; cols[ci + 1][tj] = cols[ck][tk]; cols[ck][tk] = t
                            cand = arrayListOf(intArrayOf(ci, ti, tj)); break@search
                        }
                    }
                }
            }
            if (cand.isEmpty()) break
            val p = cand[r.nextInt(cand.size)]
            link(p[0], p[1], p[0] + 1, p[2], pid)
        }
    }

    /**
     * Прячет цвет части лотков. Прячутся только лотки не в начале колонки (первый всегда виден), а на учебном
     * уровне — вторые лотки двух колонок, чтобы «?» сразу бросился в глаза.
     */
    private fun hideSome(cols: List<MutableList<TrayDef>>, spec: Spec, r: Rng) {
        if (spec.hiddenShare <= 0.0) return
        fun hide(ci: Int, ti: Int) { val t = cols[ci][ti]; cols[ci][ti] = TrayDef(t.c, t.n, t.arrow, t.pid, true) }
        if (spec.hiddenLesson) { for (ci in 0 until minOf(2, cols.size)) if (cols[ci].size > 1) hide(ci, 1); return }
        val eligible = ArrayList<IntArray>()
        for (ci in cols.indices) for (ti in 1 until cols[ci].size) eligible.add(intArrayOf(ci, ti))
        var count = 0
        for (e in eligible) if (r.next() < spec.hiddenShare) { hide(e[0], e[1]); count++ }
        // на каждом уровне после урока хотя бы два скрытых лотка, иначе механика бы пропадала
        while (count < minOf(2, eligible.size)) {
            val e = eligible[r.nextInt(eligible.size)]
            if (!cols[e[0]][e[1]].hidden) { hide(e[0], e[1]); count++ }
        }
    }

    /**
     * Цепи: у нескольких лотков (не из связанных пар) висит замок «открывается, когда собрано N коробок».
     * Цепи ложатся в разные колонки и в начало (три первых места), потому что именно там они мешают.
     * Лоток первой цепи на учебном уровне всегда стоит впереди и снимается после первой коробки.
     */
    private fun chainSome(cols: List<MutableList<TrayDef>>, spec: Spec, lesson: Boolean, r: Rng) {
        val order = cols.indices.toMutableList(); shuffle(order, r)
        // на учебном уровне первой цепью занимается колонка, у которой голова не из связанной пары
        if (lesson) { val j = order.indexOfFirst { cols[it].isNotEmpty() && cols[it][0].pid == 0 }; if (j > 0) { val t = order[0]; order[0] = order[j]; order[j] = t } }
        for (k in 0 until spec.chains) {
            val ci = order[k % order.size]
            val col = cols[ci]
            if (col.isEmpty()) continue
            val ti = if (k == 0 && lesson) 0 else r.nextInt(min(3, col.size))
            val t = col[ti]
            if (t.pid != 0 || t.lock != 0) {            // место занято парой или цепью: ищем другое случайное (первые попытки раскладки прежние)
                for (tries in 0 until 40) {
                    val cj = r.nextInt(cols.size); val cl = cols[cj]
                    if (cl.isEmpty()) continue
                    val tj = r.nextInt(min(3, cl.size)); val u = cl[tj]
                    if (u.pid != 0 || u.lock != 0) continue
                    cl[tj] = TrayDef(u.c, u.n, u.arrow, u.pid, u.hidden, 1 + r.nextInt(spec.maxLock))
                    break
                }
                continue
            }
            val lock = if (k == 0 && lesson) 1 else 1 + r.nextInt(spec.maxLock)
            col[ti] = TrayDef(t.c, t.n, t.arrow, t.pid, t.hidden, lock)
        }
    }

    /** Скрытые коробки: цвет части ждущих в очереди коробок показывается «?», пока они не выйдут на место. */
    private fun mysteryBoxes(count: Int, spec: Spec, lesson: Boolean, r: Rng): Set<Int> {
        if (spec.mysteryShare <= 0.0 || count <= SLOTS) return emptySet()
        val out = HashSet<Int>()
        for (i in SLOTS until count) if (r.next() < spec.mysteryShare) out.add(i)
        // на каждом уровне хотя бы две скрытые коробки (а на учебном — обе в первых двух стопках, сразу за активными)
        if (lesson) { out.add(SLOTS); out.add(SLOTS + 1) }
        while (out.size < 2) out.add(SLOTS + r.nextInt(count - SLOTS))
        return out
    }

    /**
     * Раскладка уровня `id`. `attempt` — номер варианта (генерируются разные, подходящий выбран проверкой),
     * `belt` — вместимость ленты.
     */
    fun layout(id: Int, attempt: Int, belt: Int = 30): Level {
        val d = diff(id)                            // всё в раскладке (параметры, зерно, уроки) считается по индексу сложности
        val r = Rng(d * 15485863 + attempt * 32452843 + 2027)
        val s = specD(d)
        val trays = ArrayList<TrayDef>()
        val boxes = ArrayList<Int>()
        for (c in 0 until s.colors) {
            repeat(s.perColor) { boxes.add(c) }
            for (n in split(s.perColor * BOX, s.sizeHi, r)) trays.add(TrayDef(c, n))
        }
        shuffle(trays, r); shuffle(boxes, r)
        // первые четыре коробки — по возможности разных цветов
        for (i in 1 until min(SLOTS, s.colors)) {
            if (boxes.subList(0, i).contains(boxes[i])) {
                val j = (i + 1 until boxes.size).firstOrNull { !boxes.subList(0, i).contains(boxes[it]) } ?: continue
                val t = boxes[i]; boxes[i] = boxes[j]; boxes[j] = t
            }
        }
        val cols = List(s.cols) { ArrayList<TrayDef>() }
        trays.forEachIndexed { i, t -> cols[i % s.cols].add(t) }
        placePairs(cols, s, r)
        hideSome(cols, s, r)

        // Новые усложнения берут числа из отдельного генератора: поток `r` выше не трогаем, поэтому
        // уровни до их появления остаются точно такими же, как были.
        val fx = Rng(d * 7368787 + attempt * 2038074 + 1013)
        if (s.chains > 0) chainSome(cols, s, d == Lessons.all[LS_CHAIN].level, fx)
        val mystery = mysteryBoxes(boxes.size, s, d == Lessons.all[LS_MYSTERY].level, fx)

        // свой набор цветов палитры на каждый уровень: цвета перемешаны, структура задачи не меняется
        val palette = (0 until COLOR_COUNT).toMutableList(); shuffle(palette, r)
        fun tint(t: TrayDef) = TrayDef(palette[t.c], t.n, t.arrow, t.pid, t.hidden, t.lock)
        val elevator = if (s.lift) r.nextInt(SLOTS) else -1
        return Level(id, cols.map { col -> col.map(::tint) }, boxes.map { palette[it] }, belt, elevator, mystery)
    }

    /** Номер варианта раскладки, выбранный проверкой (по умолчанию 0). */
    private val ATTEMPT = mapOf<Int, Int>(
        // ATTEMPT-BEGIN
        27 to 1,
        88 to 1,
        181 to 1,
        201 to 1,
        209 to 1,
        216 to 2,
        217 to 1,
        219 to 2,
        230 to 1,
        234 to 1,
        237 to 1,
        239 to 1,
        243 to 1,
        244 to 1,
        245 to 1,
        255 to 1,
        256 to 1,
        261 to 1,
        262 to 1,
        264 to 1,
        273 to 3,
        276 to 1,
        279 to 2,
        281 to 1,
        283 to 2,
        288 to 1,
        291 to 2,
        293 to 1,
        296 to 1,
        301 to 1,
        304 to 1,
        308 to 6,
        309 to 1,
        310 to 2,
        311 to 1,
        312 to 1,
        314 to 1,
        317 to 1,
        318 to 1,
        319 to 1,
        322 to 3,
        326 to 3,
        327 to 1,
        329 to 2,
        333 to 1,
        334 to 1,
        337 to 1,
        338 to 1,
        340 to 1,
        341 to 1,
        343 to 2,
        344 to 1,
        346 to 1,
        347 to 1,
        348 to 4,
        356 to 4,
        357 to 3,
        358 to 1,
        359 to 3,
        360 to 1,
        361 to 4,
        364 to 1,
        367 to 6,
        370 to 3,
        375 to 3,
        381 to 1,
        382 to 2,
        383 to 1,
        384 to 3,
        386 to 2,
        387 to 2,
        392 to 1,
        393 to 1,
        394 to 2,
        395 to 2,
        396 to 1,
        398 to 2,
        400 to 7,
        404 to 4,
        405 to 1,
        407 to 3,
        409 to 2,
        410 to 1,
        411 to 3,
        412 to 2,
        414 to 4,
        415 to 1,
        417 to 1,
        418 to 1,
        419 to 6,
        420 to 1,
        422 to 1,
        423 to 2,
        424 to 2,
        425 to 3,
        426 to 10,
        427 to 2,
        428 to 1,
        431 to 1,
        434 to 3,
        437 to 1,
        439 to 10,
        440 to 4,
        441 to 6,
        442 to 7,
        443 to 1,
        444 to 1,
        446 to 2,
        447 to 6,
        448 to 2,
        449 to 6,
        451 to 2,
        452 to 3,
        453 to 2,
        454 to 3,
        455 to 2,
        458 to 2,
        459 to 11,
        460 to 5,
        464 to 2,
        466 to 4,
        467 to 3,
        468 to 2,
        469 to 11,
        470 to 4,
        471 to 1,
        473 to 3,
        474 to 8,
        475 to 9,
        477 to 4,
        478 to 1,
        479 to 7,
        480 to 2,
        481 to 4,
        484 to 2,
        485 to 1,
        486 to 1,
        487 to 5,
        488 to 15,
        489 to 5,
        490 to 1,
        493 to 3,
        494 to 2,
        495 to 1,
        496 to 2,
        497 to 9,
        498 to 1,
        500 to 9,
        501 to 6,
        503 to 1,
        504 to 4,
        505 to 4,
        506 to 5,
        507 to 1,
        509 to 15,
        511 to 8,
        512 to 1,
        513 to 3,
        514 to 3,
        515 to 11,
        516 to 2,
        517 to 6,
        518 to 8,
        519 to 3,
        520 to 6,
        521 to 2,
        522 to 2,
        523 to 9,
        524 to 4,
        529 to 6,
        530 to 4,
        531 to 6,
        532 to 5,
        533 to 1,
        534 to 10,
        535 to 1,
        536 to 2,
        537 to 1,
        542 to 8,
        543 to 1,
        544 to 4,
        545 to 3,
        546 to 5,
        548 to 2,
        549 to 1,
        550 to 2,
        551 to 1,
        552 to 3,
        553 to 1,
        554 to 1,
        555 to 14,
        556 to 3,
        558 to 2,
        559 to 2,
        561 to 3,
        562 to 6,
        563 to 2,
        564 to 2,
        566 to 7,
        567 to 1,
        568 to 9,
        569 to 1,
        570 to 4,
        571 to 3,
        572 to 7,
        574 to 4,
        575 to 4,
        578 to 2,
        579 to 2,
        580 to 1,
        // ATTEMPT-END
    )

    /**
     * Вместимость ленты каждого уровня (индекс = номер − 1). Подобрана статистикой: игрок, который после каждого
     * хода слушается подсказки, выигрывает не реже 28 раз из 30 на разных раскладках физики воронки.
     * Игра непредсказуема по замыслу (шарики перемешиваются в воронке), поэтому доказать проходимость нельзя —
     * её проверяют на многих раскладках. Пересчёт: tools/README.md.
     */
    private val BELTS = intArrayOf(
        // BELTS-BEGIN
        22, 18, 18, 22, 18, 18, 18, 22, 18, 18,
        17, 19, 17, 17, 17, 19, 16, 16, 16, 18,
        16, 16, 16, 16, 16, 18, 16, 16, 16, 16,
        15, 15, 15, 14, 14, 14, 14, 14, 14, 14,
        14, 14, 14, 14, 14, 14, 14, 14, 14, 14,
        14, 14, 14, 14, 14, 14, 14, 14, 14, 14,
        14, 14, 14, 14, 14, 14, 14, 14, 14, 14,
        13, 13, 13, 13, 13, 15, 13, 13, 13, 13,
        13, 13, 13, 13, 13, 13, 13, 13, 13, 15,
        15, 15, 15, 15, 15, 15, 15, 15, 15, 15,
        15, 15, 15, 15, 15, 15, 15, 15, 15, 15,
        15, 15, 15, 15, 15, 15, 15, 15, 15, 15,
        15, 15, 15, 15, 18, 18, 15, 15, 15, 15,
        15, 15, 15, 15, 15, 16, 15, 15, 15, 15,
        15, 15, 15, 15, 15, 19, 15, 15, 15, 15,
        15, 18, 15, 15, 15, 15, 16, 22, 15, 16,
        19, 19, 15, 15, 15, 22, 20, 16, 15, 15,
        18, 28, 19, 15, 20, 16, 22, 17, 20, 24,
        19, 17, 24, 16, 18, 19, 15, 15, 18, 18,
        14, 15, 20, 17, 17, 16, 16, 20, 28, 18,
        19, 21, 19, 29, 15, 15, 20, 19, 19, 22,
        19, 17, 16, 21, 18, 22, 17, 22, 22, 19,
        30, 23, 25, 25, 15, 22, 30, 21, 15, 20,
        18, 24, 21, 20, 23, 25, 17, 21, 27, 15,
        16, 27, 24, 27, 21, 17, 18, 19, 18, 30,
        19, 18, 21, 21, 17, 20, 23, 28, 25, 17,
        22, 23, 21, 18, 27, 18, 22, 17, 25, 28,
        19, 28, 17, 24, 20, 20, 19, 16, 19, 18,
        27, 17, 28, 18, 19, 21, 19, 24, 30, 28,
        17, 22, 22, 23, 19, 19, 21, 22, 18, 22,
        22, 30, 27, 18, 19, 30, 23, 23, 15, 28,
        18, 20, 18, 23, 18, 30, 20, 23, 16, 19,
        22, 28, 26, 24, 27, 23, 20, 22, 28, 30,
        27, 25, 18, 29, 26, 18, 19, 30, 22, 25,
        19, 23, 22, 27, 22, 21, 24, 25, 30, 21,
        23, 30, 30, 30, 25, 25, 28, 27, 27, 25,
        24, 23, 24, 30, 27, 24, 20, 19, 30, 16,
        20, 19, 20, 20, 24, 29, 22, 20, 19, 29,
        22, 20, 29, 16, 29, 24, 29, 21, 23, 25,
        19, 28, 18, 16, 19, 30, 21, 22, 20, 20,
        30, 30, 26, 17, 30, 18, 19, 24, 20, 27,
        23, 30, 29, 19, 26, 23, 17, 30, 24, 16,
        22, 30, 19, 21, 20, 22, 21, 23, 28, 19,
        25, 19, 16, 25, 20, 21, 25, 24, 27, 23,
        17, 15, 21, 20, 25, 19, 18, 18, 19, 30,
        24, 25, 21, 27, 30, 18, 18, 25, 30, 25,
        18, 19, 27, 27, 21, 30, 30, 27, 22, 30,
        19, 29, 25, 27, 27, 30, 29, 29, 24, 24,
        29, 30, 22, 21, 23, 28, 30, 29, 23, 27,
        30, 30, 25, 19, 30, 30, 20, 25, 27, 21,
        22, 26, 22, 20, 27, 24, 25, 29, 21, 27,
        26, 25, 28, 25, 27, 24, 24, 30, 21, 19,
        26, 13, 25, 22, 30, 30, 22, 24, 23, 25,
        17, 30, 19, 26, 16, 26, 20, 17, 30, 27,
        25, 23, 27, 25, 21, 19, 25, 26, 21, 23,
        26, 30, 20, 22, 25, 30, 25, 20, 16, 30,
        23, 30, 26, 19, 26, 24, 24, 19, 30, 28,
        26, 27, 26, 30, 30, 20, 30, 22, 24, 30,
        // BELTS-END
    )

    fun make(id: Int): Level {
        val i = id.coerceIn(1, LEVEL_COUNT)
        val d = diff(i)                                      // таблицы ATTEMPT и BELTS ведутся по индексу сложности
        return layout(i, ATTEMPT[d] ?: 0, min(30, BELTS[d - 1] + if (Lessons.atLevel(i) != null) Lessons.BELT_BONUS else 0))
    }

    fun attemptOf(id: Int) = ATTEMPT[diff(id)] ?: 0
    /** Вместимость ленты по таблице (без бонуса учебного уровня). */
    fun beltOf(id: Int) = BELTS[diff(id) - 1]
}

/** Кэш сгенерированных уровней: следующий уровень готовится в фоне, пока играешь текущий. */
object LevelCache {
    private val cache = java.util.concurrent.ConcurrentHashMap<Int, Level>()
    private val pool = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "level-gen").also { it.isDaemon = true; it.priority = Thread.MIN_PRIORITY } }

    fun get(id: Int): Level = cache.getOrPut(id.coerceIn(1, LEVEL_COUNT)) { Levels.make(id.coerceIn(1, LEVEL_COUNT)) }

    /** Уже готовый уровень или null — чтобы не считать на UI-потоке. */
    fun peek(id: Int): Level? = cache[id.coerceIn(1, LEVEL_COUNT)]

    /** Генерирует уровень в фоне и вызывает done в том же фоновом потоке. */
    fun load(id: Int, done: () -> Unit) { pool.execute { try { get(id) } finally { done() } } }

    fun prefetch(id: Int) {
        val i = id.coerceIn(1, LEVEL_COUNT)
        if (!cache.containsKey(i)) pool.execute { try { get(i) } catch (e: Exception) { /* не критично: уровень создастся при входе */ } }
    }
}
