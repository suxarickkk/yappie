package ru.bible.synodal.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class CrossRefDatabase(private val context: Context) {
    private var db: SQLiteDatabase? = null
    private var isDemoMode: Boolean = true
    private var cachedStatus: CrossRefStatus = CrossRefStatus()
    private val countsMap = HashMap<Int, Int>()
    private val demoEdgesByVerse = HashMap<Int, MutableList<CrossRefEdge>>()

    @Synchronized
    fun ensureOpen(): CrossRefStatus {
        if (db != null || demoEdgesByVerse.isNotEmpty()) {
            return cachedStatus
        }

        val assetNames = runCatching { context.assets.list("")?.toSet() ?: emptySet() }
            .getOrDefault(emptySet())

        if ("crossrefs.db" in assetNames) {
            val opened = runCatching { openExternalAssetDb() }.getOrNull()
            if (opened != null) {
                db = opened
                isDemoMode = false
                loadExternalMetadataAndCounts(opened)
                return cachedStatus
            }
        }

        // Резервный режим: встроенные классические ссылки
        isDemoMode = true
        countsMap.clear()
        demoEdgesByVerse.clear()
        for (edge in DemoCrossRefs.edges) {
            demoEdgesByVerse.getOrPut(edge.fromKey) { mutableListOf() }.add(edge)
            demoEdgesByVerse.getOrPut(edge.toKey) { mutableListOf() }
                .add(CrossRefEdge(edge.toKey, edge.fromKey, edge.weight))
            countsMap[edge.fromKey] = (countsMap[edge.fromKey] ?: 0) + 1
            countsMap[edge.toKey] = (countsMap[edge.toKey] ?: 0) + 1
        }
        cachedStatus = CrossRefStatus(
            isDemo = true,
            totalRefs = DemoCrossRefs.edges.size,
            totalVerses = countsMap.size,
            sourceName = "Встроенный демонстрационный набор",
            psalmScheme = "synodal_lxx",
            builtAt = ""
        )
        return cachedStatus
    }

    private fun openExternalAssetDb(): SQLiteDatabase {
        val targetFile: File = context.getDatabasePath("crossrefs_ext.db")
        targetFile.parentFile?.mkdirs()

        val assetLength = runCatching {
            context.assets.openFd("crossrefs.db").use { it.length }
        }.getOrDefault(-1L)

        val prefs = context.getSharedPreferences("crossrefs_meta", Context.MODE_PRIVATE)
        val savedLength = prefs.getLong("asset_length", -2L)

        val needCopy = !targetFile.exists() || targetFile.length() == 0L ||
            (assetLength > 0L && assetLength != savedLength)

        if (needCopy) {
            val tmpFile = File(targetFile.parentFile, "crossrefs_ext.db.tmp")
            context.assets.open("crossrefs.db").use { input ->
                FileOutputStream(tmpFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            if (targetFile.exists()) targetFile.delete()
            tmpFile.renameTo(targetFile)
            prefs.edit().putLong("asset_length", assetLength).apply()
        }

        return SQLiteDatabase.openDatabase(
            targetFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
    }

    private fun loadExternalMetadataAndCounts(database: SQLiteDatabase) {
        val meta = HashMap<String, String>()
        runCatching {
            database.rawQuery("SELECT key, value FROM meta", null).use { c ->
                while (c.moveToNext()) {
                    meta[c.getString(0)] = c.getString(1)
                }
            }
        }

        countsMap.clear()
        runCatching {
            database.rawQuery("SELECT verse_key, cnt FROM ref_counts", null).use { c ->
                while (c.moveToNext()) {
                    countsMap[c.getInt(0)] = c.getInt(1)
                }
            }
        }

        val totalRefs = meta["total_refs"]?.toIntOrNull() ?: runCatching {
            database.rawQuery("SELECT COUNT(*) FROM cross_refs", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }.getOrDefault(0)

        cachedStatus = CrossRefStatus(
            isDemo = false,
            totalRefs = totalRefs,
            totalVerses = countsMap.size,
            sourceName = meta["source_name"] ?: "crossrefs.db",
            psalmScheme = meta["psalm_scheme"] ?: "synodal_lxx",
            builtAt = meta["built_at"] ?: ""
        )
    }

    fun getStatus(): CrossRefStatus {
        ensureOpen()
        return cachedStatus
    }

    fun getCountsSnapshot(): Map<Int, Int> {
        ensureOpen()
        return countsMap.toMap()
    }

    suspend fun getRefsForVerse(verseKey: Int, limit: Int = 120): List<CrossRefEdge> =
        withContext(Dispatchers.IO) {
            ensureOpen()
            val external = db
            if (external == null || isDemoMode) {
                return@withContext demoEdgesByVerse[verseKey]
                    ?.sortedByDescending { it.weight }
                    ?.take(limit)
                    ?: emptyList()
            }
            val result = ArrayList<CrossRefEdge>(32)
            val keyStr = verseKey.toString()
            val sql = """
                SELECT from_key, to_key, weight FROM cross_refs WHERE from_key = ?
                UNION ALL
                SELECT to_key, from_key, weight FROM cross_refs WHERE to_key = ?
                ORDER BY weight DESC
                LIMIT ?
            """.trimIndent()
            external.rawQuery(sql, arrayOf(keyStr, keyStr, limit.toString())).use { c ->
                while (c.moveToNext()) {
                    result.add(CrossRefEdge(c.getInt(0), c.getInt(1), c.getInt(2)))
                }
            }
            result
        }

    /** Загрузка всех рёбер в компактные примитивные IntArray (минимум памяти на 185 000+ связях). */
    suspend fun loadEdgesCompact(): Triple<IntArray, IntArray, IntArray> =
        withContext(Dispatchers.IO) {
            ensureOpen()
            val external = db
            if (external == null || isDemoMode) {
                val sorted = DemoCrossRefs.edges.sortedByDescending { it.weight }
                val n = sorted.size
                val fromArr = IntArray(n)
                val toArr = IntArray(n)
                val wArr = IntArray(n)
                for (i in 0 until n) {
                    fromArr[i] = sorted[i].fromKey
                    toArr[i] = sorted[i].toKey
                    wArr[i] = sorted[i].weight
                }
                return@withContext Triple(fromArr, toArr, wArr)
            }

            val total = cachedStatus.totalRefs.coerceAtLeast(
                external.rawQuery("SELECT COUNT(*) FROM cross_refs", null).use { c ->
                    if (c.moveToFirst()) c.getInt(0) else 0
                }
            )
            val fromArr = IntArray(total)
            val toArr = IntArray(total)
            val wArr = IntArray(total)
            var idx = 0
            external.rawQuery(
                "SELECT from_key, to_key, weight FROM cross_refs ORDER BY weight DESC",
                null
            ).use { c ->
                while (c.moveToNext() && idx < total) {
                    fromArr[idx] = c.getInt(0)
                    toArr[idx] = c.getInt(1)
                    wArr[idx] = c.getInt(2)
                    idx++
                }
            }
            if (idx == total) {
                Triple(fromArr, toArr, wArr)
            } else {
                Triple(fromArr.copyOf(idx), toArr.copyOf(idx), wArr.copyOf(idx))
            }
        }
}
