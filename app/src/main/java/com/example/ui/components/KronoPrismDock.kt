package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.KronoRoute
import com.example.ui.theme.kronoTokens

/**
 * Truly static PRISM Bottom Dock mounted permanently outside all routes & scroll containers.
 * Features a single shared gliding active pill that interpolates smoothly across the dock track
 * (no teleport, no snap, no resize/jitter) and slides down ONLY when Radial Overlay opens.
 */
@Composable
fun KronoPrismDock(
    currentRoute: KronoRoute,
    visible: Boolean,
    allowHeavyAnimations: Boolean,
    onNavigate: (KronoRoute) -> Unit,
    onOpenRadial: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    val dockItems = remember {
        listOf(
            KronoRoute.Home,
            KronoRoute.Files,
            KronoRoute.Search,
            KronoRoute.Trash
        )
    }

    val selectedIndex = dockItems.indexOf(currentRoute)

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(
            animationSpec = tween(if (allowHeavyAnimations) 260 else 100)
        ) { it } + fadeIn(tween(if (allowHeavyAnimations) 220 else 90)),
        exit = slideOutVertically(
            animationSpec = tween(if (allowHeavyAnimations) 200 else 90)
        ) { it } + fadeOut(tween(if (allowHeavyAnimations) 160 else 90))
    ) {
        Surface(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .height(72.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = tokens.dockSurface,
            border = BorderStroke(1.dp, tokens.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Fixed-size gliding track containing the 4 equal-width dock tabs
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val slotWidth = maxWidth / dockItems.size
                    var lastDockIndex by remember { mutableIntStateOf(selectedIndex) }
                    val animatedIndex = remember { Animatable(selectedIndex.coerceAtLeast(0).toFloat()) }

                    LaunchedEffect(selectedIndex, allowHeavyAnimations) {
                        if (selectedIndex < 0) {
                            lastDockIndex = -1
                        } else if (lastDockIndex < 0) {
                            // Returning from a non-dock radial route: snap directly to target slot
                            animatedIndex.snapTo(selectedIndex.toFloat())
                            lastDockIndex = selectedIndex
                        } else if (lastDockIndex != selectedIndex) {
                            val spec = if (allowHeavyAnimations) {
                                spring<Float>(
                                    dampingRatio = 0.85f,
                                    stiffness = 320f
                                )
                            } else {
                                tween(durationMillis = 120)
                            }
                            lastDockIndex = selectedIndex
                            animatedIndex.animateTo(selectedIndex.toFloat(), spec)
                        }
                    }

                    // Single shared gliding pill moving smoothly underneath icons & labels
                    if (selectedIndex >= 0) {
                        val effectiveIndex = if (lastDockIndex < 0) selectedIndex.toFloat() else animatedIndex.value
                        Box(
                            modifier = Modifier
                                .offset(x = slotWidth * effectiveIndex)
                                .width(slotWidth)
                                .fillMaxHeight()
                                .padding(horizontal = 2.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(tokens.dockActivePill)
                        )
                    }

                    // Static equal-width tab buttons (never resize or shift)
                    Row(modifier = Modifier.fillMaxSize()) {
                        dockItems.forEach { route ->
                            val selected = route == currentRoute
                            val tint by animateColorAsState(
                                targetValue = if (selected) tokens.dockActiveText else tokens.textMuted,
                                animationSpec = tween(if (allowHeavyAnimations) 280 else 100),
                                label = "dock_tint_${route.name}"
                            )

                            val localizedLabel = when (route) {
                                KronoRoute.Home -> stringResource(R.string.route_home)
                                KronoRoute.Files -> stringResource(R.string.route_files)
                                KronoRoute.Search -> stringResource(R.string.route_search)
                                KronoRoute.Trash -> stringResource(R.string.route_trash)
                                else -> route.label
                            }

                            Column(
                                modifier = Modifier
                                    .width(slotWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(17.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onNavigate(route) }
                                    .testTag("dock_${route.routeKey}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = route.icon(),
                                    contentDescription = localizedLabel,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = localizedLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = tint,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                // Permanent Radial Trigger (+)
                Surface(
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("dock_radial_trigger")
                        .clickable(onClick = onOpenRadial),
                    shape = RoundedCornerShape(17.dp),
                    color = tokens.ctaBg,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_radial_menu),
                            tint = tokens.ctaText,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}
