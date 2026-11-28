package com.ataulm.whatsnext.details

import android.content.res.Resources
import android.icu.text.CompactDecimalFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ataulm.letterboxd.ApiFilmStatistics
import com.ataulm.letterboxd.ApiFilmStatisticsCounts
import com.ataulm.letterboxd.ApiRatingsHistogramBar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val BarColor = Color(0xFF5C6370)
private val SecondaryTextColor = Color(0xFF8B949E)
private val AccentColor = Color(0xFFFF9F54)
private val MarkerColor = Color.White.copy(alpha = 0.8f)
private val BarGap = 2.dp

/**
 * Letterboxd-style histogram of how members rated the film, from half a star to five stars.
 *
 * This is the Compose take on the ExploreByTouchHelper approach used by the old View-based widget:
 * rather than a virtual view hierarchy, each bar is its own composable with semantics, so it gets
 * its own accessibility node. As before:
 * - each interval with a meaningful share is described ("35 percent rated 4 stars"); intervals
 *   that round to 0% are left out, mirroring how sighted users skim the chart for where ratings are
 * - each interval's bounds span the full chart height, so touching the empty space above a short
 *   bar still focuses it during Explore-by-Touch
 * Compose routes hover events to semantics nodes itself, so there's no dispatchHoverEvent override.
 */
@Composable
fun RatingsDistribution(
    stats: ApiFilmStatistics,
    hasRatedFilm: Boolean,
    modifier: Modifier = Modifier,
) {
    val average = stats.rating ?: return
    val histogram = stats.ratingsHistogram
    if (histogram.isEmpty()) return

    // Until the member has rated the film, the community's view is hidden (but can be revealed) so
    // it doesn't anchor their own rating. Once they've rated, it's always shown and can't be hidden.
    var revealed by rememberSaveable { mutableStateOf(false) }
    val showRatings = hasRatedFilm || revealed
    val resources = LocalContext.current.resources

    Column(modifier = modifier.semantics { isTraversalGroup = true }) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The count is shown even while the score is hidden: it says nothing about how people
            // rated the film, but it does tell you whether the score is worth a peek.
            val ratingsCount = stats.counts.ratings
            val title = stringResource(R.string.ratings_title)
            val compactCount = resources.getQuantityString(
                R.plurals.ratings_count,
                ratingsCount,
                CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT)
                    .format(ratingsCount),
            )
            // Same precision as what's on screen, in words: "1.3M" is spoken as "1.3 million".
            val spokenCount = resources.getQuantityString(
                R.plurals.ratings_count,
                ratingsCount,
                CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.LONG)
                    .format(ratingsCount),
            )
            Text(
                text = buildAnnotatedString {
                    append(title)
                    withStyle(SpanStyle(color = SecondaryTextColor, fontWeight = FontWeight.Normal)) {
                        append(" (")
                        append(compactCount)
                        append(")")
                    }
                },
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics {
                        heading()
                        contentDescription = "$title, $spokenCount"
                    },
            )
            if (!hasRatedFilm) {
                val toggleLabel = stringResource(
                    if (revealed) R.string.ratings_hide_description else R.string.ratings_show_description
                )
                // Not a TextButton: its min width and padding centre the label, leaving the text
                // inset from the content edge. Here the text sits flush right, and the touch target
                // still meets 48dp by extending leftwards.
                Box(
                    contentAlignment = Alignment.CenterEnd,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { revealed = !revealed }
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .padding(start = 12.dp)
                        .clearAndSetSemantics {
                            contentDescription = toggleLabel
                            role = Role.Button
                            onClick { revealed = !revealed; true }
                        },
                ) {
                    Text(
                        text = stringResource(if (revealed) R.string.ratings_hide else R.string.ratings_show),
                        color = AccentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }

        if (showRatings) {
            RatingsChart(
                histogram = histogram,
                average = average,
            )
        }
    }
}

/**
 * Bars show where the ratings are (height only, one colour); the average is a separate marker placed
 * at its exact position on the rating axis, between bars if need be. Encoding the average in the
 * bars' colour would mislead for polarising films: the "hottest" bars would be near-empty ones in
 * the middle while the two tall bars at the extremes looked coldest.
 */
@Composable
private fun RatingsChart(
    histogram: List<ApiRatingsHistogramBar>,
    average: Float,
) {
    val resources = LocalContext.current.resources
    val totalCount = histogram.sumOf { it.count }
    val averageText = String.format(Locale.getDefault(), "%.1f", average)
    val averageDescription = resources.getString(R.string.ratings_average_description, averageText)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val barCount = histogram.size
        val barWidth = (maxWidth - BarGap * (barCount - 1)) / barCount
        // Fractional bar index of the average, e.g. 4.0 → 7 for bars 0.5..5; 2.74 → 4.48.
        val first = histogram.first().rating
        val last = histogram.last().rating
        val position = if (barCount < 2 || last == first) 0f else
            ((average - first) / (last - first) * (barCount - 1)).coerceIn(0f, (barCount - 1).toFloat())
        val markerX = (barWidth + BarGap) * position + barWidth / 2

        Column {
            // Average label, centred over the marker but kept within the chart's bounds.
            Text(
                text = "$averageText ★",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minWidth = 0))
                        layout(constraints.maxWidth, placeable.height) {
                            val x = (markerX.roundToPx() - placeable.width / 2)
                                .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                            placeable.place(x, 0)
                        }
                    }
                    .clearAndSetSemantics { contentDescription = averageDescription },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(BarGap),
                ) {
                    histogram.forEach { bar ->
                        RatingsBar(
                            weight = bar.weight,
                            description = resources.barDescription(bar, totalCount),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                // Marker line drawn over the bars. No semantics: the label above already speaks for it,
                // and it mustn't steal Explore-by-Touch from the bars underneath.
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            val x = markerX.toPx()
                            drawLine(
                                color = MarkerColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                            )
                        },
                )
            }

            // Axis labels are decorative: each bar already says which rating it represents.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clearAndSetSemantics {},
            ) {
                Text(text = "★", color = SecondaryTextColor, fontSize = 12.sp)
                Spacer(modifier = Modifier.weight(1f))
                Text(text = "★★★★★", color = SecondaryTextColor, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun RatingsBar(
    weight: Float,
    description: String?,
    modifier: Modifier = Modifier,
) {
    // Bars without a significant share get no node at all, so they're skipped when swiping.
    val semantics = if (description != null) {
        Modifier.semantics { contentDescription = description }
    } else {
        Modifier
    }
    Spacer(
        modifier = modifier
            .fillMaxHeight() // node bounds cover the whole column, not just the drawn bar
            .drawBehind {
                // Keep empty intervals visible as a sliver so the scale of the chart stays readable.
                val barHeight = max(weight.coerceIn(0f, 1f) * size.height, 2.dp.toPx())
                drawRect(
                    color = BarColor,
                    topLeft = Offset(0f, size.height - barHeight),
                    size = Size(size.width, barHeight),
                )
            }
            .then(semantics),
    )
}

/**
 * Returns null for bars whose share rounds to 0%: like the chart's visual reading, what matters is
 * where the ratings are, so announcing every near-empty interval would only be noise.
 */
private fun Resources.barDescription(bar: ApiRatingsHistogramBar, totalCount: Int): String? {
    val share = if (totalCount == 0) 0f else bar.count.toFloat() / totalCount
    val percent = share.toNearest5Percent()
    if (percent == 0) return null
    val proportion = getString(R.string.ratings_percent, percent)
    val isWholeStar = bar.rating == bar.rating.toInt().toFloat()
    return if (isWholeStar) {
        val stars = bar.rating.toInt()
        getQuantityString(R.plurals.ratings_bar_description_whole_star, stars, proportion, stars)
    } else {
        // "0.5 stars", "1.5 stars": fractional quantities always take the plural in English.
        val stars = String.format(Locale.getDefault(), "%.1f", bar.rating)
        getString(R.string.ratings_bar_description_half_star, proportion, stars)
    }
}

private fun Float.toNearest5Percent(): Int = ((this * 100) / 5).roundToInt() * 5

@Preview(backgroundColor = 0xFF14171C, showBackground = true, widthDp = 360)
@Composable
private fun RatingsDistributionPreview() {
    val counts = listOf(120, 310, 450, 1400, 2600, 6800, 9100, 11800, 7400, 5200)
    val maxCount = counts.max().toFloat()
    RatingsDistribution(
        stats = ApiFilmStatistics(
            rating = 3.62f,
            counts = ApiFilmStatisticsCounts(watches = 80000, likes = 21000, ratings = counts.sum()),
            ratingsHistogram = counts.mapIndexed { index, count ->
                ApiRatingsHistogramBar(rating = (index + 1) * 0.5f, weight = count / maxCount, count = count)
            },
        ),
        hasRatedFilm = true,
        modifier = Modifier.padding(16.dp),
    )
}
