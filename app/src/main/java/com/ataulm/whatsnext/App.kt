package com.ataulm.whatsnext

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.NavOptions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ataulm.whatsnext.details.DetailsRoute
import com.ataulm.whatsnext.nav.NavRoute
import com.ataulm.whatsnext.nav.NavigateToSearch
import com.ataulm.whatsnext.search.SearchRoute
import com.ataulm.whatsnext.signin.SignInRoute

@Composable
fun App(
    startDestination: String,
    onAppReady: () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    // How much content is scrolled beneath the status bar (0..1), reported by screens that scroll under it.
    // Screens that don't (sign-in, search) reset it to 0 when they're shown.
    var contentUnderStatusBar by remember { mutableFloatStateOf(0f) }
    Scaffold { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
            ) {
                composable(route = NavRoute.SIGN_IN) {
                    LaunchedEffect(Unit) {
                        contentUnderStatusBar = 0f
                        onAppReady()
                    }
                    val navOptions = NavOptions.Builder()
                        .setPopUpTo(route = NavRoute.SIGN_IN, inclusive = true)
                        .build()
                    SignInRoute(
                        navigateToSearch = NavigateToSearch {
                            navController.navigate(NavRoute.SEARCH, navOptions)
                        },
                    )
                }
                composable(route = NavRoute.SEARCH) {
                    LaunchedEffect(Unit) {
                        contentUnderStatusBar = 0f
                        onAppReady()
                    }
                    SearchRoute(
                        onFilmClick = { filmId ->
                            navController.navigate("film_detail/$filmId")
                        }
                    )
                }
                composable(route = NavRoute.FILM_DETAIL) { backStackEntry ->
                    val filmId = backStackEntry.arguments?.getString("filmId") ?: ""
                    DetailsRoute(
                        filmId = filmId,
                        onBackClick = { navController.popBackStack() },
                        onScrollUnderStatusBarChange = { contentUnderStatusBar = it },
                    )
                }
            }
            // Drawn above every screen so the status bar icons stay legible over any content.
            // It strengthens as content scrolls beneath the bar, where white text can clash with the icons.
            StatusBarProtection(
                strength = contentUnderStatusBar,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

/**
 * Translucent gradient behind the status bar, per the edge-to-edge "system bar protection" guidance.
 * It's taller than the status bar so it fades out rather than ending in a hard edge.
 *
 * [strength] 0 is a light scrim for imagery at rest; 1 is near-opaque, for when text is scrolled underneath.
 */
@Composable
private fun StatusBarProtection(
    strength: Float,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF14171C), // app background, so the strong state reads as the screen itself
    heightFactor: Float = 1.5f,
) {
    val density = LocalDensity.current
    val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val topAlpha = 0.6f + (0.95f - 0.6f) * strength
    val midAlpha = 0.35f + (0.85f - 0.35f) * strength
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBarHeight * heightFactor)
            .background(
                Brush.verticalGradient(
                    0f to color.copy(alpha = topAlpha),
                    0.65f to color.copy(alpha = midAlpha),
                    1f to Color.Transparent,
                )
            )
    )
}
