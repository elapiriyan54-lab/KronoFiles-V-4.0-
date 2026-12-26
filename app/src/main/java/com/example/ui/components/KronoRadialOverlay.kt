package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.KronoRoute
import com.example.model.RadialSlot
import com.example.ui.theme.kronoTokens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * TRUE 6-Slot Radial Overlay rendered directly ON TOP OF the active page
 * with a dimmed backdrop scrim (zero blur, no separate screen header/route).
 * Explicitly excludes Home and Files.
 */
@Composable
fun KronoRadialOverlay(
    visible: Boolean,
    allowHeavyAnimations: Boolean,
    onSelect: (KronoRoute) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = kronoTokens
    val slots = remember { RadialSlot.entries }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (allowHeavyAnimations) 160 else 90)),
        exit = fadeOut(tween(if (allowHeavyAnimations) 130 else 90))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.64f))
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .testTag("radial_scrim_overlay"),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Position the 6-slot wheel comfortably above the dock zone using density-aware dp
            val radiusPx = with(LocalDensity.current) { 112.dp.toPx() }
            Box(
                modifier = Modifier
                    .padding(bottom = 136.dp)
                    .size(320.dp),
                contentAlignment = Alignment.Center
            ) {
                slots.forEachIndexed { index, slot ->
                    var revealed by remember(visible, index) { mutableStateOf(!allowHeavyAnimations) }
                    LaunchedEffect(visible, index, allowHeavyAnimations) {
                        if (visible) {
                            if (allowHeavyAnimations) {
                                delay(index * 45L)
                            }
                            revealed = true
                        }
                    }

                    val progress by animateFloatAsState(
                        targetValue = if (revealed) 1f else 0f,
                        animationSpec = if (allowHeavyAnimations) {
                            spring(
                                dampingRatio = 0.74f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        } else {
                            tween(100)
                        },
                        label = "radial_${slot.name}"
                    )

                    val angleRad = (-90.0 + index * 60.0) * (PI / 180.0)
                    val dx = (cos(angleRad) * radiusPx * progress).roundToInt()
                    val dy = (sin(angleRad) * radiusPx * progress).roundToInt()

                    val label = when (slot) {
                        RadialSlot.DocStudio -> stringResource(R.string.route_docstudio)
                        RadialSlot.Calendar -> stringResource(R.string.route_calendar)
                        RadialSlot.Drive -> stringResource(R.string.route_drive)
                        RadialSlot.Trash -> stringResource(R.string.route_trash)
                        RadialSlot.Diagnostics -> stringResource(R.string.route_diagnostics)
                        RadialSlot.About -> stringResource(R.string.route_about)
                    }

                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(dx, dy) }
                            .graphicsLayer {
                                alpha = progress
                                scaleX = 0.72f + 0.28f * progress
                                scaleY = 0.72f + 0.28f * progress
                            }
                            .width(96.dp)
                            .height(74.dp)
                            .testTag("radial_${slot.route.routeKey}")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onSelect(slot.route)
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(tokens.slot, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = slot.route.icon(),
                                    contentDescription = label,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Center Close '×' button
                val centerScale by animateFloatAsState(
                    targetValue = if (visible) 1f else 0.72f,
                    animationSpec = tween(if (allowHeavyAnimations) 160 else 90),
                    label = "radialCenterScale"
                )
                Surface(
                    modifier = Modifier
                        .size(62.dp)
                        .scale(centerScale)
                        .testTag("radial_close_button")
                        .clickable(onClick = onDismiss),
                    shape = CircleShape,
                    color = tokens.accent,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_radial),
                            tint = tokens.onAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}
