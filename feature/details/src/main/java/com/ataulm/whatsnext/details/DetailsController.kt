package com.ataulm.whatsnext.details

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ataulm.letterboxd.ApiFilm
import com.ataulm.letterboxd.ApiFilmRelationshipUpdateRequest
import com.ataulm.letterboxd.ApiFilmStatistics
import com.ataulm.letterboxd.LetterboxdRepository
import com.ataulm.whatsnext.core.MainContext
import com.ataulm.whatsnext.model.FilmRating
import com.ataulm.whatsnext.model.FilmRelationship
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext

@HiltViewModel
class DetailsController @Inject constructor(
    private val letterboxdRepository: LetterboxdRepository,
    savedStateHandle: SavedStateHandle,
    @MainContext private val mainContext: CoroutineContext
) : ViewModel() {

    private val filmId: String = checkNotNull(savedStateHandle["filmId"])

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadFilmDetails()
    }

    fun loadFilmDetails() {
        _uiState.update { it.copy(isLoading = true, errorMessageRes = null) }
        viewModelScope.launch(mainContext) {
            // 1. Fetch film details (critical)
            try {
                val film = letterboxdRepository.film(filmId)
                _uiState.update { it.copy(film = film) }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessageRes = R.string.something_went_wrong
                    )
                }
                return@launch
            }

            // Community stats load alongside the relationship; the section is simply hidden if they fail.
            launch { loadStats() }

            // 2. Fetch film relationship (optional - won't block details if unauthenticated)
            try {
                val apiRelationship = letterboxdRepository.filmRelationship(filmId)
                val domainRelationship = FilmRelationship(
                    watched = apiRelationship.watched,
                    liked = apiRelationship.liked,
                    inWatchlist = apiRelationship.inWatchlist,
                    rating = FilmRating.fromFloat(apiRelationship.rating)
                )
                _uiState.update { it.copy(isLoading = false, relationship = domainRelationship) }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                // Simply mark loading as false and leave relationship as null
                _uiState.update { it.copy(isLoading = false, relationship = null) }
            }
        }
    }

    private suspend fun loadStats() {
        try {
            val stats = letterboxdRepository.filmStats(filmId)
            _uiState.update { it.copy(stats = stats) }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            _uiState.update { it.copy(stats = null) }
        }
    }

    fun toggleWatched() {
        val current = _uiState.value.relationship ?: return
        val newWatched = !current.watched
        val newRating = if (!newWatched) FilmRating.UNRATED else current.rating
        updateRelationship(
            watched = newWatched,
            liked = current.liked,
            inWatchlist = current.inWatchlist,
            rating = newRating
        )
    }

    fun toggleLiked() {
        val current = _uiState.value.relationship ?: return
        updateRelationship(
            watched = current.watched,
            liked = !current.liked,
            inWatchlist = current.inWatchlist,
            rating = current.rating
        )
    }

    fun setRating(newRating: FilmRating) {
        val current = _uiState.value.relationship ?: return
        val newWatched = if (newRating != FilmRating.UNRATED) true else current.watched
        updateRelationship(
            watched = newWatched,
            liked = current.liked,
            inWatchlist = current.inWatchlist,
            rating = newRating
        )
    }

    private fun updateRelationship(
        watched: Boolean,
        liked: Boolean,
        inWatchlist: Boolean,
        rating: FilmRating
    ) {
        _uiState.update { it.copy(isUpdatingRelationship = true) }
        viewModelScope.launch(mainContext) {
            try {
                val response = letterboxdRepository.updateFilmRelationship(
                    filmId,
                    ApiFilmRelationshipUpdateRequest(
                        watched = watched,
                        liked = liked,
                        inWatchlist = inWatchlist,
                        rating = rating.toApiValue()
                    )
                )
                val domainRelationship = FilmRelationship(
                    watched = response.data.watched,
                    liked = response.data.liked,
                    inWatchlist = response.data.inWatchlist,
                    rating = FilmRating.fromFloat(response.data.rating)
                )
                _uiState.update {
                    it.copy(
                        isUpdatingRelationship = false,
                        relationship = domainRelationship
                    )
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update { it.copy(isUpdatingRelationship = false) }
            }
        }
    }

    private fun FilmRating.toApiValue(): String {
        return when (this) {
            FilmRating.UNRATED -> "null"
            FilmRating.HALF -> "0.5"
            FilmRating.ONE -> "1"
            FilmRating.ONE_HALF -> "1.5"
            FilmRating.TWO -> "2"
            FilmRating.TWO_HALF -> "2.5"
            FilmRating.THREE -> "3"
            FilmRating.THREE_HALF -> "3.5"
            FilmRating.FOUR -> "4"
            FilmRating.FOUR_HALF -> "4.5"
            FilmRating.FIVE -> "5"
        }
    }

    data class UiState(
        val isLoading: Boolean = false,
        @StringRes val errorMessageRes: Int? = null,
        val film: ApiFilm? = null,
        val relationship: FilmRelationship? = null,
        val isUpdatingRelationship: Boolean = false,
        val stats: ApiFilmStatistics? = null
    )
}