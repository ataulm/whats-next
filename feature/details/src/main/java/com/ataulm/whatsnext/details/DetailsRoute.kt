package com.ataulm.whatsnext.details

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.ataulm.letterboxd.ApiFilm
import com.ataulm.letterboxd.ApiImage
import com.ataulm.letterboxd.LetterboxdRepository
import com.ataulm.whatsnext.core.MainContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.CoroutineContext

@Composable
fun DetailsRoute(
    filmId: String,
    onBackClick: () -> Unit = {},
    controller: DetailsController = hiltViewModel()
) {
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    DetailsScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onRetry = { controller.loadFilmDetails() }
    )
}

@Composable
fun DetailsScreen(
    uiState: DetailsController.UiState,
    onBackClick: () -> Unit = {},
    onRetry: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14171C))
    ) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFFFF9F54))
            }
        } else if (uiState.errorMessageRes != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = stringResource(uiState.errorMessageRes),
                        color = Color(0xFFFF6B6B),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = Color(0xFFFF9F54),
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        } else if (uiState.film != null) {
            val film = uiState.film
            // Scrollable column with details
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header Backdrop Image
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    val backdropUrl = film.backdrop.bestUrl()
                    if (backdropUrl != null) {
                        AsyncImage(
                            model = backdropUrl,
                            contentDescription = "Backdrop",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF1E2229))
                        )
                    }
                    // Overlay gradient
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFF14171C)
                                    )
                                )
                            )
                    )
                }

                // Film Title & Metadata Info Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-40).dp), // pull up to overlap backdrop
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Small floating poster
                    Box(
                        modifier = Modifier
                            .width(100.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF242932))
                            .shadow(8.dp)
                    ) {
                        val posterUrl = film.poster.bestUrl()
                        if (posterUrl != null) {
                            AsyncImage(
                                model = posterUrl,
                                contentDescription = "Poster",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Text Metadata
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = film.name,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 28.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        val yearAndRuntime = buildString {
                            if (film.releaseYear != null) append(film.releaseYear)
                            if (film.runtimeMinutes != null) {
                                if (isNotEmpty()) append(" • ")
                                append("${film.runtimeMinutes} mins")
                            }
                        }
                        if (yearAndRuntime.isNotEmpty()) {
                            Text(
                                text = yearAndRuntime,
                                color = Color(0xFF888E9E),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Main Details Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-20).dp)
                ) {
                    // Tagline
                    val tagline = film.tagline
                    if (!tagline.isNullOrBlank()) {
                        Text(
                            text = tagline,
                            color = Color(0xFFFF9F54),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                    }

                    // Genres row
                    val genres = film.genres
                    if (!genres.isNullOrEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            genres.forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF242932), RoundedCornerShape(16.dp))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = genre.name,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Synopsis / Description
                    val description = film.description
                    if (!description.isNullOrBlank()) {
                        Text(
                            text = "Synopsis",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Text(
                            text = description,
                            color = Color(0xFFE6EDF3),
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(bottom = 24.dp)
                        )
                    }

                    // Directors
                    val directors = film.contributions?.find { it.type == "Director" }?.contributors ?: emptyList()
                    if (directors.isNotEmpty()) {
                        Text(
                            text = "Director",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Text(
                            text = directors.joinToString { it.name },
                            color = Color(0xFF888E9E),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 24.dp)
                        )
                    }

                    // Cast / Actors
                    val actors = film.contributions?.find { it.type == "Actor" }?.contributors ?: emptyList()
                    if (actors.isNotEmpty()) {
                        Text(
                            text = "Cast",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 24.dp)
                        ) {
                            actors.take(10).forEach { actor ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = actor.name,
                                        color = Color(0xFFE6EDF3),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val characterName = actor.characterName
                                    if (characterName != null) {
                                        Text(
                                            text = characterName,
                                            color = Color(0xFF888E9E),
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.navigationBarsPadding().height(24.dp))
                }
            }
        }

        // Floating Back Button
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp)
                .size(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.5f))
        ) {
            Icon(
                imageVector = ArrowBackIcon,
                contentDescription = "Back",
                tint = Color.White
            )
        }
    }
}

private fun ApiImage?.bestUrl(): String? {
    if (this == null || sizes.isEmpty()) return null
    return sizes.maxByOrNull { it.width }?.url ?: sizes.firstOrNull()?.url
}

val ArrowBackIcon: ImageVector
    get() = ImageVector.Builder(
        name = "ArrowBack",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(20f, 11f)
            lineTo(7.8f, 11f)
            lineTo(13.4f, 5.4f)
            lineTo(12f, 4f)
            lineTo(4f, 12f)
            lineTo(12f, 20f)
            lineTo(13.4f, 18.6f)
            lineTo(7.8f, 13f)
            lineTo(20f, 13f)
            close()
        }
    }.build()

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
            try {
                val film = letterboxdRepository.film(filmId)
                _uiState.update { it.copy(isLoading = false, film = film) }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessageRes = R.string.something_went_wrong
                    )
                }
            }
        }
    }

    data class UiState(
        val isLoading: Boolean = false,
        @StringRes val errorMessageRes: Int? = null,
        val film: ApiFilm? = null
    )
}

@androidx.compose.ui.tooling.preview.Preview
@Composable
fun DetailsScreenPreview() {
    DetailsScreen(
        uiState = DetailsController.UiState(
            film = ApiFilm(
                name = "Inception",
                tagline = "Your mind is the scene of the crime.",
                description = "A thief who steals corporate secrets through the use of dream-sharing technology is given the inverse task of planting an idea into the mind of a C.E.O.",
                releaseYear = 2010,
                runtimeMinutes = 148,
                poster = null,
                backdrop = null,
                links = emptyList(),
                genres = listOf(
                    com.ataulm.letterboxd.ApiGenre("1", "Action"),
                    com.ataulm.letterboxd.ApiGenre("2", "Sci-Fi")
                ),
                contributions = listOf(
                    com.ataulm.letterboxd.ApiContribution(
                        type = "Director",
                        contributors = listOf(
                            com.ataulm.letterboxd.ApiContributor("1", "Christopher Nolan", null)
                        )
                    ),
                    com.ataulm.letterboxd.ApiContribution(
                        type = "Actor",
                        contributors = listOf(
                            com.ataulm.letterboxd.ApiContributor("2", "Leonardo DiCaprio", "Cobb"),
                            com.ataulm.letterboxd.ApiContributor("3", "Joseph Gordon-Levitt", "Arthur")
                        )
                    )
                )
            )
        )
    )
}
