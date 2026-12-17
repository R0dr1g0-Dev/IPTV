package com.romeu.meuappiptv.data

import androidx.room.*

@Entity(tableName = "dramaflix_items")
data class DramaflixItem(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val thumbUrl: String,
    val isDrama: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "dramaflix_episodes")
data class DramaflixEpisode(
    @PrimaryKey val id: String,
    val dramaId: String,
    val title: String,
    val url: String,
    val episodeNumber: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_searches")
data class RecentSearch(
    @PrimaryKey val query: String,
    val itemId: String? = null,
    val tipo: String? = null,
    val poster: String? = null,
    val extraData: String? = null, // Used for auxiliary data like AUTH_NOME
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "tmdb_cache")
data class TMDBCache(
    @PrimaryKey val key: String, // e.g., "details_movie_123", "recommendations_tv_456"
    val json: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "genres")
data class Genre(
    @PrimaryKey val id: Int,
    val name: String,
    val type: String // "movie" or "tv"
)

// ==================== Catálogo próprio (08/12) ====================
// Cada VEZ que um drama é reproduzido vira um registro permanente desta tabela:
// o app vai montando o próprio catálogo (independe de a APIShort viver ou não).
// Espelhado em Firestore `dramas_proprios/{id}` pra compartilhar entre aparelhos.
@Entity(tableName = "dramas_reproduzidos")
data class DramaReproduzido(
    @PrimaryKey val id: String,          // = MidiaItem.id (drama_as_… / drama_dd_…)
    val platform: String,
    val code: String,
    val nome: String,
    val capa: String,
    val sinopse: String,
    val qtdEps: Int,
    val primeiraVezMs: Long,
    val ultimaVezMs: Long,
    val reproducoes: Int
)

@Dao
interface DramaReproduzidoDao {
    @Query("SELECT * FROM dramas_reproduzidos WHERE id = :id LIMIT 1")
    suspend fun get(id: String): DramaReproduzido?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(d: DramaReproduzido)

    @Query("SELECT * FROM dramas_reproduzidos ORDER BY ultimaVezMs DESC")
    suspend fun todos(): List<DramaReproduzido>
}

@Dao
interface DramaflixDao {
    @Query("SELECT * FROM dramaflix_items ORDER BY timestamp DESC")
    suspend fun getAllDramas(): List<DramaflixItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDramas(items: List<DramaflixItem>)

    @Query("SELECT * FROM dramaflix_episodes WHERE dramaId = :dramaId ORDER BY episodeNumber ASC")
    suspend fun getEpisodes(dramaId: String): List<DramaflixEpisode>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(items: List<DramaflixEpisode>)

    @Query("DELETE FROM dramaflix_items")
    suspend fun clearDramas()

    // Recent Searches
    @Query("SELECT * FROM recent_searches ORDER BY timestamp DESC LIMIT 10")
    suspend fun getRecentSearches(): List<RecentSearch>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentSearch(search: RecentSearch)

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun deleteRecentSearch(query: String)

    // TMDB Cache
    @Query("SELECT * FROM tmdb_cache WHERE `key` = :key")
    suspend fun getTMDBCache(key: String): TMDBCache?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTMDBCache(cache: TMDBCache)

    // Genres
    @Query("SELECT * FROM genres WHERE type = :type")
    suspend fun getGenres(type: String): List<Genre>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGenres(genres: List<Genre>)

    // Auth helpers
    @Query("SELECT extraData FROM recent_searches WHERE query = 'AUTH_NOME' LIMIT 1")
    suspend fun getRecentUserNome(): String?
}

@Database(entities = [DramaflixItem::class, DramaflixEpisode::class, RecentSearch::class, TMDBCache::class, Genre::class, DramaCatalogEntity::class, DramaEpisodeEntity::class, DramaReproduzido::class], version = 6) // v6 (08/12): +dramas_reproduzidos (catálogo próprio); v5: +drama_episodes
abstract class AppDatabase : RoomDatabase() {
    abstract fun dramaflixDao(): DramaflixDao
    abstract fun dramaCatalogDao(): DramaCatalogDao
    abstract fun dramaEpisodeDao(): DramaEpisodeDao
    abstract fun dramaReproduzidoDao(): DramaReproduzidoDao
}
