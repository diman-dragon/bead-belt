package dev.beadbelt.game

/**
 * Тексты уроков: карточка с объяснением перед учебным уровнем и строка приза после него.
 * Всплывающих подсказок в игре нет, поэтому задание («что нажать») входит в саму карточку.
 * Размер шрифта и высота карточки подгоняются под текст (`Screens.prepareInfo`).
 */
object LessonText {
    fun title(ls: Lesson) = when (ls.id) {
        LS_BASICS -> tr("Как играть", "How to play")
        LS_BULB -> tr("Авторасклад", "Auto-play")
        LS_UNDO -> tr("Отмена хода", "Undo")
        LS_CLEAR -> tr("Очистка ленты", "Clear the belt")
        LS_SHUFFLE -> tr("Перемешивание", "Shuffle")
        LS_HIDDEN -> tr("Скрытый цвет", "Hidden color")
        LS_LINKS -> tr("Связанные лотки", "Linked trays")
        LS_CHAIN -> tr("Лоток в цепи", "Chained trays")
        LS_MYSTERY -> tr("Скрытые коробки", "Mystery boxes")
        else -> tr("Коробка с замком", "Padlocked box")
    }

    fun body(ls: Lesson) = when (ls.id) {
        LS_BASICS -> tr(
            "Нажми на лоток сверху: шарики высыплются в воронку и поедут по ленте. Проезжая мимо коробки своего цвета, шарик запрыгнет внутрь. В каждую коробку помещается три шарика. Заполни все коробки!",
            "Tap a tray at the top: its beads pour into the funnel and ride the belt. As a bead passes a box of its own color, it jumps in. Every box holds three beads. Fill them all!")
        LS_BULB -> tr(
            "Не хочется думать? Волшебная палочка сама высыплет половину оставшихся лотков в лучшем порядке. Помощник дорогой, но на уроке он бесплатный: нажми на палочку внизу. Любое твоё нажатие остановит его. Пройти уровень с ним на три звезды не получится.",
            "Don't feel like thinking? The magic wand pours half of the remaining trays for you, in the best order. It is an expensive helper, but free in this lesson: tap the wand below. Any tap of yours stops it. You can't earn three stars with it.")
        LS_UNDO -> tr(
            "Что-то пошло не так? Стрелка вернёт всё как было до последнего хода. Сначала нажми на любой лоток, потом на стрелку внизу. Сейчас это бесплатно, а за урок получишь три отмены.",
            "Something went wrong? The arrow brings everything back to how it was before your last move. Tap any tray first, then the arrow below. It is free now, and the lesson gives you three undos.")
        LS_CLEAR -> tr(
            "Лента вмещает не больше шариков, чем в ней гнёзд. Если она забита и ни одна коробка не подходит, уровень проигран. Метла снимает все шарики с ленты и возвращает их в лотки. Высыпь несколько лотков и нажми на метлу внизу.",
            "The belt holds only as many beads as it has pockets. If it is full and no box fits, the level is lost. The broom sweeps every bead off the belt and puts it back into trays. Pour a few trays, then tap the broom below.")
        LS_SHUFFLE -> tr(
            "Лотки легли неудачно? Перемешивание раздаст оставшиеся лотки по колонкам заново и выберет расклад, который можно пройти. Связи между лотками при этом пропадают. Нажми на значок внизу.",
            "Trays lined up badly? Shuffle deals the remaining trays into the columns again and picks a layout that can be won. Links between trays are lost. Tap the icon below.")
        LS_HIDDEN -> tr(
            "Серый лоток с «?» прячет свой цвет. Он откроется, только когда лоток выйдет вперёд в своей колонке. Планируй заранее: следующий лоток может оказаться любого цвета.",
            "A grey tray with “?” hides its color. You will see it only when the tray reaches the front of its column. Plan ahead: the next tray can be any color.")
        LS_LINKS -> tr(
            "Лотки в золотой рамке связаны. Нажми на ведущий лоток (от него отходит стрелка), и ведомый высыплется вместе с ним. Если нажать на ведомый, высыплется только он: в обратную сторону связь не работает.",
            "Trays in a golden frame are linked. Tap the leading tray (the arrow starts there) and the follower pours out with it. Tap the follower and only it pours: the link never works backwards.")
        LS_CHAIN -> tr(
            "Лоток в цепи не открывается. Число на значке показывает, сколько коробок нужно собрать, чтобы цепь спала. Пока она держит, нажимай на другие лотки: закованный лишь задрожит.",
            "A chained tray will not open. The number on the badge is how many boxes you must fill to break the chain. Until then, tap other trays: the chained one will only rattle.")
        LS_MYSTERY -> tr(
            "Серая коробка с «?» ждёт своей очереди, и её цвет неизвестен, пока она не выйдет вперёд. Не рассчитывай на следующую коробку в стопке: она может оказаться любого цвета.",
            "A grey box with “?” waits in line, and its color stays unknown until it moves to the front. Don't count on the next box in a stack: it can be any color.")
        else -> tr(
            "Коробка с замком пока не принимает шарики. Собери любую другую коробку, и замок откроется. Выбирай, с какой начать.",
            "A padlocked box does not accept beads yet. Fill any other box and the lock opens. Choose which one to start with.")
    }

    fun ok(ls: Lesson) = if (ls.id == LS_BASICS) tr("Поехали", "Let's go") else tr("Попробовать", "Try it")
    fun tag() = tr("Новое", "New")

    /** Строка приза для итоговой карточки. */
    fun prize(ls: Lesson): String {
        val p = ls.prize
        val parts = ArrayList<String>(5)
        if (p.coins > 0) parts.add("+" + coinsText(p.coins))
        if (p.aids[AID_HINT] > 0) parts.add(tr("авторасклад ×${p.aids[AID_HINT]}", "auto-play ×${p.aids[AID_HINT]}"))
        if (p.aids[AID_UNDO] > 0) parts.add(tr("отмена ×${p.aids[AID_UNDO]}", "undo ×${p.aids[AID_UNDO]}"))
        if (p.aids[AID_SHUFFLE] > 0) parts.add(tr("перемешивание ×${p.aids[AID_SHUFFLE]}", "shuffle ×${p.aids[AID_SHUFFLE]}"))
        if (p.aids[AID_CLEAR] > 0) parts.add(tr("очистка ×${p.aids[AID_CLEAR]}", "clear ×${p.aids[AID_CLEAR]}"))
        return tr("Приз: ", "Prize: ") + parts.joinToString(", ")
    }
}
