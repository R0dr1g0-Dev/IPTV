package com.romeu.meuappiptv.data

import androidx.room.*

// ============================================================
// T11 P4 — Cache local do catálogo de dramas APIShort.
// Metadados imutáveis: nome, cover, sinopse, episódios (count), tags.
// Sync diário upserta novos itens; episódios m3u8 NUNCA ficam aqui.
// ============================================================

@Entity(tableName = "drama_catalog")
data class DramaCatalogEntity(
    @PrimaryKey val platformCode: String,  // "{platform}_{code}" — ex: "shortmax_829641"
    val platform: String,
    val code: String,
    val name: String,
    val cover: String,
    val synopsis: String = "",
    val episodeCount: Int = 0,
    val tagsJson: String = "[]",           // JSON array de strings
    val views: Long = 0,
    val dubbed: Int = 0,                   // T17-F1 — 1 = versão DUBLADA (0 = legendada/original)
    val addedAt: Long = System.currentTimeMillis()
) {
    /** Converte para DramaItem do ApishortApi. */
    fun toDramaItem(): DramaItem {
        val tags = try {
            org.json.JSONArray(tagsJson).let { arr ->
                (0 until arr.length()).map { arr.optString(it) }
            }
        } catch (_: Exception) { emptyList() }
        return DramaItem(
            platform = platform,
            code = code,
            name = name,
            rawName = name,
            cover = cover,
            synopsis = synopsis,
            episodeCount = episodeCount,
            tags = tags,
            views = views,
            dublado = dubbed == 1
        )
    }

    companion object {
        fun fromDramaItem(item: DramaItem): DramaCatalogEntity = DramaCatalogEntity(
            platformCode = "${item.platform}_${item.code}",
            platform = item.platform,
            code = item.code,
            name = item.name,
            cover = item.cover,
            synopsis = item.synopsis,
            episodeCount = item.episodeCount,
            tagsJson = org.json.JSONArray(item.tags).toString(),
            views = item.views,
            dubbed = if (item.dublado) 1 else 0
        )
    }
}

@Dao
interface DramaCatalogDao {
    @Query("SELECT * FROM drama_catalog ORDER BY name COLLATE NOCASE ASC")
    suspend fun all(): List<DramaCatalogEntity>

    @Query("SELECT * FROM drama_catalog WHERE name LIKE '%' || :query || '%' COLLATE NOCASE LIMIT 50")
    suspend fun search(query: String): List<DramaCatalogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DramaCatalogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DramaCatalogEntity)

    @Query("SELECT COUNT(*) FROM drama_catalog")
    suspend fun count(): Int

    @Query("DELETE FROM drama_catalog")
    suspend fun clear()

    @Query("SELECT * FROM drama_catalog WHERE platform = :platform")
    suspend fun byPlatform(platform: String): List<DramaCatalogEntity>

    @Query("SELECT * FROM drama_catalog WHERE addedAt < :beforeMs")
    suspend fun olderThan(beforeMs: Long): List<DramaCatalogEntity>
}

// ============================================================
// T17-F4 — COLLECTION de EPISÓDIOS separada do catálogo.
// PK composta (platformCode, numero); urlsJson = mapa qualidade→url.
// TTL de uso igual ao das prefs (<5h); linhas velhas são podadas no sync.
// ============================================================

@Entity(tableName = "drama_episodes", primaryKeys = ["platformCode", "numero"])
data class DramaEpisodeEntity(
    val platformCode: String,   // "{platform}_{code}"
    val numero: Int,
    val platform: String,
    val code: String,
    val titulo: String = "",
    val urlsJson: String = "{}", // mapa qualidade→m3u8
    val ts: Long = System.currentTimeMillis()
) {
    /** Converte para DramaEpisodioHls; null se não tiver URL nenhuma. */
    fun toHls(): DramaEpisodioHls? = try {
        val o = org.json.JSONObject(urlsJson)
        val map = mutableMapOf<String, String>()
        o.keys().forEach { k -> map[k] = o.optString(k) }
        if (map.isEmpty()) null else DramaEpisodioHls(numero, titulo, 0, map)
    } catch (_: Exception) { null }

    companion object {
        fun fromHls(platformCode: String, platform: String, code: String, e: DramaEpisodioHls): DramaEpisodeEntity =
            DramaEpisodeEntity(
                platformCode = platformCode,
                numero = e.numero,
                platform = platform,
                code = code,
                titulo = e.titulo,
                urlsJson = org.json.JSONObject(e.urls).toString()
            )
    }
}

@Dao
interface DramaEpisodeDao {
    @Query("SELECT * FROM drama_episodes WHERE platformCode = :pc ORDER BY numero ASC")
    suspend fun byTitle(pc: String): List<DramaEpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DramaEpisodeEntity>)

    /** Limpeza: apaga eps de títulos sumidos/velhos (evita crescimento infinito). */
    @Query("DELETE FROM drama_episodes WHERE ts < :beforeMs")
    suspend fun deleteOlderThan(beforeMs: Long)
}
