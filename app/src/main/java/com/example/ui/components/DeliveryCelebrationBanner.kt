package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CelebrationTier
import com.example.domain.DeliveryCelebration
import com.example.ui.theme.LocalCricketColors

@Composable
fun DeliveryCelebrationBanner(
    celebration: DeliveryCelebration?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    minimalMotionEnabled: Boolean = false
) {
    val cricketColors = LocalCricketColors.current

    AnimatedVisibility(
        visible = celebration != null,
        enter = if (minimalMotionEnabled) {
            EnterTransition.None
        } else {
            fadeIn() + expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        },
        exit = if (minimalMotionEnabled) ExitTransition.None else fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        if (celebration != null) {
            val accentColor = when (celebration.tier) {
                CelebrationTier.BATTER_150,
                CelebrationTier.BATTER_100,
                CelebrationTier.BATTER_50,
                CelebrationTier.SIX -> cricketColors.maximumSix
                CelebrationTier.BOWLER_HAT_TRICK,
                CelebrationTier.BOWLER_5W,
                CelebrationTier.BOWLER_3W,
                CelebrationTier.WICKET -> cricketColors.wicket
                CelebrationTier.FOUR -> cricketColors.boundaryFour
                CelebrationTier.WIDE,
                CelebrationTier.NO_BALL -> cricketColors.extras
            }
            val bgAlpha = if (celebration.isMajorMilestone) 0.18f else 0.12f
            val borderWidth = if (celebration.isMajorMilestone) 2.dp else 1.2.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(accentColor.copy(alpha = bgAlpha))
                    .border(borderWidth, accentColor, RoundedCornerShape(18.dp))
                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
                    .testTag("delivery_celebration_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = accentColor,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = celebration.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = cricketColors.onAccentChip,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("celebration_badge_text")
                            )
                        }
                        Text(
                            text = celebration.emojiBanner,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.testTag("celebration_emoji_text")
                        )
                    }
                    Text(
                        text = celebration.headline,
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("celebration_headline_text")
                    )
                    Text(
                        text = celebration.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("celebration_subtitle_text")
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dismiss_celebration_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss celebration banner",
                        tint = accentColor
                    )
                }
            }
        }
    }
}
