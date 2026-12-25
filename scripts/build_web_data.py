#!/usr/bin/env python3
"""
Собирает папку web_dist/ для бесплатного оффлайн PWA-сайта на GitHub Pages:
  - копирует web/*
  - разбирает app/src/main/assets/bible.fb2 -> web_dist/data/bible.json
  - конвертирует data/*.tsv|txt|csv (с пересчётом Псалмов в синодальный/LXX)
    -> web_dist/data/crossrefs.bin + crossrefs_meta.json
  - создаёт PNG-иконки (180x180 для iPhone, 192x192, 512x512) без сторонних библиотек
  - обновляет версию кэша в sw.js
"""

from __future__ import annotations

import datetime
import json
import math
import os
import re
import shutil
import struct
import sys
import xml.etree.ElementTree as ET
import zlib
from typing import Dict, List, Optional, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
REPO_ROOT = os.path.dirname(SCRIPT_DIR)
sys.path.insert(0, SCRIPT_DIR)

import build_crossrefs as bc  # переиспользуем проверенный пересчёт Псалмов и OSIS


def make_key(book_id: int, chapter: int, verse: int) -> int:
    return book_id * 1_000_000 + chapter * 1_000 + verse


# Все 77 книг синодального канона (id, name, short, testament, is_canonical, single_ch, aliases)
BOOKS_META = [
    (1, "Бытие", "Быт", "OT", 1, 0, ["быт", "бытие", "первая книга моисеева", "первая книга моисея", "gen", "genesis"]),
    (2, "Исход", "Исх", "OT", 1, 0, ["исх", "исход", "вторая книга моисеева", "вторая книга моисея", "exod", "ex", "exodus"]),
    (3, "Левит", "Лев", "OT", 1, 0, ["лев", "левит", "третья книга моисеева", "третья книга моисея", "lev", "leviticus"]),
    (4, "Числа", "Чис", "OT", 1, 0, ["чис", "числ", "числа", "четвертая книга моисеева", "четвертая книга моисея", "num", "numbers"]),
    (5, "Второзаконие", "Втор", "OT", 1, 0, ["втор", "вт", "второзаконие", "пятая книга моисеева", "пятая книга моисея", "deut", "deu", "dt"]),
    (6, "Иисус Навин", "Нав", "OT", 1, 0, ["нав", "иис нав", "иисус навин", "книга иисуса навина", "иисуса навина", "josh", "jos"]),
    (7, "Судьи", "Суд", "OT", 1, 0, ["суд", "судей", "судьи", "книга судей", "книга судей израилевых", "judg", "jdg"]),
    (8, "Руфь", "Руф", "OT", 1, 0, ["руф", "руфь", "книга руфь", "книга руфи", "ruth", "ru"]),
    (9, "1 Царств", "1 Цар", "OT", 1, 0, ["1 цар", "1 царств", "1 книга царств", "1 царей", "1 самуила", "1sam", "1sa"]),
    (10, "2 Царств", "2 Цар", "OT", 1, 0, ["2 цар", "2 царств", "2 книга царств", "2 царей", "2 самуила", "2sam", "2sa"]),
    (11, "3 Царств", "3 Цар", "OT", 1, 0, ["3 цар", "3 царств", "3 книга царств", "1kgs", "1ki"]),
    (12, "4 Царств", "4 Цар", "OT", 1, 0, ["4 цар", "4 царств", "4 книга царств", "2kgs", "2ki"]),
    (13, "1 Паралипоменон", "1 Пар", "OT", 1, 0, ["1 пар", "1 паралипоменон", "1 книга паралипоменон", "1 хроник", "1chr", "1ch"]),
    (14, "2 Паралипоменон", "2 Пар", "OT", 1, 0, ["2 пар", "2 паралипоменон", "2 книга паралипоменон", "2 хроник", "2chr", "2ch"]),
    (15, "1 Ездры", "1 Езд", "OT", 1, 0, ["1 езд", "1 ездр", "1 ездры", "1 книга ездры", "ездра", "ezra", "ezr"]),
    (16, "Неемия", "Неем", "OT", 1, 0, ["неем", "неемия", "неемии", "неемий", "неемьи", "книга неемии", "neh", "ne"]),
    (17, "2 Ездры", "2 Езд", "OT", 0, 0, ["2 езд", "2 ездр", "2 ездры", "2 книга ездры", "1esd"]),
    (18, "Товит", "Тов", "OT", 0, 0, ["тов", "товит", "товита", "книга товита", "tob", "tobit"]),
    (19, "Иудифь", "Иудф", "OT", 0, 0, ["иудф", "иудиф", "иудифь", "иудифи", "книга иудифи", "книга иудифь", "jdt", "judith"]),
    (20, "Есфирь", "Есф", "OT", 1, 0, ["есф", "есфир", "есфирь", "есфири", "книга есфири", "книга есфирь", "esth", "est"]),
    (21, "Иов", "Иов", "OT", 1, 0, ["иов", "иова", "книга иова", "job", "jb"]),
    (22, "Псалтирь", "Пс", "OT", 1, 0, ["пс", "псалт", "псалтирь", "псалтырь", "псалмы", "псалмов", "книга псалмов", "ps", "psa", "psalm", "psalms"]),
    (23, "Притчи", "Притч", "OT", 1, 0, ["притч", "прит", "притчи", "притчи соломона", "книга притчей", "книга притчей соломоновых", "притчей соломоновых", "prov", "pr"]),
    (24, "Екклесиаст", "Еккл", "OT", 1, 0, ["еккл", "эккл", "ек", "екклесиаст", "екклезиаст", "книга екклесиаста", "проповедник", "eccl", "ecc"]),
    (25, "Песнь Песней", "Песн", "OT", 1, 0, ["песн", "песнь", "песня", "песнь песней", "песня песней", "песнь песней соломона", "книга песни песней соломона", "песни песней", "song", "sos", "sng"]),
    (26, "Премудрость Соломона", "Прем", "OT", 0, 0, ["прем", "прем сол", "премудр", "премудрость соломона", "книга премудрости соломона", "премудрости соломона", "wis", "wisdom"]),
    (27, "Премудрость Иисуса, сына Сирахова", "Сир", "OT", 0, 0, ["сир", "сирах", "сираха", "прем иис", "премудрость иисуса сына сирахова", "книга премудрости иисуса сына сирахова", "иисуса сына сирахова", "sir", "sirach"]),
    (28, "Исаия", "Ис", "OT", 1, 0, ["ис", "исаия", "исаии", "исаи", "исаиа", "исайя", "исайи", "исай", "исайа", "исая", "пророк исаия", "пророк исайя", "пророка исаии", "пророка исайи", "книга исаии", "книга исайи", "книга пророка исаии", "книга пророка исайи", "пророчество исаии", "пророчество исайи", "isa", "isaiah"]),
    (29, "Иеремия", "Иер", "OT", 1, 0, ["иер", "иерем", "иеремия", "иеремии", "иеремий", "иеремья", "иеремьи", "иереми", "книга пророка иеремии", "книга пророка иеремьи", "пророка иеремии", "книга иеремии", "jer", "jeremiah"]),
    (30, "Плач Иеремии", "Плач", "OT", 1, 0, ["плач", "плач иер", "плач иеремии", "плач иеремьи", "книга плач иеремии", "lam", "lamentations"]),
    (31, "Послание Иеремии", "Посл Иер", "OT", 0, 0, ["посл иер", "послание иеремии", "послание иеремьи", "epjer"]),
    (32, "Варух", "Вар", "OT", 0, 0, ["вар", "варух", "варуха", "книга варуха", "книга пророка варуха", "bar", "baruch"]),
    (33, "Иезекииль", "Иез", "OT", 1, 0, ["иез", "иезек", "иезекииль", "иезекииля", "иезекиил", "иезекиль", "иезекиля", "книга пророка иезекииля", "пророка иезекииля", "ezek", "eze"]),
    (34, "Даниил", "Дан", "OT", 1, 0, ["дан", "даниил", "даниила", "книга пророка даниила", "пророка даниила", "dan", "daniel"]),
    (35, "Осия", "Ос", "OT", 1, 0, ["ос", "осия", "осии", "осий", "осьи", "книга пророка осии", "пророка осии", "hos", "hosea"]),
    (36, "Иоиль", "Иоил", "OT", 1, 0, ["иоил", "иоиль", "иоиля", "книга пророка иоиля", "пророка иоиля", "joel"]),
    (37, "Амос", "Ам", "OT", 1, 0, ["ам", "амос", "амоса", "книга пророка амоса", "пророка амоса", "amos"]),
    (38, "Авдий", "Авд", "OT", 1, 1, ["авд", "авди", "авдий", "авдия", "книга пророка авдия", "пророка авдия", "obad", "ob"]),
    (39, "Иона", "Ион", "OT", 1, 0, ["ион", "иона", "ионы", "книга пророка ионы", "пророка ионы", "jonah", "jon"]),
    (40, "Михей", "Мих", "OT", 1, 0, ["мих", "михе", "михей", "михея", "книга пророка михея", "пророка михея", "mic", "micah"]),
    (41, "Наум", "Наум", "OT", 1, 0, ["наум", "наума", "книга пророка наума", "пророка наума", "nah", "nahum"]),
    (42, "Аввакум", "Авв", "OT", 1, 0, ["авв", "ав", "аввак", "аввакум", "аввакума", "книга пророка аввакума", "пророка аввакума", "hab", "habakkuk"]),
    (43, "Софония", "Соф", "OT", 1, 0, ["соф", "софония", "софонии", "софоний", "софоньи", "книга пророка софонии", "пророка софонии", "zeph", "zep"]),
    (44, "Аггей", "Агг", "OT", 1, 0, ["агг", "аг", "аггей", "аггея", "книга пророка аггея", "пророка аггея", "hag", "haggai"]),
    (45, "Захария", "Зах", "OT", 1, 0, ["зах", "захар", "захария", "захарии", "захарий", "захарьи", "книга пророка захарии", "пророка захарии", "zech", "zec"]),
    (46, "Малахия", "Мал", "OT", 1, 0, ["мал", "малах", "малахия", "малахии", "малахий", "малахьи", "книга пророка малахии", "пророка малахии", "mal", "malachi"]),
    (47, "1 Маккавейская", "1 Мак", "OT", 0, 0, ["1 мак", "1 макк", "1 маккавейская", "1 книга маккавейская", "1macc", "1mac"]),
    (48, "2 Маккавейская", "2 Мак", "OT", 0, 0, ["2 мак", "2 макк", "2 маккавейская", "2 книга маккавейская", "2macc", "2mac"]),
    (49, "3 Маккавейская", "3 Мак", "OT", 0, 0, ["3 мак", "3 макк", "3 маккавейская", "3 книга маккавейская", "3macc", "3mac"]),
    (50, "3 Ездры", "3 Езд", "OT", 0, 0, ["3 езд", "3 ездр", "3 ездры", "3 книга ездры", "2esd"]),
    (51, "От Матфея", "Мф", "NT", 1, 0, ["мф", "матф", "мат", "матфей", "матфея", "от матфея", "евангелие от матфея", "святое благовествование от матфея", "от матфея святое благовествование", "matt", "mt"]),
    (52, "От Марка", "Мк", "NT", 1, 0, ["мк", "мар", "марк", "марка", "от марка", "евангелие от марка", "святое благовествование от марка", "от марка святое благовествование", "mark", "mk"]),
    (53, "От Луки", "Лк", "NT", 1, 0, ["лк", "лук", "лука", "луки", "от луки", "евангелие от луки", "святое благовествование от луки", "от луки святое благовествование", "luke", "lk"]),
    (54, "От Иоанна", "Ин", "NT", 1, 0, ["ин", "иоанн", "от иоанна", "евангелие от иоанна", "святое благовествование от иоанна", "от иоанна святое благовествование", "john", "jn"]),
    (55, "Деяния", "Деян", "NT", 1, 0, ["деян", "деяния", "деяния апостолов", "деяния святых апостолов", "acts", "ac"]),
    (56, "Иакова", "Иак", "NT", 1, 0, ["иак", "иаков", "иакова", "послание иакова", "jas", "james"]),
    (57, "1 Петра", "1 Пет", "NT", 1, 0, ["1 пет", "1 петр", "1 петра", "1 послание петра", "1pet", "1pe"]),
    (58, "2 Петра", "2 Пет", "NT", 1, 0, ["2 пет", "2 петр", "2 петра", "2 послание петра", "2pet", "2pe"]),
    (59, "1 Иоанна", "1 Ин", "NT", 1, 0, ["1 ин", "1 иоан", "1 иоанна", "1 послание иоанна", "1john", "1jn"]),
    (60, "2 Иоанна", "2 Ин", "NT", 1, 1, ["2 ин", "2 иоан", "2 иоанна", "2 послание иоанна", "2john", "2jn"]),
    (61, "3 Иоанна", "3 Ин", "NT", 1, 1, ["3 ин", "3 иоан", "3 иоанна", "3 послание иоанна", "3john", "3jn"]),
    (62, "Иуды", "Иуд", "NT", 1, 1, ["иуд", "иуда", "иуды", "послание иуды", "jude", "jud"]),
    (63, "Римлянам", "Рим", "NT", 1, 0, ["рим", "римл", "римлянам", "к римлянам", "послание к римлянам", "rom", "romans"]),
    (64, "1 Коринфянам", "1 Кор", "NT", 1, 0, ["1 кор", "1 коринфянам", "1 к коринфянам", "1 послание к коринфянам", "1 послание коринфянам", "1cor", "1co"]),
    (65, "2 Коринфянам", "2 Кор", "NT", 1, 0, ["2 кор", "2 коринфянам", "2 к коринфянам", "2 послание к коринфянам", "2 послание коринфянам", "2cor", "2co"]),
    (66, "Галатам", "Гал", "NT", 1, 0, ["гал", "галатам", "к галатам", "послание к галатам", "gal", "galatians"]),
    (67, "Ефесянам", "Еф", "NT", 1, 0, ["еф", "ефес", "ефесянам", "к ефесянам", "послание к ефесянам", "eph", "ephesians"]),
    (68, "Филиппийцам", "Флп", "NT", 1, 0, ["флп", "фил", "филип", "филиппийцам", "к филиппийцам", "послание к филиппийцам", "phil", "php"]),
    (69, "Колоссянам", "Кол", "NT", 1, 0, ["кол", "колос", "колоссянам", "к колоссянам", "послание к колоссянам", "col", "colossians"]),
    (70, "1 Фессалоникийцам", "1 Фес", "NT", 1, 0, ["1 фес", "1 фесс", "1 сол", "1 фессалоникийцам", "1 солунянам", "1 послание к фессалоникийцам", "1 послание к солунянам", "1thess", "1th"]),
    (71, "2 Фессалоникийцам", "2 Фес", "NT", 1, 0, ["2 фес", "2 фесс", "2 сол", "2 фессалоникийцам", "2 солунянам", "2 послание к фессалоникийцам", "2 послание к солунянам", "2thess", "2th"]),
    (72, "1 Тимофею", "1 Тим", "NT", 1, 0, ["1 тим", "1 тимофею", "1 к тимофею", "1 послание к тимофею", "1 послание тимофею", "1tim", "1ti"]),
    (73, "2 Тимофею", "2 Тим", "NT", 1, 0, ["2 тим", "2 тимофею", "2 к тимофею", "2 послание к тимофею", "2 послание тимофею", "2tim", "2ti"]),
    (74, "Титу", "Тит", "NT", 1, 0, ["тит", "титу", "к титу", "послание к титу", "titus", "tit"]),
    (75, "Филимону", "Флм", "NT", 1, 1, ["флм", "филим", "филимону", "к филимону", "послание к филимону", "phlm", "phm"]),
    (76, "Евреям", "Евр", "NT", 1, 0, ["евр", "евреям", "к евреям", "послание к евреям", "heb", "hebrews"]),
    (77, "Откровение", "Откр", "NT", 1, 0, ["откр", "отк", "апок", "откровение", "апокалипсис", "откровение иоанна богослова", "откровение иоанна", "rev", "revelation"]),
]

BOOK_BY_ID = {b[0]: b for b in BOOKS_META}

DEMO_EDGES = [
    (1, 1, 1, 54, 1, 1, 260), (1, 1, 1, 76, 11, 3, 180), (1, 1, 1, 77, 21, 1, 150),
    (1, 1, 3, 65, 4, 6, 165), (1, 1, 26, 54, 1, 3, 130), (1, 3, 15, 66, 4, 4, 145),
    (1, 12, 3, 66, 3, 8, 175), (1, 22, 8, 54, 1, 29, 140), (2, 12, 46, 54, 19, 36, 170),
    (5, 6, 5, 51, 22, 37, 210), (5, 8, 3, 51, 4, 4, 195), (5, 18, 15, 55, 3, 22, 160),
    (22, 15, 10, 55, 2, 27, 190), (22, 21, 1, 51, 27, 46, 250), (22, 21, 19, 54, 19, 24, 185),
    (22, 22, 1, 54, 10, 11, 200), (22, 109, 1, 51, 22, 44, 225), (22, 115, 1, 65, 4, 13, 145),
    (22, 117, 22, 51, 21, 42, 215), (28, 7, 14, 51, 1, 23, 240), (28, 9, 6, 53, 2, 11, 205),
    (28, 40, 3, 51, 3, 3, 190), (28, 53, 4, 51, 8, 17, 220), (28, 53, 5, 57, 2, 24, 235),
    (28, 53, 7, 55, 8, 32, 210), (28, 53, 9, 51, 27, 57, 160), (29, 31, 31, 76, 8, 8, 225),
    (33, 36, 26, 54, 3, 5, 155), (34, 7, 13, 51, 26, 64, 185), (36, 2, 28, 55, 2, 17, 220),
    (40, 5, 2, 51, 2, 6, 230), (45, 9, 9, 51, 21, 5, 200), (45, 11, 12, 51, 26, 15, 175),
    (46, 3, 1, 51, 11, 10, 180), (54, 3, 16, 63, 5, 8, 230), (64, 13, 4, 59, 4, 8, 170),
]

LEADING_BRACKET_RE = re.compile(r"^\s*\[([^\]]+)\]\s*")
INVISIBLE_RE = re.compile(r"[\u0300-\u0308\u00AD\u200B-\u200D\uFEFF]")
CHAPTER_PREFIX_RE = re.compile(r"^\s*(?:глава|гл\.?|псалом|пс\.?|песнь|часть|раздел)\s+(\d{1,3})\b\.?\s*$", re.I)
PURE_NUMBER_RE = re.compile(r"^\s*(\d{1,3})\.?\s*$")
VERSE_MARKER_RE = re.compile(r"^\s*\[?(\d{1,3})[\].):]?\s*$")
LEADING_PUNCT_RE = re.compile(r"^\s*(?:\[(\d{1,3})\]|(\d{1,3})[.)])\s*([\s\S]+)$")
LEADING_SPACE_RE = re.compile(r"^\s*(\d{1,3})[\s\u00A0]+([\s\S]+)$")
INLINE_TOKEN_RE = re.compile(r"\x01(\d{1,3})\x02")
MULTI_SPACE_RE = re.compile(r"[ \t\r\u00A0]+")

NON_BOOK_HEADERS = {
    "ветхий завет", "новый завет", "книги ветхого завета", "книги нового завета",
    "пятикнижие", "неканонические книги", "книги исторические", "книги учительные",
    "книги пророческие", "соборные послания", "послания павла", "святое евангелие",
    "оглавление", "примечания", "предисловие", "от переводчика", "содержание",
}

BOOK_HINT_WORDS = [
    "книга", "послание", "евангелие", "деяния", "откровение", "апокалипсис", "пророка",
    "бытие", "исход", "левит", "числа", "второзаконие", "навин", "судей", "руфь",
    "царств", "паралипоменон", "ездр", "нееми", "товит", "иудиф", "есфир", "иов",
    "псалтир", "псалтыр", "псалмов", "притч", "екклесиаст", "экклесиаст", "песнь песн",
    "премудрост", "сирах", "исаи", "исай", "исая", "иереми", "иеремь", "плач", "варух",
    "иезекиил", "иезекил", "даниил", "оси", "иоил", "амос", "авди", "ион", "михе",
    "наум", "аввакум", "софони", "агге", "захари", "малахи", "маккавейск", "матфе",
    "марка", "луки", "иоанна", "иакова", "петра", "иуды", "римлянам", "коринфянам",
    "галатам", "ефесянам", "филиппийцам", "колоссянам", "фессалоникийцам", "солунянам",
    "тимофею", "титу", "филимону", "евреям",
]


def normalize_title(raw: str) -> str:
    without_br = LEADING_BRACKET_RE.sub("", raw)
    s = without_br if without_br.strip() else raw
    s = s.lower()
    s = INVISIBLE_RE.sub("", s)
    s = (s.replace("ё", "е").replace("і", "и").replace("ї", "и")
          .replace("ѣ", "е").replace("ѳ", "ф").replace("ѵ", "и").replace("\u00A0", " "))
    s = re.sub(r"(?<=[а-я])i|i(?=[а-я])", "и", s)
    s = re.sub(r"[.,;:!?\"'«»()\[\]—–-]", " ", s)

    out: List[str] = []
    word_idx = 0
    for raw_w in s.split(" "):
        if not raw_w:
            continue
        w = raw_w
        if len(w) >= 2 and w[0] in "1234" and w[1].isalpha():
            num, rest = w[0], w[1:]
            if rest in ("я", "е", "й"):
                out.append(num)
                word_idx += 1
                continue
            out.append(num)
            w = rest
        if w in ("я", "е", "й") and out and out[-1] in ("1", "2", "3", "4"):
            continue
        if word_idx == 0 and w in ("i", "ii", "iii", "iv"):
            out.append({"i": "1", "ii": "2", "iii": "3", "iv": "4"}[w])
        elif w in ("первая", "первое", "первый"):
            out.append("1")
        elif w in ("вторая", "второе", "второй"):
            out.append("2")
        elif w in ("третья", "третье", "третий"):
            out.append("3")
        elif w in ("четвертая", "четвертое", "четвертый"):
            out.append("4")
        elif w in ("пятая", "пятое", "пятый"):
            out.append("5")
        elif w in ("соборное", "святого", "св", "апостола", "ап"):
            pass
        else:
            w = w.rstrip("ъ")
            if w:
                out.append(w)
        word_idx += 1
    return " ".join(out)


ALIAS_MAP: Dict[str, int] = {}
ORDERED_PATTERNS: List[Tuple[str, int]] = []
for b in BOOKS_META:
    bid, name, short, _, _, _, aliases = b
    for a in [name, short] + aliases:
        n = normalize_title(a)
        ALIAS_MAP.setdefault(n, bid)
        ALIAS_MAP.setdefault(n.replace(" ", ""), bid)
    for a in [name] + aliases:
        n = normalize_title(a)
        if len(n) >= 4:
            ORDERED_PATTERNS.append((n, bid))
ORDERED_PATTERNS.sort(key=lambda x: -len(x[0]))


def find_by_bracket(raw: str) -> Optional[int]:
    m = LEADING_BRACKET_RE.match(raw)
    if not m:
        return None
    inner = INVISIBLE_RE.sub("", m.group(1).lower().replace("ё", "е")).replace(".", "").replace(" ", "").strip()
    if not inner:
        return None
    if inner in ALIAS_MAP:
        return ALIAS_MAP[inner]
    if len(inner) >= 2 and inner[0] in "1234" and inner[1].isalpha():
        spaced = f"{inner[0]} {inner[1:]}"
        if spaced in ALIAS_MAP:
            return ALIAS_MAP[spaced]
    return None


def find_exact_book(raw: str, min_len: int = 4) -> Optional[int]:
    bid = find_by_bracket(raw)
    if bid:
        return bid
    norm = normalize_title(raw)
    if len(norm) < min_len or len(norm) > 90 or norm in NON_BOOK_HEADERS:
        return None
    if re.match(r"^псалом\s+\d+", norm) or re.match(r"^глава\s+\d+", norm):
        return None
    if norm in ALIAS_MAP:
        return ALIAS_MAP[norm]
    if norm.replace(" ", "") in ALIAS_MAP:
        return ALIAS_MAP[norm.replace(" ", "")]
    wl = re.sub(r"^(книга|пророка)\s+", "", norm).strip()
    if len(wl) >= min_len and wl in ALIAS_MAP:
        return ALIAS_MAP[wl]
    return None


def find_book_by_title(raw: str) -> Optional[int]:
    norm = normalize_title(raw)
    if not norm or norm in NON_BOOK_HEADERS or len(norm) > 100:
        return None
    if re.match(r"^псалом\s+\d+", norm) or re.match(r"^глава\s+\d+", norm):
        return None
    bid = find_by_bracket(raw) or find_exact_book(raw, min_len=2)
    if bid:
        return bid
    for pat, b_id in ORDERED_PATTERNS:
        if norm == pat or f" {pat} " in norm or norm.startswith(f"{pat} ") or norm.endswith(f" {pat}"):
            return b_id
    return None


def local_tag(tag: str) -> str:
    return tag.rsplit("}", 1)[-1].lower() if "}" in tag else tag.lower()


def clean_text(raw: str) -> str:
    return MULTI_SPACE_RE.sub(
        " ",
        INVISIBLE_RE.sub("", raw.replace("\x01", "").replace("\x02", "").replace("\n", " ")),
    ).strip()


def parse_roman(raw: str) -> Optional[int]:
    up = raw.strip().rstrip(".").upper()
    if not up or len(up) > 9 or any(c not in "IVXLCD" for c in up):
        return None
    vals = {"I": 1, "V": 5, "X": 10, "L": 50, "C": 100, "D": 500}
    total, prev = 0, 0
    for ch in reversed(up):
        v = vals[ch]
        total += -v if v < prev else v
        prev = v
    return total if total > 0 else None


def extract_chapter(text: str) -> Optional[int]:
    m = CHAPTER_PREFIX_RE.match(text) or PURE_NUMBER_RE.match(text)
    if m:
        n = int(m.group(1))
        return n if 1 <= n <= 200 else None
    r = parse_roman(text)
    return r if r and 1 <= r <= 150 else None


def is_plausible_verse(cand: int, cur: int) -> bool:
    if cur == 0:
        return 1 <= cand <= 3
    return cur <= cand <= cur + 5 or cand == 1


def decode_fb2(raw_bytes: bytes) -> str:
    if raw_bytes.startswith(b"\xef\xbb\xbf"):
        enc = "utf-8-sig"
    elif raw_bytes.startswith(b"\xff\xfe"):
        enc = "utf-16le"
    elif raw_bytes.startswith(b"\xfe\xff"):
        enc = "utf-16be"
    else:
        head = raw_bytes[:512].decode("iso-8859-1", errors="ignore")
        m = re.search(r'encoding\s*=\s*["\']([^"\']+)["\']', head, re.I)
        name = (m.group(1).strip().lower() if m else "utf-8")
        enc = {
            "utf-8": "utf-8", "utf8": "utf-8",
            "windows-1251": "cp1251", "cp1251": "cp1251", "win-1251": "cp1251",
            "koi8-r": "koi8-r", "iso-8859-5": "iso-8859-5",
            "utf-16": "utf-16", "utf-16le": "utf-16le", "utf-16be": "utf-16be",
        }.get(name, name)
    try:
        text = raw_bytes.decode(enc)
    except Exception:
        text = raw_bytes.decode("utf-8", errors="ignore")
    # Чиним частые HTML-сущности, встречающиеся в старых FB2
    for ent, rep in (("&nbsp;", " "), ("&mdash;", "—"), ("&ndash;", "–"),
                     ("&laquo;", "«"), ("&raquo;", "»"), ("&hellip;", "…"), ("&shy;", "")):
        text = text.replace(ent, rep)
    text = re.sub(r'(<\?xml[^>]*encoding\s*=\s*["\'])[^"\']+(["\'])', r"\1UTF-8\2", text, count=1, flags=re.I)
    return text


def parse_fb2_to_dict(fb2_path: str) -> dict:
    with open(fb2_path, "rb") as f:
        xml_str = decode_fb2(f.read())
    root = ET.fromstring(xml_str.encode("utf-8"))

    state = {"book": None, "ch": 0, "vs": 0}
    merged: Dict[int, Tuple[int, int, int, str, int]] = {}

    def switch_book(bid: int) -> None:
        state["book"] = bid
        state["ch"] = 1 if BOOK_BY_ID[bid][5] else 0
        state["vs"] = 0

    def append_verse(vnum: int, raw: str, poetry: int) -> None:
        bid = state["book"]
        if not bid or not (1 <= vnum < 1000):
            return
        if state["ch"] <= 0:
            state["ch"] = 1
        txt = clean_text(raw)
        if not txt or txt in ("*", "***", "—"):
            return
        key = make_key(bid, state["ch"], vnum)
        prev = merged.get(key)
        if prev is None:
            merged[key] = (bid, state["ch"], vnum, txt, poetry)
        else:
            sep = "\n" if (poetry or prev[4]) else " "
            merged[key] = (bid, state["ch"], vnum, prev[3] + sep + txt, max(prev[4], poetry))
        state["vs"] = vnum

    def is_note_link(el: ET.Element) -> bool:
        t = (el.attrib.get("type") or "").lower()
        href = next((v for k, v in el.attrib.items() if k.lower().endswith("href")), "")
        return t == "note" or href.startswith("#n")

    def plain_no_notes(el: ET.Element, join_p: bool = False) -> str:
        parts: List[str] = []
        def rec(node: ET.Element) -> None:
            tg = local_tag(node.tag)
            if tg == "code" or (tg == "a" and is_note_link(node)):
                if node.tail:
                    parts.append(node.tail)
                return
            if tg in ("p", "empty-line") and join_p and parts:
                parts.append(" ")
            if node.text:
                parts.append(node.text)
            for c in node:
                rec(c)
            if node.tail:
                parts.append(node.tail)
        rec(el)
        return "".join(parts)

    def collect_para(el: ET.Element, buf: List[str]) -> None:
        tg = local_tag(el.tag)
        if tg == "code" or (tg == "a" and is_note_link(el)):
            if el.tail:
                buf.append(el.tail)
            return
        if tg in ("sup", "strong", "emphasis", "v"):
            inner = plain_no_notes(el)
            m = VERSE_MARKER_RE.match(inner)
            if m:
                vn = int(m.group(1))
                if 1 <= vn <= 250 and (tg in ("sup", "v") or is_plausible_verse(vn, state["vs"])):
                    buf.append(f"\x01{vn}\x02 ")
                else:
                    buf.append(inner)
            else:
                if el.text:
                    buf.append(el.text)
                for c in el:
                    collect_para(c, buf)
            if el.tail:
                buf.append(el.tail)
            return
        if el.text:
            buf.append(el.text)
        for c in el:
            collect_para(c, buf)
        if el.tail:
            buf.append(el.tail)

    def handle_header(raw: str, is_subtitle: bool) -> None:
        text = clean_text(raw)
        if not text or normalize_title(text) in NON_BOOK_HEADERS:
            return
        nt = normalize_title(text)
        if not is_subtitle and any(h in nt for h in BOOK_HINT_WORDS) and not nt.startswith("псалом "):
            bid = find_book_by_title(text)
            if bid:
                switch_book(bid)
                return
        if is_subtitle:
            bid = find_exact_book(text, min_len=5)
            if bid and bid != state["book"]:
                switch_book(bid)
                return
        ch = extract_chapter(text)
        if ch and state["book"]:
            state["ch"] = ch
            state["vs"] = 0
            return
        if not is_subtitle:
            bid = find_book_by_title(text)
            if bid:
                switch_book(bid)

    def process_para(raw_buf: str, poetry: int) -> None:
        trimmed = raw_buf.strip()
        if not trimmed:
            return
        markers = list(INLINE_TOKEN_RE.finditer(trimmed))
        if markers:
            if not state["book"]:
                return
            before = clean_text(trimmed[:markers[0].start()])
            if before and state["vs"] > 0 and state["ch"] > 0:
                append_verse(state["vs"], before, poetry)
            for idx, m in enumerate(markers):
                vn = int(m.group(1))
                end = markers[idx + 1].start() if idx + 1 < len(markers) else len(trimmed)
                body = clean_text(trimmed[m.end():end])
                if body:
                    append_verse(vn, body, poetry)
                else:
                    state["vs"] = vn
            return
        plain = clean_text(trimmed)
        if not plain:
            return
        if state["book"] is None and plain.startswith("[") and len(plain) < 70:
            return
        if 10 <= len(plain) <= 70 and not plain.endswith(",") and not plain.startswith("["):
            eb = find_exact_book(plain, min_len=8)
            if eb and eb != state["book"]:
                switch_book(eb)
                return
        if not state["book"]:
            return
        if len(plain) <= 25:
            ch = extract_chapter(plain)
            if ch and (ch == state["ch"] + 1 or state["ch"] == 0 or "глава" in plain.lower() or "псалом" in plain.lower()):
                state["ch"] = ch
                state["vs"] = 0
                return
        pm = LEADING_PUNCT_RE.match(plain)
        if pm:
            vn = int(pm.group(1) or pm.group(2))
            if 1 <= vn <= 250 and is_plausible_verse(vn, state["vs"]):
                append_verse(vn, pm.group(3), poetry)
                return
        sm = LEADING_SPACE_RE.match(plain)
        if sm:
            vn = int(sm.group(1))
            if 1 <= vn <= 250 and is_plausible_verse(vn, state["vs"]):
                append_verse(vn, sm.group(2), poetry)
                return
        if state["vs"] > 0 and state["ch"] > 0:
            append_verse(state["vs"], plain, poetry)

    def walk(el: ET.Element, in_poem: bool) -> None:
        tg = local_tag(el.tag)
        if tg in ("description", "code"):
            return
        if tg == "body" and (el.attrib.get("name") or "").lower() in ("notes", "comments"):
            return
        if tg == "title":
            handle_header(plain_no_notes(el, join_p=True), is_subtitle=False)
            return
        if tg == "subtitle":
            handle_header(plain_no_notes(el, join_p=True), is_subtitle=True)
            return
        if tg == "poem":
            for c in el:
                walk(c, in_poem=True)
            return
        if tg in ("p", "v"):
            buf: List[str] = []
            if el.text:
                buf.append(el.text)
            for c in el:
                collect_para(c, buf)
            process_para("".join(buf), poetry=1 if (in_poem or tg == "v") else 0)
            return
        for c in el:
            walk(c, in_poem=in_poem)

    for child in root:
        if local_tag(child.tag) == "body":
            walk(child, in_poem=False)

    sorted_keys = sorted(merged.keys())
    verses_out = []
    book_ch: Dict[int, set] = {}
    book_cnt: Dict[int, int] = {}
    book_first: Dict[int, int] = {}
    for k in sorted_keys:
        bid, ch, vs, txt, po = merged[k]
        verses_out.append([k, bid, ch, vs, txt, po])
        book_ch.setdefault(bid, set()).add(ch)
        book_cnt[bid] = book_cnt.get(bid, 0) + 1
        book_first.setdefault(bid, k)

    books_out = []
    for meta in BOOKS_META:
        bid, name, short, test, canon, _, _ = meta
        vc = book_cnt.get(bid, 0)
        if vc > 0:
            books_out.append([bid, name, short, test, canon, len(book_ch[bid]), vc, book_first[bid]])

    return {"books": books_out, "verses": verses_out}


def build_crossrefs_binary(data_dir: str, out_bin: str, out_meta: str) -> None:
    src_file = ""
    if os.path.isdir(data_dir):
        cands = []
        for fn in sorted(os.listdir(data_dir)):
            low = fn.lower()
            if low.startswith("readme"):
                continue
            if low.endswith((".tsv", ".txt", ".csv")):
                cands.append(os.path.join(data_dir, fn))
        if cands:
            src_file = cands[0]

    edges: Dict[Tuple[int, int], int] = {}
    is_demo = True
    src_name = "Встроенный демонстрационный набор"

    if src_file:
        import csv
        lines = bc.detect_encoding_and_read_lines(src_file)
        delim = bc.detect_delimiter(lines)
        reader = csv.reader((ln for ln in lines if ln.strip() and not ln.strip().startswith("#")), delimiter=delim)
        rows_read = 0
        for row in reader:
            if len(row) < 2:
                continue
            if rows_read == 0 and any(k in row[0].strip().lower() for k in ("from", "verse", "source")):
                continue
            rows_read += 1
            fk = bc.parse_single_ref(row[0], apply_psalm_shift=True)
            if fk is None:
                continue
            weight = 1
            if len(row) >= 3 and row[2].strip():
                try:
                    wv = int(float(row[2].strip()))
                except ValueError:
                    wv = 1
                if wv < 1:
                    continue
                weight = max(1, wv)
            targets = row[1].split(";") if delim != ";" else [row[1]]
            for rt in targets:
                tk = bc.parse_single_ref(rt, apply_psalm_shift=True)
                if tk is None or tk == fk:
                    continue
                pair = (fk, tk) if fk < tk else (tk, fk)
                prev = edges.get(pair)
                if prev is None or weight > prev:
                    edges[pair] = weight
        if edges:
            is_demo = False
            src_name = os.path.basename(src_file)

    if not edges:
        for b1, c1, v1, b2, c2, v2, w in DEMO_EDGES:
            a, b = make_key(b1, c1, v1), make_key(b2, c2, v2)
            pair = (a, b) if a < b else (b, a)
            edges[pair] = w

    sorted_edges = sorted(edges.items(), key=lambda kv: -kv[1])
    verses_set = set()
    with open(out_bin, "wb") as f:
        for (a, b), w in sorted_edges:
            f.write(struct.pack("<iii", a, b, w))
            verses_set.add(a)
            verses_set.add(b)

    meta = {
        "isDemo": is_demo,
        "totalRefs": len(sorted_edges),
        "totalVerses": len(verses_set),
        "sourceName": src_name,
        "psalmScheme": "synodal_lxx",
        "builtAt": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M UTC"),
    }
    with open(out_meta, "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False)
    print(f"Cross-refs: {len(sorted_edges)} edges, {len(verses_set)} verses -> {os.path.getsize(out_bin) / 1048576:.2f} MB")


def write_icon_png(path: str, size: int) -> None:
    """Генерирует красивую PNG-иконку (нужна iPhone для ярлыка на экране «Домой»)."""
    pixels = bytearray(size * size * 4)
    cx_bg, cy_bg = size * 0.5, size * 0.42
    inv_r = 1.0 / (size * 0.55)
    for y in range(size):
        row_off = y * size * 4
        dy = y - cy_bg
        for x in range(size):
            d = math.hypot(x - cx_bg, dy) * inv_r
            g = (1.0 - d) * (1.0 - d) if d < 1.0 else 0.0
            i = row_off + x * 4
            pixels[i] = min(255, int(11 + g * 16))
            pixels[i + 1] = min(255, int(14 + g * 32))
            pixels[i + 2] = min(255, int(23 + g * 62))
            pixels[i + 3] = 255

    def blend(x: int, y: int, r: int, g: int, b: int, a: float) -> None:
        if 0 <= x < size and 0 <= y < size and a > 0.0:
            a = min(1.0, a)
            i = (y * size + x) * 4
            inv = 1.0 - a
            pixels[i] = int(pixels[i] * inv + r * a)
            pixels[i + 1] = int(pixels[i + 1] * inv + g * a)
            pixels[i + 2] = int(pixels[i + 2] * inv + b * a)

    def draw_arc(rx: float, ry: float, cy: float, thick: float, rgb: Tuple[int, int, int], alpha: float) -> None:
        cx = size * 0.5
        steps = max(240, int(size * 3.0))
        half_t = thick * 0.5
        pad = int(math.ceil(half_t + 1.5))
        for k in range(steps + 1):
            t = math.pi * (k / steps)
            ax = cx + rx * math.cos(t)
            ay = cy - ry * math.sin(t)
            ix, iy = int(ax), int(ay)
            for oy in range(-pad, pad + 1):
                py = iy + oy
                dy = py - ay
                for ox in range(-pad, pad + 1):
                    px = ix + ox
                    d = math.hypot(px - ax, dy)
                    if d < half_t + 1.0:
                        aa = max(0.0, min(1.0, half_t + 0.5 - d))
                        blend(px, py, rgb[0], rgb[1], rgb[2], aa * alpha)

    s = size / 108.0
    draw_arc(30 * s, 21 * s, 43 * s, 2.7 * s, (79, 195, 247), 0.90)
    draw_arc(22 * s, 14.5 * s, 43 * s, 2.2 * s, (206, 147, 216), 0.85)

    for y in range(int(40 * s), int(86 * s)):
        v = y / s
        for x in range(int(20 * s), int(88 * s)):
            u = x / s
            if 24.0 <= u <= 84.0:
                dx = abs(u - 54.0) / 30.0
                wave = -3.0 * math.sin(dx * math.pi) + 1.2 * dx
                p_top = 44.0 + wave
                p_bot = 78.0 + wave
                if p_top <= v <= p_bot:
                    if abs(u - 54.0) < 0.7:
                        blend(x, y, 140, 107, 35, 1.0)
                    elif u < 54.0:
                        blend(x, y, 245, 230, 196, 1.0)
                    else:
                        blend(x, y, 232, 212, 162, 1.0)
                elif p_bot < v <= p_bot + 4.8:
                    blend(x, y, 201, 154, 59, 1.0)
            elif 21.0 <= u < 24.0 or 84.0 < u <= 87.0:
                if 46.5 <= v <= 82.5:
                    blend(x, y, 201, 154, 59, 1.0)

    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    raw = bytearray()
    for y in range(size):
        raw.append(0)
        raw.extend(pixels[y * size * 4:(y + 1) * size * 4])
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 6)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def main() -> None:
    web_src = os.path.join(REPO_ROOT, "web")
    dist_dir = os.path.join(REPO_ROOT, "web_dist")
    if os.path.exists(dist_dir):
        shutil.rmtree(dist_dir)
    if os.path.isdir(web_src):
        shutil.copytree(web_src, dist_dir)
    else:
        os.makedirs(dist_dir, exist_ok=True)

    data_out = os.path.join(dist_dir, "data")
    os.makedirs(data_out, exist_ok=True)

    # 1. Ищем bible.fb2 в репозитории
    fb2_path = ""
    assets_dir = os.path.join(REPO_ROOT, "app", "src", "main", "assets")
    candidate = os.path.join(assets_dir, "bible.fb2")
    if os.path.isfile(candidate):
        fb2_path = candidate
    elif os.path.isdir(assets_dir):
        for fn in sorted(os.listdir(assets_dir)):
            if fn.lower().endswith(".fb2"):
                fb2_path = os.path.join(assets_dir, fn)
                break

    bible_json = os.path.join(data_out, "bible.json")
    if fb2_path:
        print(f"Parsing FB2: {fb2_path}")
        bible_data = parse_fb2_to_dict(fb2_path)
        with open(bible_json, "w", encoding="utf-8") as f:
            json.dump(bible_data, f, ensure_ascii=False, separators=(",", ":"))
        print(f"Bible: {len(bible_data['books'])} books, {len(bible_data['verses'])} verses -> {os.path.getsize(bible_json) / 1048576:.2f} MB")
    else:
        print("WARNING: bible.fb2 not found, writing empty placeholder")
        with open(bible_json, "w", encoding="utf-8") as f:
            json.dump({"books": [], "verses": []}, f)

    # 2. Перекрёстные ссылки -> компактный бинарник
    build_crossrefs_binary(
        os.path.join(REPO_ROOT, "data"),
        os.path.join(data_out, "crossrefs.bin"),
        os.path.join(data_out, "crossrefs_meta.json"),
    )

    # 3. PNG-иконки для iPhone Home Screen
    write_icon_png(os.path.join(dist_dir, "apple-touch-icon.png"), 180)
    write_icon_png(os.path.join(dist_dir, "icon-192.png"), 192)
    write_icon_png(os.path.join(dist_dir, "icon-512.png"), 512)

    # 4. Подставляем свежую версию кэша в Service Worker
    sw_path = os.path.join(dist_dir, "sw.js")
    if os.path.isfile(sw_path):
        ver = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%d%H%M%S")
        with open(sw_path, "r", encoding="utf-8") as f:
            sw_txt = f.read()
        with open(sw_path, "w", encoding="utf-8") as f:
            f.write(sw_txt.replace("__CACHE_VERSION__", ver))

    # 5. .nojekyll чтобы GitHub Pages не трогал файлы
    with open(os.path.join(dist_dir, ".nojekyll"), "w", encoding="utf-8") as f:
        f.write("")

    print("web_dist ready!")


if __name__ == "__main__":
    main()
