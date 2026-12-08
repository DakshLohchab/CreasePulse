package com.example.domain

import com.example.data.model.DismissalType
import com.example.data.model.ExtraType
import com.example.data.model.InningsDoc
import com.example.data.model.Player

enum class CelebrationTier(val isMajorMilestone: Boolean) {
    BATTER_150(isMajorMilestone = true),
    BATTER_100(isMajorMilestone = true),
    BATTER_50(isMajorMilestone = true),
    BOWLER_HAT_TRICK(isMajorMilestone = true),
    BOWLER_5W(isMajorMilestone = true),
    BOWLER_3W(isMajorMilestone = true),
    WICKET(isMajorMilestone = false),
    NO_BALL(isMajorMilestone = false),
    WIDE(isMajorMilestone = false),
    SIX(isMajorMilestone = false),
    FOUR(isMajorMilestone = false)
}

data class DeliveryCelebration(
    val eventId: Long,
    val tier: CelebrationTier,
    val emojiBanner: String,
    val headline: String,
    val subtitle: String,
    val badgeLabel: String
) {
    val isMajorMilestone: Boolean get() = tier.isMajorMilestone
}

object CricketCelebrations {

    private val sixAppreciations = listOf(
        "MAXIMUM SIX! Out of the park!",
        "MONSTER HIT! Clean over the ropes!",
        "BOOM! Sent into orbit!"
    )

    private val fourAppreciations = listOf(
        "CRACKING FOUR! Raced to the rope!",
        "PURE TIMING! Bullet to the boundary!",
        "SHOT! Pierced the fielders for four!"
    )

    private val wicketAppreciations = listOf(
        "BIG BREAKTHROUGH! On your bike!",
        "TIMBER & TEARS! Massive wicket!",
        "BOWLER STRIKES! Finger goes up!"
    )

    private val wideAppreciations = listOf(
        "Arm stretch from the umpire — Wide ball!",
        "Wayward down the line — Extra run + rebowl!"
    )

    private val noBallAppreciations = listOf(
        "Overstepped! Siren goes off — FREE HIT next!",
        "Front-foot fault! Batter gets a FREE HIT!"
    )

    fun evaluateDeliveryCelebration(
        beforeInnings: InningsDoc?,
        outcome: DeliveryOutcome,
        playersById: Map<String, Player>,
        ballsPerOver: Int = 6
    ): DeliveryCelebration? {
        val ball = outcome.ballEvent
        val eventId = System.nanoTime()
        val extraType = ExtraType.fromWire(ball.extraType)
        val dismissalType = DismissalType.fromWire(ball.dismissalType)

        val strikerId = ball.strikerId
        val bowlerId = ball.bowlerId
        val strikerName = playersById[strikerId]?.name ?: "Batter"
        val bowlerName = playersById[bowlerId]?.name ?: "Bowler"
        val dismissedName = playersById[ball.dismissedPlayerId]?.name ?: strikerName

        // 1. Check batter innings milestone crossings (50 / 100 / 150)
        if (strikerId.isNotBlank() && (extraType == ExtraType.NONE || extraType == ExtraType.NO_BALL) && ball.runsOffBat > 0L) {
            val prevLine = CricketScoringEngine
                .extractBattingLines(beforeInnings, playersById)
                .firstOrNull { it.playerId == strikerId }
            val nextLine = CricketScoringEngine
                .extractBattingLines(outcome.updatedInnings, playersById)
                .firstOrNull { it.playerId == strikerId }

            val prevRuns = prevLine?.runs ?: 0
            val newRuns = nextLine?.runs ?: 0
            val newBalls = nextLine?.balls ?: 0
            val shotBonusNote = when {
                ball.runsOffBat >= 6L -> " 🚀 Reached with a MASSIVE SIX!"
                ball.runsOffBat == 4L -> " ⚡ Brought up with a cracking FOUR!"
                else -> ""
            }

            when {
                prevRuns < 150 && newRuns >= 150 -> {
                    return DeliveryCelebration(
                        eventId = eventId,
                        tier = CelebrationTier.BATTER_150,
                        emojiBanner = "👑 💯 🔥 🏏",
                        headline = "150 UP! $strikerName is unstoppable!",
                        subtitle = "$newRuns* ($newBalls balls) — Legendary daddy knock!$shotBonusNote",
                        badgeLabel = "150 MILESTONE"
                    )
                }
                prevRuns < 100 && newRuns >= 100 -> {
                    return DeliveryCelebration(
                        eventId = eventId,
                        tier = CelebrationTier.BATTER_100,
                        emojiBanner = "💯 🏆 🎉 🏏",
                        headline = "CENTURY! Raise the bat, $strikerName!",
                        subtitle = "$newRuns* ($newBalls balls) — Superb 100 in this innings!$shotBonusNote",
                        badgeLabel = "CENTURY 100"
                    )
                }
                prevRuns < 50 && newRuns >= 50 -> {
                    return DeliveryCelebration(
                        eventId = eventId,
                        tier = CelebrationTier.BATTER_50,
                        emojiBanner = "🏏 🔥 👏 ✨",
                        headline = "FIFTY UP! Well played, $strikerName!",
                        subtitle = "$newRuns* ($newBalls balls) — Brilliant half-century!$shotBonusNote",
                        badgeLabel = "FIFTY 50"
                    )
                }
            }
        }

        // 2. Check bowler hat-trick & innings wicket milestone crossings (Hat-Trick / 3W / 5W)
        if (bowlerId.isNotBlank() && ball.isWicket && CricketScoringEngine.isBowlerCreditedWicket(dismissalType)) {
            val prevBowl = CricketScoringEngine
                .extractBowlingLines(beforeInnings, playersById, ballsPerOver)
                .firstOrNull { it.playerId == bowlerId }
            val nextBowl = CricketScoringEngine
                .extractBowlingLines(outcome.updatedInnings, playersById, ballsPerOver)
                .firstOrNull { it.playerId == bowlerId }

            val prevWkts = prevBowl?.wickets ?: 0
            val newWkts = nextBowl?.wickets ?: 0
            val runsGiven = nextBowl?.runsConceded ?: 0
            val oversText = nextBowl?.oversFormatted(ballsPerOver) ?: "0.1"

            val hatTrickAfter = MatchIntelligenceEngine.evaluateHatTrickStatus(
                bowlerId = bowlerId,
                balls = outcome.updatedInnings.parsedBalls()
            )
            if (hatTrickAfter == HatTrickStatus.HAT_TRICK_COMPLETED) {
                return DeliveryCelebration(
                    eventId = eventId,
                    tier = CelebrationTier.BOWLER_HAT_TRICK,
                    emojiBanner = "🎩 🔥 👑 ☝️",
                    headline = "HAT-TRICK! $bowlerName gets 3 IN 3!",
                    subtitle = "$newWkts/$runsGiven in $oversText ov — Unbelievable triple strike ($dismissedName out)!",
                    badgeLabel = "HAT-TRICK!"
                )
            }

            when {
                prevWkts < 5 && newWkts >= 5 -> {
                    return DeliveryCelebration(
                        eventId = eventId,
                        tier = CelebrationTier.BOWLER_5W,
                        emojiBanner = "🔥 🏆 🎯 ☝️",
                        headline = "FIFER! 5 Wickets for $bowlerName!",
                        subtitle = "$newWkts/$runsGiven in $oversText ov — Match-winning spell! ($dismissedName out)",
                        badgeLabel = "5-WICKET HAUL"
                    )
                }
                prevWkts < 3 && newWkts >= 3 -> {
                    return DeliveryCelebration(
                        eventId = eventId,
                        tier = CelebrationTier.BOWLER_3W,
                        emojiBanner = "☝️ 🔥 🌟 🎯",
                        headline = "3-FOR! $bowlerName bags 3 wickets!",
                        subtitle = "$newWkts/$runsGiven in $oversText ov — Ripping through the lineup!",
                        badgeLabel = "3-WICKET HAUL"
                    )
                }
            }
        }

        // 3. Standard enjoyable ball event appreciations (Six, Four, Wicket, Wide, No-Ball)
        val seqIdx = ball.sequence.toInt().coerceAtLeast(0)
        if (ball.isWicket && dismissalType != DismissalType.RETIRED_HURT) {
            val emoji = when (dismissalType) {
                DismissalType.BOWLED -> "☝️ 💥 🪵"
                DismissalType.CAUGHT -> "☝️ 🧤 🔥"
                DismissalType.STUMPED -> "☝️ ⚡ 🧤"
                DismissalType.RUN_OUT -> "☝️ 🏃‍♂️ 🎯"
                DismissalType.LBW -> "☝️ 🎯 💥"
                else -> "☝️ 💥 🎯"
            }
            val cheer = wicketAppreciations[seqIdx % wicketAppreciations.size]
            val headline = if (dismissalType == DismissalType.RUN_OUT || dismissalType == DismissalType.RETIRED_OUT) {
                "OUT! $dismissedName departs!"
            } else {
                "WICKET! $bowlerName gets $dismissedName!"
            }
            return DeliveryCelebration(
                eventId = eventId,
                tier = CelebrationTier.WICKET,
                emojiBanner = emoji,
                headline = headline,
                subtitle = cheer,
                badgeLabel = "WICKET"
            )
        }

        if (extraType == ExtraType.NO_BALL) {
            val emoji = when {
                ball.runsOffBat >= 6L -> "🚨 🚀 💣"
                ball.runsOffBat == 4L -> "🚨 ⚡ 💣"
                else -> "🚨 💣 ⚡"
            }
            val headline = when {
                ball.runsOffBat >= 6L -> "NO-BALL SIX! Huge bonus for $strikerName!"
                ball.runsOffBat == 4L -> "NO-BALL FOUR! +${ball.totalBallRuns} & Free Hit!"
                else -> "NO BALL! Free Hit Coming Up!"
            }
            return DeliveryCelebration(
                eventId = eventId,
                tier = CelebrationTier.NO_BALL,
                emojiBanner = emoji,
                headline = headline,
                subtitle = noBallAppreciations[seqIdx % noBallAppreciations.size],
                badgeLabel = "NO BALL"
            )
        }

        if (extraType == ExtraType.WIDE) {
            return DeliveryCelebration(
                eventId = eventId,
                tier = CelebrationTier.WIDE,
                emojiBanner = "🙅‍♂️ ↔️ 💨",
                headline = "WIDE BALL! +${ball.extraRuns} extra",
                subtitle = wideAppreciations[seqIdx % wideAppreciations.size],
                badgeLabel = "WIDE"
            )
        }

        if (ball.runsOffBat >= 6L) {
            return DeliveryCelebration(
                eventId = eventId,
                tier = CelebrationTier.SIX,
                emojiBanner = "🚀 💥 🙌",
                headline = "SIXER by $strikerName!",
                subtitle = sixAppreciations[seqIdx % sixAppreciations.size],
                badgeLabel = "SIX (6)"
            )
        }

        if (ball.runsOffBat == 4L) {
            return DeliveryCelebration(
                eventId = eventId,
                tier = CelebrationTier.FOUR,
                emojiBanner = "⚡ 🔥 👏",
                headline = "CRACKING FOUR by $strikerName!",
                subtitle = fourAppreciations[seqIdx % fourAppreciations.size],
                badgeLabel = "FOUR (4)"
            )
        }

        return null
    }

    fun batterMilestoneBadge(runs: Int): String? = when {
        runs >= 150 -> "👑 150+"
        runs >= 100 -> "💯 100+"
        runs >= 50 -> "🔥 50+"
        else -> null
    }

    fun bowlerMilestoneBadge(wickets: Int): String? = when {
        wickets >= 5 -> "🏆 5W"
        wickets >= 3 -> "🌟 3W"
        else -> null
    }
}
