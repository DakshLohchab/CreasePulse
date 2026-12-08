package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalCricketColors

enum class GuidedScoringStep(
    val stepNumber: Int,
    val badgeLabel: String,
    val title: String,
    val description: String
) {
    SCOREBOARD(
        stepNumber = 1,
        badgeLabel = "STEP 1 OF 4 • SCOREBOARD",
        title = "Live Score & Current Over",
        description = "Watch total runs, wickets, overs, and every ball of the current over right here. Everything updates automatically after each tap."
    ),
    STRIKER_CREASE(
        stepNumber = 2,
        badgeLabel = "STEP 2 OF 4 • WHO IS ON STRIKE",
        title = "Green Highlight = On Strike",
        description = "The batter with the GREEN background is facing the next ball. Tap either batter row anytime to instantly swap who is on strike!"
    ),
    FIRST_BALL_KEYPAD(
        stepNumber = 3,
        badgeLabel = "STEP 3 OF 4 • YOUR FIRST BALL",
        title = "Tap What Happened on the Ball",
        description = "No complex menus needed! Tap 0, 1, 2, 3, 4, or 6 for runs, Wide/No-Ball for extras, or OUT for a wicket. Try recording your first ball right now!"
    ),
    UNDO_AND_READY(
        stepNumber = 4,
        badgeLabel = "STEP 4 OF 4 • MISTAKE-PROOF",
        title = "Made a Wrong Tap? Just Hit Undo!",
        description = "Tap 'Undo Ball' anytime to cleanly reverse the last delivery and restore all player stats. You're all set to score like a pro!"
    );

    fun next(): GuidedScoringStep? = entries.getOrNull(ordinal + 1)
    fun previous(): GuidedScoringStep? = entries.getOrNull(ordinal - 1)
}

@Composable
fun GuidedScoringCoachOverlay(
    visible: Boolean,
    currentStep: GuidedScoringStep,
    targetBoundsInRoot: Map<GuidedScoringStep, Rect>,
    strikerName: String,
    nonStrikerName: String,
    canSwapStrike: Boolean,
    firstBallRecordedInTour: Boolean,
    minimalMotionEnabled: Boolean,
    onSwapStrikeDemo: () -> Unit,
    onScoreGuidedBall: (Int) -> Unit,
    onUndoGuidedBall: () -> Unit,
    onNextStep: () -> Unit,
    onPrevStep: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cricketColors = LocalCricketColors.current
    val density = LocalDensity.current
    var overlayRootOffset by remember { mutableStateOf(Offset.Zero) }

    val pulseProgress = if (minimalMotionEnabled) {
        1f
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "coach_spotlight_pulse")
        val animated by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100),
                repeatMode = RepeatMode.Reverse
            ),
            label = "coach_pulse_alpha"
        )
        animated
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (minimalMotionEnabled) 0 else 200)),
        exit = fadeOut(tween(if (minimalMotionEnabled) 0 else 180)),
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayRootOffset = coords.positionInRoot()
            }
            .testTag("guided_coach_overlay")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val rawTargetRect = targetBoundsInRoot[currentStep]
            val localSpotlightRect = rawTargetRect?.let { rect ->
                val padPx = with(density) { 6.dp.toPx() }
                Rect(
                    left = (rect.left - overlayRootOffset.x - padPx).coerceAtLeast(0f),
                    top = (rect.top - overlayRootOffset.y - padPx).coerceAtLeast(0f),
                    right = rect.right - overlayRootOffset.x + padPx,
                    bottom = rect.bottom - overlayRootOffset.y + padPx
                )
            }

            // Place the tooltip in the opposite half of the screen from the spotlighted target so it never hides it
            val placeTooltipAtTop = localSpotlightRect != null && localSpotlightRect.center.y > containerHeightPx * 0.50f

            // Dimmed Scrim + Cutout Spotlight Canvas
            val spotlightColor = cricketColors.liveEmerald
            val cornerRadiusPx = with(density) { 18.dp.toPx() }
            val strokeWidthPx = with(density) { 3.dp.toPx() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                drawRect(color = Color.Black.copy(alpha = 0.72f))

                if (localSpotlightRect != null && localSpotlightRect.width > 0f && localSpotlightRect.height > 0f) {
                    val topLeft = Offset(localSpotlightRect.left, localSpotlightRect.top)
                    val rectSize = Size(localSpotlightRect.width, localSpotlightRect.height)

                    // Punch transparent cutout over the spotlighted UI region
                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                        blendMode = BlendMode.Clear
                    )

                    // Crisp glowing green ring around the target
                    val ringAlpha = if (minimalMotionEnabled) 0.95f else (0.55f + 0.45f * pulseProgress)
                    drawRoundRect(
                        color = spotlightColor.copy(alpha = ringAlpha),
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                        style = Stroke(width = strokeWidthPx)
                    )
                }
            }

            // Floating Step-by-Step Tooltip Card
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .navigationBarsPadding(),
                contentAlignment = if (placeTooltipAtTop) Alignment.TopCenter else Alignment.BottomCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .border(1.5.dp, cricketColors.liveEmerald, RoundedCornerShape(22.dp))
                        .testTag("guided_tooltip_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Header row: Badge + Skip button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = cricketColors.liveEmerald.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.School,
                                        contentDescription = null,
                                        tint = cricketColors.liveEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = currentStep.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cricketColors.liveEmerald,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("guided_step_badge")
                                    )
                                }
                            }
                            TextButton(
                                onClick = onSkip,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("guided_skip_button")
                            ) {
                                Text(
                                    text = "Skip Guide",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Step Progress Dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GuidedScoringStep.entries.forEach { step ->
                                val isCurrent = step == currentStep
                                val isPast = step.ordinal < currentStep.ordinal
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(if (isCurrent) 24.dp else 8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isCurrent -> cricketColors.liveEmerald
                                                isPast -> cricketColors.liveEmerald.copy(alpha = 0.45f)
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                )
                            }
                        }

                        // Title & Friendly Plain-English Explanation
                        Text(
                            text = currentStep.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("guided_step_title")
                        )
                        Text(
                            text = currentStep.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Interactive Step-Specific Hands-On Try-It Strip
                        when (currentStep) {
                            GuidedScoringStep.STRIKER_CREASE -> {
                                if (canSwapStrike) {
                                    OutlinedButton(
                                        onClick = onSwapStrikeDemo,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("guided_try_swap_strike_button")
                                    ) {
                                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Try Swapping Strike ($strikerName ⇄ $nonStrikerName)",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            GuidedScoringStep.FIRST_BALL_KEYPAD -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (firstBallRecordedInTour) {
                                            "✅ Awesome! Your first ball is recorded on the scoreboard!"
                                        } else {
                                            "Try logging your first ball right here:"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cricketColors.liveEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        GuidedQuickBallButton(
                                            label = "0 Dot",
                                            accent = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f).testTag("guided_try_ball_0"),
                                            onClick = { onScoreGuidedBall(0) }
                                        )
                                        GuidedQuickBallButton(
                                            label = "1 Run",
                                            accent = cricketColors.liveEmerald,
                                            modifier = Modifier.weight(1f).testTag("guided_try_ball_1"),
                                            onClick = { onScoreGuidedBall(1) }
                                        )
                                        GuidedQuickBallButton(
                                            label = "4 ⚡",
                                            accent = cricketColors.boundaryFour,
                                            modifier = Modifier.weight(1f).testTag("guided_try_ball_4"),
                                            onClick = { onScoreGuidedBall(4) }
                                        )
                                        GuidedQuickBallButton(
                                            label = "6 🚀",
                                            accent = cricketColors.maximumSix,
                                            modifier = Modifier.weight(1f).testTag("guided_try_ball_6"),
                                            onClick = { onScoreGuidedBall(6) }
                                        )
                                    }
                                }
                            }
                            GuidedScoringStep.UNDO_AND_READY -> {
                                if (firstBallRecordedInTour) {
                                    OutlinedButton(
                                        onClick = onUndoGuidedBall,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("guided_try_undo_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Try Undoing That Test Ball", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            GuidedScoringStep.SCOREBOARD -> Unit
                        }

                        // Bottom Navigation Row (Back + Next / Start Scoring)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentStep.previous() != null) {
                                OutlinedButton(
                                    onClick = onPrevStep,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("guided_prev_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Back")
                                }
                            }

                            val isLastStep = currentStep.next() == null
                            Button(
                                onClick = if (isLastStep) onFinish else onNextStep,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = cricketColors.liveEmerald,
                                    contentColor = cricketColors.onAccentChip
                                ),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag(if (isLastStep) "guided_finish_button" else "guided_next_button")
                            ) {
                                if (isLastStep) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Start Scoring! 🏏", fontWeight = FontWeight.Bold)
                                } else {
                                    Text("Next Step", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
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
private fun GuidedQuickBallButton(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.14f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
