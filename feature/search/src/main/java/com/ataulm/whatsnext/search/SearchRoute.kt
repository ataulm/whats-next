package com.ataulm.whatsnext.search

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.ataulm.letterboxd.ApiFilmSummary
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
fun SearchRoute(
    onFilmClick: (String) -> Unit,
    controller: SearchController = hiltViewModel()
) {
    val uiState: SearchController.UiState by controller.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        uiState = uiState,
        onFilmClick = onFilmClick,
        onRetry = { controller.loadPopularFilms() }
    )
}

@Composable
fun SearchScreen(
    uiState: SearchController.UiState,
    onFilmClick: (String) -> Unit,
    onRetry: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14171C)) // Deep dark background matching movie theme
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Header Title
            Text(
                text = "Popular This Week",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 12.dp)
            )

            // Dynamic Content
            if (uiState.isLoading && uiState.popularFilms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFFFF9F54))
                }
            } else if (uiState.errorMessageRes != null && uiState.popularFilms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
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
                            Text(
                                text = "Retry",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 100.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(uiState.popularFilms) { film ->
                        FilmGridItem(
                            film = film,
                            onClick = { onFilmClick(film.id) }
                        )
                    }
                }
            }
        }

        // Floating Bottom Search Bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Search films, directors, or cast...",
                            color = Color(0xFF5D6370),
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp)),
                colors = TextFieldDefaults.textFieldColors(
                    backgroundColor = Color(0xFF242932),
                    textColor = Color.White,
                    cursorColor = Color(0xFFFF9F54),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent
                ),
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        // Search logic
                    }
                )
            )
        }
    }
}

@Composable
fun FilmGridItem(film: ApiFilmSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(6.dp)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF242932))
        ) {
            val posterUrl = film.poster.bestUrl()
            if (posterUrl != null) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = film.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = film.name,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = film.name,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        if (film.releaseYear != null) {
            Text(
                text = film.releaseYear.toString(),
                color = Color(0xFF888E9E),
                fontSize = 10.sp,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun com.ataulm.letterboxd.ApiImage?.bestUrl(): String? {
    if (this == null || sizes.isEmpty()) return null
    return sizes.maxByOrNull { it.width }?.url ?: sizes.firstOrNull()?.url
}

private val ApiFilmSummary.id: String
    get() = links.firstOrNull { it.type == "letterboxd" }?.id ?: ""

@HiltViewModel
class SearchController @Inject constructor(
    private val letterboxdRepository: LetterboxdRepository,
    @MainContext private val mainContext: CoroutineContext
) : ViewModel() {

    private val _uiState: MutableStateFlow<UiState> =
        MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadPopularFilms()
    }

    fun loadPopularFilms() {
        _uiState.update { it.copy(isLoading = true, errorMessageRes = null) }
        viewModelScope.launch(mainContext) {
            try {
                val films = letterboxdRepository.fetchPopularFilmsThisWeek()
                _uiState.update { it.copy(isLoading = false, popularFilms = films) }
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
        val popularFilms: List<ApiFilmSummary> = emptyList()
    )
}

@androidx.compose.ui.tooling.preview.Preview
@Composable
fun SearchScreenPreview() {
    SearchScreen(
        uiState = SearchController.UiState(
            popularFilms = listOf(
                ApiFilmSummary(
                    name = "Inception",
                    releaseYear = 2010,
                    directors = emptyList(),
                    poster = null,
                    links = emptyList()
                ),
                ApiFilmSummary(
                    name = "Pulp Fiction",
                    releaseYear = 1994,
                    directors = emptyList(),
                    poster = null,
                    links = emptyList()
                ),
                ApiFilmSummary(
                    name = "The Dark Knight",
                    releaseYear = 2008,
                    directors = emptyList(),
                    poster = null,
                    links = emptyList()
                )
            )
        ),
        onFilmClick = {}
    )
}
