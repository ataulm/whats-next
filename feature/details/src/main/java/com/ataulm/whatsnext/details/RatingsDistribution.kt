package com.ataulm.whatsnext.details

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ataulm.letterboxd.ApiFilmStatistics
import com.ataulm.letterboxd.ApiFilmStatisticsCounts
import com.ataulm.letterboxd.ApiRatingsHistogramBar
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val BarColor = Color(0xFF5C6370)
private val SecondaryTextColor = Color(0xFF8B949E)
private val AccentColor = Color(0xFFFF9F54)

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
    modifier: Modifier = Modifier,
) {
    val average = stats.rating ?: return
    val histogram = stats.ratingsHistogram
    if (histogram.isEmpty()) return

    val resources = LocalContext.current.resources
    val totalCount = histogram.sumOf { it.count }

    Column(modifier = modifier.semantics { isTraversalGroup = true }) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = stringResource(R.string.ratings_title),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            val averageText = String.format(Locale.getDefault(), "%.1f", average)
            val ratingsCount = stats.counts.ratings
            Text(
                text = "$averageText ★",
                color = AccentColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = resources.getQuantityString(
                        R.plurals.ratings_average_description,
                        ratingsCount,
                        averageText,
                        NumberFormat.getIntegerInstance().format(ratingsCount),
                    )
                },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            histogram.forEach { bar ->
                RatingsBar(
                    weight = bar.weight,
                    description = resources.barDescription(bar, totalCount),
                    modifier = Modifier.weight(1f),
                )
            }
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
        modifier = Modifier.padding(16.dp),
    )
}
