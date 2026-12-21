package ru.bible.synodal.data

import java.util.Locale

enum class Testament(val code: String, val titleRu: String) {
    OT("OT", "Ветхий Завет"),
    NT("NT", "Новый Завет")
}

data class BookInfo(
    val id: Int,
    val name: String,
    val shortName: String,
    val osis: String,
    val testament: Testament,
    val isCanonical: Boolean,
    val isSingleChapter: Boolean = false,
    val aliases: List<String> = emptyList()
)

data class ParsedReference(
    val bookId: Int,
    val chapter: Int,
    val verse: Int? = null
)

object BibleBooks {
    private val RU_LOCALE = Locale("ru")

    fun makeVerseKey(bookId: Int, chapter: Int, verse: Int): Int =
        bookId * 1_000_000 + chapter * 1_000 + verse

    fun keyBookId(key: Int): Int = key / 1_000_000
    fun keyChapter(key: Int): Int = (key % 1_000_000) / 1_000
    fun keyVerse(key: Int): Int = key % 1_000

    val all: List<BookInfo> = listOf(
        // === ВЕТХИЙ ЗАВЕТ: 1..50 (39 канонических + 11 неканонических) ===
        BookInfo(1, "Бытие", "Быт", "Gen", Testament.OT, true,
            aliases = listOf("быт", "бытие", "первая книга моисеева", "первая книга моисея", "gen", "genesis")),
        BookInfo(2, "Исход", "Исх", "Exod", Testament.OT, true,
            aliases = listOf("исх", "исход", "вторая книга моисеева", "вторая книга моисея", "exod", "ex", "exodus")),
        BookInfo(3, "Левит", "Лев", "Lev", Testament.OT, true,
            aliases = listOf("лев", "левит", "третья книга моисеева", "третья книга моисея", "lev", "leviticus")),
        BookInfo(4, "Числа", "Чис", "Num", Testament.OT, true,
            aliases = listOf("чис", "числ", "числа", "четвертая книга моисеева", "четвертая книга моисея", "num", "numbers")),
        BookInfo(5, "Второзаконие", "Втор", "Deut", Testament.OT, true,
            aliases = listOf("втор", "вт", "второзаконие", "пятая книга моисеева", "пятая книга моисея", "deut", "deu", "dt")),
        BookInfo(6, "Иисус Навин", "Нав", "Josh", Testament.OT, true,
            aliases = listOf("нав", "иис нав", "иисус навин", "книга иисуса навина", "иисуса навина", "josh", "jos")),
        BookInfo(7, "Судьи", "Суд", "Judg", Testament.OT, true,
            aliases = listOf("суд", "судей", "судьи", "книга судей", "книга судей израилевых", "judg", "jdg")),
        BookInfo(8, "Руфь", "Руф", "Ruth", Testament.OT, true,
            aliases = listOf("руф", "руфь", "книга руфь", "книга руфи", "ruth", "ru")),
        BookInfo(9, "1 Царств", "1 Цар", "1Sam", Testament.OT, true,
            aliases = listOf("1 цар", "1 царств", "1 книга царств", "1 царей", "1 самуила", "1sam", "1sa")),
        BookInfo(10, "2 Царств", "2 Цар", "2Sam", Testament.OT, true,
            aliases = listOf("2 цар", "2 царств", "2 книга царств", "2 царей", "2 самуила", "2sam", "2sa")),
        BookInfo(11, "3 Царств", "3 Цар", "1Kgs", Testament.OT, true,
            aliases = listOf("3 цар", "3 царств", "3 книга царств", "1kgs", "1ki")),
        BookInfo(12, "4 Царств", "4 Цар", "2Kgs", Testament.OT, true,
            aliases = listOf("4 цар", "4 царств", "4 книга царств", "2kgs", "2ki")),
        BookInfo(13, "1 Паралипоменон", "1 Пар", "1Chr", Testament.OT, true,
            aliases = listOf("1 пар", "1 паралипоменон", "1 книга паралипоменон", "1 хроник", "1chr", "1ch")),
        BookInfo(14, "2 Паралипоменон", "2 Пар", "2Chr", Testament.OT, true,
            aliases = listOf("2 пар", "2 паралипоменон", "2 книга паралипоменон", "2 хроник", "2chr", "2ch")),
        BookInfo(15, "1 Ездры", "1 Езд", "Ezra", Testament.OT, true,
            aliases = listOf("1 езд", "1 ездр", "1 ездры", "1 книга ездры", "ездра", "ezra", "ezr")),
        BookInfo(16, "Неемия", "Неем", "Neh", Testament.OT, true,
            aliases = listOf("неем", "неемия", "неемии", "неемий", "неемьи", "книга неемии", "neh", "ne")),
        BookInfo(17, "2 Ездры", "2 Езд", "1Esd", Testament.OT, false,
            aliases = listOf("2 езд", "2 ездр", "2 ездры", "2 книга ездры", "1esd")),
        BookInfo(18, "Товит", "Тов", "Tob", Testament.OT, false,
            aliases = listOf("тов", "товит", "товита", "книга товита", "tob", "tobit")),
        BookInfo(19, "Иудифь", "Иудф", "Jdt", Testament.OT, false,
            aliases = listOf("иудф", "иудиф", "иудифь", "иудифи", "книга иудифи", "книга иудифь", "jdt", "judith")),
        BookInfo(20, "Есфирь", "Есф", "Esth", Testament.OT, true,
            aliases = listOf("есф", "есфир", "есфирь", "есфири", "книга есфири", "книга есфирь", "esth", "est")),
        BookInfo(21, "Иов", "Иов", "Job", Testament.OT, true,
            aliases = listOf("иов", "иова", "книга иова", "job", "jb")),
        BookInfo(22, "Псалтирь", "Пс", "Ps", Testament.OT, true,
            aliases = listOf("пс", "псалт", "псалтирь", "псалтырь", "псалмы", "псалмов", "книга псалмов", "ps", "psa", "psalm", "psalms")),
        BookInfo(23, "Притчи", "Притч", "Prov", Testament.OT, true,
            aliases = listOf("притч", "прит", "притчи", "притчи соломона", "книга притчей", "книга притчей соломоновых", "притчей соломоновых", "prov", "pr")),
        BookInfo(24, "Екклесиаст", "Еккл", "Eccl", Testament.OT, true,
            aliases = listOf("еккл", "эккл", "ек", "екклесиаст", "екклезиаст", "книга екклесиаста", "проповедник", "eccl", "ecc")),
        BookInfo(25, "Песнь Песней", "Песн", "Song", Testament.OT, true,
            aliases = listOf("песн", "песнь", "песня", "песнь песней", "песня песней", "песнь песней соломона", "книга песни песней соломона", "песни песней", "song", "sos", "sng")),
        BookInfo(26, "Премудрость Соломона", "Прем", "Wis", Testament.OT, false,
            aliases = listOf("прем", "прем сол", "премудр", "премудрость соломона", "книга премудрости соломона", "премудрости соломона", "wis", "wisdom")),
        BookInfo(27, "Премудрость Иисуса, сына Сирахова", "Сир", "Sir", Testament.OT, false,
            aliases = listOf("сир", "сирах", "сираха", "прем иис", "премудрость иисуса сына сирахова", "книга премудрости иисуса сына сирахова", "иисуса сына сирахова", "sir", "sirach")),
        BookInfo(28, "Исаия", "Ис", "Isa", Testament.OT, true,
            aliases = listOf(
                "ис", "исаия", "исаии", "исаи", "исаиа", "исайя", "исайи", "исай", "исайа", "исая",
                "пророк исаия", "пророк исайя", "пророка исаии", "пророка исайи",
                "книга исаии", "книга исайи", "книга пророка исаии", "книга пророка исайи",
                "пророчество исаии", "пророчество исайи", "isa", "isaiah"
            )),
        BookInfo(29, "Иеремия", "Иер", "Jer", Testament.OT, true,
            aliases = listOf(
                "иер", "иерем", "иеремия", "иеремии", "иеремий", "иеремья", "иеремьи", "иереми",
                "книга пророка иеремии", "книга пророка иеремьи", "пророка иеремии", "книга иеремии",
                "jer", "jeremiah"
            )),
        BookInfo(30, "Плач Иеремии", "Плач", "Lam", Testament.OT, true,
            aliases = listOf("плач", "плач иер", "плач иеремии", "плач иеремьи", "книга плач иеремии", "lam", "lamentations")),
        BookInfo(31, "Послание Иеремии", "Посл Иер", "EpJer", Testament.OT, false,
            aliases = listOf("посл иер", "послание иеремии", "послание иеремьи", "epjer")),
        BookInfo(32, "Варух", "Вар", "Bar", Testament.OT, false,
            aliases = listOf("вар", "варух", "варуха", "книга варуха", "книга пророка варуха", "bar", "baruch")),
        BookInfo(33, "Иезекииль", "Иез", "Ezek", Testament.OT, true,
            aliases = listOf(
                "иез", "иезек", "иезекииль", "иезекииля", "иезекиил", "иезекиль", "иезекиля",
                "книга пророка иезекииля", "пророка иезекииля", "ezek", "eze"
            )),
        BookInfo(34, "Даниил", "Дан", "Dan", Testament.OT, true,
            aliases = listOf("дан", "даниил", "даниила", "книга пророка даниила", "пророка даниила", "dan", "daniel")),
        BookInfo(35, "Осия", "Ос", "Hos", Testament.OT, true,
            aliases = listOf("ос", "осия", "осии", "осий", "осьи", "книга пророка осии", "пророка осии", "hos", "hosea")),
        BookInfo(36, "Иоиль", "Иоил", "Joel", Testament.OT, true,
            aliases = listOf("иоил", "иоиль", "иоиля", "книга пророка иоиля", "пророка иоиля", "joel")),
        BookInfo(37, "Амос", "Ам", "Amos", Testament.OT, true,
            aliases = listOf("ам", "амос", "амоса", "книга пророка амоса", "пророка амоса", "amos")),
        BookInfo(38, "Авдий", "Авд", "Obad", Testament.OT, true, isSingleChapter = true,
            aliases = listOf("авд", "авди", "авдий", "авдия", "книга пророка авдия", "пророка авдия", "obad", "ob")),
        BookInfo(39, "Иона", "Ион", "Jonah", Testament.OT, true,
            aliases = listOf("ион", "иона", "ионы", "книга пророка ионы", "пророка ионы", "jonah", "jon")),
        BookInfo(40, "Михей", "Мих", "Mic", Testament.OT, true,
            aliases = listOf("мих", "михе", "михей", "михея", "книга пророка михея", "пророка михея", "mic", "micah")),
        BookInfo(41, "Наум", "Наум", "Nah", Testament.OT, true,
            aliases = listOf("наум", "наума", "книга пророка наума", "пророка наума", "nah", "nahum")),
        BookInfo(42, "Аввакум", "Авв", "Hab", Testament.OT, true,
            aliases = listOf("авв", "ав", "аввак", "аввакум", "аввакума", "книга пророка аввакума", "пророка аввакума", "hab", "habakkuk")),
        BookInfo(43, "Софония", "Соф", "Zeph", Testament.OT, true,
            aliases = listOf("соф", "софония", "софонии", "софоний", "софоньи", "книга пророка софонии", "пророка софонии", "zeph", "zep")),
        BookInfo(44, "Аггей", "Агг", "Hag", Testament.OT, true,
            aliases = listOf("агг", "аг", "аггей", "аггея", "книга пророка аггея", "пророка аггея", "hag", "haggai")),
        BookInfo(45, "Захария", "Зах", "Zech", Testament.OT, true,
            aliases = listOf("зах", "захар", "захария", "захарии", "захарий", "захарьи", "книга пророка захарии", "пророка захарии", "zech", "zec")),
        BookInfo(46, "Малахия", "Мал", "Mal", Testament.OT, true,
            aliases = listOf("мал", "малах", "малахия", "малахии", "малахий", "малахьи", "книга пророка малахии", "пророка малахии", "mal", "malachi")),
        BookInfo(47, "1 Маккавейская", "1 Мак", "1Macc", Testament.OT, false,
            aliases = listOf("1 мак", "1 макк", "1 маккавейская", "1 книга маккавейская", "1macc", "1mac")),
        BookInfo(48, "2 Маккавейская", "2 Мак", "2Macc", Testament.OT, false,
            aliases = listOf("2 мак", "2 макк", "2 маккавейская", "2 книга маккавейская", "2macc", "2mac")),
        BookInfo(49, "3 Маккавейская", "3 Мак", "3Macc", Testament.OT, false,
            aliases = listOf("3 мак", "3 макк", "3 маккавейская", "3 книга маккавейская", "3macc", "3mac")),
        BookInfo(50, "3 Ездры", "3 Езд", "2Esd", Testament.OT, false,
            aliases = listOf("3 езд", "3 ездр", "3 ездры", "3 книга ездры", "2esd")),

        // === НОВЫЙ ЗАВЕТ: 51..77 (синодальный порядок) ===
        BookInfo(51, "От Матфея", "Мф", "Matt", Testament.NT, true,
            aliases = listOf("мф", "матф", "мат", "матфей", "матфея", "от матфея", "евангелие от матфея", "святое благовествование от матфея", "от матфея святое благовествование", "matt", "mt")),
        BookInfo(52, "От Марка", "Мк", "Mark", Testament.NT, true,
            aliases = listOf("мк", "мар", "марк", "марка", "от марка", "евангелие от марка", "святое благовествование от марка", "от марка святое благовествование", "mark", "mk")),
        BookInfo(53, "От Луки", "Лк", "Luke", Testament.NT, true,
            aliases = listOf("лк", "лук", "лука", "луки", "от луки", "евангелие от луки", "святое благовествование от луки", "от луки святое благовествование", "luke", "lk")),
        BookInfo(54, "От Иоанна", "Ин", "John", Testament.NT, true,
            aliases = listOf("ин", "иоанн", "от иоанна", "евангелие от иоанна", "святое благовествование от иоанна", "от иоанна святое благовествование", "john", "jn")),
        BookInfo(55, "Деяния", "Деян", "Acts", Testament.NT, true,
            aliases = listOf("деян", "деяния", "деяния апостолов", "деяния святых апостолов", "acts", "ac")),
        BookInfo(56, "Иакова", "Иак", "Jas", Testament.NT, true,
            aliases = listOf("иак", "иаков", "иакова", "послание иакова", "jas", "james")),
        BookInfo(57, "1 Петра", "1 Пет", "1Pet", Testament.NT, true,
            aliases = listOf("1 пет", "1 петр", "1 петра", "1 послание петра", "1pet", "1pe")),
        BookInfo(58, "2 Петра", "2 Пет", "2Pet", Testament.NT, true,
            aliases = listOf("2 пет", "2 петр", "2 петра", "2 послание петра", "2pet", "2pe")),
        BookInfo(59, "1 Иоанна", "1 Ин", "1John", Testament.NT, true,
            aliases = listOf("1 ин", "1 иоан", "1 иоанна", "1 послание иоанна", "1john", "1jn")),
        BookInfo(60, "2 Иоанна", "2 Ин", "2John", Testament.NT, true, isSingleChapter = true,
            aliases = listOf("2 ин", "2 иоан", "2 иоанна", "2 послание иоанна", "2john", "2jn")),
        BookInfo(61, "3 Иоанна", "3 Ин", "3John", Testament.NT, true, isSingleChapter = true,
            aliases = listOf("3 ин", "3 иоан", "3 иоанна", "3 послание иоанна", "3john", "3jn")),
        BookInfo(62, "Иуды", "Иуд", "Jude", Testament.NT, true, isSingleChapter = true,
            aliases = listOf("иуд", "иуда", "иуды", "послание иуды", "jude", "jud")),
        BookInfo(63, "Римлянам", "Рим", "Rom", Testament.NT, true,
            aliases = listOf("рим", "римл", "римлянам", "к римлянам", "послание к римлянам", "rom", "romans")),
        BookInfo(64, "1 Коринфянам", "1 Кор", "1Cor", Testament.NT, true,
            aliases = listOf("1 кор", "1 коринфянам", "1 к коринфянам", "1 послание к коринфянам", "1 послание коринфянам", "1cor", "1co")),
        BookInfo(65, "2 Коринфянам", "2 Кор", "2Cor", Testament.NT, true,
            aliases = listOf("2 кор", "2 коринфянам", "2 к коринфянам", "2 послание к коринфянам", "2 послание коринфянам", "2cor", "2co")),
        BookInfo(66, "Галатам", "Гал", "Gal", Testament.NT, true,
            aliases = listOf("гал", "галатам", "к галатам", "послание к галатам", "gal", "galatians")),
        BookInfo(67, "Ефесянам", "Еф", "Eph", Testament.NT, true,
            aliases = listOf("еф", "ефес", "ефесянам", "к ефесянам", "послание к ефесянам", "eph", "ephesians")),
        BookInfo(68, "Филиппийцам", "Флп", "Phil", Testament.NT, true,
            aliases = listOf("флп", "фил", "филип", "филиппийцам", "к филиппийцам", "послание к филиппийцам", "phil", "php")),
        BookInfo(69, "Колоссянам", "Кол", "Col", Testament.NT, true,
            aliases = listOf("кол", "колос", "колоссянам", "к колоссянам", "послание к колоссянам", "col", "colossians")),
        BookInfo(70, "1 Фессалоникийцам", "1 Фес", "1Thess", Testament.NT, true,
            aliases = listOf("1 фес", "1 фесс", "1 сол", "1 фессалоникийцам", "1 солунянам", "1 послание к фессалоникийцам", "1 послание к солунянам", "1thess", "1th")),
        BookInfo(71, "2 Фессалоникийцам", "2 Фес", "2Thess", Testament.NT, true,
            aliases = listOf("2 фес", "2 фесс", "2 сол", "2 фессалоникийцам", "2 солунянам", "2 послание к фессалоникийцам", "2 послание к солунянам", "2thess", "2th")),
        BookInfo(72, "1 Тимофею", "1 Тим", "1Tim", Testament.NT, true,
            aliases = listOf("1 тим", "1 тимофею", "1 к тимофею", "1 послание к тимофею", "1 послание тимофею", "1tim", "1ti")),
        BookInfo(73, "2 Тимофею", "2 Тим", "2Tim", Testament.NT, true,
            aliases = listOf("2 тим", "2 тимофею", "2 к тимофею", "2 послание к тимофею", "2 послание тимофею", "2tim", "2ti")),
        BookInfo(74, "Титу", "Тит", "Titus", Testament.NT, true,
            aliases = listOf("тит", "титу", "к титу", "послание к титу", "titus", "tit")),
        BookInfo(75, "Филимону", "Флм", "Phlm", Testament.NT, true, isSingleChapter = true,
            aliases = listOf("флм", "филим", "филимону", "к филимону", "послание к филимону", "phlm", "phm")),
        BookInfo(76, "Евреям", "Евр", "Heb", Testament.NT, true,
            aliases = listOf("евр", "евреям", "к евреям", "послание к евреям", "heb", "hebrews")),
        BookInfo(77, "Откровение", "Откр", "Rev", Testament.NT, true,
            aliases = listOf("откр", "отк", "апок", "откровение", "апокалипсис", "откровение иоанна богослова", "откровение иоанна", "rev", "revelation"))
    )

    val byId: Map<Int, BookInfo> = all.associateBy { it.id }

    private val LEADING_BRACKET_REGEX = Regex("""^\s*\[([^\]]+)\]\s*""")
    private val INVISIBLE_AND_STRESS_REGEX = Regex("""[\u0300-\u0308\u00AD\u200B-\u200D\uFEFF]""")

    private val aliasMap: Map<String, BookInfo> by lazy {
        val map = LinkedHashMap<String, BookInfo>()
        for (book in all) {
            val candidates = buildList {
                add(book.name)
                add(book.shortName)
                add(book.osis)
                addAll(book.aliases)
            }
            for (raw in candidates) {
                val norm = normalizeTitle(raw)
                map.putIfAbsent(norm, book)
                map.putIfAbsent(norm.replace(" ", ""), book)
            }
        }
        map
    }

    private val orderedPatterns: List<Pair<String, BookInfo>> by lazy {
        val list = mutableListOf<Pair<String, BookInfo>>()
        for (book in all) {
            val names = (listOf(book.name) + book.aliases).map { normalizeTitle(it) }
            for (n in names) {
                if (n.length >= 4) {
                    list.add(n to book)
                }
            }
        }
        list.sortedByDescending { it.first.length }
    }

    fun getById(id: Int): BookInfo? = byId[id]

    fun formatRef(verseKey: Int, short: Boolean = true): String {
        val book = byId[keyBookId(verseKey)]
        val name = if (short) book?.shortName else book?.name
        return "${name ?: "Кн.${keyBookId(verseKey)}"} ${keyChapter(verseKey)}:${keyVerse(verseKey)}"
    }

    fun formatBookChapter(bookId: Int, chapter: Int, short: Boolean = false): String {
        val book = byId[bookId]
        val name = if (short) book?.shortName else book?.name
        return "${name ?: "Кн.$bookId"} $chapter"
    }

    fun normalizeForSearch(text: String): String =
        text.lowercase(RU_LOCALE)
            .replace(INVISIBLE_AND_STRESS_REGEX, "")
            .replace('ё', 'е')
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Безопасная для всех версий Android нормализация заголовка книги. */
    fun normalizeTitle(raw: String): String {
        val withoutBracket = raw.replace(LEADING_BRACKET_REGEX, "")
        var s = if (withoutBracket.isNotBlank()) withoutBracket else raw
        s = s.lowercase(RU_LOCALE)
            .replace(INVISIBLE_AND_STRESS_REGEX, "")
            .replace('ё', 'е')
            .replace('і', 'и')
            .replace('ї', 'и')
            .replace('ѣ', 'е')
            .replace('ѳ', 'ф')
            .replace('ѵ', 'и')
            .replace('\u00A0', ' ')

        // Латинская 'i' внутри кириллических слов (напр. "Исаiи")
        s = s.replace(Regex("(?<=[а-я])i|i(?=[а-я])"), "и")
        s = s.replace(Regex("[.,;:!?\"'«»()\\[\\]—–-]"), " ")

        val out = ArrayList<String>(8)
        val rawWords = s.split(' ')
        var wordIdx = 0
        for (rawWord in rawWords) {
            if (rawWord.isEmpty()) continue
            var w = rawWord
            // Разделяем слипшиеся цифру и буквы: "1цар" -> "1", "цар"; "1я" -> "1"
            if (w.length >= 2 && w[0] in '1'..'4' && w[1].isLetter()) {
                val num = w[0].toString()
                val rest = w.substring(1)
                if (rest == "я" || rest == "е" || rest == "й") {
                    out.add(num)
                    wordIdx++
                    continue
                }
                out.add(num)
                w = rest
            }
            if ((w == "я" || w == "е" || w == "й") && out.lastOrNull() in setOf("1", "2", "3", "4")) {
                continue
            }
            val mapped = when {
                wordIdx == 0 && w == "i" -> "1"
                wordIdx == 0 && w == "ii" -> "2"
                wordIdx == 0 && w == "iii" -> "3"
                wordIdx == 0 && w == "iv" -> "4"
                w == "первая" || w == "первое" || w == "первый" -> "1"
                w == "вторая" || w == "второе" || w == "второй" -> "2"
                w == "третья" || w == "третье" || w == "третий" -> "3"
                w == "четвертая" || w == "четвертое" || w == "четвертый" -> "4"
                w == "пятая" || w == "пятое" || w == "пятый" -> "5"
                w == "соборное" || w == "святого" || w == "св" || w == "апостола" || w == "ап" -> null
                else -> w.trimEnd('ъ').ifEmpty { null }
            }
            if (mapped != null) {
                out.add(mapped)
            }
            wordIdx++
        }
        return out.joinToString(" ")
    }

    private val NON_BOOK_HEADERS = setOf(
        "ветхий завет",
        "новый завет",
        "книги ветхого завета",
        "книги нового завета",
        "пятикнижие",
        "неканонические книги",
        "книги исторические",
        "книги учительные",
        "книги пророческие",
        "соборные послания",
        "послания павла",
        "святое евангелие",
        "оглавление",
        "примечания",
        "предисловие",
        "от переводчика",
        "содержание"
    )

    fun isSectionGroupHeader(rawTitle: String): Boolean {
        val norm = normalizeTitle(rawTitle)
        return norm in NON_BOOK_HEADERS
    }

    private fun findByLeadingBracket(rawTitle: String): BookInfo? {
        val match = LEADING_BRACKET_REGEX.find(rawTitle) ?: return null
        val inner = match.groupValues[1].lowercase(RU_LOCALE)
            .replace(INVISIBLE_AND_STRESS_REGEX, "")
            .replace('ё', 'е')
            .replace(".", "")
            .replace(" ", "")
            .trim()
        if (inner.isEmpty()) return null
        aliasMap[inner]?.let { return it }
        if (inner.length >= 2 && inner[0] in '1'..'4' && inner[1].isLetter()) {
            val spaced = "${inner[0]} ${inner.substring(1)}"
            aliasMap[spaced]?.let { return it }
        }
        return null
    }

    fun findExactBookByTitle(rawTitle: String, minLen: Int = 4): BookInfo? {
        findByLeadingBracket(rawTitle)?.let { return it }
        val norm = normalizeTitle(rawTitle)
        if (norm.length < minLen || norm.length > 90) return null
        if (norm in NON_BOOK_HEADERS) return null
        if (Regex("^псалом\\s+\\d+").matches(norm)) return null
        if (Regex("^глава\\s+\\d+").matches(norm)) return null
        aliasMap[norm]?.let { return it }
        aliasMap[norm.replace(" ", "")]?.let { return it }
        val withoutLeadBook = norm
            .replace(Regex("^книга\\s+"), "")
            .replace(Regex("^пророка\\s+"), "")
            .trim()
        if (withoutLeadBook.length >= minLen) {
            aliasMap[withoutLeadBook]?.let { return it }
        }
        return null
    }

    fun findBookByTitle(rawTitle: String): BookInfo? {
        val norm = normalizeTitle(rawTitle)
        if (norm.isEmpty() || norm in NON_BOOK_HEADERS) return null
        if (norm.length > 100) return null
        if (Regex("^псалом\\s+\\d+").matches(norm)) return null
        if (Regex("^глава\\s+\\d+").matches(norm)) return null

        // 1. Точное совпадение по тегу в начале ("[1Цар.]", "[Ис.]", "[Посл.Иер.]")
        findByLeadingBracket(rawTitle)?.let { return it }

        // 2. Точное совпадение по полному названию
        findExactBookByTitle(rawTitle, minLen = 2)?.let { return it }

        // 3. Совпадение по шаблону (с защитой для нумерованных книг и посланий)
        for ((pattern, book) in orderedPatterns) {
            if (norm == pattern || norm.contains(" $pattern ") ||
                norm.startsWith("$pattern ") || norm.endsWith(" $pattern")
            ) {
                return book
            }
        }
        return null
    }

    fun findBookByAlias(rawAlias: String): BookInfo? {
        val norm = normalizeTitle(rawAlias)
        if (norm.isEmpty()) return null
        return aliasMap[norm] ?: aliasMap[norm.replace(" ", "")]
    }

    private val DIRECT_REF_REGEX = Regex(
        """^\s*([1-4]?\s*[А-Яа-яЁёA-Za-z.]+(?:\s+[А-Яа-яЁёA-Za-z.]+)?)\s+(\d{1,3})(?:[:.,\s]+(\d{1,3}))?(?:\s*[-–]\s*\d{1,3})?\s*$"""
    )

    fun parseDirectReference(query: String): ParsedReference? {
        val trimmed = query.trim()
        if (trimmed.length < 3) return null
        val match = DIRECT_REF_REGEX.matchEntire(trimmed) ?: return null
        val rawBook = match.groupValues[1]
        val firstNum = match.groupValues[2].toIntOrNull() ?: return null
        val secondNum = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
        val book = findBookByAlias(rawBook) ?: return null
        if (firstNum <= 0 || firstNum >= 1000) return null
        if (secondNum != null && (secondNum <= 0 || secondNum >= 1000)) return null

        return if (book.isSingleChapter && secondNum == null && firstNum > 1) {
            ParsedReference(book.id, 1, firstNum)
        } else {
            ParsedReference(book.id, firstNum, secondNum)
        }
    }

    fun convertPsalmMtToSynodal(mtChapter: Int, mtVerse: Int): Pair<Int, Int> = when {
        mtChapter in 1..8 -> mtChapter to mtVerse
        mtChapter == 9 -> 9 to mtVerse
        mtChapter == 10 -> 9 to (mtVerse + 21)
        mtChapter in 11..113 -> (mtChapter - 1) to mtVerse
        mtChapter == 114 -> 113 to mtVerse
        mtChapter == 115 -> 113 to (mtVerse + 8)
        mtChapter == 116 && mtVerse <= 9 -> 114 to mtVerse
        mtChapter == 116 -> 115 to (mtVerse - 9)
        mtChapter in 117..146 -> (mtChapter - 1) to mtVerse
        mtChapter == 147 && mtVerse <= 11 -> 146 to mtVerse
        mtChapter == 147 -> 147 to (mtVerse - 11)
        else -> mtChapter to mtVerse
    }
}
