package com.ataulm.whatsnext.search

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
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
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.collectLatest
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

    LaunchedEffect(Unit) {
        controller.loadRecentlyViewed()
    }

    SearchScreen(
        uiState = uiState,
        onQueryChange = { query -> controller.onQueryChange(query) },
        onSearchActiveChange = { active -> controller.onSearchActiveChange(active) },
        onFilmClick = onFilmClick,
        onRetry = { controller.loadPopularFilms() }
    )
}

@Composable
fun SearchScreen(
    uiState: SearchController.UiState,
    onQueryChange: (String) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onFilmClick: (String) -> Unit,
    onRetry: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(uiState.isSearchActive) {
        if (uiState.isSearchActive) {
            focusRequester.requestFocus()
        }
    }

    if (uiState.isSearchActive) {
        BackHandler {
            focusManager.clearFocus()
            onSearchActiveChange(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14171C)) // Deep dark background matching movie theme
    ) {
        // 1. Popular Films Grid (Main Screen Background Content)
        if (uiState.isLoading && uiState.popularFilms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFFFF9F54))
            }
        } else if (uiState.errorMessageRes != null && uiState.popularFilms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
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
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 120.dp), // Padding to avoid overlapping the bottom stories row
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Header Title (spans 3 columns!)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Popular This Week",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)
                    )
                }

                // Grid Items
                items(uiState.popularFilms) { film ->
                    FilmGridItem(
                        film = film,
                        onClick = { onFilmClick(film.id) }
                    )
                }
            }
        }

        // 2. Floating Bottom "Stories" Bar (always present, but layered behind search results overlay)
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            backgroundColor = Color(0xFF1E2229),
            elevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C313C).copy(alpha = 0.5f))
        ) {
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 0.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                // First Item: Search Button "Story"
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clickable { onSearchActiveChange(true) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF242932))
                                .border(
                                    1.5.dp,
                                    Color(0xFFFF9F54),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = Color(0xFFFF9F54),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Search",
                            color = Color(0xFFFF9F54),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Remaining Items: Recently Viewed circular movie stories!
                items(uiState.recentlyViewed) { film ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clickable { onFilmClick(film.id) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF242932))
                                .border(
                                    1.5.dp,
                                    Color(0xFF888E9E),
                                    CircleShape
                                )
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
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = film.name,
                                        color = Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = film.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // 3. Search Results Overlay (slides/fades on top of everything, including bottom bar!)
        if (uiState.isSearchActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF14171C))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding() // Safely shifts everything in the overlay below the status bar
                ) {
                    // Search Bar at the TOP of the search results overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        TextField(
                            value = uiState.searchQuery,
                            onValueChange = onQueryChange,
                            placeholder = {
                                Text(
                                    text = "Search films, directors, or cast...",
                                    color = Color(0xFF5D6370),
                                    fontSize = 15.sp
                                )
                            },
                            leadingIcon = {
                                IconButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        onSearchActiveChange(false)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White
                                    )
                                }
                            },
                            trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { onQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear",
                                            tint = Color.White
                                        )
                                    }
                                }
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .focusRequester(focusRequester),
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
                                fontSize = 15.sp
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                }
                            )
                        )
                    }

                    // Dynamic Search Results Content
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (uiState.isSearchLoading) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color(0xFFFF9F54))
                            }
                        } else if (uiState.searchErrorRes != null) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(uiState.searchErrorRes),
                                    color = Color(0xFFFF6B6B),
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else if (uiState.searchQuery.isBlank()) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = Color(0xFF5D6370),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Type to search films...",
                                        color = Color(0xFF888E9E),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        } else if (uiState.searchResults.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No results found for \"${uiState.searchQuery}\"",
                                    color = Color(0xFF888E9E),
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 24.dp)
                            ) {
                                items(uiState.searchResults) { film ->
                                    SearchResultItem(
                                        film = film,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onFilmClick(film.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchResultItem(film: ApiFilmSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Small Poster
        Box(
            modifier = Modifier
                .width(50.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(6.dp))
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
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Text Info
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = film.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            val yearAndDirectors = buildString {
                if (film.releaseYear != null) append(film.releaseYear)
                val directors = film.directors?.map { it.name } ?: emptyList()
                if (directors.isNotEmpty()) {
                    if (isNotEmpty()) append(" • ")
                    append("Dir: ${directors.joinToString()}")
                }
            }
            if (yearAndDirectors.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = yearAndDirectors,
                    color = Color(0xFF888E9E),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()

    private val _searchQueryFlow = MutableStateFlow("")

    init {
        loadPopularFilms()
        setupSearchDebounce()
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun setupSearchDebounce() {
        viewModelScope.launch(mainContext) {
            _searchQueryFlow
                .debounce(300)
                .collectLatest { query ->
                    if (query.isBlank()) {
                        _uiState.update {
                            it.copy(
                                isSearchLoading = false,
                                searchResults = emptyList(),
                                searchErrorRes = null
                            )
                        }
                    } else {
                        performSearch(query)
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(searchQuery = newQuery) }
        _searchQueryFlow.value = newQuery
        if (newQuery.isBlank()) {
            _uiState.update {
                it.copy(
                    isSearchLoading = false,
                    searchResults = emptyList(),
                    searchErrorRes = null
                )
            }
        } else {
            _uiState.update { it.copy(isSearchLoading = true, searchErrorRes = null) }
        }
    }

    fun onSearchActiveChange(active: Boolean) {
        _uiState.update { it.copy(isSearchActive = active) }
        if (!active) {
            onQueryChange("")
        }
    }

    private suspend fun performSearch(query: String) {
        try {
            val response = letterboxdRepository.search(query)
            val filmSummaries = response.searchItems
                .filter { it.type == "FilmSearchItem" && it.filmSummary != null }
                .map { it.filmSummary!! }
            _uiState.update {
                it.copy(
                    isSearchLoading = false,
                    searchResults = filmSummaries,
                    searchErrorRes = null
                )
            }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            _uiState.update {
                it.copy(
                    isSearchLoading = false,
                    searchErrorRes = R.string.something_went_wrong
                )
            }
        }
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

    fun loadRecentlyViewed() {
        viewModelScope.launch(mainContext) {
            try {
                val films = letterboxdRepository.fetchRecentlyViewed()
                _uiState.update { it.copy(recentlyViewed = films) }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
            }
        }
    }

    data class UiState(
        val isLoading: Boolean = false,
        @StringRes val errorMessageRes: Int? = null,
        val popularFilms: List<ApiFilmSummary> = emptyList(),
        val searchQuery: String = "",
        val isSearchActive: Boolean = false,
        val isSearchLoading: Boolean = false,
        val searchResults: List<ApiFilmSummary> = emptyList(),
        @StringRes val searchErrorRes: Int? = null,
        val recentlyViewed: List<ApiFilmSummary> = emptyList()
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
            ),
            recentlyViewed = listOf(
                ApiFilmSummary(
                    name = "Interstellar",
                    releaseYear = 2014,
                    directors = emptyList(),
                    poster = null,
                    links = emptyList()
                ),
                ApiFilmSummary(
                    name = "The Matrix",
                    releaseYear = 1999,
                    directors = emptyList(),
                    poster = null,
                    links = emptyList()
                )
            )
        ),
        onQueryChange = {},
        onSearchActiveChange = {},
        onFilmClick = {}
    )
}

@androidx.compose.ui.tooling.preview.Preview
@Composable
fun SearchScreenActivePreview() {
    SearchScreen(
        uiState = SearchController.UiState(
            searchQuery = "Nolan",
            isSearchActive = true,
            searchResults = listOf(
                ApiFilmSummary(
                    name = "Interstellar",
                    releaseYear = 2014,
                    directors = listOf(
                        com.ataulm.letterboxd.ApiContributor("1", "Christopher Nolan", null)
                    ),
                    poster = null,
                    links = emptyList()
                ),
                ApiFilmSummary(
                    name = "Tenet",
                    releaseYear = 2020,
                    directors = listOf(
                        com.ataulm.letterboxd.ApiContributor("1", "Christopher Nolan", null)
                    ),
                    poster = null,
                    links = emptyList()
                )
            )
        ),
        onQueryChange = {},
        onSearchActiveChange = {},
        onFilmClick = {}
    )
}
