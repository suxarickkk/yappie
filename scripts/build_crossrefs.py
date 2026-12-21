#!/usr/bin/env python3
"""
Конвертер базы перекрёстных ссылок (OpenBible.info TSV, TSK TSV/CSV)
в компактную SQLite-базу app/src/main/assets/crossrefs.db для Android-приложения.

Запуск вручную (если нужно):
    python3 scripts/build_crossrefs.py data/cross_references.txt app/src/main/assets/crossrefs.db

Зависимости: только стандартная библиотека Python 3 (ничего доустанавливать не нужно).
"""

import argparse
import csv
import datetime
import os
import re
import sqlite3
import sys
from collections import Counter
from typing import Dict, List, Optional, Tuple


# ==============================================================================
# 1. КОДИРОВАНИЕ КЛЮЧА СТИХА (должно совпадать с Kotlin-кодом приложения!)
#    verse_key = book_id * 1_000_000 + chapter * 1_000 + verse
# ==============================================================================
def make_key(book_id: int, chapter: int, verse: int) -> int:
    return book_id * 1_000_000 + chapter * 1_000 + verse


# ==============================================================================
# 2. ТАБЛИЦА СООТВЕТСТВИЯ КНИГ: OSIS -> синодальный book_id (1..77)
#    Ветхий Завет: 1..50 (39 канонических + 11 неканонических)
#    Новый Завет: 51..77 (27 книг в синодальном порядке: Деян -> Соборные -> Павла -> Откр)
# ==============================================================================
OSIS_TO_BOOK_ID: Dict[str, int] = {
    # Ветхий Завет (50 книг)
    "Gen": 1,     # Бытие
    "Exod": 2,    # Исход
    "Lev": 3,     # Левит
    "Num": 4,     # Числа
    "Deut": 5,    # Второзаконие
    "Josh": 6,    # Иисус Навин
    "Judg": 7,    # Судей
    "Ruth": 8,    # Руфь
    "1Sam": 9,    # 1 Царств (в западной нумерации 1 Samuel)
    "2Sam": 10,   # 2 Царств (2 Samuel)
    "1Kgs": 11,   # 3 Царств (1 Kings)
    "2Kgs": 12,   # 4 Царств (2 Kings)
    "1Chr": 13,   # 1 Паралипоменон
    "2Chr": 14,   # 2 Паралипоменон
    "Ezra": 15,   # 1 Ездры (Ezra)
    "Neh": 16,    # Неемия
    "1Esd": 17,   # 2 Ездры* (неканоническая)
    "Tob": 18,    # Товит* (неканоническая)
    "Jdt": 19,    # Иудифь* (неканоническая)
    "Esth": 20,   # Есфирь
    "Job": 21,    # Иов
    "Ps": 22,     # Псалтирь
    "Prov": 23,   # Притчи
    "Eccl": 24,   # Екклесиаст
    "Song": 25,   # Песнь Песней
    "Wis": 26,    # Премудрость Соломона* (неканоническая)
    "Sir": 27,    # Премудрость Иисуса, сына Сирахова* (неканоническая)
    "Isa": 28,    # Исаия
    "Jer": 29,    # Иеремия
    "Lam": 30,    # Плач Иеремии
    "EpJer": 31,  # Послание Иеремии* (неканоническая)
    "Bar": 32,    # Варух* (неканоническая)
    "Ezek": 33,   # Иезекииль
    "Dan": 34,    # Даниил
    "Hos": 35,    # Осия
    "Joel": 36,   # Иоиль
    "Amos": 37,   # Амос
    "Obad": 38,   # Авдий
    "Jonah": 39,  # Иона
    "Mic": 40,    # Михей
    "Nah": 41,    # Наум
    "Hab": 42,    # Аввакум
    "Zeph": 43,   # Софония
    "Hag": 44,    # Аггей
    "Zech": 45,   # Захария
    "Mal": 46,    # Малахия
    "1Macc": 47,  # 1 Маккавейская* (неканоническая)
    "2Macc": 48,  # 2 Маккавейская* (неканоническая)
    "3Macc": 49,  # 3 Маккавейская* (неканоническая)
    "2Esd": 50,   # 3 Ездры* (неканоническая)
    # Новый Завет (27 книг — порядок синодального перевода)
    "Matt": 51,   # От Матфея
    "Mark": 52,   # От Марка
    "Luke": 53,   # От Луки
    "John": 54,   # От Иоанна
    "Acts": 55,   # Деяния
    "Jas": 56,    # Иакова
    "1Pet": 57,   # 1 Петра
    "2Pet": 58,   # 2 Петра
    "1John": 59,  # 1 Иоанна
    "2John": 60,  # 2 Иоанна
    "3John": 61,  # 3 Иоанна
    "Jude": 62,   # Иуды
    "Rom": 63,    # Римлянам
    "1Cor": 64,   # 1 Коринфянам
    "2Cor": 65,   # 2 Коринфянам
    "Gal": 66,    # Галатам
    "Eph": 67,    # Ефесянам
    "Phil": 68,   # Филиппийцам
    "Col": 69,    # Колоссянам
    "1Thess": 70, # 1 Фессалоникийцам
    "2Thess": 71, # 2 Фессалоникийцам
    "1Tim": 72,   # 1 Тимофею
    "2Tim": 73,   # 2 Тимофею
    "Titus": 74,  # Титу
    "Phlm": 75,   # Филимону
    "Heb": 76,    # Евреям
    "Rev": 77,    # Откровение
}

# Дополнительные сокращения (OpenBible, TSK, USFM, полные английские имена)
RAW_ALIASES: Dict[str, int] = {
    "gen": 1, "ge": 1, "gn": 1, "genesis": 1,
    "exod": 2, "exo": 2, "ex": 2, "exodus": 2,
    "lev": 3, "le": 3, "lv": 3, "leviticus": 3,
    "num": 4, "nu": 4, "nm": 4, "numbers": 4,
    "deut": 5, "deu": 5, "dt": 5, "deuteronomy": 5,
    "josh": 6, "jos": 6, "jsh": 6, "joshua": 6,
    "judg": 7, "jdg": 7, "jg": 7, "judges": 7,
    "ruth": 8, "rut": 8, "ru": 8,
    "1sam": 9, "1sa": 9, "1sm": 9, "1samuel": 9,
    "2sam": 10, "2sa": 10, "2sm": 10, "2samuel": 10,
    "1kgs": 11, "1ki": 11, "1kg": 11, "1kings": 11,
    "2kgs": 12, "2ki": 12, "2kg": 12, "2kings": 12,
    "1chr": 13, "1ch": 13, "1chron": 13, "1chronicles": 13,
    "2chr": 14, "2ch": 14, "2chron": 14, "2chronicles": 14,
    "ezra": 15, "ezr": 15,
    "neh": 16, "ne": 16, "nehemiah": 16,
    "1esd": 17, "1esdras": 17,
    "tob": 18, "tobit": 18,
    "jdt": 19, "judith": 19,
    "esth": 20, "est": 20, "es": 20, "esther": 20,
    "job": 21, "jb": 21,
    "ps": 22, "psa": 22, "psm": 22, "pss": 22, "psalm": 22, "psalms": 22,
    "prov": 23, "pro": 23, "pr": 23, "prv": 23, "proverbs": 23,
    "eccl": 24, "ecc": 24, "ec": 24, "qoh": 24, "ecclesiastes": 24,
    "song": 25, "sos": 25, "sng": 25, "so": 25, "cant": 25, "songofsolomon": 25, "songofsongs": 25,
    "wis": 26, "wisdom": 26,
    "sir": 27, "ecclus": 27, "sirach": 27,
    "isa": 28, "is": 28, "isaiah": 28,
    "jer": 29, "je": 29, "jr": 29, "jeremiah": 29,
    "lam": 30, "la": 30, "lamentations": 30,
    "epjer": 31, "letjer": 31,
    "bar": 32, "baruch": 32,
    "ezek": 33, "eze": 33, "ezk": 33, "ezekiel": 33,
    "dan": 34, "da": 34, "dn": 34, "daniel": 34,
    "hos": 35, "ho": 35, "hosea": 35,
    "joel": 36, "joe": 36, "jl": 36, "jol": 36,
    "amos": 37, "amo": 37, "am": 37,
    "obad": 38, "oba": 38, "ob": 38, "obadiah": 38,
    "jonah": 39, "jon": 39, "jnh": 39,
    "mic": 40, "mi": 40, "micah": 40,
    "nah": 41, "na": 41, "nam": 41, "nahum": 41,
    "hab": 42, "hb": 42, "habakkuk": 42,
    "zeph": 43, "zep": 43, "zp": 43, "zephaniah": 43,
    "hag": 44, "hg": 44, "haggai": 44,
    "zech": 45, "zec": 45, "zc": 45, "zechariah": 45,
    "mal": 46, "ml": 46, "malachi": 46,
    "1macc": 47, "1mac": 47, "2macc": 48, "2mac": 48, "3macc": 49, "3mac": 49,
    "2esd": 50, "2esdras": 50,
    "matt": 51, "mat": 51, "mt": 51, "matthew": 51,
    "mark": 52, "mrk": 52, "mk": 52, "mr": 52,
    "luke": 53, "luk": 53, "lk": 53, "lu": 53,
    "john": 54, "jhn": 54, "jn": 54, "joh": 54,
    "acts": 55, "act": 55, "ac": 55,
    "jas": 56, "jam": 56, "jm": 56, "james": 56,
    "1pet": 57, "1pe": 57, "1pt": 57, "1peter": 57,
    "2pet": 58, "2pe": 58, "2pt": 58, "2peter": 58,
    "1john": 59, "1jn": 59, "1jhn": 59, "1jo": 59,
    "2john": 60, "2jn": 60, "2jhn": 60, "2jo": 60,
    "3john": 61, "3jn": 61, "3jhn": 61, "3jo": 61,
    "jude": 62, "jud": 62, "jde": 62,
    "rom": 63, "ro": 63, "rm": 63, "romans": 63,
    "1cor": 64, "1co": 64, "1corinthians": 64,
    "2cor": 65, "2co": 65, "2corinthians": 65,
    "gal": 66, "ga": 66, "galatians": 66,
    "eph": 67, "ep": 67, "ephesians": 67,
    "phil": 68, "php": 68, "pp": 68, "philippians": 68,
    "col": 69, "co": 69, "colossians": 69,
    "1thess": 70, "1ths": 70, "1th": 70, "1thessalonians": 70,
    "2thess": 71, "2ths": 71, "2th": 71, "2thessalonians": 71,
    "1tim": 72, "1ti": 72, "1tm": 72, "1timothy": 72,
    "2tim": 73, "2ti": 73, "2tm": 73, "2timothy": 73,
    "titus": 74, "tit": 74, "ti": 74,
    "phlm": 75, "phm": 75, "philem": 75, "philemon": 75,
    "heb": 76, "he": 76, "hebrews": 76,
    "rev": 77, "re": 77, "rv": 77, "apoc": 77, "revelation": 77,
}

BOOK_LOOKUP: Dict[str, int] = {k.lower(): v for k, v in OSIS_TO_BOOK_ID.items()}
BOOK_LOOKUP.update(RAW_ALIASES)

# ==============================================================================
# 3. ТАБЛИЦА СМЕЩЕНИЯ НУМЕРАЦИИ ПСАЛМОВ:
#    Масоретская / протестантская (OpenBible, TSK, KJV, ESV)
#    -> Синодальная / Септуагинта (LXX)
#
#    MT 1–8      -> Synodal 1–8     (без изменений)
#    MT 9        -> Synodal 9       (без изменений)
#    MT 10       -> Synodal 9:22+   (глава - 1, стих + 21)
#    MT 11–113   -> Synodal 10–112  (глава - 1)
#    MT 114      -> Synodal 113:1–8 (глава - 1)
#    MT 115      -> Synodal 113:9+  (глава - 2, стих + 8)
#    MT 116:1–9  -> Synodal 114:1–9 (глава - 2)
#    MT 116:10+  -> Synodal 115:1+  (глава - 1, стих - 9)
#    MT 117–146  -> Synodal 116–145 (глава - 1)
#    MT 147:1–11 -> Synodal 146:1–11 (глава - 1)
#    MT 147:12+  -> Synodal 147:1+  (стих - 11)
#    MT 148–150  -> Synodal 148–150 (без изменений)
# ==============================================================================
MT_TO_SYNODAL_PSALM_RULES = [
    # (mt_ch_start, mt_ch_end, mt_v_start, mt_v_end, chapter_delta, verse_delta)
    (1,   8,   1, 999,  0,   0),
    (9,   9,   1, 999,  0,   0),
    (10,  10,  1, 999, -1,  21),
    (11,  113, 1, 999, -1,   0),
    (114, 114, 1, 999, -1,   0),
    (115, 115, 1, 999, -2,   8),
    (116, 116, 1,   9, -2,   0),
    (116, 116, 10, 999,-1,  -9),
    (117, 146, 1, 999, -1,   0),
    (147, 147, 1,  11, -1,   0),
    (147, 147, 12, 999, 0, -11),
    (148, 150, 1, 999,  0,   0),
]

# Необязательная поправка на надписания: в части изданий Синодальной Псалтири
# надписание считается стихом 1 (или 1–2), а в OpenBible/ESV надписание не нумеруется.
# Если в вашем bible.fb2, например, Пс 50:1 — это надписание, можно добавить сюда {50: 2}.
PSALM_SUPERSCRIPTION_SHIFT: Dict[int, int] = {}


def convert_psalm_mt_to_synodal(chapter: int, verse: int) -> Tuple[int, int]:
    syn_ch, syn_v = chapter, verse
    for ch_s, ch_e, v_s, v_e, d_ch, d_v in MT_TO_SYNODAL_PSALM_RULES:
        if ch_s <= chapter <= ch_e and v_s <= verse <= v_e:
            syn_ch = chapter + d_ch
            syn_v = verse + d_v
            break
    extra = PSALM_SUPERSCRIPTION_SHIFT.get(syn_ch, 0)
    return syn_ch, syn_v + extra


REF_RE = re.compile(r"^\s*([1-3]?\s*[A-Za-z]+)[.\s]+(\d+)[.:](\d+)\s*$")


def parse_single_ref(raw: str, apply_psalm_shift: bool) -> Optional[int]:
    """Разбирает ссылку вида 'Gen.1.1', 'Ps.22.1-Ps.22.2' или '1 Sa 1:1'."""
    token = raw.strip().strip('"').strip("'")
    if not token:
        return None
    # Если указан диапазон (например Isa.53.4-Isa.53.6), берём первый стих
    first_part = token.split("-")[0].strip()
    m = REF_RE.match(first_part)
    if not m:
        return None
    raw_book = re.sub(r"\s+", "", m.group(1)).lower()
    book_id = BOOK_LOOKUP.get(raw_book)
    if book_id is None:
        return None
    chapter = int(m.group(2))
    verse = int(m.group(3))
    if chapter <= 0 or chapter >= 1000 or verse <= 0 or verse >= 1000:
        return None
    if book_id == 22 and apply_psalm_shift:
        chapter, verse = convert_psalm_mt_to_synodal(chapter, verse)
    return make_key(book_id, chapter, verse)


def detect_encoding_and_read_lines(path: str) -> List[str]:
    with open(path, "rb") as f:
        data = f.read()
    for enc in ("utf-8-sig", "utf-8", "cp1251"):
        try:
            text = data.decode(enc)
            return text.splitlines()
        except UnicodeDecodeError:
            continue
    return data.decode("utf-8", errors="ignore").splitlines()


def detect_delimiter(lines: List[str]) -> str:
    for line in lines[:20]:
        s = line.strip()
        if not s or s.startswith("#"):
            continue
        if "\t" in s:
            return "\t"
        if ";" in s:
            return ";"
        if "," in s:
            return ","
    return "\t"


def build_database(input_path: str, output_path: str, min_votes: int, apply_psalm_shift: bool) -> None:
    lines = detect_encoding_and_read_lines(input_path)
    delimiter = detect_delimiter(lines)

    edges: Dict[Tuple[int, int], int] = {}
    rows_read = 0
    rows_skipped = 0

    reader = csv.reader(
        (ln for ln in lines if ln.strip() and not ln.strip().startswith("#")),
        delimiter=delimiter,
    )

    for row in reader:
        if len(row) < 2:
            rows_skipped += 1
            continue
        first_cell = row[0].strip().lower()
        if rows_read == 0 and ("from" in first_cell or "verse" in first_cell or "source" in first_cell):
            # Пропускаем строку заголовка (например: From Verse\tTo Verse\tVotes)
            continue
        rows_read += 1

        from_key = parse_single_ref(row[0], apply_psalm_shift)
        if from_key is None:
            rows_skipped += 1
            continue

        # Вес / релевантность (3-я колонка в OpenBible.info)
        weight = 1
        if len(row) >= 3:
            w_str = row[2].strip()
            if w_str:
                try:
                    w_val = int(float(w_str))
                except ValueError:
                    w_val = 1
                if w_val < min_votes:
                    rows_skipped += 1
                    continue
                weight = max(1, w_val)

        # Поддержка нескольких ссылок через ';' во второй колонке (встречается в TSK)
        raw_targets = row[1].split(";") if delimiter != ";" else [row[1]]
        for raw_to in raw_targets:
            to_key = parse_single_ref(raw_to, apply_psalm_shift)
            if to_key is None or to_key == from_key:
                continue
            pair = (from_key, to_key) if from_key < to_key else (to_key, from_key)
            prev = edges.get(pair)
            if prev is None or weight > prev:
                edges[pair] = weight

    if not edges:
        print("ОШИБКА: не удалось распознать ни одной ссылки в файле:", input_path, file=sys.stderr)
        sys.exit(1)

    os.makedirs(os.path.dirname(os.path.abspath(output_path)), exist_ok=True)
    if os.path.exists(output_path):
        os.remove(output_path)

    conn = sqlite3.connect(output_path)
    cur = conn.cursor()
    cur.execute("PRAGMA journal_mode = OFF;")
    cur.execute("PRAGMA synchronous = OFF;")
    cur.executescript(
        """
        CREATE TABLE cross_refs (
            from_key INTEGER NOT NULL,
            to_key   INTEGER NOT NULL,
            weight   INTEGER NOT NULL DEFAULT 1
        );
        CREATE TABLE ref_counts (
            verse_key INTEGER PRIMARY KEY,
            cnt       INTEGER NOT NULL
        );
        CREATE TABLE meta (
            key   TEXT PRIMARY KEY,
            value TEXT NOT NULL
        );
        """
    )

    counts: Counter = Counter()
    cur.executemany(
        "INSERT INTO cross_refs (from_key, to_key, weight) VALUES (?, ?, ?);",
        ((a, b, w) for (a, b), w in edges.items()),
    )
    for a, b in edges.keys():
        counts[a] += 1
        counts[b] += 1

    cur.executemany(
        "INSERT INTO ref_counts (verse_key, cnt) VALUES (?, ?);",
        counts.items(),
    )

    cur.execute("CREATE INDEX idx_cross_refs_from ON cross_refs (from_key, weight DESC);")
    cur.execute("CREATE INDEX idx_cross_refs_to ON cross_refs (to_key, weight DESC);")

    now_iso = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    meta_rows = [
        ("source_name", os.path.basename(input_path)),
        ("total_refs", str(len(edges))),
        ("total_verses", str(len(counts))),
        ("psalm_scheme", "synodal_lxx" if apply_psalm_shift else "as_is"),
        ("built_at", now_iso),
    ]
    cur.executemany("INSERT INTO meta (key, value) VALUES (?, ?);", meta_rows)

    conn.commit()
    cur.execute("ANALYZE;")
    cur.execute("VACUUM;")
    conn.close()

    size_mb = os.path.getsize(output_path) / (1024 * 1024)
    print(f"Готово! Создана база: {output_path} ({size_mb:.2f} МБ)")
    print(f"  Прочитано строк:          {rows_read}")
    print(f"  Уникальных связей:        {len(edges)}")
    print(f"  Стихов со ссылками:       {len(counts)}")
    print(f"  Пропущено строк:          {rows_skipped}")
    print(f"  Сдвиг нумерации Псалмов:  {'ДА (MT -> Синодальный)' if apply_psalm_shift else 'НЕТ'}")


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Конвертация перекрёстных ссылок Библии (TSV/CSV) в crossrefs.db"
    )
    parser.add_argument("input", help="Путь к исходному файлу (.txt / .tsv / .csv)")
    parser.add_argument("output", help="Путь к выходному файлу crossrefs.db")
    parser.add_argument(
        "--min-votes",
        type=int,
        default=1,
        help="Минимальный вес/Votes (по умолчанию 1; отрицательные и нулевые отсекаются)",
    )
    parser.add_argument(
        "--no-psalm-shift",
        action="store_true",
        help="Не пересчитывать номера Псалмов (если исходник уже в синодальной нумерации)",
    )
    args = parser.parse_args()
    build_database(args.input, args.output, args.min_votes, not args.no_psalm_shift)


if __name__ == "__main__":
    main()
