package com.ataulm.letterboxd

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class LetterboxdRepositoryImpl @Inject constructor(
    private val letterboxdApi: LetterboxdApi,
    private val authRepository: AuthRepository,
    private val whatsNextDao: WhatsNextDao
) : LetterboxdRepository, LetterboxdApi by letterboxdApi {

    override suspend fun login(username: String, password: String) {
        authRepository.login(username, password)
    }

    override fun logout() {
        authRepository.clearUserTokens()
    }

    override fun hasUserAccessToken(): Boolean {
        return authRepository.getUserAccessToken() != null
    }

    override suspend fun fetchRecentlyViewed(): List<ApiFilmSummary> {
        return whatsNextDao.getRecentlyViewed(limit = 10).map { detail ->
            ApiFilmSummary(
                name = detail.name,
                releaseYear = detail.releaseYear,
                directors = null,
                poster = detail.poster,
                links = detail.links
            )
        }
    }

    override suspend fun film(letterboxdId: String): ApiFilm {
        return try {
            val apiFilm = letterboxdApi.film(letterboxdId)
            whatsNextDao.insertAndPruneFilmDetail(apiFilm.toEntity(letterboxdId), maxItems = 100)
            apiFilm
        } catch (exception: Exception) {
            if (exception is kotlinx.coroutines.CancellationException) throw exception
            val cached = whatsNextDao.getFilmDetail(letterboxdId)
            if (cached != null) {
                // Keep it fresh in LRU list by updating its lastAccessed timestamp
                whatsNextDao.insertFilmDetail(cached.copy(lastAccessed = System.currentTimeMillis()))
                cached.toApi()
            } else {
                throw exception
            }
        }
    }

    override suspend fun fetchPopularFilmsThisWeek(): List<ApiFilmSummary> {
        return try {
            val response = popularFilmsThisWeek(
                cursor = null,
                perPage = 50,
                sort = "FilmPopularityThisWeek"
            )
            val films = response.items
            whatsNextDao.clearPopularFilms()
            whatsNextDao.insertPopularFilms(films.mapIndexed { index, film -> film.toEntity(index) })
            films
        } catch (exception: Exception) {
            if (exception is kotlinx.coroutines.CancellationException) throw exception
            val cached = whatsNextDao.getPopularFilms()
            if (cached.isNotEmpty()) {
                cached.map { it.toApi() }
            } else {
                throw exception
            }
        }
    }

    override suspend fun popularFilmsThisWeek(cursor: String?, perPage: Int, sort: String): ApiPopularFilmsThisWeekResponse {
        return try {
            val response = letterboxdApi.popularFilmsThisWeek(cursor, perPage, sort)
            if (cursor == null) {
                whatsNextDao.clearPopularFilms()
                whatsNextDao.insertPopularFilms(response.items.mapIndexed { index, film -> film.toEntity(index) })
            }
            response
        } catch (exception: Exception) {
            if (exception is kotlinx.coroutines.CancellationException) throw exception
            if (cursor == null) {
                val cached = whatsNextDao.getPopularFilms()
                if (cached.isNotEmpty()) {
                    ApiPopularFilmsThisWeekResponse(
                        cursor = null,
                        items = cached.map { it.toApi() }
                    )
                } else {
                    throw exception
                }
            } else {
                throw exception
            }
        }
    }
}

private fun ApiFilmSummary.toEntity(index: Int): CachedPopularFilm {
    return CachedPopularFilm(
        letterboxdId = links.firstOrNull { it.type == "letterboxd" }?.id ?: "",
        name = name,
        releaseYear = releaseYear,
        poster = poster,
        links = links,
        indexOrder = index
    )
}

private fun CachedPopularFilm.toApi(): ApiFilmSummary {
    return ApiFilmSummary(
        name = name,
        releaseYear = releaseYear,
        directors = null,
        poster = poster,
        links = links
    )
}

private fun ApiFilm.toEntity(id: String): CachedFilmDetail {
    return CachedFilmDetail(
        letterboxdId = id,
        name = name,
        tagline = tagline,
        description = description,
        releaseYear = releaseYear,
        runtimeMinutes = runtimeMinutes,
        poster = poster,
        backdrop = backdrop,
        links = links,
        genres = genres,
        contributions = contributions
    )
}

private fun CachedFilmDetail.toApi(): ApiFilm {
    return ApiFilm(
        name = name,
        tagline = tagline,
        description = description,
        releaseYear = releaseYear,
        runtimeMinutes = runtimeMinutes,
        poster = poster,
        backdrop = backdrop,
        links = links,
        genres = genres,
        contributions = contributions
    )
}
