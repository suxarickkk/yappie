(function () {
  "use strict";

  const BOOKMARK_COLORS = [
    { name: "Золотой", color: "#E5B84B" },
    { name: "Голубой", color: "#4FB3E8" },
    { name: "Фиолетовый", color: "#B388EB" },
    { name: "Зелёный", color: "#56C288" },
    { name: "Розовый", color: "#EC7FA9" },
    { name: "Коралловый", color: "#EE7F65" }
  ];

  const THEMES = [
    { id: "dark", title: "Тёмная", bg: "#0D1018", fg: "#EAEEF6", sub: "#9AA4BA", bar: "#0D1018" },
    { id: "oled", title: "OLED", bg: "#000000", fg: "#EAEEF6", sub: "#9AA4BA", bar: "#000000" },
    { id: "light", title: "Светлая", bg: "#FAF9F6", fg: "#1E2026", sub: "#5F6575", bar: "#FAF9F6" },
    { id: "sepia", title: "Сепия", bg: "#F5ECDC", fg: "#3A2D1F", sub: "#6E5B45", bar: "#F5ECDC" }
  ];

  const BOOKS_META = [
    [1, "Бытие", "Быт", "OT", 1, 0, ["быт", "бытие", "первая книга моисеева", "первая книга моисея", "gen", "genesis"]],
    [2, "Исход", "Исх", "OT", 1, 0, ["исх", "исход", "вторая книга моисеева", "вторая книга моисея", "exod", "ex", "exodus"]],
    [3, "Левит", "Лев", "OT", 1, 0, ["лев", "левит", "третья книга моисеева", "третья книга моисея", "lev", "leviticus"]],
    [4, "Числа", "Чис", "OT", 1, 0, ["чис", "числ", "числа", "четвертая книга моисеева", "четвертая книга моисея", "num", "numbers"]],
    [5, "Второзаконие", "Втор", "OT", 1, 0, ["втор", "вт", "второзаконие", "пятая книга моисеева", "пятая книга моисея", "deut", "deu", "dt"]],
    [6, "Иисус Навин", "Нав", "OT", 1, 0, ["нав", "иис нав", "иисус навин", "книга иисуса навина", "иисуса навина", "josh", "jos"]],
    [7, "Судьи", "Суд", "OT", 1, 0, ["суд", "судей", "судьи", "книга судей", "judg", "jdg"]],
    [8, "Руфь", "Руф", "OT", 1, 0, ["руф", "руфь", "книга руфь", "книга руфи", "ruth", "ru"]],
    [9, "1 Царств", "1 Цар", "OT", 1, 0, ["1 цар", "1 царств", "1 книга царств", "1 царей", "1sam", "1sa"]],
    [10, "2 Царств", "2 Цар", "OT", 1, 0, ["2 цар", "2 царств", "2 книга царств", "2 царей", "2sam", "2sa"]],
    [11, "3 Царств", "3 Цар", "OT", 1, 0, ["3 цар", "3 царств", "3 книга царств", "1kgs", "1ki"]],
    [12, "4 Царств", "4 Цар", "OT", 1, 0, ["4 цар", "4 царств", "4 книга царств", "2kgs", "2ki"]],
    [13, "1 Паралипоменон", "1 Пар", "OT", 1, 0, ["1 пар", "1 паралипоменон", "1 книга паралипоменон", "1chr", "1ch"]],
    [14, "2 Паралипоменон", "2 Пар", "OT", 1, 0, ["2 пар", "2 паралипоменон", "2 книга паралипоменон", "2chr", "2ch"]],
    [15, "1 Ездры", "1 Езд", "OT", 1, 0, ["1 езд", "1 ездр", "1 ездры", "1 книга ездры", "ездра", "ezra", "ezr"]],
    [16, "Неемия", "Неем", "OT", 1, 0, ["неем", "неемия", "неемии", "книга неемии", "neh", "ne"]],
    [17, "2 Ездры", "2 Езд", "OT", 0, 0, ["2 езд", "2 ездр", "2 ездры", "2 книга ездры", "1esd"]],
    [18, "Товит", "Тов", "OT", 0, 0, ["тов", "товит", "товита", "книга товита", "tob", "tobit"]],
    [19, "Иудифь", "Иудф", "OT", 0, 0, ["иудф", "иудиф", "иудифь", "иудифи", "книга иудифи", "jdt", "judith"]],
    [20, "Есфирь", "Есф", "OT", 1, 0, ["есф", "есфирь", "есфири", "книга есфири", "esth", "est"]],
    [21, "Иов", "Иов", "OT", 1, 0, ["иов", "иова", "книга иова", "job", "jb"]],
    [22, "Псалтирь", "Пс", "OT", 1, 0, ["пс", "псалт", "псалтирь", "псалтырь", "псалмы", "псалмов", "ps", "psa", "psalm"]],
    [23, "Притчи", "Притч", "OT", 1, 0, ["притч", "прит", "притчи", "притчи соломона", "prov", "pr"]],
    [24, "Екклесиаст", "Еккл", "OT", 1, 0, ["еккл", "эккл", "ек", "екклесиаст", "екклезиаст", "eccl", "ecc"]],
    [25, "Песнь Песней", "Песн", "OT", 1, 0, ["песн", "песнь", "песня", "песнь песней", "песня песней", "song", "sos"]],
    [26, "Премудрость Соломона", "Прем", "OT", 0, 0, ["прем", "премудрость соломона", "wis", "wisdom"]],
    [27, "Премудрость Иисуса, сына Сирахова", "Сир", "OT", 0, 0, ["сир", "сирах", "сираха", "премудрость иисуса сына сирахова", "sir"]],
    [28, "Исаия", "Ис", "OT", 1, 0, ["ис", "исаия", "исаии", "исаи", "исайя", "исайи", "исай", "исая", "книга пророка исаии", "книга пророка исайи", "isa", "isaiah"]],
    [29, "Иеремия", "Иер", "OT", 1, 0, ["иер", "иерем", "иеремия", "иеремии", "иеремьи", "книга пророка иеремии", "jer"]],
    [30, "Плач Иеремии", "Плач", "OT", 1, 0, ["плач", "плач иер", "плач иеремии", "lam"]],
    [31, "Послание Иеремии", "Посл Иер", "OT", 0, 0, ["посл иер", "послание иеремии", "epjer"]],
    [32, "Варух", "Вар", "OT", 0, 0, ["вар", "варух", "варуха", "книга пророка варуха", "bar"]],
    [33, "Иезекииль", "Иез", "OT", 1, 0, ["иез", "иезек", "иезекииль", "иезекииля", "иезекиль", "книга пророка иезекииля", "ezek"]],
    [34, "Даниил", "Дан", "OT", 1, 0, ["дан", "даниил", "даниила", "книга пророка даниила", "dan"]],
    [35, "Осия", "Ос", "OT", 1, 0, ["ос", "осия", "осии", "книга пророка осии", "hos"]],
    [36, "Иоиль", "Иоил", "OT", 1, 0, ["иоил", "иоиль", "иоиля", "книга пророка иоиля", "joel"]],
    [37, "Амос", "Ам", "OT", 1, 0, ["ам", "амос", "амоса", "книга пророка амоса", "amos"]],
    [38, "Авдий", "Авд", "OT", 1, 1, ["авд", "авдий", "авдия", "книга пророка авдия", "obad"]],
    [39, "Иона", "Ион", "OT", 1, 0, ["ион", "иона", "ионы", "книга пророка ионы", "jonah"]],
    [40, "Михей", "Мих", "OT", 1, 0, ["мих", "михей", "михея", "книга пророка михея", "mic"]],
    [41, "Наум", "Наум", "OT", 1, 0, ["наум", "наума", "книга пророка наума", "nah"]],
    [42, "Аввакум", "Авв", "OT", 1, 0, ["авв", "ав", "аввакум", "аввакума", "книга пророка аввакума", "hab"]],
    [43, "Софония", "Соф", "OT", 1, 0, ["соф", "софония", "софонии", "книга пророка софонии", "zeph"]],
    [44, "Аггей", "Агг", "OT", 1, 0, ["агг", "аг", "аггей", "аггея", "книга пророка аггея", "hag"]],
    [45, "Захария", "Зах", "OT", 1, 0, ["зах", "захария", "захарии", "книга пророка захарии", "zech"]],
    [46, "Малахия", "Мал", "OT", 1, 0, ["мал", "малахия", "малахии", "книга пророка малахии", "mal"]],
    [47, "1 Маккавейская", "1 Мак", "OT", 0, 0, ["1 мак", "1 макк", "1 маккавейская", "1 книга маккавейская", "1macc"]],
    [48, "2 Маккавейская", "2 Мак", "OT", 0, 0, ["2 мак", "2 макк", "2 маккавейская", "2 книга маккавейская", "2macc"]],
    [49, "3 Маккавейская", "3 Мак", "OT", 0, 0, ["3 мак", "3 макк", "3 маккавейская", "3 книга маккавейская", "3macc"]],
    [50, "3 Ездры", "3 Езд", "OT", 0, 0, ["3 езд", "3 ездр", "3 ездры", "3 книга ездры", "2esd"]],
    [51, "От Матфея", "Мф", "NT", 1, 0, ["мф", "матф", "мат", "матфей", "матфея", "от матфея", "евангелие от матфея", "matt", "mt"]],
    [52, "От Марка", "Мк", "NT", 1, 0, ["мк", "мар", "марк", "марка", "от марка", "евангелие от марка", "mark", "mk"]],
    [53, "От Луки", "Лк", "NT", 1, 0, ["лк", "лук", "лука", "луки", "от луки", "евангелие от луки", "luke", "lk"]],
    [54, "От Иоанна", "Ин", "NT", 1, 0, ["ин", "иоанн", "от иоанна", "евангелие от иоанна", "john", "jn"]],
    [55, "Деяния", "Деян", "NT", 1, 0, ["деян", "деяния", "деяния апостолов", "acts"]],
    [56, "Иакова", "Иак", "NT", 1, 0, ["иак", "иаков", "иакова", "послание иакова", "jas"]],
    [57, "1 Петра", "1 Пет", "NT", 1, 0, ["1 пет", "1 петр", "1 петра", "1 послание петра", "1pet"]],
    [58, "2 Петра", "2 Пет", "NT", 1, 0, ["2 пет", "2 петр", "2 петра", "2 послание петра", "2pet"]],
    [59, "1 Иоанна", "1 Ин", "NT", 1, 0, ["1 ин", "1 иоан", "1 иоанна", "1 послание иоанна", "1john", "1jn"]],
    [60, "2 Иоанна", "2 Ин", "NT", 1, 1, ["2 ин", "2 иоан", "2 иоанна", "2 послание иоанна", "2john", "2jn"]],
    [61, "3 Иоанна", "3 Ин", "NT", 1, 1, ["3 ин", "3 иоан", "3 иоанна", "3 послание иоанна", "3john", "3jn"]],
    [62, "Иуды", "Иуд", "NT", 1, 1, ["иуд", "иуда", "иуды", "послание иуды", "jude"]],
    [63, "Римлянам", "Рим", "NT", 1, 0, ["рим", "римл", "римлянам", "к римлянам", "послание к римлянам", "rom"]],
    [64, "1 Коринфянам", "1 Кор", "NT", 1, 0, ["1 кор", "1 коринфянам", "1 послание к коринфянам", "1cor"]],
    [65, "2 Коринфянам", "2 Кор", "NT", 1, 0, ["2 кор", "2 коринфянам", "2 послание к коринфянам", "2cor"]],
    [66, "Галатам", "Гал", "NT", 1, 0, ["гал", "галатам", "к галатам", "послание к галатам", "gal"]],
    [67, "Ефесянам", "Еф", "NT", 1, 0, ["еф", "ефес", "ефесянам", "к ефесянам", "послание к ефесянам", "eph"]],
    [68, "Филиппийцам", "Флп", "NT", 1, 0, ["флп", "фил", "филип", "филиппийцам", "послание к филиппийцам", "phil"]],
    [69, "Колоссянам", "Кол", "NT", 1, 0, ["кол", "колос", "колоссянам", "послание к колоссянам", "col"]],
    [70, "1 Фессалоникийцам", "1 Фес", "NT", 1, 0, ["1 фес", "1 фесс", "1 сол", "1 фессалоникийцам", "1 солунянам", "1thess"]],
    [71, "2 Фессалоникийцам", "2 Фес", "NT", 1, 0, ["2 фес", "2 фесс", "2 сол", "2 фессалоникийцам", "2 солунянам", "2thess"]],
    [72, "1 Тимофею", "1 Тим", "NT", 1, 0, ["1 тим", "1 тимофею", "1 послание к тимофею", "1tim"]],
    [73, "2 Тимофею", "2 Тим", "NT", 1, 0, ["2 тим", "2 тимофею", "2 послание к тимофею", "2tim"]],
    [74, "Титу", "Тит", "NT", 1, 0, ["тит", "титу", "к титу", "послание к титу", "titus"]],
    [75, "Филимону", "Флм", "NT", 1, 1, ["флм", "филим", "филимону", "послание к филимону", "phlm"]],
    [76, "Евреям", "Евр", "NT", 1, 0, ["евр", "евреям", "к евреям", "послание к евреям", "heb"]],
    [77, "Откровение", "Откр", "NT", 1, 0, ["откр", "отк", "апок", "откровение", "апокалипсис", "rev"]]
  ];

  const BOOK_META_BY_ID = new Map(BOOKS_META.map((b) => [b[0], b]));
  const NON_BOOK_HEADERS = new Set([
    "ветхий завет", "новый завет", "книги ветхого завета", "книги нового завета",
    "пятикнижие", "неканонические книги", "книги исторические", "книги учительные",
    "книги пророческие", "соборные послания", "послания павла", "святое евангелие",
    "оглавление", "примечания", "предисловие", "от переводчика", "содержание"
  ]);

  const LEADING_BRACKET_RE = /^\s*\[([^\]]+)\]\s*/;
  const INVIS_RE = /[\u0300-\u0308\u00AD\u200B-\u200D\uFEFF]/g;

  function makeKey(b, c, v) { return b * 1000000 + c * 1000 + v; }
  function keyBook(k) { return (k / 1000000) | 0; }
  function keyChapter(k) { return ((k % 1000000) / 1000) | 0; }
  function keyVerse(k) { return k % 1000; }

  function normSearch(s) {
    return String(s).toLowerCase().replace(INVIS_RE, "").replace(/ё/g, "е").replace(/\u00A0/g, " ").replace(/\s+/g, " ").trim();
  }

  function normTitle(raw) {
    const withoutBr = String(raw).replace(LEADING_BRACKET_RE, "");
    let s = withoutBr.trim() ? withoutBr : String(raw);
    s = s.toLowerCase().replace(INVIS_RE, "")
      .replace(/ё/g, "е").replace(/і/g, "и").replace(/ї/g, "и")
      .replace(/ѣ/g, "е").replace(/ѳ/g, "ф").replace(/ѵ/g, "и")
      .replace(/\u00A0/g, " ")
      .replace(/([а-я])i/g, "$1и").replace(/i([а-я])/g, "и$1")
      .replace(/[.,;:!?"'«»()\[\]—–-]/g, " ");
    const out = [];
    const parts = s.split(" ");
    let wi = 0;
    for (let p of parts) {
      if (!p) continue;
      if (p.length >= 2 && p[0] >= "1" && p[0] <= "4" && /[а-яa-z]/.test(p[1])) {
        const rest = p.slice(1);
        if (rest === "я" || rest === "е" || rest === "й") { out.push(p[0]); wi++; continue; }
        out.push(p[0]);
        p = rest;
      }
      if ((p === "я" || p === "е" || p === "й") && out.length && "1234".includes(out[out.length - 1])) continue;
      if (wi === 0 && (p === "i" || p === "ii" || p === "iii" || p === "iv")) {
        out.push({ i: "1", ii: "2", iii: "3", iv: "4" }[p]);
      } else if (p === "первая" || p === "первое" || p === "первый") out.push("1");
      else if (p === "вторая" || p === "второе" || p === "второй") out.push("2");
      else if (p === "третья" || p === "третье" || p === "третий") out.push("3");
      else if (p === "четвертая" || p === "четвертое" || p === "четвертый") out.push("4");
      else if (p === "пятая" || p === "пятое" || p === "пятый") out.push("5");
      else if (p === "соборное" || p === "святого" || p === "св" || p === "апостола" || p === "ап") { /* skip */ }
      else {
        p = p.replace(/ъ+$/, "");
        if (p) out.push(p);
      }
      wi++;
    }
    return out.join(" ");
  }

  const ALIAS_MAP = new Map();
  const ORDERED_PATTERNS = [];
  for (const meta of BOOKS_META) {
    const [bid, name, short, , , , aliases] = meta;
    for (const a of [name, short, ...aliases]) {
      const n = normTitle(a);
      if (!ALIAS_MAP.has(n)) ALIAS_MAP.set(n, bid);
      const ns = n.replace(/\s+/g, "");
      if (!ALIAS_MAP.has(ns)) ALIAS_MAP.set(ns, bid);
    }
    for (const a of [name, ...aliases]) {
      const n = normTitle(a);
      if (n.length >= 4) ORDERED_PATTERNS.push([n, bid]);
    }
  }
  ORDERED_PATTERNS.sort((a, b) => b[0].length - a[0].length);

  function findBookByBracket(raw) {
    const m = LEADING_BRACKET_RE.exec(raw);
    if (!m) return null;
    const inner = m[1].toLowerCase().replace(INVIS_RE, "").replace(/ё/g, "е").replace(/[.\s]/g, "").trim();
    if (!inner) return null;
    if (ALIAS_MAP.has(inner)) return ALIAS_MAP.get(inner);
    if (inner.length >= 2 && "1234".includes(inner[0]) && /[а-яa-z]/.test(inner[1])) {
      const sp = inner[0] + " " + inner.slice(1);
      if (ALIAS_MAP.has(sp)) return ALIAS_MAP.get(sp);
    }
    return null;
  }

  function findExactBook(raw, minLen = 4) {
    const bb = findBookByBracket(raw);
    if (bb) return bb;
    const norm = normTitle(raw);
    if (norm.length < minLen || norm.length > 90 || NON_BOOK_HEADERS.has(norm)) return null;
    if (/^псалом\s+\d+/.test(norm) || /^глава\s+\d+/.test(norm)) return null;
    if (ALIAS_MAP.has(norm)) return ALIAS_MAP.get(norm);
    const ns = norm.replace(/\s+/g, "");
    if (ALIAS_MAP.has(ns)) return ALIAS_MAP.get(ns);
    const wl = norm.replace(/^(книга|пророка)\s+/, "").trim();
    if (wl.length >= minLen && ALIAS_MAP.has(wl)) return ALIAS_MAP.get(wl);
    return null;
  }

  function findBookByTitle(raw) {
    const norm = normTitle(raw);
    if (!norm || NON_BOOK_HEADERS.has(norm) || norm.length > 100) return null;
    if (/^псалом\s+\d+/.test(norm) || /^глава\s+\d+/.test(norm)) return null;
    const hit = findBookByBracket(raw) || findExactBook(raw, 2);
    if (hit) return hit;
    for (const [pat, bid] of ORDERED_PATTERNS) {
      if (norm === pat || norm.includes(" " + pat + " ") || norm.startsWith(pat + " ") || norm.endsWith(" " + pat)) {
        return bid;
      }
    }
    return null;
  }

  function parseDirectRef(query) {
    const trimmed = query.trim();
    if (trimmed.length < 3) return null;
    const m = /^([1-4]?\s*[А-Яа-яЁёA-Za-z.]+(?:\s+[А-Яа-яЁёA-Za-z.]+)?)\s+(\d{1,3})(?:[:.,\s]+(\d{1,3}))?(?:\s*[-–]\s*\d{1,3})?$/.exec(trimmed);
    if (!m) return null;
    const norm = normTitle(m[1]);
    const bid = ALIAS_MAP.get(norm) || ALIAS_MAP.get(norm.replace(/\s+/g, ""));
    if (!bid) return null;
    const first = Number(m[2]);
    const second = m[3] ? Number(m[3]) : null;
    if (first <= 0 || first >= 1000 || (second !== null && (second <= 0 || second >= 1000))) return null;
    const singleCh = BOOK_META_BY_ID.get(bid)[5] === 1;
    if (singleCh && second === null && first > 1) return { bookId: bid, chapter: 1, verse: first };
    return { bookId: bid, chapter: first, verse: second };
  }

  function formatRef(key, short = true) {
    const bid = keyBook(key);
    const meta = BOOK_META_BY_ID.get(bid);
    const name = meta ? (short ? meta[2] : meta[1]) : `Кн.${bid}`;
    return `${name} ${keyChapter(key)}:${keyVerse(key)}`;
  }

  function formatBookChapter(bid, ch) {
    const meta = BOOK_META_BY_ID.get(bid);
    return `${meta ? meta[1] : "Кн." + bid} ${ch}`;
  }

  function getBookShort(bid) {
    const m = BOOK_META_BY_ID.get(bid);
    return m ? m[2] : String(bid);
  }

  function escapeHtml(s) {
    return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
  }

  // === Хранилище (localStorage для настроек/закладок/заметок/истории + IndexedDB для кастомного FB2) ===
  const LS = {
    settings: "bible_settings_v1",
    position: "bible_position_v1",
    bookmarks: "bible_bookmarks_v1",
    notes: "bible_notes_v1",
    history: "bible_history_v1"
  };

  function loadJson(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : fallback;
    } catch { return fallback; }
  }
  function saveJson(key, val) {
    try { localStorage.setItem(key, JSON.stringify(val)); } catch { /* ignore */ }
  }

  function openIdb() {
    return new Promise((resolve, reject) => {
      const req = indexedDB.open("bible_web_store", 1);
      req.onupgradeneeded = () => {
        if (!req.result.objectStoreNames.contains("kv")) req.result.createObjectStore("kv");
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
    });
  }
  async function idbGet(key) {
    try {
      const db = await openIdb();
      return await new Promise((res, rej) => {
        const tx = db.transaction("kv", "readonly").objectStore("kv").get(key);
        tx.onsuccess = () => res(tx.result || null);
        tx.onerror = () => rej(tx.error);
      });
    } catch { return null; }
  }
  async function idbSet(key, val) {
    try {
      const db = await openIdb();
      await new Promise((res, rej) => {
        const tx = db.transaction("kv", "readwrite").objectStore("kv").put(val, key);
        tx.onsuccess = () => res();
        tx.onerror = () => rej(tx.error);
      });
    } catch { /* ignore */ }
  }

  // === Состояние ===
  const defaultSettings = {
    theme: "dark",
    fontSize: 18,
    lineHeight: 1.48,
    fontFamily: "serif",
    highlightRefs: true,
    highlightIntensity: 0.65,
    keepScreenOn: false
  };
  let settings = Object.assign({}, defaultSettings, loadJson(LS.settings, {}));
  let position = Object.assign({ verseKey: 1001001, scrollOffset: 0 }, loadJson(LS.position, {}));
  let bookmarks = loadJson(LS.bookmarks, {}); // { [verseKey]: { colorIndex, tag, createdAt } }
  let notes = loadJson(LS.notes, {});         // { [verseKey]: { text, updatedAt } }
  let historyList = loadJson(LS.history, []); // [{ verseKey, source, visitedAt }]

  let books = [];
  let verses = [];
  let verseMap = new Map();
  let searchTexts = null; // лениво собирается при первом поиске
  let keyToNormX = new Map();
  let bookStartX = new Float32Array(78);
  let bookEndX = new Float32Array(78);
  let chaptersByBook = new Map();
  let verseNumsByBookCh = new Map();

  let refCounts = new Map();
  let refAdj = new Map();
  let crossRefMeta = { isDemo: true, totalRefs: 0, totalVerses: 0, sourceName: "Демо", psalmScheme: "synodal_lxx", builtAt: "" };
  let rawEdgeTriplets = null;

  // Виртуализированная лента чтения
  let rows = [];
  let rowHeights = new Float32Array(0);
  let rowTops = new Float32Array(0);
  let totalHeight = 0;
  let verseKeyToRow = new Map();
  let chapterToRow = new Map();
  let bookToRow = new Map();
  let renderedNodes = new Map();
  let activeHighlightKey = null;
  let highlightTimer = 0;
  let scrollSaveTimer = 0;
  let renderScrollRaf = 0;
  let initialRestoreDone = false;
  let backStack = [];

  // UI состояние
  let activeTab = "read";
  let refChain = [];
  let tocSection = "OT_CANON";
  let tocBook = null;
  let tocChapter = null;
  let searchFilter = "ALL";
  let searchBookId = null;
  let searchTimer = 0;
  let moreSection = "bookmarks";
  let bmFilterColor = null;
  let noteSearch = "";
  let editingNoteKey = null;
  let editingBmKey = null;
  let editingBmColor = 0;
  let bookPickerCallback = null;
  let wakeLock = null;
  let toastTimer = 0;

  // === DOM-хелперы ===
  const $ = (id) => document.getElementById(id);

  function setLoading(pct, status, sub = "") {
    $("loading-bar").style.width = `${Math.max(4, Math.min(100, pct))}%`;
    $("loading-status").textContent = status;
    $("loading-sub").textContent = sub;
  }

  function showToast(msg) {
    const el = $("toast");
    el.textContent = msg;
    el.classList.remove("hidden");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add("hidden"), 2300);
  }

  function applySettings() {
    document.documentElement.setAttribute("data-theme", settings.theme);
    const metaTheme = THEMES.find((t) => t.id === settings.theme) || THEMES[0];
    $("meta-theme-color").setAttribute("content", activeTab === "map" ? "#05060B" : metaTheme.bar);
    document.documentElement.style.setProperty("--reader-size", `${settings.fontSize}px`);
    document.documentElement.style.setProperty("--reader-lh", String(settings.lineHeight));
    document.documentElement.style.setProperty(
      "--reader-font",
      settings.fontFamily === "serif"
        ? 'Georgia, "Times New Roman", serif'
        : '-apple-system, BlinkMacSystemFont, "SF Pro Text", sans-serif'
    );
    document.documentElement.style.setProperty("--ref-intensity", String(settings.highlightIntensity));
    updateWakeLock();
    if (rows.length) {
      reestimateHeights();
      renderedNodes.forEach((el) => el.remove());
      renderedNodes.clear();
      renderVisibleRows(true);
    }
  }

  async function updateWakeLock() {
    try {
      if (settings.keepScreenOn && document.visibilityState === "visible" && "wakeLock" in navigator) {
        if (!wakeLock) wakeLock = await navigator.wakeLock.request("screen");
      } else if (wakeLock) {
        await wakeLock.release();
        wakeLock = null;
      }
    } catch { wakeLock = null; }
  }

  // === Загрузка данных ===
  async function boot() {
    applySettings();
    bindUI();

    if ("serviceWorker" in navigator) {
      navigator.serviceWorker.register("./sw.js").catch(() => {});
    }

    try {
      setLoading(12, "Загрузка текста Библии…");
      let bibleData = await idbGet("custom_bible");
      if (!bibleData) {
        const resp = await fetch("./data/bible.json");
        if (!resp.ok) throw new Error("Файл bible.json не найден");
        bibleData = await resp.json();
      }
      setLoading(48, "Загрузка перекрёстных ссылок…");
      const [metaResp, binResp] = await Promise.all([
        fetch("./data/crossrefs_meta.json"),
        fetch("./data/crossrefs.bin")
      ]);
      if (metaResp.ok) crossRefMeta = await metaResp.json();
      if (binResp.ok) {
        const buf = await binResp.arrayBuffer();
        rawEdgeTriplets = new Int32Array(buf);
        setLoading(74, `Индексация ${((rawEdgeTriplets.length / 3) | 0).toLocaleString("ru-RU")} связей…`);
        await new Promise((r) => setTimeout(r, 10));
        buildCrossRefIndex(rawEdgeTriplets);
      }

      setLoading(88, "Построение ленты чтения…");
      await new Promise((r) => setTimeout(r, 10));
      applyBibleData(bibleData);

      setLoading(100, "Готово!");
      $("loading-screen").classList.add("hidden");
      $("app").classList.remove("hidden");

      initArcMap();
      restorePosition();
      renderToc();
      renderMore();
    } catch (e) {
      setLoading(100, "Ошибка загрузки", e.message || "");
      showToast("Ошибка: " + (e.message || "проверьте сборку"));
    }
  }

  function buildCrossRefIndex(arr) {
    refCounts = new Map();
    refAdj = new Map();
    const edgeCount = (arr.length / 3) | 0;
    for (let i = 0; i < edgeCount; i++) {
      const a = arr[i * 3];
      const b = arr[i * 3 + 1];
      refCounts.set(a, (refCounts.get(a) || 0) + 1);
      refCounts.set(b, (refCounts.get(b) || 0) + 1);
    }
    const cursor = new Map();
    for (const [k, c] of refCounts) {
      refAdj.set(k, new Int32Array(c * 2));
      cursor.set(k, 0);
    }
    for (let i = 0; i < edgeCount; i++) {
      const base = i * 3;
      const a = arr[base];
      const b = arr[base + 1];
      const w = arr[base + 2];
      const pa = cursor.get(a);
      const aa = refAdj.get(a);
      aa[pa] = b; aa[pa + 1] = w; cursor.set(a, pa + 2);
      const pb = cursor.get(b);
      const ab = refAdj.get(b);
      ab[pb] = a; ab[pb + 1] = w; cursor.set(b, pb + 2);
    }
  }

  function applyBibleData(data) {
    books = data.books || [];
    verses = data.verses || [];
    verseMap = new Map();
    searchTexts = null;
    chaptersByBook = new Map();
    verseNumsByBookCh = new Map();
    keyToNormX = new Map();
    bookStartX = new Float32Array(78);
    bookEndX = new Float32Array(78);

    const total = Math.max(1, verses.length);
    const firstIdx = new Int32Array(78).fill(-1);
    const lastIdx = new Int32Array(78).fill(-1);

    for (let i = 0; i < verses.length; i++) {
      const v = verses[i];
      verseMap.set(v[0], v);
      keyToNormX.set(v[0], (i + 0.5) / total);
      const bid = v[1];
      const ch = v[2];
      if (bid >= 1 && bid <= 77) {
        if (firstIdx[bid] === -1) firstIdx[bid] = i;
        lastIdx[bid] = i;
      }
      if (!chaptersByBook.has(bid)) chaptersByBook.set(bid, []);
      const chArr = chaptersByBook.get(bid);
      if (chArr[chArr.length - 1] !== ch) chArr.push(ch);
      const ck = bid * 1000 + ch;
      if (!verseNumsByBookCh.has(ck)) verseNumsByBookCh.set(ck, []);
      verseNumsByBookCh.get(ck).push(v[3]);
    }
    for (let b = 1; b <= 77; b++) {
      if (firstIdx[b] !== -1) {
        bookStartX[b] = firstIdx[b] / total;
        bookEndX[b] = (lastIdx[b] + 1) / total;
      } else {
        bookStartX[b] = (b - 1) / 77;
        bookEndX[b] = b / 77;
      }
    }

    // Строим плоский список строк ленты
    rows = [];
    verseKeyToRow = new Map();
    chapterToRow = new Map();
    bookToRow = new Map();
    let lastBook = -1;
    let lastCh = -1;
    for (const v of verses) {
      if (v[1] !== lastBook) {
        lastBook = v[1];
        lastCh = -1;
        const meta = BOOK_META_BY_ID.get(v[1]);
        if (meta) {
          bookToRow.set(v[1], rows.length);
          rows.push({ type: "book", bookId: v[1], name: meta[1], testament: meta[3], isCanon: meta[4] === 1 });
        }
      }
      if (v[2] !== lastCh) {
        lastCh = v[2];
        chapterToRow.set(v[1] * 1000 + v[2], rows.length);
        rows.push({ type: "chapter", bookId: v[1], chapter: v[2] });
      }
      verseKeyToRow.set(v[0], rows.length);
      rows.push({ type: "verse", v, refCount: refCounts.get(v[0]) || 0 });
    }

    renderedNodes.forEach((el) => el.remove());
    renderedNodes.clear();
    reestimateHeights();
  }

  function initArcMap() {
    window.BibleArcMap.init({
      onJumpToVerse: (key) => jumpToVerse(key, "Карта связей"),
      getVerseText: (key) => {
        const v = verseMap.get(key);
        return v ? v[4].replace(/\n/g, " ") : "";
      },
      getCrossRefs: (key, limit) => getCrossRefItems(key, limit),
      getBookShort,
      formatRef,
      resolveVerseNorm: (key, bid) => {
        const f = keyToNormX.get(key);
        if (f !== undefined) return f;
        const ch = Math.max(1, Math.min(150, keyChapter(key)));
        return bookStartX[bid] + (bookEndX[bid] - bookStartX[bid]) * ((ch - 1) / 150);
      },
      onOpenBookPicker: () => {
        openBookPicker("Фильтр по книге", window.BibleArcMap.getBookFilter(), true, (bid) => {
          window.BibleArcMap.setBookFilter(bid);
        });
      }
    });

    if (rawEdgeTriplets && rawEdgeTriplets.length >= 3) {
      const edgeCount = (rawEdgeTriplets.length / 3) | 0;
      const fromKeys = new Int32Array(edgeCount);
      const toKeys = new Int32Array(edgeCount);
      const weights = new Int32Array(edgeCount);
      let maxW = 1;
      for (let i = 0; i < edgeCount; i++) {
        fromKeys[i] = rawEdgeTriplets[i * 3];
        toKeys[i] = rawEdgeTriplets[i * 3 + 1];
        const w = rawEdgeTriplets[i * 3 + 2];
        weights[i] = w;
        if (w > maxW) maxW = w;
      }
      window.BibleArcMap.setData({
        fromKeys, toKeys, weights, keyToNormX, bookStartX, bookEndX,
        maxWeight: maxW,
        isDemo: crossRefMeta.isDemo
      });
    }
  }

  // === Виртуализация бесконечной ленты ===
  function reestimateHeights() {
    const n = rows.length;
    rowHeights = new Float32Array(n);
    rowTops = new Float32Array(n);
    const vpW = Math.max(300, $("reader-viewport").clientWidth || window.innerWidth);
    const charsPerLine = Math.max(22, Math.floor((vpW - 58) / (settings.fontSize * 0.56)));
    const linePx = settings.fontSize * settings.lineHeight;
    let y = 0;
    for (let i = 0; i < n; i++) {
      rowTops[i] = y;
      const r = rows[i];
      let h;
      if (r.type === "book") h = 96;
      else if (r.type === "chapter") h = 48;
      else {
        const lines = Math.max(1, Math.ceil((r.v[4].length + 4) / charsPerLine) + (r.v[5] ? (r.v[4].split("\n").length - 1) : 0));
        h = Math.max(30, Math.round(lines * linePx + 11));
      }
      rowHeights[i] = h;
      y += h;
    }
    totalHeight = y + 96;
    $("reader-spacer").style.height = `${totalHeight}px`;
  }

  function findRowAtY(y) {
    let lo = 0, hi = rows.length - 1;
    while (lo < hi) {
      const mid = (lo + hi + 1) >> 1;
      if (rowTops[mid] <= y) lo = mid; else hi = mid - 1;
    }
    return lo;
  }

  function renderVisibleRows(measure = false) {
    if (!rows.length) {
      $("reader-items").innerHTML = `<div class="empty-state"><div class="empty-state-title">Нет текста</div><div class="empty-state-sub">Импортируйте файл .fb2 в разделе «Ещё → Настройки».</div></div>`;
      return;
    }
    const vp = $("reader-viewport");
    const scrollTop = vp.scrollTop;
    const viewH = vp.clientHeight || window.innerHeight;
    const startIdx = Math.max(0, findRowAtY(Math.max(0, scrollTop - 320)));
    const endIdx = Math.min(rows.length - 1, findRowAtY(scrollTop + viewH + 520));
    const container = $("reader-items");

    // Удаляем невидимые узлы
    for (const [idx, el] of renderedNodes) {
      if (idx < startIdx || idx > endIdx) {
        el.remove();
        renderedNodes.delete(idx);
      }
    }

    const frag = document.createDocumentFragment();
    const added = [];
    for (let i = startIdx; i <= endIdx; i++) {
      let el = renderedNodes.get(i);
      if (!el) {
        el = buildRowElement(rows[i], i);
        el.style.position = "absolute";
        el.style.left = "0";
        el.style.right = "0";
        el.style.top = `${rowTops[i]}px`;
        renderedNodes.set(i, el);
        frag.appendChild(el);
        added.push([i, el]);
      } else {
        el.style.top = `${rowTops[i]}px`;
      }
    }
    if (added.length) container.appendChild(frag);

    if (measure && added.length) {
      let deltaSum = 0;
      let firstShiftIdx = rows.length;
      for (const [i, el] of added) {
        const realH = el.getBoundingClientRect().height;
        const diff = realH - rowHeights[i];
        if (Math.abs(diff) > 0.7) {
          rowHeights[i] = realH;
          if (i < firstShiftIdx) firstShiftIdx = i;
          deltaSum += diff;
        }
      }
      if (Math.abs(deltaSum) > 0.7) {
        let y = firstShiftIdx === 0 ? 0 : rowTops[firstShiftIdx - 1] + rowHeights[firstShiftIdx - 1];
        for (let j = firstShiftIdx; j < rows.length; j++) {
          rowTops[j] = y;
          y += rowHeights[j];
        }
        totalHeight = y + 96;
        $("reader-spacer").style.height = `${totalHeight}px`;
        for (const [j, el] of renderedNodes) {
          el.style.top = `${rowTops[j]}px`;
        }
      }
    }

    updateReaderTopbar(scrollTop);
  }

  function buildRowElement(r) {
    const div = document.createElement("div");
    if (r.type === "book") {
      div.className = "book-banner";
      div.innerHTML =
        `<div class="book-banner-sub">${r.testament === "OT" ? "Ветхий Завет" : "Новый Завет"}${r.isCanon ? "" : " • НЕКАНОНИЧЕСКАЯ"}</div>` +
        `<div class="book-banner-name">${escapeHtml(r.name)}</div>`;
      return div;
    }
    if (r.type === "chapter") {
      div.className = "chapter-banner";
      div.textContent = `Глава ${r.chapter}`;
      return div;
    }
    const v = r.v;
    const key = v[0];
    const hasRef = r.refCount > 0;
    const bm = bookmarks[key];
    const hasNote = !!notes[key];
    div.className = "verse-row" +
      (hasRef ? " has-ref" : "") +
      (settings.highlightRefs ? " hl-on" : "") +
      (v[5] ? " poetry" : "") +
      (activeHighlightKey === key ? " jump-hl" : "");
    div.dataset.key = String(key);

    let metaHtml = "";
    if ((hasRef && settings.highlightRefs) || bm || hasNote) {
      metaHtml += `<div class="verse-meta">`;
      if (hasRef && settings.highlightRefs) metaHtml += `<span class="ref-badge">${r.refCount}</span>`;
      if (bm || hasNote) {
        metaHtml += `<span class="verse-icons">`;
        if (bm) metaHtml += `<span style="color:${BOOKMARK_COLORS[bm.colorIndex]?.color || "#E5B84B"}">●</span>`;
        if (hasNote) metaHtml += `<span style="color:var(--accent-sec)">✎</span>`;
        metaHtml += `</span>`;
      }
      metaHtml += `</div>`;
    }
    div.innerHTML =
      `<div class="verse-bar"></div>` +
      `<div class="verse-body"><span class="verse-num">${v[3]}</span>${escapeHtml(v[4])}</div>` +
      metaHtml;

    // Тап (ссылки) и долгое нажатие (меню) без конфликта со скроллом
    let lpTimer = 0;
    let lpFired = false;
    let sx = 0, sy = 0, moved = false;
    div.addEventListener("pointerdown", (e) => {
      lpFired = false;
      moved = false;
      sx = e.clientX;
      sy = e.clientY;
      clearTimeout(lpTimer);
      lpTimer = setTimeout(() => {
        if (!moved) {
          lpFired = true;
          if (navigator.vibrate) navigator.vibrate(15);
          openVerseMenu(v, r.refCount);
        }
      }, 480);
    }, { passive: true });
    div.addEventListener("pointermove", (e) => {
      if (Math.hypot(e.clientX - sx, e.clientY - sy) > 10) {
        moved = true;
        clearTimeout(lpTimer);
      }
    }, { passive: true });
    div.addEventListener("pointerup", () => {
      clearTimeout(lpTimer);
      if (!moved && !lpFired && hasRef) openRefSheet(key);
    });
    div.addEventListener("pointercancel", () => clearTimeout(lpTimer));
    div.addEventListener("contextmenu", (e) => { e.preventDefault(); });
    return div;
  }

  function refreshVerseRow(key) {
    const idx = verseKeyToRow.get(key);
    if (idx === undefined) return;
    const oldEl = renderedNodes.get(idx);
    if (oldEl) {
      oldEl.remove();
      renderedNodes.delete(idx);
      renderVisibleRows(false);
    }
  }

  function updateReaderTopbar(scrollTop) {
    const topIdx = findRowAtY(scrollTop + 4);
    for (let i = topIdx; i < Math.min(rows.length, topIdx + 6); i++) {
      const r = rows[i];
      if (r.type === "verse") {
        const bid = r.v[1], ch = r.v[2], vs = r.v[3];
        const meta = BOOK_META_BY_ID.get(bid);
        $("reader-title").textContent = `${meta ? meta[1] : "Книга"} ${ch}`;
        $("reader-subtitle").textContent = `${meta && meta[3] === "NT" ? "Новый Завет" : "Ветхий Завет"}${meta && !meta[4] ? " • неканоническая" : ""} • стих ${vs}`;
        if (initialRestoreDone) {
          position = { verseKey: r.v[0], scrollOffset: Math.max(0, Math.round(scrollTop - rowTops[i])) };
        }
        return;
      }
    }
  }

  function savePositionNow() {
    if (initialRestoreDone) saveJson(LS.position, position);
  }

  function scrollToRow(rowIdx, offset = 0, highlightKey = null) {
    const safeIdx = Math.max(0, Math.min(rows.length - 1, rowIdx));
    const vp = $("reader-viewport");
    vp.scrollTop = Math.max(0, rowTops[safeIdx] + offset);
    if (highlightKey) triggerJumpHighlight(highlightKey);
    renderVisibleRows(true);
    requestAnimationFrame(() => {
      vp.scrollTop = Math.max(0, rowTops[safeIdx] + offset);
      renderVisibleRows(false);
    });
  }

  function restorePosition() {
    const idx = findBestRow(position.verseKey);
    initialRestoreDone = true;
    scrollToRow(idx, position.scrollOffset || 0, null);
  }

  function findBestRow(key) {
    if (verseKeyToRow.has(key)) return verseKeyToRow.get(key);
    const chKey = keyBook(key) * 1000 + keyChapter(key);
    if (chapterToRow.has(chKey)) return chapterToRow.get(chKey);
    if (bookToRow.has(keyBook(key))) return bookToRow.get(keyBook(key));
    return 0;
  }

  function triggerJumpHighlight(key) {
    const prev = activeHighlightKey;
    activeHighlightKey = key;
    if (prev) refreshVerseRow(prev);
    refreshVerseRow(key);
    clearTimeout(highlightTimer);
    highlightTimer = setTimeout(() => {
      if (activeHighlightKey === key) {
        activeHighlightKey = null;
        refreshVerseRow(key);
      }
    }, 2800);
  }

  function jumpToVerse(key, source, pushBack = true, recordHist = true) {
    if (pushBack && position.verseKey && position.verseKey !== key && rows.length) {
      backStack.push({ verseKey: position.verseKey, scrollOffset: position.scrollOffset || 0, label: formatRef(position.verseKey, true) });
      if (backStack.length > 40) backStack.shift();
      updateBackButton();
    }
    if (recordHist) {
      historyList.unshift({ verseKey: key, source, visitedAt: Date.now() });
      if (historyList.length > 200) historyList.length = 200;
      saveJson(LS.history, historyList);
    }
    closeAllSheets();
    switchTab("read");
    requestAnimationFrame(() => {
      scrollToRow(findBestRow(key), 0, key);
      savePositionNow();
    });
  }

  function updateBackButton() {
    const btn = $("back-jump-btn");
    if (!backStack.length) {
      btn.classList.add("hidden");
      return;
    }
    const top = backStack[backStack.length - 1];
    $("back-jump-label").textContent = `Назад к ${top.label}${backStack.length > 1 ? ` (${backStack.length})` : ""}`;
    btn.classList.remove("hidden");
  }

  // === Вкладки ===
  function switchTab(tab) {
    if (activeTab === tab) return;
    if (activeTab === "map") window.BibleArcMap.onHide();
    activeTab = tab;
    document.querySelectorAll(".screen").forEach((s) => s.classList.toggle("active", s.id === `screen-${tab}`));
    document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.tab === tab));
    document.body.classList.toggle("map-active", tab === "map");
    const metaTheme = THEMES.find((t) => t.id === settings.theme) || THEMES[0];
    $("meta-theme-color").setAttribute("content", tab === "map" ? "#05060B" : metaTheme.bar);

    if (tab === "map") window.BibleArcMap.onShow();
    else if (tab === "read") renderVisibleRows(false);
    else if (tab === "toc") renderToc();
    else if (tab === "more") renderMore();
  }

  // === Перекрёстные ссылки и цепочка А -> Б -> В ===
  function getCrossRefItems(verseKey, limit = 100) {
    const arr = refAdj.get(verseKey);
    if (!arr) return [];
    const maxItems = Math.min(limit, arr.length / 2);
    const out = [];
    for (let i = 0; i < maxItems; i++) {
      const tk = arr[i * 2];
      const w = arr[i * 2 + 1];
      const v = verseMap.get(tk);
      const raw = v ? v[4].replace(/\n/g, " ") : "Текст стиха отсутствует в текущем FB2";
      out.push({
        targetKey: tk,
        weight: w,
        reference: formatRef(tk, true),
        preview: raw.length > 130 ? raw.slice(0, 127) + "…" : raw
      });
    }
    return out;
  }

  function openRefSheet(verseKey) {
    refChain = [verseKey];
    renderRefSheet();
    showSheet("ref-sheet");
  }

  function renderRefSheet() {
    if (!refChain.length) return;
    const key = refChain[refChain.length - 1];
    const v = verseMap.get(key);
    const items = getCrossRefItems(key, 100);
    $("ref-title").textContent = formatRef(key, true);
    $("ref-back-btn").classList.toggle("hidden", refChain.length <= 1);
    $("ref-bookmark-btn").textContent = bookmarks[key] ? "★" : "☆";
    $("ref-bookmark-btn").style.color = bookmarks[key] ? "#E5B84B" : "var(--text-sec)";
    $("ref-verse-text").textContent = v ? v[4] : "Стих отсутствует в файле FB2";
    $("ref-count-label").textContent = `Перекрёстные ссылки (${items.length})`;

    const crumbs = $("ref-breadcrumbs");
    if (refChain.length > 1) {
      crumbs.classList.remove("hidden");
      crumbs.innerHTML = refChain.map((k, idx) =>
        `<button class="crumb${idx === refChain.length - 1 ? " active" : ""}" data-ci="${idx}">${escapeHtml(formatRef(k, true))}</button>` +
        (idx < refChain.length - 1 ? `<span class="crumb-sep">›</span>` : "")
      ).join("");
      crumbs.querySelectorAll(".crumb").forEach((b) => {
        b.addEventListener("click", () => {
          refChain = refChain.slice(0, Number(b.dataset.ci) + 1);
          renderRefSheet();
        });
      });
    } else {
      crumbs.classList.add("hidden");
    }

    const list = $("ref-list");
    if (!items.length) {
      list.innerHTML = `<div class="muted-text" style="padding:14px 4px">Для этого стиха в базе нет перекрёстных ссылок.</div>`;
    } else {
      list.innerHTML = items.map((it) =>
        `<div class="ref-item" data-tk="${it.targetKey}">` +
        `<div class="ref-item-head"><span class="card-ref">${escapeHtml(it.reference)}</span><span class="ref-weight">вес ${it.weight}</span></div>` +
        `<div class="card-text-muted">${escapeHtml(it.preview)}</div>` +
        `</div>`
      ).join("");
      list.querySelectorAll(".ref-item").forEach((el) => {
        el.addEventListener("click", () => {
          const tk = Number(el.dataset.tk);
          if (refChain[refChain.length - 1] !== tk) {
            refChain.push(tk);
            renderRefSheet();
          }
        });
      });
    }
    list.scrollTop = 0;
  }

  // === Долгое меню, Закладки, Заметки, Выбор книги ===
  function showSheet(id) {
    closeAllSheets(false);
    $("sheet-backdrop").classList.remove("hidden");
    $(id).classList.remove("hidden");
  }
  function closeAllSheets(clearChain = true) {
    $("sheet-backdrop").classList.add("hidden");
    ["ref-sheet", "verse-menu-sheet", "bookmark-sheet", "book-picker-sheet"].forEach((id) => $(id).classList.add("hidden"));
    $("note-modal").classList.add("hidden");
    if (clearChain) refChain = [];
  }

  function openVerseMenu(v, refCount) {
    const key = v[0];
    const ref = formatRef(key, true);
    $("vmenu-title").textContent = ref;
    $("vmenu-preview").textContent = v[4].replace(/\n/g, " ");
    const actions = $("vmenu-actions");
    const isBm = !!bookmarks[key];
    const hasNote = !!notes[key];

    const items = [
      { label: "Копировать стих", icon: "📋", fn: () => copyText(`${ref} — ${v[4]}`) },
      { label: isBm ? "Убрать закладку" : "Добавить в закладки (выбрать цвет)", icon: isBm ? "★" : "☆", fn: () => {
        if (isBm) { delete bookmarks[key]; saveJson(LS.bookmarks, bookmarks); refreshVerseRow(key); showToast("Закладка удалена"); }
        else openBookmarkSheet(key);
      }},
      { label: hasNote ? "Редактировать заметку" : "Создать заметку к стиху", icon: "✎", fn: () => openNoteModal(key) }
    ];
    if (refCount > 0) items.push({ label: `Открыть ссылки (${refCount})`, icon: "🔗", fn: () => openRefSheet(key) });

    actions.innerHTML = items.map((it, i) => `<button class="vmenu-btn" data-ai="${i}" type="button"><span>${it.icon}</span><span>${it.label}</span></button>`).join("");
    actions.querySelectorAll(".vmenu-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        closeAllSheets();
        items[Number(btn.dataset.ai)].fn();
      });
    });
    showSheet("verse-menu-sheet");
  }

  function copyText(txt) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(txt).then(() => showToast("Скопировано")).catch(() => fallbackCopy(txt));
    } else fallbackCopy(txt);
  }
  function fallbackCopy(txt) {
    const ta = document.createElement("textarea");
    ta.value = txt;
    ta.style.position = "fixed";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.select();
    try { document.execCommand("copy"); showToast("Скопировано"); } catch { showToast("Не удалось скопировать"); }
    ta.remove();
  }

  function openBookmarkSheet(key) {
    editingBmKey = key;
    const existing = bookmarks[key];
    editingBmColor = existing ? existing.colorIndex : 0;
    $("bm-sheet-title").textContent = `Закладка: ${formatRef(key, true)}`;
    $("bm-tag-input").value = existing ? (existing.tag || "") : "";
    renderBookmarkDots();
    showSheet("bookmark-sheet");
  }
  function renderBookmarkDots() {
    $("bm-colors").innerHTML = BOOKMARK_COLORS.map((c, idx) =>
      `<button class="color-dot${idx === editingBmColor ? " active" : ""}" data-ci="${idx}" style="background:${c.color}" type="button" aria-label="${c.name}"></button>`
    ).join("");
    $("bm-colors").querySelectorAll(".color-dot").forEach((btn) => {
      btn.addEventListener("click", () => {
        editingBmColor = Number(btn.dataset.ci);
        renderBookmarkDots();
      });
    });
  }

  function openNoteModal(key) {
    editingNoteKey = key;
    const existing = notes[key];
    $("note-modal-title").textContent = `Заметка: ${formatRef(key, true)}`;
    $("note-textarea").value = existing ? existing.text : "";
    $("note-delete-btn").classList.toggle("hidden", !existing);
    $("note-modal").classList.remove("hidden");
    setTimeout(() => $("note-textarea").focus(), 60);
  }

  function openBookPicker(title, currentBookId, useAllMeta, onSelect) {
    bookPickerCallback = onSelect;
    $("book-picker-title").textContent = title;
    const list = useAllMeta ? BOOKS_META.map((m) => [m[0], m[1], m[2], m[3], m[4]]) : books;
    $("book-picker-list").innerHTML =
      `<div class="card clickable${currentBookId === null ? " current" : ""}" data-bid="">Все книги</div>` +
      list.map((b) =>
        `<div class="card clickable${currentBookId === b[0] ? " current" : ""}" data-bid="${b[0]}">` +
        `<div class="card-row"><div class="card-title" style="flex:1">${escapeHtml(b[1])}${b[4] ? "" : " *"}</div><span class="muted-text">${b[2]}</span></div></div>`
      ).join("");
    $("book-picker-list").querySelectorAll(".card").forEach((el) => {
      el.addEventListener("click", () => {
        const val = el.dataset.bid ? Number(el.dataset.bid) : null;
        closeAllSheets();
        if (bookPickerCallback) bookPickerCallback(val);
      });
    });
    showSheet("book-picker-sheet");
  }

  // === Оглавление ===
  function renderToc() {
    const body = $("toc-body");
    const backBtn = $("toc-back-btn");
    const sectionsBar = $("toc-sections");
    const actionBar = $("toc-action-bar");

    if (!tocBook) {
      backBtn.classList.add("hidden");
      sectionsBar.classList.remove("hidden");
      actionBar.classList.add("hidden");
      $("toc-title").textContent = "Оглавление";
      $("toc-subtitle").textContent = `Книг в базе: ${books.length}`;
      sectionsBar.querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c.dataset.toc === tocSection));

      const filtered = books.filter((b) => {
        if (tocSection === "OT_CANON") return b[3] === "OT" && b[4] === 1;
        if (tocSection === "OT_NONCANON") return b[3] === "OT" && b[4] === 0;
        return b[3] === "NT";
      });
      if (!filtered.length) {
        body.innerHTML = `<div class="empty-state"><div class="empty-state-title">Пусто</div><div class="empty-state-sub">В текущем файле FB2 нет книг этого раздела.</div></div>`;
        return;
      }
      const curB = keyBook(position.verseKey);
      body.innerHTML = filtered.map((b) =>
        `<div class="card clickable${curB === b[0] ? " current" : ""}" data-bid="${b[0]}">` +
        `<div class="card-row"><span class="book-badge">${escapeHtml(b[2])}</span>` +
        `<div style="flex:1;min-width:0"><div class="card-title">${escapeHtml(b[1])}</div>` +
        `<div class="card-sub">Глав: ${b[5]} • Стихов: ${b[6]}</div></div><span class="muted-text">›</span></div></div>`
      ).join("");
      body.querySelectorAll(".card").forEach((el) => {
        el.addEventListener("click", () => {
          tocBook = books.find((b) => b[0] === Number(el.dataset.bid)) || null;
          tocChapter = null;
          renderToc();
        });
      });
      return;
    }

    backBtn.classList.remove("hidden");
    sectionsBar.classList.add("hidden");
    actionBar.classList.remove("hidden");

    if (tocChapter === null) {
      $("toc-title").textContent = tocBook[1];
      $("toc-subtitle").textContent = `Выберите главу (${tocBook[5]})`;
      $("toc-action-label").textContent = "Нажмите на главу:";
      $("toc-action-btn").textContent = "В начало книги";
      $("toc-action-btn").onclick = () => jumpToVerse(tocBook[7], "Оглавление");
      const chs = chaptersByBook.get(tocBook[0]) || [];
      const curB = keyBook(position.verseKey), curC = keyChapter(position.verseKey);
      body.innerHTML = `<div class="num-grid">${chs.map((c) => `<button class="num-cell${curB === tocBook[0] && curC === c ? " current" : ""}" data-c="${c}">${c}</button>`).join("")}</div>`;
      body.querySelectorAll(".num-cell").forEach((el) => {
        el.addEventListener("click", () => {
          tocChapter = Number(el.dataset.c);
          renderToc();
        });
      });
      return;
    }

    $("toc-title").textContent = `${tocBook[1]} • Глава ${tocChapter}`;
    $("toc-subtitle").textContent = "Выберите стих";
    $("toc-action-label").textContent = `Стихи главы ${tocChapter}:`;
    $("toc-action-btn").textContent = "С 1-го стиха";
    $("toc-action-btn").onclick = () => {
      const nums = verseNumsByBookCh.get(tocBook[0] * 1000 + tocChapter) || [1];
      jumpToVerse(makeKey(tocBook[0], tocChapter, nums[0]), "Оглавление");
    };
    const nums = verseNumsByBookCh.get(tocBook[0] * 1000 + tocChapter) || [];
    const curK = position.verseKey;
    body.innerHTML = `<div class="num-grid">${nums.map((vn) => `<button class="num-cell${curK === makeKey(tocBook[0], tocChapter, vn) ? " current" : ""}" data-vn="${vn}">${vn}</button>`).join("")}</div>`;
    body.querySelectorAll(".num-cell").forEach((el) => {
      el.addEventListener("click", () => jumpToVerse(makeKey(tocBook[0], tocChapter, Number(el.dataset.vn)), "Оглавление"));
    });
  }

  // === Поиск ===
  function ensureSearchIndex() {
    if (searchTexts) return;
    searchTexts = new Array(verses.length);
    for (let i = 0; i < verses.length; i++) searchTexts[i] = normSearch(verses[i][4]);
  }

  function runSearch() {
    const q = $("search-input").value.trim();
    $("search-clear-btn").classList.toggle("hidden", !q);
    $("search-book-btn").textContent = searchBookId ? getBookShort(searchBookId) : "Выбрать книгу";
    $("search-book-btn").classList.toggle("active", searchBookId !== null);
    const out = $("search-results");

    if (!q) {
      out.innerHTML = `<div class="empty-state"><div class="empty-state-title">Ищите по всем ${books.length} книгам</div><div class="empty-state-sub">Примеры: «любовь», «пастырь», «Ин 3:16», «Пс 22», «Мф 5», «Быт 1:1».<br>Буквы «е» и «ё» считаются одинаковыми.</div></div>`;
      return;
    }

    const direct = parseDirectRef(q);
    let html = "";
    if (direct) {
      const targetKey = makeKey(direct.bookId, direct.chapter, direct.verse || 1);
      const pv = verseMap.get(targetKey);
      const label = direct.verse ? formatRef(targetKey, false) : formatBookChapter(direct.bookId, direct.chapter);
      html += `<div class="card clickable current" data-jump="${pv ? pv[0] : targetKey}">` +
        `<div class="card-ref">Быстрый переход: ${escapeHtml(label)} →</div>` +
        (pv ? `<div class="card-text-muted">${escapeHtml(pv[4].replace(/\n/g, " "))}</div>` : "") +
        `</div>`;
    }

    ensureSearchIndex();
    const norm = normSearch(q);
    const tokens = norm.split(/[^а-яa-z0-9]+/i).filter((t) => t.length >= 2);
    const matches = [];
    const LIMIT = 250;

    for (let i = 0; i < verses.length && matches.length < LIMIT; i++) {
      const v = verses[i];
      if (searchBookId !== null && v[1] !== searchBookId) continue;
      if (searchBookId === null && searchFilter !== "ALL") {
        const meta = BOOK_META_BY_ID.get(v[1]);
        if (meta && meta[3] !== searchFilter) continue;
      }
      const st = searchTexts[i];
      if (tokens.length > 0) {
        let ok = true;
        for (const t of tokens) { if (!st.includes(t)) { ok = false; break; } }
        if (ok) matches.push(v);
      } else if (st.includes(norm)) {
        matches.push(v);
      }
    }

    if (!matches.length && !direct) {
      html = `<div class="empty-state"><div class="empty-state-title">Ничего не найдено</div><div class="empty-state-sub">Попробуйте другое слово или ссылку (напр. Ин 3:16).</div></div>`;
    } else if (matches.length) {
      html += `<div class="muted-text" style="padding:2px 4px 8px">Найдено: ${matches.length}${matches.length >= LIMIT ? " (первые 250)" : ""}</div>`;
      html += matches.map((v) =>
        `<div class="card clickable" data-jump="${v[0]}">` +
        `<div class="card-ref">${escapeHtml(formatRef(v[0], false))}</div>` +
        `<div class="card-text">${highlightTokens(v[4].replace(/\n/g, " "), tokens)}</div></div>`
      ).join("");
    }

    out.innerHTML = html;
    out.querySelectorAll("[data-jump]").forEach((el) => {
      el.addEventListener("click", () => jumpToVerse(Number(el.dataset.jump), "Поиск"));
    });
  }

  function highlightTokens(text, tokens) {
    if (!tokens.length) return escapeHtml(text);
    const norm = text.toLowerCase().replace(/ё/g, "е");
    if (norm.length !== text.length) return escapeHtml(text);
    const ranges = [];
    for (const t of tokens) {
      let from = 0;
      while (from < norm.length) {
        const idx = norm.indexOf(t, from);
        if (idx === -1) break;
        ranges.push([idx, idx + t.length]);
        from = idx + t.length;
      }
    }
    if (!ranges.length) return escapeHtml(text);
    ranges.sort((a, b) => a[0] - b[0]);
    let res = "", pos = 0;
    for (const [s, e] of ranges) {
      if (s < pos) continue;
      res += escapeHtml(text.slice(pos, s)) + `<span class="search-hl">${escapeHtml(text.slice(s, e))}</span>`;
      pos = e;
    }
    return res + escapeHtml(text.slice(pos));
  }

  // === Раздел Ещё (Закладки / Заметки / История / Настройки) ===
  function renderMore() {
    document.querySelectorAll("[data-more]").forEach((c) => c.classList.toggle("active", c.dataset.more === moreSection));
    const body = $("more-body");

    if (moreSection === "bookmarks") {
      const entries = Object.entries(bookmarks).map(([k, val]) => ({ key: Number(k), ...val }))
        .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0));
      const filtered = bmFilterColor === null ? entries : entries.filter((e) => e.colorIndex === bmFilterColor);

      let html = "";
      if (entries.length) {
        html += `<div class="chip-row" style="align-items:center;margin-bottom:10px">` +
          `<button class="chip${bmFilterColor === null ? " active" : ""}" data-bfc="">Все (${entries.length})</button>` +
          BOOKMARK_COLORS.map((c, idx) =>
            `<button class="color-dot${bmFilterColor === idx ? " active" : ""}" data-bfc="${idx}" style="background:${c.color};width:26px;height:26px;flex-shrink:0" aria-label="${c.name}"></button>`
          ).join("") + `</div>`;
      }
      if (!filtered.length) {
        html += `<div class="empty-state"><div class="empty-state-title">Закладок пока нет</div><div class="empty-state-sub">Удерживайте палец на любом стихе при чтении и выберите «Добавить в закладки».</div></div>`;
      } else {
        html += filtered.map((bm) => {
          const col = BOOKMARK_COLORS[bm.colorIndex]?.color || "#E5B84B";
          const v = verseMap.get(bm.key);
          return `<div class="card clickable" data-jump="${bm.key}"><div class="card-row">` +
            `<div class="bm-stripe" style="background:${col}"></div>` +
            `<div style="flex:1;min-width:0"><div class="card-ref">${escapeHtml(formatRef(bm.key, false))}` +
            (bm.tag ? `<span class="bm-tag" style="background:${col}38">${escapeHtml(bm.tag)}</span>` : "") +
            `</div><div class="card-text-muted">${escapeHtml(v ? v[4].replace(/\n/g, " ") : "")}</div></div>` +
            `<button class="icon-btn small" data-editbm="${bm.key}" type="button">✎</button>` +
            `<button class="icon-btn small danger" data-delbm="${bm.key}" type="button">✕</button></div></div>`;
        }).join("");
      }
      body.innerHTML = html;
      body.querySelectorAll("[data-bfc]").forEach((el) => el.addEventListener("click", () => {
        bmFilterColor = el.dataset.bfc === "" ? null : Number(el.dataset.bfc);
        renderMore();
      }));
      body.querySelectorAll("[data-editbm]").forEach((el) => el.addEventListener("click", (e) => {
        e.stopPropagation();
        openBookmarkSheet(Number(el.dataset.editbm));
      }));
      body.querySelectorAll("[data-delbm]").forEach((el) => el.addEventListener("click", (e) => {
        e.stopPropagation();
        const k = Number(el.dataset.delbm);
        delete bookmarks[k]; saveJson(LS.bookmarks, bookmarks); refreshVerseRow(k); renderMore();
      }));
      body.querySelectorAll("[data-jump]").forEach((el) => el.addEventListener("click", () => jumpToVerse(Number(el.dataset.jump), "Закладка")));
      return;
    }

    if (moreSection === "notes") {
      const all = Object.entries(notes).map(([k, val]) => ({ key: Number(k), ...val }))
        .sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0));
      const q = normSearch(noteSearch);
      const filtered = !q ? all : all.filter((n) => {
        const v = verseMap.get(n.key);
        return normSearch(n.text).includes(q) || normSearch(formatRef(n.key, false)).includes(q) || (v && normSearch(v[4]).includes(q));
      });
      let html = all.length ? `<input id="note-filter-in" class="text-input" style="margin-bottom:10px" type="search" placeholder="Поиск по заметкам…" value="${escapeHtml(noteSearch)}">` : "";
      if (!filtered.length) {
        html += `<div class="empty-state"><div class="empty-state-title">${all.length ? "Заметки не найдены" : "Заметок пока нет"}</div><div class="empty-state-sub">Удерживайте палец на стихе во время чтения → «Создать заметку к стиху».</div></div>`;
      } else {
        html += filtered.map((n) => {
          const v = verseMap.get(n.key);
          return `<div class="card clickable" data-jump="${n.key}">` +
            `<div class="card-row"><div class="card-ref-sec" style="flex:1">${escapeHtml(formatRef(n.key, false))}</div>` +
            `<button class="icon-btn small" data-editn="${n.key}" type="button">✎</button>` +
            `<button class="icon-btn small danger" data-deln="${n.key}" type="button">✕</button></div>` +
            `<div class="card-text">${escapeHtml(n.text)}</div>` +
            `<div class="card-text-muted">${escapeHtml(v ? v[4].replace(/\n/g, " ") : "")}</div></div>`;
        }).join("");
      }
      body.innerHTML = html;
      const fin = $("note-filter-in");
      if (fin) fin.addEventListener("input", () => { noteSearch = fin.value; renderMore(); });
      body.querySelectorAll("[data-editn]").forEach((el) => el.addEventListener("click", (e) => { e.stopPropagation(); openNoteModal(Number(el.dataset.editn)); }));
      body.querySelectorAll("[data-deln]").forEach((el) => el.addEventListener("click", (e) => {
        e.stopPropagation();
        const k = Number(el.dataset.deln);
        delete notes[k]; saveJson(LS.notes, notes); refreshVerseRow(k); renderMore();
      }));
      body.querySelectorAll("[data-jump]").forEach((el) => el.addEventListener("click", () => jumpToVerse(Number(el.dataset.jump), "Заметка")));
      return;
    }

    if (moreSection === "history") {
      if (!historyList.length) {
        body.innerHTML = `<div class="empty-state"><div class="empty-state-title">История пуста</div><div class="empty-state-sub">Здесь сохраняются ваши переходы из оглавления, поиска, ссылок и карты связей.</div></div>`;
        return;
      }
      const fmt = new Intl.DateTimeFormat("ru-RU", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" });
      body.innerHTML =
        `<div style="display:flex;justify-content:space-between;align-items:center;padding:2px 4px 8px">` +
        `<span class="muted-text">Переходов: ${historyList.length}</span>` +
        `<button id="hist-clear-btn" class="btn-danger-text" type="button">Очистить</button></div>` +
        historyList.map((h, i) => {
          const v = verseMap.get(h.verseKey);
          return `<div class="card clickable" data-jump="${h.verseKey}"><div class="card-row">` +
            `<div style="flex:1;min-width:0"><div class="card-ref">${escapeHtml(formatRef(h.verseKey, false))} ` +
            `<span class="ref-weight">${escapeHtml(h.source)}</span></div>` +
            `<div class="card-text-muted">${escapeHtml(v ? v[4].replace(/\n/g, " ") : "")}</div>` +
            `<div class="card-sub">${fmt.format(new Date(h.visitedAt))}</div></div>` +
            `<button class="icon-btn small" data-delh="${i}" type="button">✕</button></div></div>`;
        }).join("");
      $("hist-clear-btn").addEventListener("click", () => {
        if (confirm("Очистить всю историю переходов?")) {
          historyList = []; saveJson(LS.history, historyList); renderMore(); showToast("История очищена");
        }
      });
      body.querySelectorAll("[data-delh]").forEach((el) => el.addEventListener("click", (e) => {
        e.stopPropagation();
        historyList.splice(Number(el.dataset.delh), 1); saveJson(LS.history, historyList); renderMore();
      }));
      body.querySelectorAll("[data-jump]").forEach((el) => el.addEventListener("click", () => jumpToVerse(Number(el.dataset.jump), "История")));
      return;
    }

    // Настройки
    body.innerHTML =
      `<div class="settings-card"><div class="settings-title">Тема оформления</div><div class="theme-grid">` +
      THEMES.map((t) =>
        `<div class="theme-tile${settings.theme === t.id ? " active" : ""}" data-th="${t.id}" style="background:${t.bg}">` +
        `<div class="theme-aa" style="color:${t.fg}">Аа</div><div class="theme-name" style="color:${t.sub}">${t.title}</div></div>`
      ).join("") + `</div></div>` +

      `<div class="settings-card"><div class="settings-title">Шрифт и чтение</div>` +
      `<div class="preview-box">1 В начале сотворил Бог небо и землю.</div>` +
      `<div class="slider-head"><span>Размер шрифта</span><span class="accent-text">${settings.fontSize} px</span></div>` +
      `<input id="set-fs" class="range-input" type="range" min="13" max="30" step="1" value="${settings.fontSize}">` +
      `<div class="slider-head"><span>Межстрочный интервал</span><span class="accent-text">${settings.lineHeight.toFixed(2)}×</span></div>` +
      `<input id="set-lh" class="range-input" type="range" min="1.15" max="2.0" step="0.05" value="${settings.lineHeight}">` +
      `<div style="display:flex;gap:8px;margin-top:6px">` +
      `<button class="chip${settings.fontFamily === "serif" ? " active" : ""}" style="flex:1" data-ff="serif" type="button">С засечками</button>` +
      `<button class="chip${settings.fontFamily === "sans" ? " active" : ""}" style="flex:1" data-ff="sans" type="button">Без засечек</button></div></div>` +

      `<div class="settings-card"><div class="settings-title">Подсветка и экран</div>` +
      `<label class="switch-row"><div><div>Выделять стихи со ссылками</div><div class="card-sub">Цветная полоска, подсветка и число связей</div></div><input id="set-hl" type="checkbox"${settings.highlightRefs ? " checked" : ""}></label>` +
      (settings.highlightRefs
        ? `<div class="slider-head"><span>Яркость выделения</span><span class="accent-text">${Math.round(settings.highlightIntensity * 100)}%</span></div>` +
          `<input id="set-hli" class="range-input" type="range" min="0.15" max="1" step="0.05" value="${settings.highlightIntensity}">`
        : "") +
      `<div class="divider"></div>` +
      `<label class="switch-row"><div><div>Не гасить экран при чтении</div><div class="card-sub">На iPhone работает в ярлыке с iOS 18.4+</div></div><input id="set-wake" type="checkbox"${settings.keepScreenOn ? " checked" : ""}></label></div>` +

      `<div class="settings-card"><div class="settings-title">База, бэкап и импорт FB2</div>` +
      `<div class="stat-line"><span class="stat-label">Книг в базе:</span><span class="stat-val">${books.length}</span></div>` +
      `<div class="stat-line"><span class="stat-label">Перекрёстных связей:</span><span class="stat-val">${crossRefMeta.totalRefs.toLocaleString("ru-RU")}</span></div>` +
      `<div class="stat-line"><span class="stat-label">Стихов со ссылками:</span><span class="stat-val">${crossRefMeta.totalVerses.toLocaleString("ru-RU")}</span></div>` +
      `<div class="stat-line"><span class="stat-label">Источник:</span><span class="stat-val">${escapeHtml(crossRefMeta.sourceName || "")}</span></div>` +
      `<button id="btn-export-backup" class="btn-outline full" type="button">Сохранить бэкап (закладки, заметки)</button>` +
      `<button id="btn-import-backup" class="btn-outline full" type="button">Загрузить бэкап JSON</button>` +
      `<button id="btn-import-fb2" class="btn-primary full" type="button">Импортировать другой .fb2 с телефона</button></div>`;

    body.querySelectorAll("[data-th]").forEach((el) => el.addEventListener("click", () => {
      settings.theme = el.dataset.th; saveJson(LS.settings, settings); applySettings(); renderMore();
    }));
    body.querySelectorAll("[data-ff]").forEach((el) => el.addEventListener("click", () => {
      settings.fontFamily = el.dataset.ff; saveJson(LS.settings, settings); applySettings(); renderMore();
    }));
    $("set-fs").addEventListener("input", (e) => {
      settings.fontSize = Number(e.target.value); saveJson(LS.settings, settings); applySettings(); renderMore();
    });
    $("set-lh").addEventListener("input", (e) => {
      settings.lineHeight = Number(e.target.value); saveJson(LS.settings, settings); applySettings(); renderMore();
    });
    $("set-hl").addEventListener("change", (e) => {
      settings.highlightRefs = e.target.checked; saveJson(LS.settings, settings); applySettings(); renderMore();
    });
    const hli = $("set-hli");
    if (hli) hli.addEventListener("input", (e) => {
      settings.highlightIntensity = Number(e.target.value); saveJson(LS.settings, settings); applySettings(); renderMore();
    });
    $("set-wake").addEventListener("change", (e) => {
      settings.keepScreenOn = e.target.checked; saveJson(LS.settings, settings); updateWakeLock();
    });
    $("btn-export-backup").addEventListener("click", exportBackup);
    $("btn-import-backup").addEventListener("click", () => $("backup-file-input").click());
    $("btn-import-fb2").addEventListener("click", () => $("fb2-file-input").click());
  }

  function exportBackup() {
    const payload = JSON.stringify({ bookmarks, notes, historyList, settings, position }, null, 2);
    const blob = new Blob([payload], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "bible-backup.json";
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    showToast("Бэкап сохранён");
  }

  async function importBackupFile(file) {
    try {
      const data = JSON.parse(await file.text());
      if (data.bookmarks) { bookmarks = data.bookmarks; saveJson(LS.bookmarks, bookmarks); }
      if (data.notes) { notes = data.notes; saveJson(LS.notes, notes); }
      if (data.historyList) { historyList = data.historyList; saveJson(LS.history, historyList); }
      if (data.settings) { settings = Object.assign({}, defaultSettings, data.settings); saveJson(LS.settings, settings); applySettings(); }
      renderMore();
      showToast("Бэкап загружен");
    } catch { showToast("Не удалось прочитать файл бэкапа"); }
  }

  // === Импорт пользовательского FB2 прямо в браузере (UTF-8 / windows-1251) ===
  async function importFb2File(file) {
    try {
      $("loading-screen").classList.remove("hidden");
      setLoading(15, "Чтение FB2…", file.name);
      const buf = await file.arrayBuffer();
      const head = new TextDecoder("iso-8859-1").decode(buf.slice(0, 512));
      const encMatch = /encoding\s*=\s*["']([^"']+)["']/i.exec(head);
      const encRaw = (encMatch ? encMatch[1] : "utf-8").toLowerCase();
      const enc = encRaw.includes("1251") ? "windows-1251" : encRaw.includes("koi8") ? "koi8-r" : "utf-8";
      let xml = new TextDecoder(enc).decode(buf);
      xml = xml.replace(/&nbsp;/g, " ").replace(/&mdash;/g, "—").replace(/&ndash;/g, "–")
        .replace(/&laquo;/g, "«").replace(/&raquo;/g, "»").replace(/&hellip;/g, "…").replace(/&shy;/g, "");
      const doc = new DOMParser().parseFromString(xml, "text/xml");
      setLoading(55, "Разбор книг и стихов…");
      await new Promise((r) => setTimeout(r, 15));

      const parsed = parseFb2Dom(doc);
      if (!parsed.verses.length) throw new Error("Не удалось распознать стихи в этом FB2");
      setLoading(85, "Сохранение оффлайн…", `Книг: ${parsed.books.length}`);
      await idbSet("custom_bible", parsed);
      applyBibleData(parsed);
      initArcMap();
      backStack = []; updateBackButton();
      position = { verseKey: parsed.verses[0][0], scrollOffset: 0 };
      savePositionNow();
      scrollToRow(0, 0, null);
      renderToc();
      renderMore();
      $("loading-screen").classList.add("hidden");
      showToast(`Готово! Загружено книг: ${parsed.books.length}`);
    } catch (e) {
      $("loading-screen").classList.add("hidden");
      showToast("Ошибка FB2: " + (e.message || "неизвестный формат"));
    }
  }

  function parseFb2Dom(doc) {
    let book = null, ch = 0, vs = 0;
    const merged = new Map();

    const extractCh = (t) => {
      const m = /^(?:глава|гл\.?|псалом|пс\.?|песнь|часть|раздел)\s+(\d{1,3})\b\.?$/i.exec(t) || /^(\d{1,3})\.?$/.exec(t);
      if (m) { const n = Number(m[1]); return n >= 1 && n <= 200 ? n : null; }
      return null;
    };
    const append = (vn, raw, po) => {
      if (!book || vn <= 0 || vn >= 1000) return;
      if (ch <= 0) ch = 1;
      const txt = raw.replace(/[\x01\x02]/g, "").replace(INVIS_RE, "").replace(/\n/g, " ").replace(/\s+/g, " ").trim();
      if (!txt || txt === "*" || txt === "—") return;
      const k = makeKey(book, ch, vn);
      const prev = merged.get(k);
      if (!prev) merged.set(k, [k, book, ch, vn, txt, po]);
      else { prev[4] += (po || prev[5] ? "\n" : " ") + txt; prev[5] = prev[5] || po; }
      vs = vn;
    };
    const switchBook = (bid) => { book = bid; ch = BOOK_META_BY_ID.get(bid)[5] ? 1 : 0; vs = 0; };
    const isNote = (el) => {
      const t = (el.getAttribute("type") || "").toLowerCase();
      const href = el.getAttribute("l:href") || el.getAttribute("xlink:href") || el.getAttribute("href") || "";
      return t === "note" || href.startsWith("#n");
    };
    const plainNoNotes = (el, joinP = false) => {
      let s = "";
      for (const n of el.childNodes) {
        if (n.nodeType === 3) s += n.nodeValue;
        else if (n.nodeType === 1) {
          const tg = n.localName.toLowerCase();
          if (tg === "code" || (tg === "a" && isNote(n))) continue;
          if (joinP && (tg === "p" || tg === "empty-line") && s) s += " ";
          s += plainNoNotes(n, joinP);
        }
      }
      return s;
    };
    const collectPara = (el) => {
      let s = "";
      for (const n of el.childNodes) {
        if (n.nodeType === 3) s += n.nodeValue;
        else if (n.nodeType === 1) {
          const tg = n.localName.toLowerCase();
          if (tg === "code" || (tg === "a" && isNote(n))) continue;
          if (tg === "sup" || tg === "strong" || tg === "emphasis" || tg === "v") {
            const inner = plainNoNotes(n).trim();
            const m = /^\[?(\d{1,3})[\].):]?$/.exec(inner);
            if (m) { s += `\x01${m[1]}\x02 `; continue; }
          }
          s += collectPara(n);
        }
      }
      return s;
    };
    const walk = (el, inPoem) => {
      const tg = (el.localName || "").toLowerCase();
      if (tg === "description" || tg === "code") return;
      if (tg === "body" && /^(notes|comments)$/i.test(el.getAttribute("name") || "")) return;
      if (tg === "title" || tg === "subtitle") {
        const t = plainNoNotes(el, true).replace(/\s+/g, " ").trim();
        if (!t || NON_BOOK_HEADERS.has(normTitle(t))) return;
        const isSub = tg === "subtitle";
        if (!isSub) {
          const b = findBookByTitle(t);
          if (b) { switchBook(b); return; }
        } else {
          const eb = findExactBook(t, 5);
          if (eb && eb !== book) { switchBook(eb); return; }
        }
        const cn = extractCh(t);
        if (cn && book) { ch = cn; vs = 0; }
        return;
      }
      if (tg === "poem") { for (const c of el.children) walk(c, true); return; }
      if (tg === "p" || tg === "v") {
        const po = inPoem || tg === "v" ? 1 : 0;
        const raw = collectPara(el).trim();
        if (!raw) return;
        const tokens = [...raw.matchAll(/\x01(\d{1,3})\x02/g)];
        if (tokens.length) {
          if (!book) return;
          for (let i = 0; i < tokens.length; i++) {
            const vn = Number(tokens[i][1]);
            const end = i + 1 < tokens.length ? tokens[i + 1].index : raw.length;
            const body = raw.slice(tokens[i].index + tokens[i][0].length, end);
            if (body.trim()) append(vn, body, po); else vs = vn;
          }
          return;
        }
        const plain = raw.replace(/\s+/g, " ").trim();
        if (!book && plain.startsWith("[") && plain.length < 70) return;
        if (plain.length >= 10 && plain.length <= 70 && !plain.endsWith(",") && !plain.startsWith("[")) {
          const eb = findExactBook(plain, 8);
          if (eb && eb !== book) { switchBook(eb); return; }
        }
        if (!book) return;
        if (plain.length <= 25) {
          const cn = extractCh(plain);
          if (cn) { ch = cn; vs = 0; return; }
        }
        const pm = /^(?:\[(\d{1,3})\]|(\d{1,3})[.)])\s*([\s\S]+)$/.exec(plain) || /^(\d{1,3})[\s\u00A0]+([\s\S]+)$/.exec(plain);
        if (pm) {
          const vn = Number(pm[1] || pm[2]);
          const body = pm[3] !== undefined ? pm[3] : pm[2];
          if (vn >= 1 && vn <= 250 && (vs === 0 ? vn <= 3 : (vn >= vs && vn <= vs + 5) || vn === 1)) {
            append(vn, body, po); return;
          }
        }
        if (vs > 0 && ch > 0) append(vs, plain, po);
        return;
      }
      for (const c of el.children) walk(c, inPoem);
    };
    for (const c of doc.documentElement.children) {
      if ((c.localName || "").toLowerCase() === "body") walk(c, false);
    }

    const keys = Array.from(merged.keys()).sort((a, b) => a - b);
    const versesOut = [];
    const chSets = new Map(), cntMap = new Map(), firstMap = new Map();
    for (const k of keys) {
      const item = merged.get(k);
      versesOut.push(item);
      if (!chSets.has(item[1])) chSets.set(item[1], new Set());
      chSets.get(item[1]).add(item[2]);
      cntMap.set(item[1], (cntMap.get(item[1]) || 0) + 1);
      if (!firstMap.has(item[1])) firstMap.set(item[1], k);
    }
    const booksOut = [];
    for (const m of BOOKS_META) {
      const vc = cntMap.get(m[0]) || 0;
      if (vc > 0) booksOut.push([m[0], m[1], m[2], m[3], m[4], chSets.get(m[0]).size, vc, firstMap.get(m[0])]);
    }
    return { books: booksOut, verses: versesOut };
  }

  // === Привязка событий ===
  function bindUI() {
    document.querySelectorAll(".nav-btn").forEach((b) => b.addEventListener("click", () => switchTab(b.dataset.tab)));
    $("reader-topbar").addEventListener("click", () => switchTab("toc"));
    $("back-jump-btn").addEventListener("click", () => {
      if (!backStack.length) return;
      const top = backStack.pop();
      updateBackButton();
      switchTab("read");
      scrollToRow(findBestRow(top.verseKey), top.scrollOffset || 0, top.verseKey);
      savePositionNow();
    });

    $("reader-viewport").addEventListener("scroll", () => {
      if (!renderScrollRaf) {
        renderScrollRaf = requestAnimationFrame(() => {
          renderScrollRaf = 0;
          renderVisibleRows(true);
        });
      }
      clearTimeout(scrollSaveTimer);
      scrollSaveTimer = setTimeout(savePositionNow, 400);
    }, { passive: true });

    window.addEventListener("pagehide", savePositionNow);
    document.addEventListener("visibilitychange", () => {
      if (document.visibilityState === "hidden") savePositionNow();
      updateWakeLock();
    });

    // Bottom sheets
    $("sheet-backdrop").addEventListener("click", () => closeAllSheets());
    $("ref-close-btn").addEventListener("click", () => closeAllSheets());
    $("ref-back-btn").addEventListener("click", () => {
      if (refChain.length > 1) { refChain.pop(); renderRefSheet(); }
    });
    $("ref-bookmark-btn").addEventListener("click", () => {
      const k = refChain[refChain.length - 1];
      if (!k) return;
      if (bookmarks[k]) { delete bookmarks[k]; showToast("Закладка удалена"); }
      else { bookmarks[k] = { colorIndex: 0, tag: "", createdAt: Date.now() }; showToast("Добавлено в закладки"); }
      saveJson(LS.bookmarks, bookmarks);
      refreshVerseRow(k);
      renderRefSheet();
    });
    $("ref-jump-btn").addEventListener("click", () => {
      const k = refChain[refChain.length - 1];
      if (k) jumpToVerse(k, "Перекрёстная ссылка");
    });

    $("bm-cancel-btn").addEventListener("click", () => closeAllSheets());
    $("bm-save-btn").addEventListener("click", () => {
      if (!editingBmKey) return;
      bookmarks[editingBmKey] = {
        colorIndex: editingBmColor,
        tag: $("bm-tag-input").value.trim(),
        createdAt: Date.now()
      };
      saveJson(LS.bookmarks, bookmarks);
      refreshVerseRow(editingBmKey);
      closeAllSheets();
      showToast("Закладка сохранена");
      if (activeTab === "more" && moreSection === "bookmarks") renderMore();
    });

    $("book-picker-close").addEventListener("click", () => closeAllSheets());

    $("note-cancel-btn").addEventListener("click", () => $("note-modal").classList.add("hidden"));
    $("note-delete-btn").addEventListener("click", () => {
      if (!editingNoteKey) return;
      delete notes[editingNoteKey];
      saveJson(LS.notes, notes);
      refreshVerseRow(editingNoteKey);
      $("note-modal").classList.add("hidden");
      showToast("Заметка удалена");
      if (activeTab === "more" && moreSection === "notes") renderMore();
    });
    $("note-save-btn").addEventListener("click", () => {
      if (!editingNoteKey) return;
      const txt = $("note-textarea").value.trim();
      if (txt) notes[editingNoteKey] = { text: txt, updatedAt: Date.now() };
      else delete notes[editingNoteKey];
      saveJson(LS.notes, notes);
      refreshVerseRow(editingNoteKey);
      $("note-modal").classList.add("hidden");
      showToast(txt ? "Заметка сохранена" : "Заметка удалена");
      if (activeTab === "more" && moreSection === "notes") renderMore();
    });

    // TOC
    $("toc-back-btn").addEventListener("click", () => {
      if (tocChapter !== null) tocChapter = null; else tocBook = null;
      renderToc();
    });
    document.querySelectorAll("[data-toc]").forEach((b) => b.addEventListener("click", () => {
      tocSection = b.dataset.toc; tocBook = null; tocChapter = null; renderToc();
    }));

    // Поиск
    $("search-input").addEventListener("input", () => {
      clearTimeout(searchTimer);
      searchTimer = setTimeout(runSearch, 180);
    });
    $("search-clear-btn").addEventListener("click", () => { $("search-input").value = ""; runSearch(); });
    document.querySelectorAll("[data-search-filter]").forEach((b) => b.addEventListener("click", () => {
      searchFilter = b.dataset.searchFilter;
      searchBookId = null;
      document.querySelectorAll("[data-search-filter]").forEach((c) => c.classList.toggle("active", c === b));
      runSearch();
    }));
    $("search-book-btn").addEventListener("click", () => {
      openBookPicker("Поиск по книге", searchBookId, false, (bid) => {
        searchBookId = bid;
        if (bid) document.querySelectorAll("[data-search-filter]").forEach((c) => c.classList.remove("active"));
        runSearch();
      });
    });

    // Ещё
    document.querySelectorAll("[data-more]").forEach((b) => b.addEventListener("click", () => {
      moreSection = b.dataset.more; renderMore();
    }));

    // Импорт файлов
    $("fb2-file-input").addEventListener("change", (e) => {
      const f = e.target.files?.[0];
      e.target.value = "";
      if (f) importFb2File(f);
    });
    $("backup-file-input").addEventListener("change", (e) => {
      const f = e.target.files?.[0];
      e.target.value = "";
      if (f) importBackupFile(f);
    });

    runSearch();
  }

  document.addEventListener("DOMContentLoaded", boot);
})();
