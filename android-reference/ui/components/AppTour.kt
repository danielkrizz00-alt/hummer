package com.example.myapplication.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myapplication.R
import kotlinx.coroutines.launch

@Immutable
private data class TourTip(
    val icon: ImageVector,
    val title: String,
    val detail: String
)

private enum class TourVisualType {
    LOGO,
    GESTURES,
    LYRICS,
    TACTILE,
    QUALITY
}

@Immutable
private data class AppTourSlide(
    val visualType: TourVisualType,
    val badge: String,
    val title: String,
    val subtitle: String,
    val tips: List<TourTip>
)

private val APP_TOUR_SLIDES = listOf(
    AppTourSlide(
        visualType = TourVisualType.LOGO,
        badge = "WELCOME",
        title = "Meet Hummer",
        subtitle = "An offline-first lossless music player built around natural gestures, live lyrics, and tactile sound.",
        tips = listOf(
            TourTip(
                icon = Icons.Rounded.MusicNote,
                title = "100% Local & Instant",
                detail = "Your library stays cached on your phone and refreshes automatically in the background."
            ),
            TourTip(
                icon = Icons.Rounded.AutoAwesome,
                title = "Resumes Right Where You Left Off",
                detail = "Remembers your last played song and exact timestamp across restarts."
            )
        )
    ),
    AppTourSlide(
        visualType = TourVisualType.GESTURES,
        badge = "GESTURES",
        title = "Swipe to Control Everything",
        subtitle = "No need to hunt through menus — the main stage responds directly to your thumb.",
        tips = listOf(
            TourTip(
                icon = Icons.Rounded.SwapHoriz,
                title = "Swipe Left or Right",
                detail = "Skip to the next or previous song from either Album Artwork or Lyrics."
            ),
            TourTip(
                icon = Icons.Rounded.SwapVert,
                title = "Swipe Up or Down",
                detail = "Flip smoothly between Album Artwork and Live Lyrics anytime."
            ),
            TourTip(
                icon = Icons.Rounded.TouchApp,
                title = "Tap Artist or Album",
                detail = "Jump straight to that artist's or album's page in your library."
            )
        )
    ),
    AppTourSlide(
        visualType = TourVisualType.LYRICS,
        badge = "LYRICS",
        title = "Live Lyrics & Full-Screen",
        subtitle = "Sing along with smooth, zero-snap synced lyrics and instrumental pause countdowns.",
        tips = listOf(
            TourTip(
                icon = Icons.Rounded.Lyrics,
                title = "Tap Any Line to Seek",
                detail = "Jump directly to your favorite verse or chorus with a single tap."
            ),
            TourTip(
                icon = Icons.Rounded.OpenInFull,
                title = "Expand to Full-Screen",
                detail = "Tap the expand button inside the lyrics box to scroll freely and swipe tracks."
            )
        )
    ),
    AppTourSlide(
        visualType = TourVisualType.TACTILE,
        badge = "IMMERSION",
        title = "Vinyl, Cassette & HD Haptics",
        subtitle = "Shape both how your music looks and how it feels in your hand.",
        tips = listOf(
            TourTip(
                icon = Icons.Rounded.Album,
                title = "Vinyl Platter & Landscape Deck",
                detail = "Switch to the spinning Vinyl Platter from the menu, or rotate sideways for the Stereo Cassette Deck."
            ),
            TourTip(
                icon = Icons.Rounded.Vibration,
                title = "Audio-Reactive Haptics & EQ",
                detail = "Feel sub-bass and beats with adaptive haptics, and tune your sound with the multi-band Equalizer."
            )
        )
    ),
    AppTourSlide(
        visualType = TourVisualType.QUALITY,
        badge = "AUDIO QUALITY",
        title = "Clear Quality, Pro Depth",
        subtitle = "Simple everyday labels by default — with full audiophile specs whenever you want them.",
        tips = listOf(
            TourTip(
                icon = Icons.Rounded.HighQuality,
                title = "At-a-Glance Quality Tiers",
                detail = "Low, Medium, High, Lossless (16-bit), Lossless+ (24-bit), and Hi-Res Master."
            ),
            TourTip(
                icon = Icons.Rounded.Equalizer,
                title = "Labs & Pro Controls",
                detail = "Open Labs anytime for Experimental AutoMix, Crossfade, and full technical codec readouts."
            )
        )
    )
)

/**
 * Branded Hummer logo badge matching the forest-green & sage-mint production icon.
 */
@Composable
fun HummerBrandLogo(
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF284638),
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "Hummer logo",
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Interactive horizontal-pager App Tour used both during first-run setup
 * and when reopened from the hamburger menu.
 */
@Composable
fun AppTourContent(
    finishButtonLabel: String,
    skipButtonLabel: String?,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null
) {
    val pagerState = rememberPagerState(pageCount = { APP_TOUR_SLIDES.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == APP_TOUR_SLIDES.lastIndex
    val isFirstPage = pagerState.currentPage == 0

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top progress header + optional Skip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${pagerState.currentPage + 1} / ${APP_TOUR_SLIDES.size}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (skipButtonLabel != null && onSkip != null) {
                TextButton(onClick = onSkip) {
                    Text(
                        text = skipButtonLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Swipeable tour slides
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            TourSlideCard(slide = APP_TOUR_SLIDES[page])
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Animated page indicator dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(APP_TOUR_SLIDES.size) { index ->
                val isSelected = pagerState.currentPage == index
                val dotWidth by animateDpAsState(
                    targetValue = if (isSelected) 24.dp else 8.dp,
                    animationSpec = tween(durationMillis = 220),
                    label = "tourDotWidth_$index"
                )
                val dotColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    animationSpec = tween(durationMillis = 220),
                    label = "tourDotColor_$index"
                )
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(dotWidth)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Bottom Back / Next-or-Finish bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isFirstPage) {
                FilledTonalIconButton(
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Previous slide"
                    )
                }
            }

            Button(
                onClick = {
                    if (isLastPage) {
                        onFinish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text(
                    text = if (isLastPage) finishButtonLabel else "Next",
                    style = MaterialTheme.typography.titleMedium
                )
                if (!isLastPage) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TourSlideCard(slide: AppTourSlide) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TourHeroGraphic(visualType = slide.visualType)

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = slide.badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = slide.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = slide.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                slide.tips.forEach { tip ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = tip.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tip.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tip.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TourHeroGraphic(visualType: TourVisualType) {
    val infinite = rememberInfiniteTransition(label = "tourHeroAnim")
    val nudge by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tourNudge"
    )

    when (visualType) {
        TourVisualType.LOGO -> {
            HummerBrandLogo(modifier = Modifier.size(88.dp))
        }

        TourVisualType.GESTURES -> {
            Box(
                modifier = Modifier.size(112.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { translationY = -nudge * 0.5f }
                        .size(22.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer { translationY = nudge * 0.5f }
                        .size(22.dp)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .graphicsLayer { translationX = -nudge * 0.5f }
                        .size(22.dp)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .graphicsLayer { translationX = nudge * 0.5f }
                        .size(22.dp)
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(64.dp)
                        .graphicsLayer { translationX = nudge * 0.6f }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }

        TourVisualType.LYRICS -> {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer { translationY = nudge * 0.35f }
                    )
                }
            }
        }

        TourVisualType.TACTILE -> {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }
        }

        TourVisualType.QUALITY -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Lossless", "Lossless+", "Hi-Res Master").forEachIndexed { idx, label ->
                    val highlighted = idx == 2
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (highlighted) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Modal App Tour dialog callable anytime from the Hamburger Menu.
 */
@Composable
fun AppTourDialog(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .height(620.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppTourContent(
                    finishButtonLabel = "Got It",
                    skipButtonLabel = null,
                    onFinish = onDismiss,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close app tour"
                    )
                }
            }
        }
    }
}
