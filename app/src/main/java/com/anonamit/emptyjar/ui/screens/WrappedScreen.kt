package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.wrapped.CeremonyGhostButton
import com.anonamit.emptyjar.ui.wrapped.CeremonyPrimaryButton
import com.anonamit.emptyjar.ui.wrapped.CeremonySans
import com.anonamit.emptyjar.ui.wrapped.WrappedData
import com.anonamit.emptyjar.ui.wrapped.WrappedSceneContent
import com.anonamit.emptyjar.ui.wrapped.rememberCeremonyColors
import com.anonamit.emptyjar.util.ShareUtils
import com.anonamit.emptyjar.util.formatShortDate
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

/**
 * EmptyJar Wrapped: a warm story of the year, told only with
 * real data. Swipe or tap through full-screen scenes under story-style
 * progress segments; spring page transitions with a gentle parallax fade.
 *
 * Sealed jars are respected exactly as in Notes: while slips are sealed
 * and the jar is unbroken, Wrapped shows counts and dates only — no note
 * text, no top words, no moods, on screen or on the share card.
 *
 * Full-screen story in the Moment Jar room palette (see
 * ui/wrapped/CeremonyPalette.kt): the bottom dock is hidden while
 * Wrapped is open (MainActivity top-level routes) and returns on exit.
 */
@Composable
fun WrappedScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val yearNotes by viewModel.yearNotes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val colors = rememberCeremonyColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Settings gate: avoids flashing the empty invitation while the
        // first DataStore/Room emission is still in flight.
        if (settings == null) {
            CircularProgressIndicator(
                color = colors.accent,
                modifier = Modifier.align(Alignment.Center)
            )
            return@Box
        }

        val reducedMotion = settings?.reducedMotion ?: false
        val sealed = (settings?.sealNotes == true) &&
            settings?.openedYear != viewModel.currentYear &&
            LocalDate.now().isBefore(settings?.breakDate ?: LocalDate.MAX)

        val model = remember(yearNotes, stats, sealed) {
            WrappedData.build(yearNotes, stats, sealed)
        }
        val scenes = model.scenes
        val pagerState = rememberPagerState(pageCount = { scenes.size })

        fun goTo(page: Int) {
            val target = page.coerceIn(0, scenes.lastIndex)
            scope.launch {
                if (reducedMotion) {
                    pagerState.scrollToPage(target)
                } else {
                    pagerState.animateScrollToPage(
                        target,
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 190f)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Story progress segments + close.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f)) {
                    val progress = pagerState.currentPage +
                        pagerState.currentPageOffsetFraction
                    scenes.forEachIndexed { index, _ ->
                        // Pager offset already moves smoothly; no extra
                        // animation state per segment.
                        val fill = (progress - index + 1f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .background(colors.barTrack, RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fill)
                                    .fillMaxHeight()
                                    .background(colors.accent, RoundedCornerShape(2.dp))
                            )
                        }
                        if (index < scenes.lastIndex) Spacer(Modifier.width(6.dp))
                    }
                }
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close Wrapped",
                        tint = colors.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val offset = pagerState.getOffsetDistanceInPages(page)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (!reducedMotion) {
                                    alpha = 1f - (abs(offset) * 0.55f).coerceIn(0f, 0.55f)
                                    val s = 1f - (abs(offset) * 0.035f).coerceIn(0f, 0.035f)
                                    scaleX = s
                                    scaleY = s
                                    translationX = offset * size.width * 0.06f
                                }
                            }
                    ) {
                        WrappedSceneContent(
                            scene = scenes[page.coerceIn(0, scenes.lastIndex)],
                            model = model,
                            colors = colors,
                            active = pagerState.currentPage == page,
                            reducedMotion = reducedMotion,
                            breakDateLabel = settings?.breakDate?.let {
                                formatShortDate(it)
                            },
                            onShare = {
                                ShareUtils.shareWrappedCard(
                                    context = context,
                                    stats = stats,
                                    includeWords = !sealed,
                                    activePercent = model.activePercent
                                )
                            },
                            onReplay = { goTo(0) },
                            onBack = onBack
                        )
                    }
                }

                // Tap zones (upper sides only, so scene buttons stay safe).
                if (scenes.size > 1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth(0.22f)
                            .fillMaxHeight(0.62f)
                            .semantics { contentDescription = "Previous scene" }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { goTo(pagerState.currentPage - 1) }
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .fillMaxWidth(0.22f)
                            .fillMaxHeight(0.62f)
                            .semantics { contentDescription = "Next scene" }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { goTo(pagerState.currentPage + 1) }
                    )
                }
            }

            // Explicit navigation (accessibility + discoverability).
            // No dock on this route; just clear the navigation bar.
            if (scenes.size > 1) {
                val page = pagerState.currentPage
                val isLast = page >= scenes.lastIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (page > 0) {
                        CeremonyGhostButton(
                            text = "Back",
                            onClick = { goTo(page - 1) },
                            colors = colors
                        )
                    } else {
                        Spacer(Modifier.width(76.dp))
                    }
                    Text(
                        "${page + 1} of ${scenes.size}",
                        style = TextStyle(
                            fontFamily = CeremonySans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        ),
                        color = colors.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        textAlign = TextAlign.Center
                    )
                    if (!isLast) {
                        CeremonyPrimaryButton(
                            text = if (page == 0) "Begin" else "Next",
                            onClick = { goTo(page + 1) },
                            colors = colors,
                            modifier = Modifier.width(128.dp)
                        )
                    } else {
                        Spacer(Modifier.width(128.dp))
                    }
                }
            } else {
                Spacer(
                    Modifier
                        .navigationBarsPadding()
                        .height(24.dp)
                )
            }
        }
    }
}
