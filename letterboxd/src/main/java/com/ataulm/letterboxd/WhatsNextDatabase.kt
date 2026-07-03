package com.ataulm.letterboxd

import androidx.room.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@Entity(tableName = "popular_films")
data class CachedPopularFilm(
    @PrimaryKey val letterboxdId: String,
    val name: String,
    val releaseYear: Int?,
    val poster: ApiImage?,
    val links: List<ApiLink>,
    val indexOrder: Int
)

@Entity(tableName = "film_details")
data class CachedFilmDetail(
    @PrimaryKey val letterboxdId: String,
    val name: String,
    val tagline: String?,
    val description: String?,
    val releaseYear: Int?,
    val runtimeMinutes: Int?,
    val poster: ApiImage?,
    val backdrop: ApiImage?,
    val links: List<ApiLink>,
    val genres: List<ApiGenre>?,
    val contributions: List<ApiContribution>?,
    val lastAccessed: Long = System.currentTimeMillis()
)

internal object WhatsNextTypeConverters {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    private val genresType = Types.newParameterizedType(List::class.java, ApiGenre::class.java)
    private val genresAdapter = moshi.adapter<List<ApiGenre>>(genresType)

    private val contributionsType = Types.newParameterizedType(List::class.java, ApiContribution::class.java)
    private val contributionsAdapter = moshi.adapter<List<ApiContribution>>(contributionsType)

    private val linksType = Types.newParameterizedType(List::class.java, ApiLink::class.java)
    private val linksAdapter = moshi.adapter<List<ApiLink>>(linksType)

    private val posterAdapter = moshi.adapter(ApiImage::class.java)

    @TypeConverter
    @JvmStatic
    fun fromGenres(genres: List<ApiGenre>?): String? = genres?.let { genresAdapter.toJson(it) }

    @TypeConverter
    @JvmStatic
    fun toGenres(json: String?): List<ApiGenre>? = json?.let { genresAdapter.fromJson(it) }

    @TypeConverter
    @JvmStatic
    fun fromContributions(contributions: List<ApiContribution>?): String? = contributions?.let { contributionsAdapter.toJson(it) }

    @TypeConverter
    @JvmStatic
    fun toContributions(json: String?): List<ApiContribution>? = json?.let { contributionsAdapter.fromJson(it) }

    @TypeConverter
    @JvmStatic
    fun fromImage(apiImage: ApiImage?): String? = apiImage?.let { apiImageAdapter().toJson(it) }

    @TypeConverter
    @JvmStatic
    fun toImage(json: String?): ApiImage? {
        if (json.isNullOrEmpty()) return null
        return apiImageAdapter.fromJson(json)
    }

    @TypeConverter
    @JvmStatic
    fun fromLinksList(links: List<ApiLink>?): String? = links?.let { linksAdapter.toJson(it) }

    @TypeConverter
    @JvmStatic
    fun toLinksList(json: String?): List<ApiLink>? = json?.let { linksAdapter.fromJson(it) }

    private fun apiImageAdapter() = moshi.adapter(ApiImage::class.java)
    private val apiImageAdapter = moshi.adapter(ApiImage::class.java)
}

@Dao
interface WhatsNextDao {

    @Query("SELECT * FROM popular_films ORDER BY indexOrder ASC")
    suspend fun getPopularFilms(): List<CachedPopularFilm>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPopularFilms(films: List<CachedPopularFilm>)

    @Query("DELETE FROM popular_films")
    suspend fun clearPopularFilms()

    @Query("SELECT * FROM film_details WHERE letterboxdId = :id")
    suspend fun getFilmDetail(id: String): CachedFilmDetail?

    @Query("SELECT * FROM film_details ORDER BY lastAccessed DESC LIMIT :limit")
    suspend fun getRecentlyViewed(limit: Int): List<CachedFilmDetail>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFilmDetail(film: CachedFilmDetail)

    @Query("DELETE FROM film_details WHERE letterboxdId NOT IN (SELECT letterboxdId FROM film_details ORDER BY lastAccessed DESC LIMIT :maxItems)")
    suspend fun pruneFilmDetails(maxItems: Int)

    @Transaction
    suspend fun insertAndPruneFilmDetail(film: CachedFilmDetail, maxItems: Int = 100) {
        insertFilmDetail(film)
        pruneFilmDetails(maxItems)
    }
}

@Database(
    entities = [CachedPopularFilm::class, CachedFilmDetail::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(WhatsNextTypeConverters::class)
abstract class WhatsNextDatabase : RoomDatabase() {
    abstract fun dao(): WhatsNextDao
}
